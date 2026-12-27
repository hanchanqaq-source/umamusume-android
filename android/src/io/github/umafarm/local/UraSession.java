package io.github.umafarm.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import java.util.Map;

/** Owns exactly one natural-TP run. State survives a service or device restart. */
final class UraSession {
    static final String MODE="ura_full", HISTORY="ura_history";
    private final Context app;
    private final SharedPreferences prefs;
    private UraSetup setup;
    private final UraTraining training;
    private final UraSettings settings;
    private final UraSkills skills;
    private final UraRaces races;
    private final MechaCareer mechanical;
    private final UraFinale finale=new UraFinale();
    private final UraFinale concert=new UraFinale();
    private volatile int finalePhase;
    boolean mayRotate(){return entered && mechanical!=null && finalePhase!=UraFinale.NONE;}
    boolean validOrientation(boolean wide,UraStep step) {
        return (!wide || mayRotate() && !step.submit && step.hold==0) &&
                UraFinale.accepted(finalePhase,wide,step.kind==UraStep.TAP,step.x,step.y,step.msg);
    }
    private final UraEvent.MailNotice mail=new UraEvent.MailNotice();
    private final DailyLoading transfer=new DailyLoading();
    private final DailyWait transitions=new DailyWait();
    private long dateSeen=-1;
    private boolean dateConfirmed;
    private DailyRecovery.DateNotice dateCandidate=DailyRecovery.DateNotice.NONE;
    private static final String UPDATE="资料更新 · 返回标题";
    private volatile boolean rejoining;
    private boolean updateConfirmed;
    private Map<String,byte[]> colors;
    private volatile boolean entered;
    private boolean leftTitle;
    private volatile boolean titleSent;
    boolean beforeSetup() {return rejoining || !entered && !leftTitle;}
    // Called in OCR queue order after the invalidated frame has finished.
    void interrupted(boolean login) {
        stillSince=0;
        nextHint=0;
        transfer.reset();
        transitions.reset();
        finale.interrupted();
        concert.interrupted();
        if(mechanical!=null)mechanical.interrupted();
        dateSeen=-1;
        if (login && !entered && beforeSetup()) setup=null;
        else if (setup!=null) setup.interrupted();
    }
    private volatile long submitted;
    private long stillSince;
    private long nextHint;
    private String previous="未见已核实的游戏页";
    private String lastAction="";
    private long actionTime=-1;
    long waitDuration(long sampled) {
        return stillSince<=0?0:Math.max(0,sampled-stillSince);
    }
    String waitLabel(int actions,long sampled,String reason) {
        return UraProgress.label(actions,waitDuration(sampled),reason,lastAction);
    }
    private boolean underway;
    private String recordedNotes="";
    UraSession(Context context) {
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences(HISTORY,0);
        entered=prefs.getBoolean("started",false);
        rejoining=entered && prefs.getBoolean("runReconnect",false);
        updateConfirmed=rejoining;
        settings=UraSettings.read(prefs);
        mechanical=settings.scenario==UraScenario.MECHA?new MechaCareer(
                entered?prefs.getInt("runMechaStage",0):0,settings.researchPlan(prefs),
                settings.profile==null?"":settings.profile.skills):null;
        skills=new UraSkills(settings.profile==null?"":settings.profile.skills,settings.profile,mechanical!=null);
        races=new UraRaces(settings.profile,entered?prefs.getInt("runDebutFans",-1):-1,mechanical!=null);
        int decisions=0;
        if(entered) {
            // A restored paid-in run never returns to selection, but can
            // still encounter the intro before training or a race.
            if(settings.profile!=null && settings.scenario!=null)
                setup=new UraSetup(null,settings.profile,settings.scenario);
            decisions=prefs.getInt("runDecisions",-1);
            if(decisions<0) decisions=UraRecap.decisions(prefs.getString("trace",""));
        }
        training=new UraTraining(settings.policy,decisions,mechanical!=null);
        if(entered && mechanical!=null) {
            finalePhase=UraFinale.restore(prefs.getInt("runMechaStage",0),prefs.getString("trace",""));
            int drive=prefs.getInt("runMechaAction",-1);
            if(drive<0)drive=MechaGear.lastDrive(prefs.getString("trace",""));
            mechanical.restoreDrive(drive);
            mechanical.restoreExam(prefs.getString("trace",""),prefs.getInt("runMechaExam",-1),decisions);
            if(MechaGear.reserved(drive))training.driveReserved();
        }
    }
    void rememberStop(String reason,int steps) {
        // A completed run already cleared started. Never save its result as an error.
        if(entered!=prefs.getBoolean("started",false))return;
        String scope=UraProgress.scope(settings.profile,settings.scenario,entered,prefs.getLong("sent",0));
        if(scope.isEmpty())return;
        prefs.edit().putString("pauseScope",scope)
                .putString("pauseReason",UraProgress.stopped(reason,steps)).apply();
    }
    boolean reserve(UraStep step) {
        if (UPDATE.equals(step.msg)) {
            if (step.kind!=UraStep.TAP || step.x!=360 || step.y!=834 || step.submit || !updateConfirmed) return false;
            if (entered && (!prefs.getBoolean("started",false) ||
                    !prefs.edit().putBoolean("runReconnect",true).commit())) return false;
            rejoining=entered;
            leftTitle=titleSent=false;
            setup=entered?new UraSetup(null,settings.profile,settings.scenario):null;
            return true;
        }
        if (rejoining && UraSetup.TITLE.equals(step.msg)) titleSent=true;
        if (!entered) {
            if (UraSetup.TITLE.equals(step.msg)) titleSent=true;
            else if (!step.msg.equals("确认游戏日期变更")) leftTitle=true;
        }
        if(!step.submit) return true;
        if (entered || setup==null || prefs.getBoolean("started",false) || settings.profile==null
                || settings.scenario==null || settings.scenario!=UraSettings.scenario(prefs)
                || settings.profile!=UraSettings.selected(prefs) || setup.confirmation().isEmpty()) return false;
        String header="培育角色 · "+settings.profile.label()+" · 前列"+settings.profile.distance+"\n"+
                setup.confirmation()+"练法 · "+settings.description()+"\n";
        if (!settings.freeze(prefs.edit()).putBoolean("started",true).putLong("sent",System.currentTimeMillis())
                .putString("trace",header).putInt("runDecisions",0).remove("runDebutFans").remove("runReconnect")
                .remove("runMechaStage").remove("runMechaExam").remove("runMechaAction")
                .remove("pauseScope").remove("pauseReason").commit())
            return false;
        android.util.Log.i("UmaUra","练法 · "+settings.description());
        entered=true;
        submitted=android.os.SystemClock.elapsedRealtime();
        return true;
    }
    // Keep a bounded history inside the assistant. Do not record screenshots or account data.
    void recordStep(UraStep step) {
        if (!entered || step.kind!=UraStep.TAP) return;
        String m=step.msg;
        if(mechanical!=null) {
            int stage=mechanical.checkpoint(m);
            int exam=mechanical.examCheckpoint();
            int action=mechanical.driveCheckpoint();
            if(prefs.getInt("runMechaStage",0)!=stage || prefs.getInt("runMechaExam",-1)!=exam ||
                    prefs.getInt("runMechaAction",-1)!=action)
                prefs.edit().putInt("runMechaStage",stage).putInt("runMechaExam",exam)
                        .putInt("runMechaAction",action).apply();
        }
        String notes=skills.planNotes();
        if(!notes.isEmpty() && !notes.equals(recordedNotes)) {
            recordedNotes=notes;
            prefs.edit().putString("trace",prefs.getString("trace","")+notes+"\n").apply();
            android.util.Log.i("UmaUra",notes);
        }
        if (m.startsWith("预览 ") || m.startsWith("查看 ") || m.startsWith("勾选 ")) return;
        String prior=prefs.getString("trace","");
        String stamp=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
        String value=prior+stamp+"  "+m+"\n";
        if (value.length()>48000) {
            String header="练法 · "+settings.description()+"\n早期记录已精简\n";
            value=header+value.substring(value.indexOf('\n',value.length()-48000+header.length())+1);
        }
        // FarmService calls this only from the successful gesture callback.
        SharedPreferences.Editor edit=prefs.edit().putString("trace",value);
        if(mechanical!=null)finalePhase=UraFinale.restore(prefs.getInt("runMechaStage",0),value);
        // Preserve the debut receipt across a service restart. The date, goal
        // and exact total on the race list are still checked independently.
        if(settings.profile==UraProfile.SCARLET && m.equals("比赛奖励 · 继续"))
            edit.putInt("runDebutFans",races.debutFans());
        if (UraRecap.isDecision(m)) edit.putInt("runDecisions",training.decisionCompleted());
        edit.apply();
    }
    boolean complete(String result) {
        if (!entered || !prefs.getBoolean("started",false) || settings.scenario==null ||
                settings.scenario!=UraSettings.scenario(prefs) || settings.profile==null ||
                settings.profile!=UraSettings.selected(prefs)) return false;
        int index=prefs.getInt("finished",0);
        String slot="round"+index%5,source="roundAuto"+index%5;
        String oldRound=prefs.getString(slot,null),oldResult=prefs.getString("result",null);
        boolean hasSource=prefs.contains(source),oldSource=prefs.getBoolean(source,true);
        String trace=prefs.getString("trace","");
        int stage=prefs.getInt("runMechaStage",0),exam=prefs.getInt("runMechaExam",-1);
        int action=prefs.getInt("runMechaAction",-1);
        String scope=prefs.getString("pauseScope",null),reason=prefs.getString("pauseReason",null);
        String date=new java.text.SimpleDateFormat("MM-dd HH:mm",java.util.Locale.ROOT).format(new java.util.Date());
        String edition="roundEdition"+index%5,oldEdition=prefs.getString(edition,null);
        String scenario="roundScenario"+index%5,oldScenario=prefs.getString(scenario,null);
        String key=settings.scenario.samples(settings.profile),oldAuto=prefs.getString(key,null);
        String legacy=UraSeries.key(UraProfile.OGURI),oldLegacy=prefs.getString(legacy,null);
        SharedPreferences.Editor save=prefs.edit().putString(edition,settings.profile.id)
                .putString(scenario,settings.scenario.id);
        // Preserve the last old-format results even when a different runner rotates the slots.
        if(oldLegacy==null)save.putString(legacy,UraSettings.series(prefs,UraProfile.OGURI,UraScenario.NORMAL));
        if(settings.auto) {
            save.putString(key,UraSeries.add(UraSettings.series(prefs,settings.profile),result,
                    prefs.getLong("sent",0),System.currentTimeMillis()));
        }
        if (save.putBoolean("started",false).putString("result",result)
                .putString(slot,date+"　"+result+"\n"+trace).putBoolean(source,settings.auto)
                .remove("trace").remove("runDecisions").remove("runDebutFans")
                .remove("runMechaStage").remove("runMechaExam").remove("runMechaAction")
                .remove("pauseScope").remove("pauseReason")
                .putInt("finished",index+1).commit()) return true;
        // SharedPreferences can expose edits in memory even when commit reports a disk failure.
        // Keep the previous slot and the paid run's guard intact for a later settlement retry.
        SharedPreferences.Editor restore=prefs.edit().putBoolean("started",true).putInt("finished",index)
                .putString(edition,oldEdition).putString(scenario,oldScenario)
                .putString(key,oldAuto).putString(legacy,oldLegacy)
                .putString("result",oldResult).putString(slot,oldRound)
                .putString("trace",trace).putInt("runDecisions",training.decisions())
                .putString("pauseScope",scope).putString("pauseReason",reason)
                .putInt("runDebutFans",races.debutFans());
        if(mechanical!=null)restore.putInt("runMechaStage",stage).putInt("runMechaExam",exam)
                .putInt("runMechaAction",action);
        if (hasSource) restore.putBoolean(source,oldSource); else restore.remove(source);
        restore.commit();
        return false;
    }
    private int transition(UraFrame f) throws Exception {
        int kind=DailyWait.detect(f::pixel,f::alt);
        if(kind!=0)return kind;
        // Keep the tighter career crop when the wider daily label is obscured.
        int n=0;
        for(int j=58;j<96;j+=3) for(int i=492;i<705;i+=3) {
            int c=f.pixel(i,j);
            if ((c&255)>225 && (c>>8&255)>225 && (c>>16&255)>225) n++;
        }
        return n>=48 && f.alt(487,56,713,98).toLowerCase(java.util.Locale.ROOT).contains("connect")
                ? DailyWait.NET : 0;
    }
    private UraStep dateNotice(UraFrame f,boolean idle) throws Exception {
        DailyRecovery.DateNotice date=idle?DailyRecovery.dateNotice(f.b.getWidth(),f.b.getHeight(),
                f::pixel,f::text):DailyRecovery.DateNotice.NONE;
        if (date!=dateCandidate || date==DailyRecovery.DateNotice.CHECK) dateSeen=-1;
        dateCandidate=date;
        if (date==DailyRecovery.DateNotice.NONE) return null;
        if (date==DailyRecovery.DateNotice.CHECK) return UraStep.waitFor("日期或资料更新提示内容待核对，未确认",360);
        boolean refresh=date==DailyRecovery.DateNotice.RETURN_TITLE;
        if (refresh ? updateConfirmed : dateConfirmed) return UraStep.waitFor("已确认更新提示，等待页面恢复",500);
        if (dateSeen<0 || f.now<=dateSeen || f.now-dateSeen>4000) dateSeen=f.now;
        if (f.now-dateSeen<100) return UraStep.waitFor("复核"+(refresh?"资料更新":"日期变更")+"提示和唯一按钮",180);
        if (refresh) {
            updateConfirmed=true;
            return UraStep.tap(360,834,UPDATE,1450);
        }
        dateConfirmed=true;
        return UraStep.tap(360,834,"确认游戏日期变更",1100);
    }
    private UraStep unread(UraFrame f,boolean loading) throws Exception {
        // Share the daily reader, never start a daily job or enter the mailbox.
        DailyFlow.Step cancel=!loading && (!entered || rejoining || skills.returningHome())
                ? DailyRoutine.panels(f.b,f.ocr).unread(DailyChecklist.REWARD) : null;
        switch(mail.observe(cancel!=null,entered,f.now)) {
            case CHECK:return UraStep.waitFor("核对未读邮件提醒与取消按钮",180);
            case WAIT:return UraStep.waitFor("已取消邮件提醒，等待主页显示",520);
            case CANCEL:return UraStep.tap(cancel.x,cancel.y,"取消未读邮件提醒",1120);
            default:return null;
        }
    }
    // Read-only explanation for a prolonged wait. Never feed these broad
    // hints into action matching or write arbitrary OCR text to the log.
    private String waitingPage(UraFrame f) throws Exception {
        String health=FrameHealth.diagnose(720,1280,f::pixel);
        if(health.equals("采样纯白") || health.equals("采样纯黑") || health.equals("采样近黑"))
            return "转场画面仍为空白，等待游戏显示";
        String heading=f.text(194,37,524,88);
        if(heading.matches(".*(因子|技能|培育等級).*"))
            return heading.contains("因子")?"因子页等待核对":heading.contains("技能")?
                    "技能页等待核对":"结算页等待核对";
        if(!entered) {
            String title=f.text(3,148,188,198);
            if(title.contains("選擇繼承"))return "双亲页信息不完整";
            if(title.contains("編組支援"))return "支援卡页信息不完整";
            return "核对登录或编组画面";
        }
        if(f.text(43,975,165,1005).matches("目[標标][達达]成[數数]")) {
            if(!f.text(307,1087,414,1135).matches("[繼继][續续]"))return "目标清单未读到「继续」，等待按钮显示";
            if(!RacePageReader.nextGoalRow(720,1280,f::pixel))return "目标清单等待核对 NEXT 和高亮行";
            return "目标清单等待核对「继续」按钮状态";
        }
        if(f.text(13,98,143,171).equals("上場") || mechanical!=null && f.text(12,60,151,126).equals("上場"))
            return "目标日等待核对参赛入口";
        if(f.alt(166,146,224,176).matches("[體体]力")) {
            if(f.text(101,194,364,244).contains("事件"))return "等待事件演出或选项";
            if(f.text(319,990,399,1036).matches("[訓训][練练]"))return "训练主页等待核对回合和按钮";
            if(f.alt(48,1212,122,1254).equals("返回"))return "训练预览等待核对项目和失败率";
        }
        if("因子继承".equals(lastAction) && "靈感Lv提升!".equals(f.text(20,677,701,823)) &&
                "縮短版".equals(f.text(336,1220,504,1265)))
            return "因子继承演出 · 灵感等级提升";
        if(mechanical!=null) {
            String hint=mechanical.examHint(f);
            if(!hint.isEmpty())return hint;
        }
        String transition=UraProgress.transition(lastAction,f.now-actionTime);
        if(!transition.isEmpty())return transition;
        return "当前画面还没有可确认的操作";
    }
    // Repeat completions may ask whether to attend in portrait, instead of
    // rotating directly into the show. Only after the three race receipts.
    private UraStep concert(UraFrame f) throws Exception {
        if(!mayRotate() || finalePhase!=UraFinale.SHOW || !f.green(225,326) || !f.green(574,326) ||
                !f.text(253,297,479,356).equals("演唱會確認")) {
            concert.interrupted();
            return null;
        }
        boolean verified=DailyNavigation.at(f::pixel,202,955,0x615c7d) &&
                DailyNavigation.at(f::pixel,518,955,0x346a00) &&
                DailyNavigation.at(f::pixel,81,917,0xf3f2f5) && DailyNavigation.at(f::pixel,320,917,0xffffff) &&
                f.green(404,917) && f.green(630,917) &&
                UraFinale.concert(f.text(267,299,456,354),f.text(177,644,545,740),
                        f.text(210,780,504,854),f.text(142,890,267,953),f.text(398,886,645,949)) &&
                f.alt(126,891,273,949).equals("跳過") && f.alt(409,891,620,942).equals("前往演唱會");
        if (!concert.ready(f.now,verified))
            return UraStep.waitFor(verified?"复核闭幕演唱会的跳过按钮":"闭幕演唱会按钮未核实，未点击",330);
        return UraStep.tap(202,919,UraFinale.SKIPPED,1450);
    }
    private UraStep ending(UraFrame f) throws Exception {
        concert.interrupted();
        if(!mayRotate())return UraStep.stop("当前不是已核实的机械结尾，横屏未操作");
        if(finale.expired(f.now))return UraStep.stop("结尾横屏持续超过 5 分钟，保留本局");
        if(stillSince==0)stillSince=f.now;
        if(finalePhase==UraFinale.ACK)return UraStep.waitFor("结尾通知已关闭，等待竖屏",480);
        boolean receipt=f.green(345,127) && f.green(921,127) &&
                (f.pixel(527,555)&255)>225 && (f.pixel(744,555)&255)>225 &&
                UraFinale.receipt(f.wide(542,102,739,161),f.wide(541,439,745,482),f.wide(574,528,704,590));
        if(!finale.ready(f.now,receipt))return UraStep.waitFor(receipt?
                "复核结尾已获得通知":"结尾演出中，等待返回竖屏",receipt?320:800);
        return UraStep.tap(640,555,UraFinale.CLOSED,1450);
    }
    UraStep next(Bitmap frame,Ocr ocr,long now) throws Exception {
        if(settings.profile==null || settings.profile!=UraSettings.selected(prefs)
                || settings.scenario==null || settings.scenario!=UraSettings.scenario(prefs))
            return UraStep.stop("角色或剧本设置异常或发生变化，未继续操作");
        if(frame.getWidth()==1280 && frame.getHeight()==720)
            return ending(new UraFrame(app,frame,ocr,now,null));
        if (frame.getWidth()!=720 || frame.getHeight()!=1280) return UraStep.stop("请使用 720 × 1280 竖屏");
        finale.interrupted();
        if (colors==null) colors=UraFrame.load(app);
        UraFrame f=new UraFrame(app,frame,ocr,now,colors,mechanical!=null && mechanical.finalTuningDone());
        DailyLoading.Reading progress=entered?DailyLoading.career(f::pixel,f::text):null;
        // A login movie can last longer than the normal wait. Only an increasing
        // percentage backed by the progress bar extends it, never the animation.
        if (progress==null && (!entered || rejoining)) progress=DailyLoading.read(f::pixel,f::alt);
        int transition=progress==null?transition(f):0;
        boolean connecting=transition!=0;
        UraStep step=dateNotice(f,progress==null && !connecting);
        if (step==null && progress==null && !connecting) step=concert(f);
        else concert.interrupted();
        if (step==null) step=progress==null?unread(f,connecting):UraStep.waitFor(progress.label(),650);
        if (step==null && !connecting && rejoining) {
            step=setup.login(f);
            if (titleSent && step!=null && UraSetup.TITLE.equals(step.msg))
                step=UraStep.waitFor("已进入标题，等待恢复本局",500);
        }
        if (step==null && !connecting && entered && (rejoining || !underway && submitted==0))
            step=setup.saved(f,prefs.getString("trace",""));
        if (connecting) step=UraStep.waitFor(transition==DailyWait.NET?"游戏连接中":"游戏加载中",430);
        else if (step==null && !entered) {
            if(setup==null) {
                HallBook hall;
                try {hall=HallBook.load(app.getExternalFilesDir(null));}
                catch(java.io.IOException | IllegalArgumentException | SecurityException invalid) {
                    hall=new HallBook();
                }
                setup=new UraSetup(hall,settings.profile,settings.scenario,settings.auto);
            }
            step=setup.read(f);
            // A transition frame may have no setup action after the title tap.
            // Let the normal wait and page diagnosis handle it.
            if (titleSent && step!=null && UraSetup.TITLE.equals(step.msg))
                step=UraStep.waitFor("等待登录完成",500);
        }
        else if (step==null) {
            if (!underway && submitted==0) step=skills.recover(f);
            if (!underway && step==null) step=setup.intro(f,submitted!=0 && now-submitted<60000);
            if (step!=null && skills.active()) underway=true;
            if (step==null) {
                if(mechanical!=null)step=mechanical.read(f);
                if(step==null)step=skills.read(f);
                if (step==null) step=races.read(f);
                if (step==null) step=training.read(f);
                if (step!=null) underway=true;
            }
            if (rejoining && step!=null && (step.kind==UraStep.TAP || step.kind==UraStep.SWIPE)) {
                rejoining=false;
                prefs.edit().remove("runReconnect").apply();
            }
        }
        if (step==null || step.kind==UraStep.WAIT) {
            if (stillSince==0) stillSince=now;
            if (step!=null) { previous=step.msg;nextHint=0; }
            else if (now-stillSince>=5000) {
                if(now>=nextHint) {
                    previous=waitingPage(f);
                    nextHint=now+3000;
                }
                step=UraStep.waitFor(previous,420);
            }
            else if (previous.equals("游戏连接中") || previous.equals("游戏加载中")
                    || previous.startsWith("资料下载") || previous.startsWith("游戏启动 "))
                previous=entered?"连接结束后未识别本局画面":"连接结束后未识别登录或编组画面";
            // Credit only verified loading, at most 60s combined between actions.
            // Text flicker cannot renew the budget or authorize any input.
            if(progress!=null && transfer.observe(progress,now))transitions.reset();
            if(connecting)transitions.seen(transition,now);
            else transitions.resume(now);
            long began=transfer.since(stillSince);
            if (transitions.elapsed(began,now)>52000)
                return UraStep.stop(UraProgress.timeout(previous,now-began,lastAction,entered));
            return step==null ? UraStep.waitFor(entered?"识别本局画面":"核对登录或编组画面",420) : step;
        }
        stillSince=0;
        nextHint=0;
        transfer.reset();
        transitions.reset();
        lastAction=UraProgress.brief(step.msg);
        actionTime=now;
        previous="未识别到下一页";
        return step;
    }
}
