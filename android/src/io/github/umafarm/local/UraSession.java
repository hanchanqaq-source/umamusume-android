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
    private final UraEvent.MailNotice mail=new UraEvent.MailNotice();
    private Map<String,byte[]> colors;
    private volatile boolean entered;
    private boolean leftTitle;
    private volatile boolean titleSent;
    boolean beforeSetup() {return !entered && !leftTitle;}
    // Called in OCR queue order after the invalidated frame has finished.
    void interrupted(boolean login) {
        stillSince=0;
        if (login && beforeSetup()) setup=null;
        else if (setup!=null) setup.interrupted();
    }
    private volatile long submitted;
    private long stillSince;
    private String previous="未见已核实的游戏页";
    private String lastAction="";
    long waitDuration(long sampled) {
        return stillSince<=0?0:Math.max(0,sampled-stillSince);
    }
    private boolean underway;
    private String recordedNotes="";
    UraSession(Context context) {
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences(HISTORY,0);
        entered=prefs.getBoolean("started",false);
        settings=UraSettings.read(prefs);
        skills=new UraSkills(settings.profile==null?"":settings.profile.skills,settings.profile);
        races=new UraRaces(settings.profile);
        int decisions=0;
        if(entered) {
            // A restored paid-in run never returns to selection, but can
            // still encounter the intro before training or a race.
            if(settings.profile!=null && settings.scenario!=null)
                setup=new UraSetup(null,settings.profile,settings.scenario);
            decisions=prefs.getInt("runDecisions",-1);
            if(decisions<0) decisions=UraRecap.decisions(prefs.getString("trace",""));
        }
        training=new UraTraining(settings.policy,decisions);
    }
    boolean reserve(UraStep step) {
        if (!entered) {
            if (UraSetup.TITLE.equals(step.msg)) titleSent=true;
            else leftTitle=true;
        }
        if(!step.submit) return true;
        if (entered || setup==null || prefs.getBoolean("started",false) || settings.profile==null
                || settings.scenario==null || settings.scenario!=UraSettings.scenario(prefs)
                || settings.profile!=UraSettings.selected(prefs) || setup.confirmation().isEmpty()) return false;
        String header="培育角色 · "+settings.profile.label()+" · 前列"+settings.profile.distance+"\n"+
                setup.confirmation()+"练法 · "+settings.description()+"\n";
        if (!settings.freeze(prefs.edit()).putBoolean("started",true).putLong("sent",System.currentTimeMillis())
                .putString("trace",header).putInt("runDecisions",0).commit())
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
                .remove("trace").remove("runDecisions").putInt("finished",index+1).commit()) return true;
        // SharedPreferences can expose edits in memory even when commit reports a disk failure.
        // Keep the previous slot and the paid run's guard intact for a later settlement retry.
        SharedPreferences.Editor restore=prefs.edit().putBoolean("started",true).putInt("finished",index)
                .putString(edition,oldEdition).putString(scenario,oldScenario)
                .putString(key,oldAuto).putString(legacy,oldLegacy)
                .putString("result",oldResult).putString(slot,oldRound)
                .putString("trace",trace).putInt("runDecisions",training.decisions());
        if (hasSource) restore.putBoolean(source,oldSource); else restore.remove(source);
        restore.commit();
        return false;
    }
    private boolean loading(UraFrame f) throws Exception {
        int n=0;
        for(int j=58;j<96;j+=3) for(int i=492;i<705;i+=3) {
            int c=f.pixel(i,j);
            if ((c&255)>225 && (c>>8&255)>225 && (c>>16&255)>225) n++;
        }
        return n>=48 && f.alt(487,56,713,98).toLowerCase(java.util.Locale.ROOT).contains("connect");
    }
    private UraStep unread(UraFrame f,boolean loading) throws Exception {
        // Share the daily reader, never start a daily job or enter the mailbox.
        DailyFlow.Step cancel=!loading && (!entered || skills.returningHome())
                ? DailyRoutine.panels(f.b,f.ocr).unread(DailyChecklist.REWARD) : null;
        switch(mail.observe(cancel!=null,entered,f.now)) {
            case CHECK:return UraStep.waitFor("核对未读邮件提醒与取消按钮",180);
            case WAIT:return UraStep.waitFor("已取消邮件提醒，等待主页显示",520);
            case CANCEL:return UraStep.tap(cancel.x,cancel.y,"取消未读邮件提醒",1120);
            default:return null;
        }
    }
    UraStep next(Bitmap frame,Ocr ocr,long now) throws Exception {
        if(settings.profile==null || settings.profile!=UraSettings.selected(prefs)
                || settings.scenario==null || settings.scenario!=UraSettings.scenario(prefs))
            return UraStep.stop("角色或剧本设置异常或发生变化，未继续操作");
        if (frame.getWidth()!=720 || frame.getHeight()!=1280) return UraStep.stop("请使用 720 × 1280 竖屏");
        if (colors==null) colors=UraFrame.load(app);
        UraFrame f=new UraFrame(app,frame,ocr,now,colors);
        boolean connecting=loading(f);
        UraStep step=unread(f,connecting);
        if (connecting) step=UraStep.waitFor("游戏连接中",430);
        else if (step==null && !entered) {
            if(setup==null) {
                HallBook hall;
                try {hall=HallBook.load(app.getExternalFilesDir(null));}
                catch(java.io.IOException | IllegalArgumentException | SecurityException invalid) {
                    hall=new HallBook();
                }
                setup=new UraSetup(hall,settings.profile,settings.scenario);
            }
            step=setup.read(f);
            if (titleSent && UraSetup.TITLE.equals(step.msg)) step=UraStep.waitFor("等待登录完成",500);
        }
        else if (step==null) {
            if (!underway && submitted==0) step=skills.recover(f);
            if (!underway && step==null) step=setup.intro(f,submitted!=0 && now-submitted<60000);
            if (step!=null && skills.active()) underway=true;
            if (step==null) {
                step=skills.read(f);
                if (step==null) step=races.read(f);
                if (step==null) step=training.read(f);
                if (step!=null) underway=true;
            }
        }
        if (step==null || step.kind==UraStep.WAIT) {
            if (stillSince==0) stillSince=now;
            if (step!=null) previous=step.msg;
            else if (previous.equals("游戏连接中"))
                previous=entered?"连接结束后未识别本局画面":"连接结束后未识别登录或编组画面";
            if (now-stillSince>52000) return UraStep.stop(UraProgress.pause(previous,lastAction,entered));
            return step==null ? UraStep.waitFor(entered?"识别本局画面":"核对登录或编组画面",420) : step;
        }
        stillSince=0;
        lastAction=UraProgress.brief(step.msg);
        previous="未识别到下一页";
        return step;
    }
}
