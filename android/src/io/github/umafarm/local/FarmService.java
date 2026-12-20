package io.github.umafarm.local;

import android.accessibilityservice.AccessibilityService;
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
    private int generation, count, limit;
    private boolean running, execute, inGame, single;
    private long began, uncertainSince, lastTap;
    private String candidate, sent;
    private Coach plan;

    public static boolean connected() { return live != null; }
    public static boolean startPlan(String mode) {
        FarmService s = live;
        return s != null && s.begin(mode);
    }
    public static void stopPlan() {
        FarmService s = live;
        if (s != null) s.finish("已手动停止");
    }

    @Override protected void onServiceConnected() {
        prefs = getSharedPreferences("plan", MODE_PRIVATE);
        prefs.edit().putBoolean("running", false).apply();
        live = this;
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        // Reading an event never authorizes a tap. Verify a fresh active window for every frame.
    }
    @Override public void onInterrupt() { finish("服务已中断"); }
    @Override public void onDestroy() {
        if (live == this) live = null;
        finish("服务已关闭");
        worker.execute(() -> { if (reader != null) reader.close(); });
        worker.shutdown();
        super.onDestroy();
    }
    private boolean begin(String mode) {
        if (running) return false;
        generation++;
        single = "native".equals(mode);
        boolean run = single || "run".equals(mode);
        execute = run;
        count = 0;
        limit = single ? 1 : Math.max(1, Math.min(200, prefs.getInt("limit",10)));
        plan = new Coach(prefs.getString("focus","speed"), prefs.getInt("stamina",40),
                prefs.getInt("risk",5));
        lastTap = uncertainSince = 0;
        candidate = sent = null;
        began = SystemClock.elapsedRealtime();
        inGame = false;
        running = true;
        prefs.edit().putString("mode",single?"native":run?"run":"observe").apply();
        record(run ? "等待游戏 · 执行模式" : "等待读取游戏 · 只读模式");
        again(650);
        return true;
    }
    private void record(String line) {
        String old = prefs.getString("log","");
        String report = new SimpleDateFormat("HH:mm:ss",Locale.ROOT).format(new Date())+"  "+line+"\n"+old;
        prefs.edit().putBoolean("running",running).putInt("count",count)
                .putString("status",line).putString("log",report.substring(0,Math.min(2500,report.length()))).apply();
        if (stop != null) stop.setText((execute ? "执行 "+count+"/"+limit : "只读")+"  ·  停止");
    }
    private void finish(String why) {
        if (!running) return;
        running = false;
        generation++;
        main.removeCallbacksAndMessages(null);
        if (stop != null) {
            try { getSystemService(WindowManager.class).removeView(stop); }
            catch (RuntimeException ignored) {}
            stop = null;
        }
        record(why);
        android.widget.Toast.makeText(this, why, android.widget.Toast.LENGTH_LONG).show();
    }
    private void showStop() {
        stop = new TextView(this);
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
        getSystemService(WindowManager.class).addView(stop,p);
        record(execute ? "已接入 · 两帧一致才执行" : "已接入 · 只读核对");
    }
    private boolean game() {
        if (!getSystemService(PowerManager.class).isInteractive() ||
                getSystemService(KeyguardManager.class).isKeyguardLocked()) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || !GAME.contentEquals(String.valueOf(root.getPackageName()))) return false;
        for (AccessibilityWindowInfo w : getWindows()) {
            if (w.isActive() && w.isFocused() && w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION
                    && w.getId()==root.getWindowId() && w.getDisplayId()==Display.DEFAULT_DISPLAY) return true;
        }
        return false;
    }
    private boolean valid(int token) { return running && token == generation; }
    private void again(long delay) {
        final int token = generation;
        main.postDelayed(() -> { if (valid(token)) scan(token); },delay);
    }
    private void scan(final int token) {
        long age = SystemClock.elapsedRealtime() - began;
        if (age > 20*60*1000) { finish("已达 20 分钟时限"); return; }
        try {
            if (!game()) {
                if (inGame || age > 15000) finish("游戏不在前台，计划停止");
                else again(650);
                return;
            }
            if (!inGame) {
                inGame = true;
                showStop();
                again(650);
                return;
            }
            final Coach coach = plan;
            final long frameTime = SystemClock.elapsedRealtime();
            takeScreenshot(Display.DEFAULT_DISPLAY, getMainExecutor(), new TakeScreenshotCallback() {
                public void onFailure(int code) {
                    if (valid(token)) finish("系统未允许截图 · "+code);
                }
                public void onSuccess(ScreenshotResult result) {
                    try (HardwareBuffer buffer = result.getHardwareBuffer()) {
                        if (!valid(token)) return;
                        if (!game()) { finish("已离开游戏"); return; }
                        Bitmap hw = Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                        if (hw == null) { finish("屏幕缓冲区不可读"); return; }
                        Bitmap b = hw.copy(Bitmap.Config.ARGB_8888,false);
                        hw.recycle();
                        worker.execute(() -> {
                            try {
                                if (reader == null) reader = new Ocr(getApplicationContext());
                                int width = b.getWidth(), height = b.getHeight();
                                Coach.Step step = coach.inspect(b,reader);
                                main.post(() -> {
                                    if (valid(token)) decide(step, width, height, frameTime, token);
                                });
                            } catch (Exception | LinkageError e) {
                                main.post(() -> { if (valid(token)) finish("本地识别中断 · "+e.getClass().getSimpleName()); });
                            } finally { b.recycle(); }
                        });
                    } catch (RuntimeException e) { finish("无法读取屏幕，请检查权限"); }
                }
            });
        } catch (RuntimeException e) { finish("无法接入前台或显示停止按钮"); }
    }
    private void decide(Coach.Step step,int width,int height,long frameTime,int token) {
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
        if (!execute) { finish("只读 · "+step.label); return; }
        if (step.x == 0 || step.nativeStart != single) {
            finish("已暂停 · "+step.label+" · 请核对所选模式"); return;
        }
        if (count >= limit) { finish("已达动作上限"); return; }
        if (step.key.equals(sent)) {
            if (now-lastTap > 6500) finish("未确认页面变化，停止且不补点");
            else again(850);
            return;
        }
        if (!step.key.equals(candidate)) {
            candidate = step.key;
            record("复核 · "+step.label);
            again(800);
            return;
        }
        if (now - frameTime > 2200 || !game()) { finish("画面过期或前台变化，未点击"); return; }
        Rect bounds = getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds();
        if (bounds.width()!=width || bounds.height()!=height) { finish("显示尺寸变化，已暂停"); return; }
        Path path = new Path();
        path.moveTo(step.x * width / 720f,step.offset + step.y * width / 720f);
        GestureDescription gesture = new GestureDescription.Builder()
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
