package io.github.umafarm.local;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.HardwareBuffer;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

/** The main thread owns the plan. The OCR worker can only propose an action. */
public final class FarmService extends AccessibilityService {
    static final String GAME = "com.komoe.umamusumeofficial";
    private static volatile FarmService live;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Ocr reader;
    private SharedPreferences prefs;
    private TextView stop;
    private int boundScreen=-1;
    private int stripeSeed,missingStripe;
    private boolean verifiedStripe,refreshDot;
    private boolean checkGameScreen() {return routine!=null || ura!=null && trainingStream();}
    private String screenLog() {return ura==null ? "UmaDaily" : "UmaUra";}
    private boolean needSharedScreen;
    private android.content.Context displayContext;
    private int screenId() {return boundScreen<0 ? Display.DEFAULT_DISPLAY : boundScreen;}
    private WindowManager screenWindows() {
        return (displayContext==null ? this : displayContext).getSystemService(WindowManager.class);
    }
    private GestureDescription.Builder gestureOnScreen() {
        return new GestureDescription.Builder().setDisplayId(screenId());
    }
    private int generation, count, limit;
    private boolean running, execute, inGame, single;
    private long began, uncertainSince, lastTap;
    private long runBegan;
    private int previousTaps;
    private final DailyFrames.ArenaTaps arenaTaps=new DailyFrames.ArenaTaps();
    private String candidate, sent;
    private Coach plan;
    private UraSession ura;
    private boolean uraWide;
    private String lastWindowCheck="";
    private long rotationSince=-1;
    private int freshAfterRotation;
    static boolean finaleResize(int w,int h) {
        FarmService s=live;
        return s!=null && s.running && s.inGame && s.boundScreen>0 && s.trainingStream() &&
                s.ura!=null && s.ura.mayRotate() && (w==720 && h==1280 || w==1280 && h==720);
    }
    private String uraLast="";
    private DailyFrames.StreamWatch uraWatch;
    private ScreenReview review;
    private DailyShortcut stadium;
    private RaceFlow race;
    private FrameProbe probe;
    private boolean streaming;
    private RewardPolicy.Frame rewardFirst;

    private String projectionMode="";
    private boolean sharedDaily() {
        return streaming && execute && daily!=null &&
                (DailyFrames.batch(projectionMode) && routine!=null ||
                 "mission_pages".equals(projectionMode) && daily.pages!=null);
    }
    private boolean trainingStream() {
        return streaming && plan!=null && daily==null && ordinary==null && !single &&
                (ura!=null && execute && UraSession.MODE.equals(projectionMode) || (execute ? "run" : "observe").equals(projectionMode));
    }
    static boolean waitingForProjection(String mode,boolean actions) {
        FarmService s=live;
        return s!=null && s.running && s.streaming && s.projectionMode.equals(mode) &&
                (actions ? s.sharedDaily() || s.execute && s.trainingStream() : !s.execute && (s.probe!=null || s.daily!=null || s.trainingStream()));
    }
    static void projectionClosed() {
        if (live!=null && live.running && live.streaming) live.finish("系统共享已停止，未继续操作");
    }
    private DailyShortcut.Frame stadiumFirst;
    private DailyCapture daily;
    private DailyRoutine routine;
    private int dailyWindow;
    private Ordinary ordinary;
    private int[] ordinaryCrop;
    private String manualRule;
    private String eventAreas;
    private long candidateTime, candidateStamp;

    static Ordinary current() { return live == null ? null : live.ordinary; }

    static void newOrdinary(int minimum, int ceiling, String target, ClockPolicy clocks) {
        FarmService s = live;
        if (s == null || s.running || s.ordinary != null) return;
        s.ordinary = new Ordinary(minimum, ceiling, target, clocks);
        s.prefs.edit().putString("mode", "ordinary").putBoolean("ordinaryPending", true).apply();
        s.record(s.ordinary.status());
    }

    static void manual(Ordinary expected, boolean confirm, boolean failed) {
        FarmService s = live;
        if (s == null || expected == null || s.ordinary != expected || s.running) return;
        String message;
        if (confirm) message = expected.needsFactors() ? expected.confirmFactors() : expected.confirmSaved();
        else message = failed ? expected.fail() : expected.cancel();
        s.closeIfDone();
        s.record(message);
    }

    private void closeIfDone() {
        if (ordinary != null && ordinary.done()) {
            ordinary = null;
            prefs.edit().remove("ordinaryPending").apply();
        }
    }

    static void pauseReview() {
        FarmService s = live;
        if (s != null && s.ordinary != null) s.finish("手动暂停");
    }


    public static boolean connected() { return live != null; }
    public static boolean startPlan(String mode,boolean shareDaily) {
        FarmService s = live;
        return s != null && s.begin(mode,shareDaily);
    }
    public static void stopPlan() {
        FarmService s = live;
        if (s == null) return;
        if (s.ordinary != null) {
            String message = s.ordinary.cancel();
            s.closeIfDone();
            if (s.running) s.finish(message);
            else s.record(message);
        } else s.finish("已手动停止");
    }

    @Override protected void onServiceConnected() {
        prefs = getSharedPreferences("plan", MODE_PRIVATE);
        prefs.edit().putBoolean("running", false).apply();
        if (prefs.getBoolean("ordinaryPending", false) && ordinary == null) {
            prefs.edit().remove("ordinaryPending").apply();
            record("普通培育失败 · 服务曾中断，进度未计入，请手动检查");
        }
        live = this;
    }
    private DailyLogin login;
    private DailyLogin.ReturnGate returns;
    private boolean outputRestored;
    private String overlapReason="";
    private int verifiedPeer=-1;
    private final DailyLogin.Mirror mirror=new DailyLogin.Mirror();
    private boolean dailyRunning() {
        return running && execute && routine!=null && daily!=null && daily.batch && !daily.observe && !daily.sale();
    }
    private boolean uraLogin() {
        return running && execute && inGame && ura!=null && trainingStream() && ura.beforeSetup();
    }
    private boolean mayWaitForLogin() {return uraLogin() || dailyRunning() && routine.flow.beforeFirstJob();}
    private boolean loginCurrent() {return uraLogin() || dailyRunning() && routine.current(this);}
    private boolean sharedGame() {return sharedDaily() || ura!=null && execute && trainingStream();}

    private int returnOwner(AccessibilityNodeInfo root) {
        int current=owner(root);
        if (!getSystemService(PowerManager.class).isInteractive() ||
                getSystemService(KeyguardManager.class).isKeyguardLocked()) return DailyLogin.OTHER;
        if (current==DailyLogin.MISSING || root!=null && getPackageName().contentEquals(root.getPackageName()))
            return MainActivity.inFront() ? DailyLogin.HELPER : DailyLogin.MISSING;
        return current;
    }

    private int owner(AccessibilityNodeInfo root) {
        if (!getSystemService(PowerManager.class).isInteractive() ||
                getSystemService(KeyguardManager.class).isKeyguardLocked()) return DailyLogin.OTHER;
        if (root==null || root.getPackageName()==null) return DailyLogin.MISSING;
        return GAME.contentEquals(root.getPackageName()) ? DailyLogin.GAME_WINDOW : DailyLogin.OTHER;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if (!running) return;
        if ((mayWaitForLogin() || login!=null) && e.getEventType()==AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                GAME.equals(String.valueOf(e.getPackageName()))) {
            String name=String.valueOf(e.getClassName());
            if (login==null && DailyLogin.signIn(name)) pauseBeforeJob(false);
            if (login!=null) login.window(name,e.getWindowId());
        }
        if (login==null && inGame && (review!=null || stadium!=null || daily!=null || race!=null || probe!=null || ura!=null))
            foreground("窗口已改变，停止核对");
    }

    // Only an explicitly started daily run can reconnect after returning to the helper.
    private boolean foreground(String reason) {
        if (login!=null) return false;
        if (game()) {rotationSince=-1;return true;}
        if(finaleResize(1280,720)) {
            AccessibilityNodeInfo root=getRootInActiveWindow();
            int who=owner(root);
            if(who==DailyLogin.MISSING || who==DailyLogin.GAME_WINDOW && root.getWindowId()==dailyWindow) {
                long now=SystemClock.elapsedRealtime();
                if(rotationSince<0)rotationSince=now;
                if(now-rotationSince<3600) {
                    ++generation;
                    interruptFinale();
                    again(420);
                    return false;
                }
            }
        }
        if (inGame && (dailyRunning() || uraLogin())) {
            try {
                int current=returnOwner(getRootInActiveWindow());
                if (dailyRunning() && (current==DailyLogin.HELPER || current==DailyLogin.MISSING) ||
                        current==DailyLogin.GAME_WINDOW && mayWaitForLogin()) {
                    pauseWindow(false,current!=DailyLogin.GAME_WINDOW);
                    return false;
                }
            } catch (RuntimeException unavailable) { /* stop on service failure */ }
        }
        finish(reason);
        return false;
    }

    private void pauseBeforeJob(boolean stalled) {pauseWindow(stalled,false);}

    private void pauseWindow(boolean stalled,boolean lost) {
        int token=++generation; // Invalidate OCR results, screenshot callbacks and the old monitor.
        login=new DailyLogin();
        verifiedPeer=-1;
        mirror.reset();
        outputRestored=false;
        overlapReason="";
        login.begin(dailyWindow,SystemClock.elapsedRealtime());
        DailyFrames.StreamWatch watch=ura!=null ? uraWatch : daily.watch;
        if (routine!=null) {
            routine.interrupted();
            daily.transition.reset();
            daily.firstText=null;
            daily.badFrames=daily.lateFrames=0;
        }
        watch.reset();
        if (inGame && streaming) {
            if (!sharedGame() || (!lost && !watch.reconnect(stalled)) || !ProjectionProbe.pauseDaily()) {
                finish("共享取图未恢复，请在游戏主页重新启动助手");return;
            }
            UraSession pilot=ura;
            worker.execute(()->{
                if (reader!=null) reader.clearCache();
                if (pilot!=null) pilot.interrupted(true);
            });
            android.util.Log.i(screenLog(),stalled ? "shared paused · no frames" : "shared paused · login");
        }
        if (lost) {
            record("游戏窗口已离开，正在核实是否回到助手");
            if (stop!=null) stop.setText("等待游戏 · 点此停止");
        } else if (stalled) {
            record("共享画面未更新，正在重新连接");
            if (stop!=null) stop.setText("停止 · 重连读屏");
        } else {
            record("等待游戏登录 · 账号和条款请自行核对，回游戏后继续");
            if (stop!=null) stop.setText("停止 · 等待游戏登录");
            android.util.Log.i(screenLog(),"login hold");
        }
        main.postDelayed(()->pollLogin(token),300);
    }

    private boolean canReadAgain() {
        return running && execute && login==null && daily!=null && daily.batch && !daily.observe &&
                !daily.sale() && routine!=null && (!streaming || sharedDaily()) && game() && routine.current(this);
    }

    // Called only between reads. Never rebuild the flow or reset the job deadline,
    // timestamp watermark, transaction reservations or the last confirmed action.
    private void rereadDaily(String status,int delay) {
        routine.interrupted();
        daily.firstText=null;
        worker.execute(()->{if (reader!=null) reader.clearCache();});
        record(status);
        if (stop!=null) stop.setText("停止 · "+status);
        again(delay);
    }

    private boolean recoverStalledStream() {
        if (ura!=null && trainingStream() && uraWatch.reconnect(true) && game()) {
            // Preserve the current session and its TP receipt. Replace only the
            // reader on this consent, never replay the last gesture.
            if (!ProjectionProbe.pauseDaily() || !ProjectionProbe.resumeDaily()) {
                finish("本局无法重连读屏，已保留进度");return true;
            }
            uraWatch.reset();
            UraSession pilot=ura;
            worker.execute(()->{if (reader!=null) reader.clearCache();pilot.interrupted(false);});
            android.util.Log.i("UmaUra","shared stream reattached display="+screenId());
            again(550);
            return true;
        }
        if (!sharedDaily() || !canReadAgain()) return false;
        if (mayWaitForLogin()) {
            pauseBeforeJob(true);
            return true;
        }
        if (!routine.recovery.reconnect()) return false;
        if (!ProjectionProbe.pauseDaily() || !ProjectionProbe.resumeDaily()) {
            finish("无法恢复共享取图，进度已保留");return true;
        }
        daily.badFrames=daily.lateFrames=0;
        daily.watch.reset();
        android.util.Log.i("UmaDaily","shared stream reattached during job");
        rereadDaily("重新连接读屏",600);
        return true;
    }

    private void failedRead(int token,DailyCapture operation,Throwable error,String reason) {
        if (!valid(token) || daily!=operation) return;
        int delay=canReadAgain() ? routine.recovery.retry(error) : 0;
        if (delay==0) {finish(reason+" · "+error.getClass().getSimpleName());return;}
        android.util.Log.i("UmaDaily","retry read "+error.getClass().getSimpleName()+" delay="+delay);
        rereadDaily("读屏中断，重新核对",delay);
    }

    private void reopenGame(int token,long now) {
        if (!valid(token) || !dailyRunning() || !routine.current(this) ||
                returnOwner(getRootInActiveWindow())!=DailyLogin.HELPER) {
            finish("前台或计划已变化，未重开游戏");return;
        }
        android.content.Intent intent=MainActivity.gameEntry(getPackageManager());
        if (intent==null) {finish("找不到繁中服游戏，进度已保留");return;}
        routine=new DailyRoutine(routine);
        arenaTaps.result(false);
        if (!syncSupplyDock()) return;
        dailyWindow=verifiedPeer=-1;
        dailyDock.progress();
        login.begin(-1,now);
        returns.sent(now);
        startActivity(intent);
        android.util.Log.i("UmaDaily","reopen game attempt="+returns.attempts()+" visited="+routine.visited+" count="+count);
        record("已重开游戏，保留本轮进度");
        if (stop!=null) stop.setText("重开游戏中 · 停止");
        main.postDelayed(()->pollLogin(token),350);
    }

    private boolean refreshLoginWindows() {
        DailyLogin.Refresh refresh=login.refresh;
        verifiedPeer=-1;
        mirror.reset();
        if (refresh.cycleOutput()) {
            // Keep the same consent and VirtualDisplay. Disconnect its output
            // for the new observation, not just the local accessibility cache.
            if (!ProjectionProbe.pauseDaily()) {
                finish("共享画面无法暂停，已保留日常进度");return false;
            }
            outputRestored=false;
        }
        int flag=AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS;
        boolean relisted=false;
        try {
            AccessibilityServiceInfo info=getServiceInfo();
            if (info!=null) {
                relisted=refresh.relist(info.flags,flag,flags->{
                    info.flags=flags;
                    setServiceInfo(info);
                },()->{
                    AccessibilityServiceInfo current=getServiceInfo();
                    return current!=null && (current.flags & flag)!=0;
                });
            }
            if (Build.VERSION.SDK_INT>=33) clearCache();
        } catch (RuntimeException e) {
            android.util.Log.i(screenLog(),"login window update failed "+e.getClass().getSimpleName());
        }
        // Another accessibility client may keep the old system list alive.
        // Even a confirmed subscription is not evidence that a window is gone.
        if (!relisted) {
            finish("无法恢复窗口列表，请检查助手无障碍服务");return false;
        }
        android.util.Log.i(screenLog(),"login windows attempt="+refresh.attempts()+
                " resubscribed=true outputPaused="+!outputRestored);
        if (stop!=null) stop.setText("重查登录窗口 "+refresh.attempts()+"/4 · 停止");
        return true;
    }
    private void pollLogin(int token) {
        if (!valid(token) || login==null) return;
        long now=SystemClock.elapsedRealtime();
        int decision=DailyLogin.STOP,id=-1,status=BLOCKED;
        try {
            AccessibilityNodeInfo root=getRootInActiveWindow();
            int owner=returnOwner(root);
            if (!loginCurrent()) {finish("计划变化，已暂停");return;}
            // Training shares the login window checks, never the daily relaunch path.
            int route=ura!=null ? DailyLogin.RESUME : returns.poll(now,owner);
            if (route==DailyLogin.REOPEN) {reopenGame(token,now);return;}
            if (route==DailyLogin.EXHAUSTED) {finish("本轮已重开两次，进度已保留");return;}
            if (route==DailyLogin.TIMEOUT) {finish("重开后未见游戏窗口，请检查游戏");return;}
            if (route==DailyLogin.WAIT) {
                login.interrupted();
                if (owner==DailyLogin.HELPER && !returns.launching() && stop!=null)
                    stop.setText("即将重开游戏 · 停止");
                main.postDelayed(()->pollLogin(token),300);return;
            }
            if (owner==DailyLogin.GAME_WINDOW) id=root.getWindowId();
            if (login.mayRead(id)) status=windowStatus(root);
            // Reattach the existing output while waiting for a stale mirror to disappear.
            // Do not read a frame until the foreground window passes the full gate.
            if (status==OVERLAPPED && inGame && sharedGame() && !outputRestored) {
                outputRestored=ProjectionProbe.resumeDaily();
                android.util.Log.i(screenLog(),"overlap hold, output="+outputRestored);
                if (!outputRestored) {finish("共享取图未恢复，进度已保留");return;}
                if (stop!=null) stop.setText("等待登录窗口恢复 · 停止");
            }
            decision=login.poll(now,owner,id,status==CLEAR,status==OVERLAPPED && sharedGame());
            if (decision==DailyLogin.WAIT && login.refresh.due(now,
                    status==OVERLAPPED && inGame && sharedGame() && outputRestored)) {
                if (!refreshLoginWindows()) return;
                // Discard the pre-refresh observation. Never act on a transient
                // empty list or on a window removal event caused by resubscribing.
                main.postDelayed(()->pollLogin(token),outputRestored ? 300 : 900);
                return;
            }
        } catch (RuntimeException unavailable) { /* never resume on an unverified surface */ }
        if (decision==DailyLogin.WAIT) {
            main.postDelayed(()->pollLogin(token),300);
            return;
        }
        if (decision!=DailyLogin.RESUME || !loginCurrent()) {
            android.util.Log.i(screenLog(),"login stop reason="+decision+" window="+status);
            if (decision==DailyLogin.OVERLAP_TIMEOUT || decision==DailyLogin.TIMEOUT && status==OVERLAPPED) {
                finish("登录窗口仍重叠。请保留游戏，在主页重新启动助手");return;
            }
            finish(decision==DailyLogin.TIMEOUT ? "登录等待超时，请回游戏主页再启动" : "登录期间游戏离开前台或设置变化，已停止");
            return;
        }
        if (inGame && streaming && (!sharedGame() || !outputRestored && !ProjectionProbe.resumeDaily())) {
            finish("系统共享未恢复，请在游戏主页重新启动助手");return;
        }
        if (inGame && streaming) ProjectionProbe.discardBeforeResume();
        android.util.Log.i(screenLog(),"login foreground verified after "+login.refresh.attempts()+" refreshes");
        returns.resumed();
        dailyWindow=id;
        login=null;
        if (routine!=null) routine.interrupted();
        if (ura!=null && stop!=null) stop.setText(UraProgress.running(count));
        began=now;
        record("已回到游戏，重新核对当前页面");
        android.util.Log.i(screenLog(),"login resume source="+(streaming ? "shared" : "accessibility"));
        if (inGame) monitorReview(token);
        if (valid(token)) again(350);
    }
    @Override public void onInterrupt() { finish("服务已中断"); }
    @Override public void onDestroy() {
        if (live == this) live = null;
        if (ordinary != null) {
            ordinary.cancel();
            closeIfDone();
            if (running) finish("普通培育失败 · 服务关闭");
            else record("普通培育失败 · 服务关闭");
        } else finish("服务已关闭");
        worker.execute(() -> { if (reader != null) reader.close(); });
        worker.shutdown();
        super.onDestroy();
    }
    private boolean begin(String mode,boolean shareDaily) {
        if (shareDaily && !DailyFrames.supported(mode) && !"observe".equals(mode)) return false;
        if (running) return false;
        if ("native".equals(mode)) {
            String scenario = prefs.getString("scenarioId", "");
            if (!scenario.isEmpty() && !"ura".equals(scenario)) return false;
        }
        if ("ordinary".equals(mode) != (ordinary != null)) return false;
        boolean shop = "shop".equals(mode);
        boolean batch=DailyFrames.batch(mode);
        if (shop && !prefs.getBoolean("shopAllCoins",false)) return false;
        if (batch && DailyFrames.scope(mode,DailyRoutine.mask(this,prefs,DailyDialog.read(prefs)))==0) return false;
        if (!DailyDialog.read(prefs).permits(mode)) return false;
        boolean reward=RewardPolicy.index(mode)>=0;
        if (reward && !RewardPolicy.enabled(mode,prefs.getInt("rewardMask",15))) return false;
        boolean inspect=DailyFrames.observe(mode);
        boolean readStream="daily_probe_stream".equals(mode) || DailyScanDialog.type(mode)>=0 || "club_stream".equals(mode) || "shop_stream".equals(mode) || "roster_stream".equals(mode);
        boolean paging="mission_pages".equals(mode);
        boolean dailyMode = inspect || paging || batch || reward || readStream || "shop_preview".equals(mode) ||
                shop || "club".equals(mode) || "legend".equals(mode) || "legend_bind".equals(mode);
        rewardFirst=null;
        if (ordinary == null && !dailyMode && !"screen".equals(mode) && !"observe".equals(mode) &&
                !(shareDaily && UraSession.MODE.equals(mode)) && !"run".equals(mode) && !"native".equals(mode) && !"stadium".equals(mode) &&
                !"career_race".equals(mode) && !"probe".equals(mode) && !"stream".equals(mode)) return false;
        generation++;
        review = null;
        stadium = "stadium".equals(mode) ? new DailyShortcut() : null;
        race = "career_race".equals(mode) ? new RaceFlow() : null;
        streaming = shareDaily || readStream || "stream".equals(mode);
        projectionMode=streaming ? mode : "";
        probe = "probe".equals(mode) || "stream".equals(mode) ? new FrameProbe() : null;
        stadiumFirst = null;
        routine=batch || inspect ? new DailyRoutine(this,prefs,mode) : null;
        daily = dailyMode ? new DailyCapture(batch ? "daily_flow" : mode, shop ? getSharedPreferences("shop_ledger", MODE_PRIVATE) : null) : null;
        if (batch) android.util.Log.i("UmaDaily","start jobs="+routine.selectedJobs()+" source="+(streaming ? "shared" : "accessibility"));
        if (daily!=null && daily.scan>=0) DailyScanDialog.store(daily.scan,"",this);
        dailyWindow = -1;
        needSharedScreen=false;
        boundScreen=-1;
        displayContext=null;
        verifiedPeer=-1;
        mirror.reset();
        returns=new DailyLogin.ReturnGate();
        login=null;
        eventAreas = "";
        ordinaryCrop = null;
        if (ordinary != null || "screen".equals(mode) || probe != null) {
            eventAreas = prefs.getString("eventAreas", "");
            try {
                if (ordinary != null) ordinaryCrop = Ordinary.crop(prefs.getString("ordinaryCrop", ""));
                manualRule = prefs.getString("eventRule", "");
                review = new ScreenReview(generation, EventRule.parse(manualRule));
            } catch (IllegalArgumentException badConfig) {
                record("请重新设置事件规则");
                return false;
            }
        }
        single = "native".equals(mode);
        ura=UraSession.MODE.equals(mode) ? new UraSession(this) : null;
        uraWide=false;rotationSince=-1;freshAfterRotation=0;lastWindowCheck="";
        uraLast="";uraWatch=ura==null ? null : new DailyFrames.StreamWatch();
        boolean run = ura!=null || paging || batch || reward || single || "run".equals(mode) || stadium != null || shop || race != null;
        execute = !inspect && run;
        count = 0;
        arenaTaps.reset();
        supplyDock=false;
        limit = ura!=null ? 1500 : paging ? 4 : batch ? (routine.enabled(DailyChecklist.ARENA) ? 100 : 32) : race != null ? RaceFlow.LIMIT : shop ? 3 : reward || single || stadium != null ? 1
                : Math.max(1, Math.min(200, prefs.getInt("limit",10)));
        plan = new Coach(prefs.getString("focus","speed"), prefs.getInt("alternate",-1), prefs.getInt("stamina",40),
                prefs.getInt("risk",5),MainActivity.profile(prefs));
        lastTap = uncertainSince = 0;
        candidate = sent = null;
        began = runBegan = SystemClock.elapsedRealtime();
        previousTaps=0;
        inGame = false;
        running = true;
        prefs.edit().putString("mode",mode).apply();
        record(run ? "等待游戏 · 执行模式" : "等待读取游戏 · 只读模式");
        again(650);
        return true;
    }
    private void record(String line) {
        String old = prefs.getString("log","");
        String report = new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+"  "+line+"\n"+old;
        prefs.edit().putBoolean("running",running).putInt("count",count)
                .putString("status",line).putString("log",report.substring(0,Math.min(2500,report.length()))).apply();
        if (stop != null) {
            String mode = execute ? "执行 "+arenaTaps.spent(count)+"/"+limit : "只读";
            if (daily!=null && daily.pages!=null) mode="只翻页 "+count+"/4";
            if (daily != null && daily.legend) mode = daily.bind ? "只读取样" : "只读核对";
            stop.setText(ura==null ? "停止 · "+mode : UraProgress.skill(count,line));
        }
    }
    private void finish(String why) {
        if (!running) return;
        running = false;
        if(ura!=null) {
            ura.rememberStop(why,count);
            android.util.Log.i("UmaUra","stop taps="+count+" "+why);
            ura=null;
        }
        login=null;
        if (daily!=null || stadium!=null) {
            if (daily!=null && daily.roster!=null) prefs.edit().putString("rosterReport",why).apply();
            else if (daily!=null && daily.scan==DailyScanDialog.ALARM) prefs.edit().putString("alarmReport",why).apply();
            else {
                String message=routine==null || daily.observe ? why : routine.report(why);
                prefs.edit().putString("dailyReport",message).putLong("dailyReportDay",DailyChecklist.day(System.currentTimeMillis())).apply();
            }
        }
        if (routine!=null || daily!=null && daily.pages!=null) {
            android.util.Log.i("UmaDaily","stop mode="+(routine==null ? "missions" : "daily")+
                    " source="+(streaming ? "shared" : "accessibility")+" taps="+(previousTaps+count)+
                    " bad="+(daily==null ? 0 : daily.badFrames)+" elapsed="+(SystemClock.elapsedRealtime()-runBegan));
            if (routine!=null) android.util.Log.i("UmaDaily","end reason="+why);
        }
        if (streaming) {
            streaming = false;
            ProjectionProbe.closeProbe();
        }
        review = null;
        rewardFirst=null;
        routine=null;
        daily = null;
        stadium = null;
        race = null;
        probe = null;
        stadiumFirst = null;
        eventAreas = "";
        generation++;
        // FIFO: discard line results after any in-flight read, before the next plan's first frame.
        worker.execute(() -> { if (reader != null) reader.clearCache(); });
        main.removeCallbacksAndMessages(null);
        if (stop != null) {
            try { screenWindows().removeView(stop); }
            catch (RuntimeException ignored) {}
            stop = null;
        }
        boundScreen=-1;
        displayContext=null;
        if (ordinary != null) why = "普通单局暂停 · " + why;
        record(why);
        android.widget.Toast.makeText(this, why, android.widget.Toast.LENGTH_LONG).show();
    }
    private long stopMovedAt;
    private boolean supplyDock;
    private String lastLegendCheck="";
    private final DailyFrames.Dock dailyDock=new DailyFrames.Dock();
    private void moveDailyStop(boolean remember) {
        if (!running || routine==null || daily==null || !daily.batch || daily.observe ||
                stop==null || !stop.isShown()) return;
        boolean left=!routine.stopLeft;
        try {
            WindowManager.LayoutParams p=(WindowManager.LayoutParams)stop.getLayoutParams();
            p.gravity=(left ? Gravity.LEFT : Gravity.RIGHT)|Gravity.TOP;
            screenWindows().updateViewLayout(stop,p);
        } catch (RuntimeException lost) {
            finish("无法移动停止按钮，已暂停");
            return;
        }
        routine.stopLeft=left;
        if (remember) prefs.edit().putBoolean("dailyStopLeft",left).apply();
        dailyDock.moved();
        invalidateDockFrames();
        if (login==null) stop.setText(remember ? "停止 · 长按换边" : "停止 · 换边重读");
        android.util.Log.i("UmaDaily",remember ? "dock manual" : "dock clear and reread");
    }
    private void invalidateDockFrames() {
        stopMovedAt=SystemClock.elapsedRealtime();
        routine.interrupted();
        worker.execute(()->{if (reader!=null) reader.clearCache();});
        if (streaming) ProjectionProbe.discardBeforeResume();
    }
    private boolean syncSupplyDock() {
        return supplyDock==routine.supplying() || placeDailyDock(false);
    }
    // Keep a single overlay window for the whole daily run. Replacing it can
    // leave the old window in getWindows() after the new button is attached.
    private boolean placeDailyDock(boolean sale) {
        if (routine==null || stop==null || !stop.isShown()) {
            finish("停止按钮不可用，已暂停");
            return false;
        }
        try {
            WindowManager.LayoutParams p=(WindowManager.LayoutParams)stop.getLayoutParams();
            p.gravity=(!sale && routine.stopLeft ? Gravity.LEFT : Gravity.RIGHT)|Gravity.TOP;
            supplyDock=!sale && routine.supplying();
            p.y=sale ? DailyFrames.SALE_Y : DailyFrames.stopY(supplyDock);
            stop.setLongClickable(!sale);
            stop.setContentDescription(sale ? "轻点停止特卖" : "轻点停止日常，长按左右换边");
            screenWindows().updateViewLayout(stop,p);
        } catch(RuntimeException lost) {
            finish("无法移动停止按钮，已暂停");
            return false;
        }
        dailyDock.progress();
        invalidateDockFrames();
        android.util.Log.i("UmaDaily",sale?"shop dock enter":supplyDock?"refill dock enter":"daily dock restored");
        return true;
    }
    private void showStop() {
        stripeSeed=(int)SystemClock.elapsedRealtime();
        missingStripe=0;
        verifiedStripe=false;
        if (boundScreen>0 && streaming && checkGameScreen()) {
            stop=new TextView(displayContext) {
                final Paint stripe=new Paint();
                @Override protected void onDraw(Canvas canvas) {
                    super.onDraw(canvas);
                    for(int i=0;i<12;i++) {
                        int x=getWidth()/2-24+i*4;
                        stripe.setColor(DailyFrames.stripe(i,stripeSeed));
                        canvas.drawRect(x,1,x+4,5,stripe);
                    }
                    // Cause a real composition even on a stationary splash. This pixel
                    // is outside the signature, never used as proof of a valid frame.
                    if (refreshDot) {
                        stripe.setColor(Color.WHITE);
                        canvas.drawRect(getWidth()/2+25,1,getWidth()/2+27,3,stripe);
                    }
                }
            };
        } else stop = new TextView(displayContext==null ? this : displayContext);
        stop.setTextColor(Color.WHITE);
        stop.setTextSize(13);
        int dp = Math.max(1,Math.round(getResources().getDisplayMetrics().density));
        stop.setPadding(10*dp,10*dp,10*dp,10*dp);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(execute ? 0xed993526 : 0xed065d56);
        bg.setCornerRadius(dp*15);
        stop.setBackground(bg);
        stop.setOnClickListener(v -> stopPlan());
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-2,-2,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        p.gravity = Gravity.END|Gravity.TOP;
        p.y = getResources().getDisplayMetrics().heightPixels / 4;
        if (race != null || probe != null) p.y = 275;
        // Keep the stop control away from the reader's text and portrait regions.
        if (routine!=null && !daily.sale()) {
            stopMovedAt=-1;
            dailyDock.progress();
            if (execute && daily.batch && !daily.observe) {
                routine.stopLeft=prefs.getBoolean("dailyStopLeft",false);
                stop.setOnLongClickListener(v->{moveDailyStop(true);return true;});
                stop.setContentDescription("轻点停止日常，长按左右换边");
            }
        }
        // Match the fixed 720x1280 capture coordinates even when system font scaling changes.
        if (daily!=null && daily.roster==null) {
            boolean left=routine!=null && !daily.sale() && routine.stopLeft;
            p.gravity=(left ? Gravity.LEFT : Gravity.RIGHT)|Gravity.TOP;
            p.y=daily.sale() ? DailyFrames.SALE_Y : DailyFrames.stopY(supplyDock);
            stop.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,18);
            stop.setIncludeFontPadding(false);
            stop.setMaxLines(2);
            stop.setMaxWidth(DailyFrames.STOP_W);
            stop.setMaxHeight(DailyFrames.STOP_H);
            stop.setMinWidth(110);
            stop.setMinHeight(48);
            stop.setEllipsize(android.text.TextUtils.TruncateAt.END);
            stop.setGravity(Gravity.CENTER);
            stop.setPadding(6,2,6,2);
        } else if (daily!=null) p.y=1000;
        if(ura!=null) {
            p.gravity=Gravity.LEFT|Gravity.TOP;p.y=UraFactorRow.NORMAL_Y;p.width=110;p.height=46;
            stop.setText(UraProgress.running(count));
            stop.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,17);
            stop.setIncludeFontPadding(false);
            stop.setMaxLines(2);
            stop.setPadding(1,1,1,1);stop.setGravity(Gravity.CENTER);
        }
        screenWindows().addView(stop,p);
        record(execute ? "已接入 · 两帧一致才执行" : "已接入 · 只读核对");
    }
    private boolean game() {
        try { return login==null && activeGameWindow(getRootInActiveWindow()); }
        catch (RuntimeException inaccessible) {
            if(ura!=null)windowCheck("窗口信息不可用 · "+inaccessible.getClass().getSimpleName());
            return false;
        }
    }
    private int windowCheck(String reason) {
        if(ura!=null && !reason.equals(lastWindowCheck)) {
            lastWindowCheck=reason;
            android.util.Log.i("UmaUra","window "+reason);
        }
        return BLOCKED;
    }
    private boolean activeGameWindow(AccessibilityNodeInfo root) {
        return windowStatus(root)==CLEAR;
    }
    private static final int BLOCKED=0, CLEAR=1, OVERLAPPED=2;
    private int windowStatus(AccessibilityNodeInfo root) {
        if (owner(root)!=DailyLogin.GAME_WINDOW) return BLOCKED;
        android.util.SparseArray<List<AccessibilityWindowInfo>> groups=getWindowsOnAllDisplays();
        for (int i=0;i<groups.size();i++) {
            int id=groups.keyAt(i);
            if (id!=0 && !checkGameScreen()) continue;
            List<AccessibilityWindowInfo> windows=groups.valueAt(i);
            for (AccessibilityWindowInfo w:windows) {
                if (w.getType()!=AccessibilityWindowInfo.TYPE_APPLICATION || w.getDisplayId()!=id ||
                        w.getId()!=root.getWindowId()) continue;
                Display display=getSystemService(android.hardware.display.DisplayManager.class).getDisplay(id);
                // A new display is eligible only after our own confirmed reopen.
                // pauseWindow invalidated all captures and actions before that launch.
                boolean relaunch=login!=null && returns.launching() && login.mayRead(w.getId()) && sharedDaily();
                if (!DailyFrames.displayAllowed(relaunch ? -1 : boundScreen,id,checkGameScreen(),
                        display!=null && display.isValid() && display.getState()==Display.STATE_ON,
                        display==null || (display.getFlags() & Display.FLAG_PRIVATE)!=0,
                        w.isFocused(),w.isActive(),w.getId()==root.getWindowId())) return BLOCKED;
                if (id!=0 && !streaming) {needSharedScreen=true;return BLOCKED;}
                boolean changing=boundScreen!=id;
                if (!changing && stop!=null && (!stop.isAttachedToWindow() || !stop.isShown() ||
                        stop.getDisplay()==null || stop.getDisplay().getDisplayId()!=id)) return BLOCKED;
                android.content.Context target=!changing ? displayContext :
                        id==Display.DEFAULT_DISPLAY ? null : createDisplayContext(display);
                int status=(ura==null && stadium==null && daily==null && race==null && probe==null) ? CLEAR :
                        dailyWindowStatus(w,windows,target==null ? this : target);
                if (!changing || status!=CLEAR) return status;
                boolean replace=stop!=null;
                if (replace) {
                    if (!relaunch) return BLOCKED;
                    if (stop.isAttachedToWindow()) screenWindows().removeViewImmediate(stop);
                    stop=null;
                }
                displayContext=target;
                boundScreen=id;
                if (checkGameScreen()) android.util.Log.i(screenLog(),"game display="+id);
                if (replace) {
                    showStop();
                    ProjectionProbe.discardBeforeResume();
                    return BLOCKED; // Require a fresh stable window and the new overlay.
                }
                return CLEAR;
            }
        }
        return BLOCKED;
    }
    private int dailyWindowStatus(AccessibilityWindowInfo app,List<AccessibilityWindowInfo> windows,
                                  android.content.Context target) {
        if (login!=null ? !login.mayRead(app.getId()) : dailyWindow!=-1 && dailyWindow!=app.getId()) return BLOCKED;
        Rect display = target.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        Rect area = new Rect();
        app.getBoundsInScreen(area);
        if (!area.equals(display)) {
            // A display context may still have the pre-rotation metrics.
            // Only trust the active window if the same physical display
            // independently confirms its entire, exactly swapped rectangle.
            android.graphics.Point real=new android.graphics.Point();
            if(ura!=null && ura.mayRotate() && trainingStream() && app.getDisplayId()>0 &&
                    area.left==0 && area.top==0 && display.left==0 && display.top==0) {
                Display screen=getSystemService(android.hardware.display.DisplayManager.class)
                        .getDisplay(app.getDisplayId());
                if(screen!=null && screen.isValid())screen.getRealSize(real);
            }
            if(!UraFinale.swapped(display.width(),display.height(),area.width(),area.height(),real.x,real.y))
                return windowCheck("游戏窗口 "+area.width()+"×"+area.height()+" 与屏幕 "+
                        display.width()+"×"+display.height()+" 不符");
            if(!"rotated".equals(lastWindowCheck))android.util.Log.i("UmaUra","verified rotated bounds "+real.x+"x"+real.y);
            lastWindowCheck="rotated";
            display=new Rect(area);
        }
        boolean wide=ura!=null && ura.mayRotate() && trainingStream() &&
                app.getDisplayId()>0 && area.equals(new Rect(0,0,1280,720));
        if ((ura!=null || stadium != null || race != null || daily != null && (routine!=null || daily.pages!=null || daily.shop != null || !daily.claim.isEmpty()))
                && !wide && !area.equals(new Rect(0, 0, 720, 1280)))
            return windowCheck("当前窗口 "+area.width()+"×"+area.height()+"，未确认决赛结束");
        int own = stop == null ? -1 : stop.createAccessibilityNodeInfo().getWindowId();
        boolean twin=false;
        for (AccessibilityWindowInfo other : windows) {
            if (other.getDisplayId() != app.getDisplayId() || other.getLayer() <= app.getLayer()) continue;
            if (own >= 0 && other.getId() == own &&
                    other.getType() == AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) continue;
            other.getBoundsInScreen(area);
            if (!Rect.intersects(area,display)) continue;
            if (twin || !DailyLogin.sameSurface(app.getTitle(),other.getTitle(),
                    other.getType()==AccessibilityWindowInfo.TYPE_APPLICATION,area.equals(display),
                    other.isFocused(),other.isActive())) return BLOCKED;
            if (login==null && other.getId()!=verifiedPeer) return BLOCKED;
            AccessibilityNodeInfo peer=other.getRoot();
            boolean gameRoot=peer!=null && owner(peer)==DailyLogin.GAME_WINDOW;
            boolean gamePeer=false;
            boolean signed=login==null || !login.accountWindow(other.getId());
            // MuMu can leave a rootless mirror of the login activity above the focused
            // game. Never use a title alone, or accept a live foreign/account root.
            boolean task=DailyLogin.sameTask(app.toString(),other.toString());
            boolean proxy=peer!=null && peer.getWindowId()==app.getId();
            // An independent live root can be a real sign-in page, even if its
            // package matches and its window-state event was coalesced.
            if (DailyLogin.mirrorCandidate(sharedGame(),
                    login!=null && outputRestored || verifiedPeer==other.getId(),signed,
                    task,peer==null,gameRoot,proxy)) {
                gamePeer=mirror.accept(SystemClock.elapsedRealtime(),app.getId(),other.getId());
                if (gamePeer && verifiedPeer<0) android.util.Log.i(screenLog(),"verified stable same-task mirror");
            } else mirror.reset();
            if (!DailyLogin.verifiedTwin(sharedGame(),true,gamePeer,signed)) {
                String state=(peer==null?"missing":!gameRoot?"foreign":proxy?"main-proxy":"other")+
                        " signed="+signed+" task="+task;
                if (!state.equals(overlapReason)) {
                    android.util.Log.i(screenLog(),"overlap state="+state);
                    overlapReason=state;
                }
                return OVERLAPPED;
            }
            verifiedPeer=other.getId();
            twin=true;
        }
        if (!twin) {verifiedPeer=-1;mirror.reset();}
        if (login==null) dailyWindow=app.getId();
        if(ura!=null)uraWide=wide;
        return CLEAR;
    }
    private boolean valid(int token) { return running && token == generation; }
    private void monitorReview(int token) {
        if (!valid(token) || (review == null && stadium == null && daily == null && race == null)) return;
        if (!foreground("游戏不在前台，停止核对")) return;
        if (routine!=null && daily!=null && !daily.sale() && !daily.observe) {
            long now=SystemClock.elapsedRealtime();
            long age=daily.transition.elapsed(began,now);
            if (daily.transition.stalled(began,now)) {
                finish(daily.transition.label()+"超时，保留本次进度，未重复点击");return;
            }
            if (age>90000) {
                android.util.Log.i("UmaDaily","timeout pending="+routine.flow.attempted+" visited="+routine.visited);
                finish((routine.waiting.isEmpty() ? "未能核对"+routine.hint() : routine.waiting)+"，已暂停"+(routine.last.isEmpty() ? "" : "。上一步 · "+routine.last));
                return;
            }
        } else if (SystemClock.elapsedRealtime() - began > (race == null ? 30000 : 50000)) {
            finish(race != null ? "赛后快进超时，已停止" :
                    daily!=null && daily.shop!=null ? "限时特卖 · 核对超时，请检查订单，未重复操作" :
                    daily != null ? "日常核对超时，已停止" :
                    stadium == null ? "只读核对超时，未执行操作" : "竞技场核对超时，已停止");
            return;
        }
        main.postDelayed(() -> monitorReview(token), 300);
    }
    private void again(long delay) {
        final int token = generation;
        main.postDelayed(() -> { if (valid(token)) scan(token); },delay);
    }
    private void interruptFinale() {
        UraSession pilot=ura;
        if(pilot==null)return;
        verifiedStripe=false;missingStripe=0;freshAfterRotation=2;
        uraWatch.reset();
        ProjectionProbe.discardBeforeResume();
        worker.execute(()->{
            if(reader!=null)reader.clearCache();
            pilot.interrupted(false);
        });
    }
    private boolean syncUraDock(boolean clear,UraStep step) {
        if(stop==null || !stop.isShown()) {
            finish("停止按钮不可见，已保留进度");return false;
        }
        try {
            WindowManager.LayoutParams p=(WindowManager.LayoutParams)stop.getLayoutParams();
            boolean old=p.y==UraFactorRow.CLEAR_Y;
            if(step.kind!=UraStep.WAIT &&
                    (UraFactorRow.blocks(step.x,step.y,old) || UraFactorRow.blocks(step.x,step.y,clear))) {
                finish("停止控件与目标重叠，单局暂停");return false;
            }
            if(p.y==UraFactorRow.stopY(clear))return true;
            p.y=UraFactorRow.stopY(clear);
            screenWindows().updateViewLayout(stop,p);
        } catch(RuntimeException lost) {
            finish("无法移动停止按钮，单局暂停");return false;
        }
        // A queued frame still has the stripe at its old location. Require a
        // freshly verified frame before the next OCR pass, just as after rotation.
        verifiedStripe=false;missingStripe=0;freshAfterRotation=2;
        ProjectionProbe.discardBeforeResume();
        worker.execute(()->{if(reader!=null)reader.clearCache();});
        android.util.Log.i("UmaUra",clear?"dock clear factor rows":"dock restored");
        return true;
    }
    private void advanceUra(int token,UraSession pilot,UraStep step,long sampled) {
        if (!valid(token) || pilot!=ura || !trainingStream()) return;
        if(step.kind==UraStep.DONE || step.kind==UraStep.STOP) {
            if (step.kind==UraStep.DONE) {
                if (!foreground("结算时已离开游戏，保留本局")) return;
                if (SystemClock.elapsedRealtime()-sampled>3100) {finish("结算画面已过期，保留本局");return;}
            }
            if(step.kind==UraStep.DONE && !pilot.complete(step.msg)) {
                finish("已回主页，记录保存待核对，保留本局保护。");return;
            }
            finish(step.msg);return;
        }
        if(!syncUraDock(pilot.readingFactors(),step))return;
        if(step.kind==UraStep.WAIT) {
            if(!uraLast.equals(step.msg)) {
                android.util.Log.i("UmaUra","wait "+step.msg);
                record(step.msg);uraLast=step.msg;
            }
            if (stop!=null && login==null) {
                String status=pilot.waitLabel(count,sampled,step.msg);
                if (!status.contentEquals(stop.getText())) stop.setText(status);
            }
            again(step.delay);return;
        }
        if (count>=limit || SystemClock.elapsedRealtime()-sampled>3100) {
            finish("动作次数或画面延迟超限，单局暂停");return;
        }
        if (!foreground("游戏已离开前台，单局暂停")) return;
        if(!pilot.validOrientation(uraWide,step)){finish("目标已转屏，未点击");return;}
        Path path=new Path();path.moveTo(step.x,step.y);
        if(step.kind==UraStep.SWIPE) path.lineTo(step.x2,step.y2);
        GestureDescription.StrokeDescription stroke=new GestureDescription.StrokeDescription(
                path,0,step.duration,step.hold>0);
        GestureDescription g=gestureOnScreen().addStroke(stroke).build();
        if (!pilot.reserve(step)) {finish("开局已提交或本机记录失败，未再次开局");return;}
        if (!valid(token) || pilot!=ura || !foreground("窗口已变化，单局暂停")) return;
        if(!pilot.validOrientation(uraWide,step)){finish("目标已转屏，未点击");return;}
        if (SystemClock.elapsedRealtime()-sampled>3100 || stop==null || !stop.isShown()) {
            finish("画面已过期或停止按钮不可见，保留进度");return;
        }
        uraLast="";
        GestureResultCallback done=new GestureResultCallback(){
            @Override public void onCompleted(GestureDescription gesture) {
                if (!valid(token) || pilot!=ura) return;
                count++;
                pilot.recordStep(step);
                android.util.Log.i("UmaUra",count+" ("+step.x+","+step.y+") "+step.msg);
                record(step.msg);
                again(step.delay);
            }
            @Override public void onCancelled(GestureDescription gesture) {
                if(valid(token)) finish("单局手势被取消，已保留进度");
            }
        };
        GestureResultCallback release=done;
        if(step.hold>0) {
            // A new tap here could select a row. Use only the continuation of
            // the original pointer, on the original display, without moving.
            Path end=new Path();
            end.moveTo(step.x2,step.y2);
            GestureDescription lift=gestureOnScreen()
                    .addStroke(stroke.continueStroke(end,0,step.hold,false)).build();
            release=new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription gesture) {
                    if(!valid(token) || pilot!=ura) return;
                    if(screenId()!=g.getDisplayId()) {finish("滑动时游戏窗口已变化，保留进度");return;}
                    if(!foreground("滑动时游戏已离开前台，保留进度"))return;
                    try {
                        if(!dispatchGesture(lift,done,main))finish("系统拒绝结束滑动，已保留进度");
                    } catch(RuntimeException error) {
                        finish("技能列表滑动被中断，已保留进度");
                    }
                }
                @Override public void onCancelled(GestureDescription gesture) {done.onCancelled(gesture);}
            };
        }
        if (!dispatchGesture(g,release,main)) finish("系统拒绝单局手势，已保留进度");
    }
    private void scan(final int token) {
        long age = SystemClock.elapsedRealtime() - began;
        if (ura!=null && age>60*60*1000) {finish("单局超过 60 分钟，已暂停");return;}
        if (ura==null && age > 20*60*1000 &&
                !(dailyRunning() && routine.flow.beforeFirstJob() && daily.transition.downloading(began,began+age))) {
            finish("本步骤已达时限，保留本次进度");return;
        }
        try {
            if (inGame && !foreground("游戏不在前台，计划停止")) return;
            if (!inGame && !game()) {
                if (needSharedScreen) {finish("游戏在独立屏，请勾选系统连续读屏后启动日常");return;}
                if (dailyRunning() && age>2000 && returnOwner(getRootInActiveWindow())==DailyLogin.HELPER) {
                    pauseWindow(false,true);return;
                }
                if (age > 15000) finish(stop!=null ? "游戏窗口或停止按钮未能在同一屏核实，未点击" :
                        boundScreen>=0 ? "游戏窗口未能核实全屏和遮挡，未点击" :
                        ura!=null && !lastWindowCheck.isEmpty() && !"rotated".equals(lastWindowCheck) ?
                                lastWindowCheck+"，未点击" : "未检测到当前游戏窗口，未点击");
                else again(650);
                return;
            }
            if (!inGame) {
                // addView schedules attachment. Do not test getDisplay() in
                // the same message or assume that a submitted view is visible.
                if (stop==null) {
                    showStop();
                    if (valid(token)) again(300);
                    return;
                }
                inGame = true;
                if (checkGameScreen()) android.util.Log.i(screenLog(),"stop attached display="+screenId());
                if (stadium != null || daily != null || race != null || trainingStream()) {
                    if (streaming && !ProjectionProbe.open()) {finish("无法建立共享，请确认系统授权");return;}
                    if (daily != null) {
                        String reason = daily.unavailable();
                        if (reason != null) { finish("限时特卖 · " + reason); return; }
                    }
                    monitorReview(token);
                    // On resume the compositor may briefly present the previous game surface.
                    if (valid(token)) again(race != null ? 2400 : 1000);
                    return;
                }
                if (review != null) {
                    monitorReview(token);
                    if (!valid(token)) return;
                    if (streaming && !ProjectionProbe.open()) { finish("未建立系统共享，已停止"); return; }
                    final ScreenReview pending = review;
                    final String rule = manualRule;
                    // Reading both copies must not consume the two-frame time budget.
                    worker.execute(() -> {
                        try {
                            pending.prepare(new Library(getFilesDir()), rule);
                            main.post(() -> {
                                if (valid(token) && review == pending) again(650);
                            });
                        } catch (RuntimeException | LinkageError e) {
                            main.post(() -> {
                                if (valid(token)) finish("资料库无法加载，停止核对");
                            });
                        }
                    });
                    return;
                }
                again(650);
                return;
            }
            final Coach coach = plan;
            final ScreenReview check = review;
            final DailyShortcut shortcut = stadium;
            final RaceFlow sequence = race;
            final FrameProbe measurement = probe;
            final DailyCapture operation = daily;
            final String regions = eventAreas;
            final Ordinary session = ordinary;
            final int[] crop = ordinaryCrop;
            final long frameTime = SystemClock.elapsedRealtime();
            if (streaming) {
                final boolean train=trainingStream();
                final UraSession pilot=ura;
                if (!train && (execute && !sharedDaily() || operation==null && (measurement==null || check==null))) {
                    finish("共享只支持读屏"); return;
                }
                final Bitmap frame;
                try {
                    if(pilot!=null && pilot.mayRotate() && boundScreen>0) {
                        int align=ProjectionProbe.alignFinale(uraWide);
                        if(align<0){finish("结尾转屏无法核对读屏尺寸，已保留进度");return;}
                        if(align>0) {
                            interruptFinale();
                            android.util.Log.i("UmaUra",uraWide?"finale landscape":"finale portrait");
                            stop.setText("停止 "+count+"\n转屏");
                            again(400);return;
                        }
                    }
                    frame = ProjectionProbe.latest();
                } catch (IllegalStateException staleBuffer) {
                    if (!recoverStalledStream()) finish("系统共享画面不可用，已保留进度");
                    return;
                }
                if (frame==null) {
                    if (pilot!=null && uraWatch.missing(frameTime)) {
                        if (!recoverStalledStream()) finish("本局读屏重连后仍未收到新画面，已保留进度");
                        return;
                    }
                    if (operation!=null && operation.batch) {
                        boolean cold=dailyRunning() && mayWaitForLogin() && count==0 && previousTaps==0;
                        if (operation.watch.missing(frameTime,cold)) {
                            android.util.Log.i("UmaDaily","capture timeout opening="+cold+" "+ProjectionProbe.diagnostics());
                            if (!recoverStalledStream()) finish("系统共享没有新画面，已保留日常进度");
                            return;
                        }
                        if (stop!=null && sharedDaily() && operation.watch.redraw(frameTime)) {
                            refreshDot=!refreshDot;
                            stop.postInvalidateOnAnimation();
                        }
                    }
                    again(90);
                    return;
                }
                if (boundScreen>0) {
                    int[] origin=new int[2];
                    stop.getLocationOnScreen(origin);
                    boolean wide=pilot!=null && pilot.mayRotate() && uraWide;
                    if (frame.getWidth()!=(wide?1280:720) || frame.getHeight()!=(wide?720:1280) ||
                            !DailyFrames.sameScreen(frame::getPixel,origin[0]+stop.getWidth()/2-24,origin[1]+1,stripeSeed)) {
                        frame.recycle();
                        if (routine!=null) routine.interrupted();
                        if(pilot!=null && pilot.mayRotate()) {
                            if(verifiedStripe)interruptFinale();
                            freshAfterRotation=2;
                        }
                        if (pilot!=null && verifiedStripe ||
                                operation!=null && operation.shop!=null && !operation.interruptShopPair() || ++missingStripe>=8) {
                            android.util.Log.i(screenLog(),"projection screen not verified display="+boundScreen);
                            finish("未能核对共享画面与游戏在同一屏，已暂停");return;
                        }
                        again(400);return;
                    }
                    if (missingStripe>0 || !verifiedStripe)
                        android.util.Log.i(screenLog(),"projection verified display="+boundScreen);
                    verifiedStripe=true;
                    missingStripe=0;
                    if(pilot!=null && freshAfterRotation>0 && --freshAfterRotation>0) {
                        frame.recycle();again(200);return;
                    }
                }
                if (pilot!=null) uraWatch.reset();
                if (operation!=null) operation.watch.frameAccepted();
                final long timestamp = ProjectionProbe.stamp();
                final long sampled=ProjectionProbe.captureStart(frameTime);
                worker.execute(() -> {
                    try {
                        if (pilot!=null) {
                            if(reader==null) reader=new Ocr(getApplicationContext());
                            UraStep step=pilot.next(frame,reader,frameTime);
                            main.post(()->{
                                try { advanceUra(token,pilot,step,sampled); }
                                catch(RuntimeException e) {
                                    if (valid(token) && pilot==ura)
                                        finish("单局操作中断，保留进度 · "+e.getClass().getSimpleName());
                                }
                            });
                        } else if (train) {
                            int w=frame.getWidth(),h=frame.getHeight();
                            Coach.Step step=coach.inspect(frame,reader);
                            main.post(()->{if (valid(token) && trainingStream()) decide(step,w,h,sampled,timestamp,token);});
                        } else if (operation!=null) readDaily(frame,operation,sampled,timestamp,token);
                        else measure(frame,token,measurement,check,regions,frameTime,timestamp);
                    }
                    catch (Exception | LinkageError e) {
                        if (pilot!=null) android.util.Log.e("UmaUra","单局读取中断",e);
                        main.post(() -> failedRead(token,operation,e,"共享画面读取中断"));
                    } finally { frame.recycle(); }
                });
                return;
            }
            takeScreenshot(screenId(), getMainExecutor(), new TakeScreenshotCallback() {
                public void onFailure(int code) {
                    if (!valid(token) || !foreground("游戏画面已移出前台")) return;
                    if (code==ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT && operation!=null && daily==operation &&
                            operation.batch && routine!=null && operation.watch.intervalRetry()) {
                        routine.interrupted();
                        operation.firstText=null;
                        again(650);
                        return;
                    }
                    finish("系统未允许截图 · "+code);
                }
                public void onSuccess(ScreenshotResult result) {
                    try (HardwareBuffer buffer = result.getHardwareBuffer()) {
                        if (!valid(token)) return;
                        if (!foreground("已离开游戏")) return;
                        if (operation!=null) operation.watch.reset();
                        Bitmap hw = Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                        if (hw == null) { failedRead(token,operation,new IllegalStateException(),"屏幕缓冲区不可读"); return; }
                        Bitmap b = hw.copy(Bitmap.Config.ARGB_8888,false);
                        hw.recycle();
                        if (b == null) { failedRead(token,operation,new IllegalStateException(),"画面复制失败"); return; }
                        final long stamp = result.getTimestamp();
                        worker.execute(() -> {
                            try {
                                int width = b.getWidth(), height = b.getHeight();
                                if (measurement != null) {
                                    measure(b,token,measurement,check,regions,frameTime,stamp);
                                    return;
                                }
                                if (sequence != null) {
                                    GameViewport view = width == 720 && height == 1280 ?
                                            GameViewport.find(width, height, (y, row) ->
                                                    b.getPixels(row, 0, width, 0, y, width, 1)) : null;
                                    RacePageReader.Page raw = RacePageReader.read(width, height, b::getPixel);
                                    boolean dim = raw == RacePageReader.Page.FIRST &&
                                            RacePageReader.dimResultEdges(width,height,b::getPixel);
                                    RacePageReader.Page page = view != null || dim ? raw : RacePageReader.Page.UNKNOWN;
                                    String diagnostic = width+"×"+height+(view == null ? " 边界未确认 " : " ")+raw.name()
                                            + (raw == RacePageReader.Page.UNKNOWN ?
                                            RacePageReader.preparationMismatch(width,height,b::getPixel) : "");
                                    main.post(() -> {
                                        if (valid(token) && race == sequence)
                                            advanceRace(page, frameTime, stamp, token, diagnostic);
                                    });
                                    return;
                                }
                                if (operation != null) {
                                    readDaily(b,operation,frameTime,stamp,token);
                                    return;
                                }
                                if (reader == null) reader = new Ocr(getApplicationContext());
                                if (shortcut != null) {
                                    DailyShortcut.Frame frame = StadiumReader.read(b, reader, stamp);
                                    main.post(() -> {
                                        if (valid(token) && stadium == shortcut)
                                            stadiumResult(frame, frameTime, stamp, token);
                                    });
                                    return;
                                }
                                if (check != null) {
                                    boolean waiting = check.startup.waitForFirstFrame(width, height,
                                            (y, row) -> b.getPixels(row, 0, width, 0, y, width, 1));
                                    ScreenReader.Observation seen = waiting ? null : new ScreenReader(reader, regions, check.snapshot()).read(
                                            b, true, crop, session == null ? null : screen -> coach.turnDetails(screen, reader));
                                    main.post(() -> {
                                        if (!valid(token) || review != check) return;
                                        Rect bounds = screenWindows().getMaximumWindowMetrics().getBounds();
                                        if (bounds.width() != width || bounds.height() != height) {
                                            finish("显示区域已改变，停止核对");
                                            return;
                                        }
                                        long now = SystemClock.elapsedRealtime();
                                        if (now - began > 30000) { finish("核对超时"); return; }
                                        if (waiting) {
                                            String issue = ScreenReview.frameIssue(frameTime, now, stamp, game());
                                            if (issue != null) { finish("只读 · " + issue); return; }
                                            record("切回游戏时画面全黑，等待首帧");
                                            again(850);
                                            return;
                                        }
                                        String answer = check.accept(frameTime, now, stamp,
                                                game(), seen.page, seen.signature, seen.width, seen.height, seen.top, seen.event);
                                        if (answer == null) {
                                            record("只读 · 正在核对第二帧");
                                            again(650);
                                        } else if (check.notebookEvent() != null) {
                                            rememberEvent(check, token, answer);
                                        } else if (session != null && session == ordinary &&
                                                check.verifiedPage() != ScreenClassifier.Page.UNKNOWN) {
                                            String receipt = session.receive(check);
                                            closeIfDone();
                                            finish(receipt);
                                        } else finish("只读 · " + answer);
                                    });
                                    return;
                                }
                                Coach.Step step = coach.inspect(b,reader);
                                main.post(() -> {
                                    if (valid(token)) decide(step, width, height, frameTime, stamp, token);
                                });
                            } catch (Exception | LinkageError e) {
                                main.post(() -> failedRead(token,operation,e,"本地识别中断"));
                            } finally { b.recycle(); }
                        });
                    } catch (RuntimeException e) { finish("无法读取屏幕，请检查权限"); }
                }
            });
        } catch (RuntimeException e) {
            if (routine!=null) android.util.Log.i("UmaDaily","screen setup failed "+e.getClass().getSimpleName());
            finish("无法接入前台或显示停止按钮");
        }
    }
    private void measure(Bitmap b, int token, FrameProbe measurement, ScreenReview check, String regions,
                         long frameTime, long stamp) throws Exception {
        int width = b.getWidth(), height = b.getHeight();
        long ready = SystemClock.elapsedRealtime();
        String health = FrameHealth.diagnose(width,height,b::getPixel);
        GameViewport view = GameViewport.find(width,height,(y,row) ->
                b.getPixels(row,0,width,0,y,width,1));
        String name = "UNKNOWN";
        if (view != null) {
            RacePageReader.Page fast = RacePageReader.read(width,height,b::getPixel);
            if (fast != RacePageReader.Page.UNKNOWN) name = fast.name();
            else {
                if (reader == null) reader = new Ocr(getApplicationContext());
                name = new ScreenReader(reader,regions,check.snapshot()).read(b,true).page.name();
            }
        }
        String label = name;
        long duration = SystemClock.elapsedRealtime() - ready;
        main.post(() -> {
            if (!valid(token) || measurement != probe) return;
            if (!game()) { finish("前台改变，测速已停止"); return; }
            String report = measurement.add(stamp,ready-frameTime,duration,
                    view != null,label,health);
            if (report != null) finish((streaming ? "系统共享 · " : "无障碍 · ") + report);
            else again(streaming ? 75 : 420);
        });
    }

    private void rememberEvent(ScreenReview check, int token, String answer) {
        EventPolicy.Frame event = check.notebookEvent();
        worker.execute(() -> {
            String note;
            try {
                boolean added = new EventNotebook(getFilesDir()).record("未分类", event.title(), event.rows());
                note = added ? "已记入事件笔记" : "事件笔记已有记录";
            } catch (java.io.IOException | RuntimeException failure) {
                note = "笔记未保存，请检查文字、存储或清理笔记（最多 500 条、1 MiB）";
            }
            String report = "只读 · " + note + " · " + answer;
            main.post(() -> {
                if (!valid(token) || review != check) return;
                finish(game() ? report : "游戏已离开前台，停止核对");
            });
        });
    }

    private void readDaily(Bitmap b,DailyCapture op,long captured,long stamp,int token) throws Exception {
        int width=b.getWidth(),height=b.getHeight();
        boolean local=(op.batch || op.pages!=null || op.scan==DailyScanDialog.TASKS || op.sale()) && width==720 && height==1280;
        // A real white loading screen may not pass the content-contrast test.
        // Recognize only a wait signal here, before any job-specific tap can be considered.
        if (local && (op.batch || op.pages!=null || op.shop!=null)) {
            if (reader==null) reader=new Ocr(getApplicationContext());
            DailyNavigation.Text text=(x,y,r,bot)->reader.read(b,x,y,r,bot);
            DailyRoutine current=routine;
            DailyLoading.Reading progress=op.batch && current!=null && current.flow.beforeFirstJob()
                    ? DailyLoading.read(b::getPixel,text) : null;
            int transition=progress!=null ? DailyWait.LOAD : DailyWait.detect(b::getPixel,text);
            if (transition!=0) {
                main.post(()->{
                    if (!valid(token) || daily!=op) return;
                    if (!foreground("游戏已离开前台")) return;
                    if (streaming && !sharedDaily() && !op.observe) {finish("共享已停止");return;}
                    if (op.shop!=null && !op.interruptShopPair()) {
                        finish("限时特卖 · 最后确认时画面加载，未提交，请核对");return;
                    }
                    if (routine!=null) routine.interrupted();
                    if (op.pages!=null) op.pages.interrupted();
                    op.badFrames=op.lateFrames=0;
                    op.firstText=null;
                    if (progress!=null) {
                        if (current!=routine || !current.flow.beforeFirstJob() ||
                                !op.observe && !current.current(this)) {finish("日常设置已变，暂停等待");return;}
                        if (!op.accept(captured,SystemClock.elapsedRealtime(),stamp,width,height)) {
                            again(480);return;
                        }
                        if(!op.observe)current.flow.transfer(progress,captured);
                    }
                    boolean first=!op.transition.active();
                    op.transition.seen(transition,captured,progress);
                    if (first) android.util.Log.i("UmaDaily","waiting "+op.transition.label());
                    if (op.observe && ++op.observations>=FrameProbe.LIMIT) {
                        finish("只识别 · "+op.transition.label()+" · 未操作");return;
                    }
                    if (stop!=null) stop.setText(op.transition.label()+" · 停止");
                    again(progress!=null && progress.download && !op.observe ? 2000 : 480);
                });
                return;
            }
            main.post(()->{if (valid(token) && daily==op) op.transition.resume(captured);});
        }
        GameViewport.Source rows=(y,row)->b.getPixels(row,0,width,0,y,width,1);
        GameViewport view=local ? GameViewport.daily(width,height,rows) : GameViewport.find(width,height,rows);
        if (view==null || op.sale() && (width!=720 || height!=1280)) {
            String issue=FrameHealth.diagnose(width,height,b::getPixel);
            main.post(()->{
                if (!valid(token) || daily!=op) return;
                if (view==null && local && (op.batch || op.pages!=null)) {
                    if (routine!=null) routine.interrupted();
                    if (op.pages!=null) op.pages.interrupted();
                    int misses=++op.badFrames;
                    op.firstText=null;
                    if (op.observe && ++op.observations>=FrameProbe.LIMIT) {
                        finish("只识别 · "+issue+"，已停止。可以切换取图方式后对照。");return;
                    }
                    String reason=DailyFrames.prompt(streaming,misses,issue);
                    if (misses==1 || misses==DailyFrames.ATTEMPTS) {
                        android.util.Log.i("UmaDaily","Frame unavailable: "+reason);
                        record(reason);
                    }
                    if (misses>=DailyFrames.ATTEMPTS) {
                        if (!recoverStalledStream()) finish(reason);
                        return;
                    }
                    if (stop!=null) stop.setText((streaming ? "共享" : "截图")+"未读到 "+misses+"/"+DailyFrames.ATTEMPTS+" · 停止");
                    again(550);
                    return;
                }
                if (count==0 && op.badFrames++<2 && view==null && !op.verifying() && !execute) {
                    record("画面尚未稳定 · "+issue+"，重读中");
                    again(650);
                    return;
                }
                finish("读屏 "+width+" × "+height+" · "+issue+
                        (op.sale() && (width!=720 || height!=1280) ? "。特卖需要 720 × 1280" :
                        streaming || !op.sale() && op.legend ? "。请恢复全屏，关闭遮挡后再试" : "。请检查游戏全屏或改用系统共享只读检查"));
            });
            return;
        }
        if (op.roster!=null) {
            Bitmap normalized=EventReader.normalize(b,view);
            RosterScan.Batch result;
            try {result=op.roster.scan(getApplicationContext(),normalized);}
            finally {if (normalized!=b) normalized.recycle();}
            main.post(()->{
                if (!valid(token) || daily!=op || !game()) return;
                LiveRoster.publish(result);
                if (result.images>=FrameProbe.LIMIT || SystemClock.elapsedRealtime()-began>23000)
                    finish("识别到 "+result.seen.size()+" 个版本。5 分钟内回「更新已拥有」核对。");
                else {
                    record("扫描第 "+result.images+" 页 · 请手动翻页");
                    if (stop!=null) stop.setText("已读 "+result.images+" 页 · 停止");
                    again(2050);
                }
            });
            return;
        }
        if (reader==null) reader=new Ocr(getApplicationContext());
        final DailyRoutine batch=routine;
        if (batch!=null && !op.sale()) {
            if (width!=720 || height!=1280) {
                main.post(()->{if(valid(token)) finish("日常需 720 × 1280 竖屏");});
                return;
            }
            if (op.observe) {
                String text=batch.describe(b,reader,stamp);
                main.post(()->{
                    if (!valid(token) || daily!=op || routine!=batch) return;
                    if (execute || !game()) {finish("只识别已停止");return;}
                    boolean validFrame=op.accept(captured,SystemClock.elapsedRealtime(),stamp,width,height);
                    op.badFrames=0;
                    if (validFrame && !text.isEmpty() && text.equals(op.firstText)) {
                        finish("只识别 · "+text+" · 未操作");return;
                    }
                    op.firstText=validFrame ? text : null;
                    if (++op.observations>=FrameProbe.LIMIT) {
                        finish("只识别 · 已取得画面，未连续识别到同一目标，未操作");return;
                    }
                    again(460);
                });
                return;
            }
            DailyRoutine.Screen screen=batch.read(b,reader,stamp);
            main.post(()->{
                try {advanceDaily(batch,op,screen,captured,stamp,token);}
                catch (RuntimeException e) {if(valid(token)) finish("日常已暂停，请检查服务连接");}
            });
            return;
        }
        if (op.scan>=0) {
            Bitmap normalized=EventReader.normalize(b,view);
            boolean tasks=op.scan==DailyScanDialog.TASKS;
            if (op.pages!=null) {
                try {
                    int tab=MissionCards.detail(normalized,reader) ? 3 : RewardReader.current(normalized,reader);
                    String page=(tab==1 || tab==3) ? DailyTextReader.read(normalized,reader,true,prefs.getBoolean("eventSpecial",false)) : "";
                    main.post(()->{
                        if (!valid(token) || daily!=op) return;
                        try {moveMissions(op,tab,page,captured,stamp,token);}
                        catch (RuntimeException interrupted) {finish("已停止翻页，请核对已读任务");}
                    });
                } finally {if (normalized!=b) normalized.recycle();}
                return;
            }
            String text;
            try {text=DailyTextReader.read(normalized,reader,tasks,prefs.getBoolean("eventSpecial",false));}
            finally {if (normalized!=b) normalized.recycle();}
            main.post(()->{
                if (!valid(token) || daily!=op) return;
                if (!game() || !op.accept(captured,SystemClock.elapsedRealtime(),stamp,width,height)) {
                    finish("只读 · 画面已变或超时，请重读");return;
                }
                if (text.isEmpty()) {
                    finish(tasks ? "未找到可见任务文字，请停在活动任务详情" : "未读到唯一持有数，请打开单件详情或手动填写");return;
                }
                if (op.firstText==null) {op.firstText=text;record("只读 · 正在核对第二帧");again(550);return;}
                if (!text.equals(op.firstText)) {finish("两次读数不同，请保持静止");return;}
                DailyScanDialog.store(op.scan,text,this);
                finish(op.scan==DailyScanDialog.TASKS ? "两帧一致，请在 2 分钟内回「查看活动」的更多设置核对" : "已取得两次一致读数，请在 2 分钟内回助手点「核对读数」");
            });
            return;
        }
        if (!op.claim.isEmpty()) {
            RewardPolicy.Frame reward=RewardReader.read(b,reader,op.claim);
            main.post(()->{if (valid(token) && daily==op) claimResult(op,reward,captured,stamp,token);});
            return;
        }
        ShopPolicy.Frame sale=op.sale() ? ShopReader.read(b,reader) : null;
        ClubReader.Result club=op.sale() || op.legend ? null : ClubReader.read(b,reader);
        LegendTarget.Frame target=op.legend ? LegendReader.read(b,reader) : null;
        main.post(()->{
            if (!valid(token) || daily!=op) return;
            try {dailyResult(sale,club,target,captured,stamp,width,height,token);}
            catch (RuntimeException error) {finish("日常核对中断，请手动检查");}
        });
    }

    private void moveMissions(DailyCapture op,int tab,String text,long captured,long stamp,int token) {
        long now=SystemClock.elapsedRealtime();
        if (!valid(token) || op!=daily || op.pages==null) return;
        if (!game() || !execute || streaming && !sharedDaily() || stop==null || !stop.isShown() ||
                !DailyDialog.read(prefs).pending(DailyChecklist.EVENT) || !op.accept(captured,now,stamp,720,1280) ||
                now-captured>1800 || now-began>28000) {
            finish("活动扫描已暂停，请核对已读任务");return;
        }
        op.badFrames=0;
        int decision=op.pages.read(tab,text,prefs.getBoolean("eventSpecial",false));
        if (!op.pages.list.items.isEmpty())
            DailyScanDialog.store(DailyScanDialog.TASKS,op.pages.list.text(),this);
        if (decision==MissionBook.Pages.AGAIN) {again(650);return;}
        if (decision==MissionBook.Pages.END || count>=4) {
            int total=op.pages.list.items.size();
            finish(total==0 ? "请打开「任务」的活动或限定页。单页可用系统共享读取。" :
                    "已读 "+total+" 条候选，回「查看活动」的更多设置核对");
            return;
        }
        // Drag through the list body only. Never send a tap or enter a reward/transfer control.
        Path path=new Path();
        path.moveTo(305,842);path.lineTo(305,600);
        GestureDescription drag=gestureOnScreen()
                .addStroke(new GestureDescription.StrokeDescription(path,0,580)).build();
        if (!valid(token) || daily!=op || !game() || !dispatchGesture(drag,new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gesture) {
                if (!valid(token) || daily!=op) return;
                count++;
                record("活动任务 · 滑动 "+count+" 次，已读 "+op.pages.list.items.size()+" 条候选");
                again(1250);
            }
            @Override public void onCancelled(GestureDescription gesture) {
                if (valid(token)) finish("翻页中断，保留已读任务");
            }
        },main)) finish("未能翻页，保留已读任务");
    }

    private void advanceDaily(DailyRoutine flow, DailyCapture op, DailyRoutine.Screen screen,
                              long captured,long stamp,int token) {
        long now=SystemClock.elapsedRealtime();
        if (!valid(token) || daily!=op || flow!=routine) return;
        if (!foreground("游戏已离开前台，已暂停")) return;
        if (op.observe || !execute || streaming && !sharedDaily() || !flow.current(this)) {
            finish("前台或日常设置有变化，已暂停");return;
        }
        if (stopMovedAt>=0 && captured<=stopMovedAt+280) {
            flow.interrupted();
            again(400);return;
        }
        if (!op.accept(captured,now,stamp,720,1280)) {
            flow.interrupted();
            if (++op.lateFrames>=5) {
                if (!recoverStalledStream()) finish("连续读到旧帧或识别超时，请切换取图方式");
                return;
            }
            again(450);return;
        }
        op.lateFrames=0;
        op.badFrames=0;
        flow.recovery.accepted();
        boolean confirmedNotice=op.transition.confirmNotice(screen.clientUpgrade ? screen.reason : "",captured);
        if (screen.clientUpgrade) {
            flow.interrupted();
            if (confirmedNotice) {finish(screen.reason);return;}
            record("核对游戏版本或资料下载提示");
            again(350);return;
        }
        DailyFlow.Step action=screen.step;
        // Tap 100 may have been the return button. Allow the two fresh lobby
        // reads to settle that round, never another gesture on a spent budget.
        boolean lobbyReceipt=action!=null && action.type==DailyFlow.RESULT && action.x==0 &&
                flow.confirmedArenaRound(action);
        boolean waitingForLobby=action==null && flow.flow.arena.returning();
        if (!arenaTaps.allows(count,limit,lobbyReceipt || waitingForLobby)) {
            finish("本次操作已到上限，请核对进度");return;
        }
        if (!lastLegendCheck.equals(screen.legendCheck)) {
            lastLegendCheck=screen.legendCheck;
            if (!lastLegendCheck.isEmpty()) android.util.Log.i("UmaDaily","legend check="+lastLegendCheck);
        }
        if (action==null && flow.awaitingHome() && flow.recovery.recheckHome(began,op.transition.elapsed(began,now))) {
            flow.recheckHome();
            worker.execute(()->{if (reader!=null) reader.clearCache();});
            if (stop!=null) stop.setText("停止 · "+flow.waiting);
            android.util.Log.i("UmaDaily","rechecking home and dialogs");
            again(400);return;
        }
        if (flow.hint().isEmpty() && (action==null || action.type!=DailyFlow.SHOP_EXISTING)) {
            finish(flow.last.isEmpty() ? "已检查选中项目" : flow.last);return;
        }
        // A failed whole-screen read may simply be the dock covering a label.
        // Move our own view at most once per unrecognized step. A verified target
        // under the dock also requires a new pair before any reservation.
        boolean obscured=action!=null && action.x>0 &&
                DailyFrames.overlapsStop(flow.stopLeft,supplyDock,action.x,action.y,action.x,action.y);
        if (dailyDock.shouldMove(flow.stopLeft,flow.flow.needsLeftClear(),screen.checked,
                !supplyDock && action==null && (flow.stopLeft || screen.reason.isEmpty()),obscured)) {
            if (stop==null || !stop.isShown()) {finish("停止按钮不可见，已暂停");return;}
            moveDailyStop(false);
            if (valid(token)) again(480);
            return;
        }
        if (action!=null) flow.recognized();
        if (!flow.pair(screen,captured,now)) {
            String status=action==null ? flow.pendingPage(screen) :
                    action.type==DailyFlow.REWARD_CLOSE ? "核对领取回执" :
                    action.type==DailyFlow.MAIL_MORE ? "邮箱 · 核对下一批" :
                    action.type==DailyFlow.SORT_OPEN ? "打开选手排序" :
                    action.type==DailyFlow.SORT_SCORE ? "选择评价" :
                    action.type==DailyFlow.SORT_OK ? "核对评价排序" :
                    action.type==DailyFlow.SORT_DESC ? "切到降序" :
                    action.type==DailyFlow.RACE_CLOSE ? "核对参赛结果和关闭按钮" :
                    action.type==DailyFlow.PICK_RUNNER ? "核对选手 · "+action.value+" 分" :
                    action.type==DailyFlow.UNVERIFIED ? DailyChecklist.NAMES[action.job]+" · 等待回执，不重试" :
                    action.type==DailyFlow.SENT ? "社团 · 核对自己的请求" :
                    action.type==DailyFlow.UNREAD_CANCEL ? "未读邮件 · 核对取消" :
                    action.type==DailyFlow.SHOP_CANCEL ? "特卖仅取消 · 核对按钮" :
                    action.type==DailyFlow.SHOP_EXISTING ? "确认页已存在 · 不兑换" :
                    action.type==DailyFlow.CLOSE_NOTICE ? action.key+" · 核对关闭" :
                    action.type==DailyFlow.DOWNLOAD_RETRY ? "追加资料下载超时 · 核对重试" :
                    action.type==DailyFlow.EVENT_OPEN ? "核对活动入口" :
                    action.type==DailyFlow.EVENT_SCROLL ? "读取任务进度" :
                    action.type==DailyFlow.EVENT_LIMITED ? "打开限定任务" :
                    action.type==DailyFlow.EVENT_BACK || action.type==DailyFlow.EVENT_EXIT ? "读完 · 核对返回" :
                    action.type==DailyFlow.LOGIN_GIFT ? "登录 · 核对"+action.key :
                    action.type==DailyFlow.START_TITLE ? "游戏标题 · 核对开始" :
                    action.type==DailyFlow.WRONG_RACE ? "赛事与目标不符" :
                    action.job==DailyChecklist.RACE && action.type>=DailyFlow.COURSE ? "核对"+flow.flow.race.hint() :
                    action.type==DailyFlow.SKIP ? "核对"+action.key+action.value+"张券" :
                    action.type==DailyFlow.RETURN_HOME ? action.key+" · 回主页" :
                    action.type==DailyFlow.LEGEND_CANCEL ? "传奇只取消，不用券" :
                    action.type==DailyFlow.STORY_CLOSE ? "核对故事开放提示" :
                    action.type==DailyFlow.PROMOTION ? "核对晋级奖励" :
                    action.type==DailyFlow.HIGH_SCORE ? "核对新高分" :
                    action.type==DailyFlow.OFFER_OPEN ? "已选金币全买 · 核对特卖入口" :
                    action.type==DailyFlow.OFFER_CANCEL ? "特卖提醒 · 核对取消" :
                    action.type==DailyFlow.SHOP_SOLD_OUT ? "特卖已兑换 · 核对返回" :
                    action.type==DailyFlow.LATER ? "暂缓特卖，先结算" :
                    action.type==DailyFlow.FAST_FORWARD ? "等待五场总表" :
                    action.type==DailyFlow.HOME ? (action.value==1 ? "主页 · 重试" : "主页 · 进入")+DailyChecklist.NAMES[action.job] :
                    "核对"+DailyChecklist.NAMES[action.job];
            if (stop!=null) stop.setText("停止 · "+status);
            boolean recordPanel=screen.recordFading || action!=null && action.type==DailyFlow.HIGH_SCORE;
            again(recordPanel && streaming ? 165 : screen.title() ? 280 : action==null ? 630 : streaming ? 245 : 410);
            return;
        }
        if (!foreground("游戏已离开前台，未继续操作")) return;
        if (!flow.enabled(action)) {finish("设置变化，未继续操作");return;}
        if (action.type==DailyFlow.WRONG_RACE) {
            finish("所选目标是"+action.key+"，当前赛事不符，已暂停，未用券");return;
        }
        if (action.type==DailyFlow.SOLD) {
            if (screen.shop==null || !prefs.getBoolean("shopAllCoins",false)) {finish("未开启金币全买");return;}
            DailyCapture sale=new DailyCapture("shop",getSharedPreferences("shop_ledger",MODE_PRIVATE));
            String reason=sale.unavailable();
            if (reason!=null) {finish("特卖 · "+reason);return;}
            // Restart all checks inside the normal capped coin-only transaction, never reuse a routing frame.
            daily=sale;
            previousTaps+=count;
            began=now;
            count=0;
            arenaTaps.reset();
            limit=3;
            prefs.edit().putString("mode","shop").apply();
            if(!placeDailyDock(true))return;
            again(850);
            return;
        }
        if (action.x==0) {
            flow.observed(this,action);
            if (action.type==DailyFlow.RESULT && action.job==DailyChecklist.ARENA) arenaTaps.result(lobbyReceipt);
            if (!syncSupplyDock()) return;
            dailyDock.progress();
            op.transition.reset();
            android.util.Log.i("UmaDaily",(action.type==DailyFlow.UNVERIFIED ? "deferred" : "observed")+
                    " action="+action.type+" job="+action.job);
            began=now;
            record(flow.last);
            if (flow.hint().isEmpty() || action.type==DailyFlow.LEGEND_SAMPLE ||
                    action.type==DailyFlow.SHOP_EXISTING) finish(flow.last);
            else again(850);
            return;
        }
        if (stop==null || !stop.isShown() || !flow.reserve(action,screen) || !valid(token) || !game() ||
                SystemClock.elapsedRealtime()-captured>1800 || !flow.current(this)) {
            finish("日常暂停，未重复提交。请核对游戏结果");return;
        }
        Path path=new Path();
        path.moveTo(action.x,action.y);
        boolean scroll=action.type==DailyFlow.EVENT_SCROLL || action.type==DailyFlow.SHOP_SCROLL;
        if (action.type==DailyFlow.SHOP_SCROLL) path.lineTo(535,572);
        else if (scroll) path.lineTo(305,600);
        GestureDescription tap=gestureOnScreen()
                .addStroke(new GestureDescription.StrokeDescription(path,0,scroll?580:80)).build();
        if (!dispatchGesture(tap,new GestureResultCallback() {
            @Override public void onCompleted(GestureDescription gesture) {
                if (!valid(token) || daily!=op) return;
                count++;
                long deliveredAt=SystemClock.elapsedRealtime();
                if(action.type!=DailyFlow.DOWNLOAD_RETRY) {
                    began=deliveredAt;
                    op.transition.reset();
                }
                flow.delivered(action,deliveredAt);
                if (action.job==DailyChecklist.ARENA && (flow.arenaActive() || action.type==DailyFlow.RP_RECEIPT))
                    arenaTaps.delivered(action.type==DailyFlow.ARENA_JOIN);
                if (!syncSupplyDock()) return;
                dailyDock.progress();
                android.util.Log.i("UmaDaily","submitted action="+action.type+" count="+count+" job="+action.job+
                        (action.type==DailyFlow.CLOSE_NOTICE ? " notice="+action.value : "")+
                        (action.job==DailyChecklist.REWARD ? " tab="+action.value+" y="+action.y : "")+
                        (action.job==DailyChecklist.RACE ? " pt="+flow.support+" value="+action.value : ""));
                if (action.type==DailyFlow.RACE_CLOSE || action.type==DailyFlow.LEGEND_SAMPLE || action.type==DailyFlow.LEGEND_CANCEL ||
                        action.type==DailyFlow.SHOP_RETURN || action.type==DailyFlow.SHOP_SOLD_OUT ||
                        action.type==DailyFlow.MAIL_EMPTY || action.type==DailyFlow.REWARD_CLOSE && action.value>0 && action.value!=4) {
                    flow.observed(FarmService.this,action);
                    android.util.Log.i("UmaDaily","observed action="+action.type+" job="+action.job);
                    record(flow.last);
                    if (flow.hint().isEmpty()) finish(flow.last);
                    else again(1150);
                    return;
                }
                if (action.type>=DailyFlow.EVENT_LIMITED && action.type<=DailyFlow.EVENT_EXIT) {
                    flow.last=flow.missionResult(FarmService.this,screen);
                    record(flow.last);
                    if (flow.hint().isEmpty()) {finish(flow.last);return;}
                    if (stop!=null) stop.setText("停止 · "+flow.last);
                    again(1150);return;
                }
                flow.last=action.type==DailyFlow.HIGH_SCORE ? "已确认新高分，继续核对结算" :
                        action.type==DailyFlow.DOWNLOAD_RETRY ? "下载连接超时，已点重试，等待进度恢复" :
                        action.type==DailyFlow.UNREAD_CANCEL ? "已取消邮件提醒，继续日常" :
                        action.type==DailyFlow.MAIL_MORE ? "已点下一批，等待新的邮箱回执" :
                        action.type==DailyFlow.REWARD_CLOSE && action.value==4 ? "上批已领取，正在检查剩余礼物" :
                        action.type==DailyFlow.CLOSE_NOTICE ? action.key+" · 已点关闭，重新识别页面" :
                        action.type==DailyFlow.SHOP_CANCEL ? "特卖未兑换 · 等待返回商品列表" :
                        action.type==DailyFlow.LOGIN_GIFT ? action.key+" · 已点快进，继续核对" :
                        action.type==DailyFlow.START_TITLE ? "已点开始，等待进入游戏" :
                        action.type==DailyFlow.RETURN_HOME ? action.key+" · 返回主页，准备"+DailyChecklist.NAMES[action.job] :
                        action.type==DailyFlow.OFFER_OPEN ? "前往限时特卖，核对商品和金币" :
                        action.type==DailyFlow.OFFER_CANCEL ? "已关闭特卖提醒，继续日常" :
                        action.type==DailyFlow.STORY_CLOSE ? "已点关闭故事提示，继续核对结算" :
                        action.type==DailyFlow.LATER ? "已关闭特卖提醒，继续结算" :
                        action.type==DailyFlow.PICK_RUNNER ? "已选 "+action.value+" 分，核对草地和距离适性" :
                        action.type==DailyFlow.SKIP ? action.key+" · 已尝试用 "+action.value+" 张现有券，等待结果" :
                        action.type>=DailyFlow.CLUB_OPEN && action.type<=DailyFlow.CHALLENGE_RACE ? action.key :
                        action.job==DailyChecklist.RACE && action.type>=DailyFlow.COURSE && action.type<=DailyFlow.FEWER ? flow.flow.race.hint() :
                        action.type>=DailyFlow.TRIALS && action.job==DailyChecklist.ARENA ? "竞技场 · "+action.key :
                            action.type==DailyFlow.RP_OPEN ? "0 RP · 核对小果冻库存" :
                            action.type==DailyFlow.RP_SELECT ? "只选 1 RP 小果冻 · 核对数量" :
                            action.type==DailyFlow.ARENA_REFILL ? "已尝试使用 1 个小果冻，等待 RP 更新" :
                            action.type==DailyFlow.RP_RECEIPT ? "小果冻已扣 1 个 · 核对大厅 RP" :
                        action.type==DailyFlow.ARENA_JOIN ? "已尝试用 1 RP 参赛，等待赛况" :
                        action.type==DailyFlow.ARENA_RESULT ? "竞技场 · 第 "+action.value+" 场，等结果" :
                        action.type==DailyFlow.HOME ? "已点主页入口，请核对"+DailyChecklist.NAMES[action.job]+"页面" :
                        action.type==DailyFlow.LEGEND_OPEN ? "传奇 · 核对对手和主要报酬" :
                        action.type==DailyFlow.LEGEND_GRID ? "传奇 · 核对版本和赛场" :
                        action.type==DailyFlow.LEGEND_ENTER ? "传奇 · 核对参赛选手" :
                        action.type==DailyFlow.LEGEND_TICKET ? "传奇 · 已提交 1 张券，等待赛果" :
                        action.type==DailyFlow.RUNNER && action.job==DailyChecklist.LEGEND ? "传奇 · 已选参赛选手" :
                        action.type==DailyFlow.LEGEND_VIEW ? "已尝试查看传奇结果" :
                        action.type==DailyFlow.PICK ? "特卖 · 已尝试勾选 "+action.key+"，请手动结账" :
                        action.type==DailyFlow.ITEM ? "社团 · 核对道具确认页" :
                        action.type==DailyFlow.CLAIM ? RewardPolicy.NAMES[Integer.numberOfTrailingZeros(action.value)]+" · 已点领取，请核对" :
                        DailyChecklist.NAMES[action.job]+" · 已点按，等待回执";
                record(flow.last);
                if (action.type==DailyFlow.START_TITLE && stop!=null) stop.setText("进入游戏中 · 停止");
                if (action.type==DailyFlow.RETURN_HOME && stop!=null) stop.setText("返回主页中 · 停止");
                again(action.type==DailyFlow.RETURN_HOME ? 2300 : 1200);
            }
            @Override public void onCancelled(GestureDescription gesture) {
                if (valid(token) && foreground("日常点按时游戏已离开")) finish("日常点按取消，不重试");
            }
        },main)) finish("本次点按未送出，请检查服务状态");
    }

    private void claimResult(DailyCapture op,RewardPolicy.Frame frame,long captured,long stamp,int token) {
        long now=SystemClock.elapsedRealtime();
        if (!execute || count!=0 || streaming || frame==null || !game() || now-captured>1600 ||
                !DailyDialog.read(prefs).permits(op.claim) || !RewardPolicy.enabled(op.claim,prefs.getInt("rewardMask",15)) ||
                !op.accept(captured,now,stamp,720,1280)) {
            finish("领奖 · 未核对到指定页面和可用的全部领取按钮，未点按");return;
        }
        if (rewardFirst==null) {
            rewardFirst=frame;record("领奖 · 核对第二帧");again(650);return;
        }
        if (!rewardFirst.same(frame) || !game()) {finish("领奖 · 两帧不一致，已停止");return;}
        int bit=1<<RewardPolicy.index(op.claim);
        if (!DailyLedger.reserve(prefs,op.day(),bit)) {
            finish("领奖 · 已有记录或无法保存，请先核对上次领取");return;
        }
        if (!valid(token) || !game() || SystemClock.elapsedRealtime()-captured>1600 ||
                !DailyDialog.read(prefs).permits(op.claim) || !RewardPolicy.enabled(op.claim,prefs.getInt("rewardMask",15))) {
            finish("领奖 · 条件变化，已保留待核对记录");return;
        }
        rewardFirst=null;
        Path path=new Path();
        path.moveTo(frame.x,frame.y);
        count=1;
        try {
            GestureDescription tap=gestureOnScreen()
                    .addStroke(new GestureDescription.StrokeDescription(path,0,80)).build();
            if (!dispatchGesture(tap,new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription gesture) {
                    if (valid(token)) finish("领奖 · 已点击一次，请核对游戏回执后登记");
                }
                @Override public void onCancelled(GestureDescription gesture) {
                    if (valid(token)) finish("领奖 · 已取消，不重试");
                }
            },main)) finish("领奖 · 系统拒绝点按，已停止");
        } catch (RuntimeException e) {finish("领奖 · 点按中断，不重试");}
    }

    private void returnFromShop(String result) {
        routine.exitOrder=daily.shop;
        daily=new DailyCapture("daily_flow",null);
        began=SystemClock.elapsedRealtime();
        previousTaps+=count;
        arenaTaps.reset();
        count=0;limit=routine.enabled(DailyChecklist.ARENA) ? 100 : 32;
        prefs.edit().putString("mode","daily_flow").apply();
        if(!placeDailyDock(false))return;
        record(result);
        again(1100);
    }
    private boolean checkShopExitOnly() {
        if (routine==null || !routine.current(this) || !routine.enabled(DailyChecklist.SHOP)) return false;
        if (routine.flow.reviewExchange()) {
            // Already dispatched. Only the receipt and sold-out list may be used.
            android.util.Log.i("UmaDaily","shop receipt unresolved, checking exit only");
            routine.last="特卖待核对，只检查回执和返回";
        } else if (daily!=null && daily.shop!=null && daily.shop.canCheckCancel() &&
                !daily.verifying() && daily.unavailable()==null &&
                routine.flow.deferUnsentOrder()) {
            // Only after our own Decide callback and before any reservation.
            // Obtain fresh, paired observations for both Cancel and Home.
            android.util.Log.i("UmaDaily","shop unsubmitted, checking cancel only");
            routine.last="库存等信息未能核对，未兑换。正在复核原订单和取消按钮";
        } else return false;
        routine.interrupted();
        returnFromShop(routine.last);
        return true;
    }
    private void dailyResult(ShopPolicy.Frame sale, ClubReader.Result club, LegendTarget.Frame target,
                             long captured, long stamp, int width, int height, int token) {
        Rect bounds = screenWindows().getMaximumWindowMetrics().getBounds();
        long now = SystemClock.elapsedRealtime();
        if (!game() || bounds.width() != width || bounds.height() != height || now - began > 30000 ||
                !daily.accept(captured, now, stamp, width, height)) {
            finish("日常 · 画面过期、重复或前台变化，已停止");
            return;
        }
        if (daily.legend) {
            if (target == null || !target.valid()) {
                finish("传奇赛事 · 未确认目标画面，请手动核对");
            } else if (daily.first(null, null, target)) {
                record("传奇赛事 · 只读复核第二帧");
                again(650);
            } else {
                finish(daily.reviewLegend(this, target));
            }
            return;
        }
        if (daily.preview) {
            if (sale==null) finish("特卖 · 请打开限时特卖商品列表顶部，取消勾选，关闭弹窗。未兑换");
            else if (daily.first(sale,null,null)) {record("特卖 · 只读核对余额与商品列表");again(650);}
            else finish(daily.previewResult(sale));
            return;
        }
        if (daily.shop == null) {
            if (club == null || !club.valid()) {
                finish(club == null ? "社团 · 未确认清单" : club.message);
            } else if (daily.first(null, club, null)) {
                record("社团 · 只读复核库存");
                again(650);
            } else if (!daily.matches(club)) {
                finish("社团 · 两帧清单或库存不同，未保存");
            } else {
                finish(club.message);
            }
            return;
        }
        if (sale == null) {
            android.util.Log.i("UmaDaily","shop unreadable verifying="+daily.verifying());
            if (daily.rereadShop()) {
                record("特卖 · 等待画面清晰，重新核对两帧");
                again(450);
                return;
            }
            if(!checkShopExitOnly())finish("限时特卖 · 未核实金币、按钮或页面，请手动检查");
            return;
        }
        ShopPolicy.Action action;
        if (daily.verifying()) {
            if (!daily.verify(sale)) {
                finish("限时特卖 · 预留后确认画面变化，未提交");
                return;
            }
            action = ShopPolicy.Action.CONFIRM;
        } else {
            if (daily.first(sale, null, null)) {
                record("限时特卖 · 复核金币、商品及金额");
                again(650);
                return;
            }
            action = daily.decide(sale);
            android.util.Log.i("UmaDaily","shop stage="+sale.stage+" decision="+action);
            if (action == ShopPolicy.Action.CONFIRM) {
                if (!daily.reserve()) {
                    finish("限时特卖 · 无法预留当天兑换次数，未确认");
                    return;
                }
                if (routine!=null) routine.flow.saleReserved=true;
                record("限时特卖 · 已预留次数，再次核对确认页");
                again(650);
                return;
            }
        }
        if (action == ShopPolicy.Action.DONE) {
            if (!daily.receipt()) {finish("限时特卖 · 回执记录失败，请手动检查");return;}
            String result="特卖 · 已核对兑换，消耗 "+sale.cost+" 金币";
            if (routine!=null && routine.current(this)) {
                android.util.Log.i("UmaDaily","sale receipt verified");
                routine.flow.saleVerified=true;
                routine.last=result;
                if (routine.routeSaleExit()) {
                    returnFromShop(result);
                    return;
                }
            }
            finish(result);
            return;
        }
        final int x, y;
        final String label;
        switch (action) {
            case SELECT_ALL:
                x = ShopReader.ALL_X; y = ShopReader.ALL_Y; label = "全选";
                break;
            case DECIDE:
                x = ShopReader.DECIDE_X; y = ShopReader.DECIDE_Y; label = "决定";
                break;
            case CONFIRM:
                x = ShopReader.CONFIRM_X; y = ShopReader.CONFIRM_Y; label = "兑换，等待读取回执";
                break;
            default:
                // A readable contradiction may be a different order. Leave its
                // dialog or receipt open even if an earlier gesture was delivered.
                finish("限时特卖 · 商品、金额或步骤与本单不符，保留画面待核对");
                return;
        }
        // Allow an intervening stop to invalidate this task before dispatch.
        main.post(() -> {
            if (!valid(token) || daily == null || daily.shop == null) return;
            try {
                Path path = new Path();
                path.moveTo(x, y);
                GestureDescription tap = gestureOnScreen()
                        .addStroke(new GestureDescription.StrokeDescription(path, 0, 80)).build();
                if (!game() || !execute || count >= limit || !stop.isShown() || !daily.canTap() ||
                        !prefs.getBoolean("shopAllCoins",false) || !DailyDialog.read(prefs).permits("shop") ||
                        !daily.fresh(captured, SystemClock.elapsedRealtime()) ||
                        (action == ShopPolicy.Action.CONFIRM && SystemClock.elapsedRealtime() - captured > 1200) ||
                        SystemClock.elapsedRealtime() - began > 30000) {
                    finish("限时特卖 · 前台、时效或操作条件变化，已停止");
                    return;
                }
                boolean sent = dispatchGesture(tap, new GestureResultCallback() {
                    @Override public void onCompleted(GestureDescription gesture) {
                        if (!valid(token)) return;
                        count++;
                        if (routine!=null) {
                            if (action==ShopPolicy.Action.CONFIRM) routine.flow.exchangeDispatched();
                            if (action==ShopPolicy.Action.DECIDE) routine.flow.saleDecisionDelivered();
                        }
                        android.util.Log.i("UmaDaily","shop delivered="+action);
                        record("限时特卖 · 已点按" + label);
                        again(1100);
                    }
                    @Override public void onCancelled(GestureDescription gesture) {
                        if (valid(token)) finish("限时特卖 · 点按取消，不重试");
                    }
                }, main);
                if (!sent) finish("限时特卖 · 系统拒绝点按，不重试");
            } catch (RuntimeException error) {
                finish("限时特卖 · 点按中断，不重试");
            }
        });
    }

    private void advanceRace(RacePageReader.Page page, long captured, long stamp, int token, String diagnostic) {
        long now = SystemClock.elapsedRealtime();
        if (now - began > 50000 || count >= RaceFlow.LIMIT || !game()) {
            finish("赛后快进 · 前台变化、超过时限或达到上限");
            return;
        }
        RaceFlow.Step step = race.observe(page, captured, stamp, now, true);
        if (step == RaceFlow.Step.WAIT) {
            again(480);
            return;
        }
        if (step == RaceFlow.Step.STOP || !game() || SystemClock.elapsedRealtime() - captured > 1200) {
            finish("赛后快进 · 未确认下一页，已点 " + count + " 次，停止且不重试 · "
                    + diagnostic + " · " + (now - began) + "ms");
            return;
        }
        Path path = new Path();
        path.moveTo(step.x, step.y);
        GestureDescription tap = gestureOnScreen()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 65)).build();
        try {
            boolean accepted = dispatchGesture(tap, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription gesture) {
                    if (!valid(token)) return;
                    count++;
                    record("赛后快进 · 已点 " + count + " 次 · " + step.name());
                    if (step == RaceFlow.Step.REWARD) {
                        finish("赛后快进 · 已点奖励页继续，共 " + count + " 次。后续事件请核对");
                    } else again(step == RaceFlow.Step.WATCH ? 1250 : 680);
                }
                @Override public void onCancelled(GestureDescription gesture) {
                    if (valid(token)) finish("赛后快进 · 操作中断，停止且不重试");
                }
            }, main);
            if (!accepted) finish("赛后快进 · 系统拒绝点按，已停止");
        } catch (RuntimeException error) {
            finish("赛后快进 · 操作失败，停止且不重试");
        }
    }

    private void stadiumResult(DailyShortcut.Frame frame, long captured, long stamp, int token) {
        long now = SystemClock.elapsedRealtime();
        if (frame == null || stamp < 0 || now < captured || now - captured > 1800 ||
                now - began > 30000 || !game()) {
            finish("竞技场 · 未确认第 5 场免费按钮或画面已变，请手动处理");
            return;
        }
        if (stadiumFirst == null) {
            stadiumFirst = frame;
            candidateTime = captured;
            record("竞技场 · 复核第 5 场免费「觀看結果」");
            again(650);
            return;
        }
        if (captured <= candidateTime || now - candidateTime > ScreenReview.MAX_AGE ||
                stadium.decide(stadiumFirst, frame) != DailyShortcut.Action.VIEW_RESULT || !game()) {
            finish("竞技场 · 两帧不一致、过期或页面变化，已停止");
            return;
        }
        Path path = new Path();
        path.moveTo(StadiumReader.RESULT_X, StadiumReader.RESULT_Y);
        GestureDescription tap = gestureOnScreen()
                .addStroke(new GestureDescription.StrokeDescription(path, 0, 80)).build();
        try {
            boolean accepted = dispatchGesture(tap, new GestureResultCallback() {
                @Override public void onCompleted(GestureDescription gesture) {
                    if (!valid(token)) return;
                    count++;
                    finish("竞技场 · 已点一次「觀看結果」，请手动查看结果");
                }
                @Override public void onCancelled(GestureDescription gesture) {
                    if (valid(token)) finish("竞技场 · 点按已取消，不重试");
                }
            }, main);
            if (!accepted) finish("竞技场 · 系统拒绝点按，不重试");
        } catch (RuntimeException error) {
            finish("竞技场 · 点按中断，不重试");
        }
    }

    private void decide(Coach.Step step,int width,int height,long frameTime,long stamp,int token) {
        long now = SystemClock.elapsedRealtime();
        if (!game()) { finish("已离开游戏"); return; }
        if (step.waiting) {
            candidate = null;
            if (uncertainSince == 0) { uncertainSince = now; record(step.label); }
            if (now - uncertainSince >= 11000) finish("未识别可操作页面，已停止");
            else again(1150);
            return;
        }
        uncertainSince = 0;
        String key = step.key + "|" + width + "|" + height + "|" + step.offset;
        if (!execute) {
            if (candidate == null) {
                candidate = key;
                candidateTime = frameTime;
                candidateStamp = stamp;
                again(650);
            } else if (!candidate.equals(key) || stamp <= candidateStamp ||
                    now - candidateTime > ScreenReview.MAX_AGE) finish("训练画面变化或过期，预览暂停");
            else finish("只读 · "+step.label);
            return;
        }
        if (step.x == 0 || step.nativeStart != single) {
            finish("已暂停 · "+step.label+" · 请核对所选模式"); return;
        }
        if (count >= limit) { finish("已达动作上限"); return; }
        if (step.key.equals(sent)) {
            if (now-lastTap > 6500) finish("未确认页面变化，停止且不补点");
            else again(850);
            return;
        }
        if (!key.equals(candidate)) {
            candidate = key;
            candidateTime = frameTime;
            candidateStamp = stamp;
            record("复核 · "+step.label);
            again(800);
            return;
        }
        if (now - frameTime > 2200 || now - candidateTime > ScreenReview.MAX_AGE ||
                stamp <= candidateStamp || !game()) { finish("画面过期、重复或前台变化，未点击"); return; }
        Rect bounds = screenWindows().getMaximumWindowMetrics().getBounds();
        if (bounds.width()!=width || bounds.height()!=height) { finish("显示尺寸变化，已暂停"); return; }
        Path path = new Path();
        path.moveTo(step.x * width / 720f,step.offset + step.y * width / 720f);
        GestureDescription gesture = gestureOnScreen()
                .addStroke(new GestureDescription.StrokeDescription(path,0,80)).build();
        candidate = null;
        sent = step.key;
        lastTap = now;
        boolean accepted = dispatchGesture(gesture,new GestureResultCallback(){
            @Override public void onCancelled(GestureDescription gesture) {
                if (valid(token)) finish("点按被取消，已停止");
            }
            @Override public void onCompleted(GestureDescription gesture) {
                if (!valid(token)) return;
                count++;
                record("已点按 · "+step.label);
                if (single) finish("已点一次开始，请查看游戏进度，不自动重试");
                else if (count >= limit) finish("已达动作上限");
                else again(1700);
            }
        },main);
        if (!accepted) finish("系统拒绝手势，已停止");
    }
}
