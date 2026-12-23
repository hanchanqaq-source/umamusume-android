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
    private final UraSetup setup=new UraSetup();
    private final UraTraining training=new UraTraining();
    private final UraSkills skills=new UraSkills(SkillPlan.recommended(1,2));
    private final UraRaces races=new UraRaces();
    private Map<String,byte[]> colors;
    private volatile boolean entered;
    private volatile long submitted;
    private long stillSince;
    private String previous="未见已核实的游戏页";
    private boolean underway;
    UraSession(Context context) {
        app=context.getApplicationContext();
        prefs=app.getSharedPreferences(HISTORY,0);
        entered=prefs.getBoolean("started",false);
    }
    boolean reserve(UraStep step) {
        if(!UraSetup.SUBMIT.equals(step.msg)) return true;
        if (entered || !prefs.edit().putBoolean("started",true).putLong("sent",System.currentTimeMillis()).commit())
            return false;
        entered=true;
        submitted=android.os.SystemClock.elapsedRealtime();
        return true;
    }
    // Keep a bounded history inside the assistant. Do not record screenshots or account data.
    void recordStep(UraStep step) {
        if (!entered || step.kind!=UraStep.TAP) return;
        String m=step.msg;
        if (m.startsWith("预览 ") || m.startsWith("查看 ") || m.startsWith("勾选 ")) return;
        String prior=UraSetup.SUBMIT.equals(m) ? setup.confirmation() : prefs.getString("trace","");
        String stamp=new java.text.SimpleDateFormat("HH:mm:ss",java.util.Locale.ROOT).format(new java.util.Date());
        String value=prior+stamp+"  "+m+"\n";
        if (value.length()>48000) value=value.substring(value.indexOf('\n',value.length()-48000)+1);
        prefs.edit().putString("trace",value).apply();
    }
    void complete(String result) {
        int index=prefs.getInt("finished",0);
        String date=new java.text.SimpleDateFormat("MM-dd HH:mm",java.util.Locale.ROOT).format(new java.util.Date());
        prefs.edit().putBoolean("started",false).putString("result",result)
                .putString("round"+(index%5),date+"　"+result+"\n"+prefs.getString("trace",""))
                .remove("trace").putInt("finished",index+1).commit();
    }
    private boolean loading(UraFrame f) throws Exception {
        int n=0;
        for(int j=58;j<96;j+=3) for(int i=492;i<705;i+=3) {
            int c=f.pixel(i,j);
            if ((c&255)>225 && (c>>8&255)>225 && (c>>16&255)>225) n++;
        }
        return n>=48 && f.alt(487,56,713,98).toLowerCase(java.util.Locale.ROOT).contains("connect");
    }
    UraStep next(Bitmap frame,Ocr ocr,long now) throws Exception {
        if (frame.getWidth()!=720 || frame.getHeight()!=1280) return UraStep.stop("请使用 720 × 1280 竖屏");
        if (colors==null) colors=UraFrame.load(app);
        UraFrame f=new UraFrame(app,frame,ocr,now,colors);
        UraStep step=null;
        if (loading(f)) step=UraStep.waitFor("游戏连接中",430);
        else if (!entered) step=setup.read(f);
        else {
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
            if (now-stillSince>52000) return UraStep.stop("本局暂停 · "+previous+"，没有重复提交");
            return step==null ? UraStep.waitFor(entered?"识别本局画面":"核对登录或编组画面",420) : step;
        }
        stillSince=0;
        previous="上一步 "+step.msg+" 后未识别到下一页";
        return step;
    }
}
