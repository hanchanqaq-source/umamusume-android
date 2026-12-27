package io.github.umafarm.local;

/** The mechanical epilogue may rotate after the last race. No training gesture
 * is legal on a wide frame. The one exception is a fully identified receipt. */
final class UraFinale {
    static final String CLOSED="机械 · 关闭已获得歌曲通知";
    static final String SKIPPED="机械 · 跳过闭幕演唱会";
    static final int NONE=0,SHOW=1,ACK=2;
    static final long LIMIT=300000;
    private static final String ENTRY="确认参赛 · 目标赛 決勝系列賽舉辦中 ";
    private static final String SERIES="系列赛奖励 · 继续";
    static boolean swapped(int metricsW,int metricsH,int appW,int appH,int realW,int realH) {
        return appW==realW && appH==realH && metricsW==appH && metricsH==appW &&
                (appW==1280 && appH==720 || appW==720 && appH==1280);
    }
    static int restore(int stage,String trace) {
        if(stage!=6 || trace==null)return NONE;
        String log=trace.trim();
        boolean closed=log.endsWith(CLOSED);
        if(closed) {
            int cut=log.lastIndexOf('\n');
            if(cut<0)return NONE;
            log=log.substring(0,cut).trim();
        }
        if(!log.endsWith("比赛奖励 · 继续"))return NONE;
        int offset=0;
        for(int i=0;i<3;i++) {
            int found=log.indexOf(ENTRY,offset);
            if(found<0)return NONE;
            offset=found+ENTRY.length();
            if(i<2) {
                int reward=log.indexOf(SERIES,offset);
                int next=log.indexOf(ENTRY,offset);
                if(reward<0 || next<0 || reward>next)return NONE;
                offset=reward+SERIES.length();
            }
        }
        if(log.indexOf(ENTRY,offset)>=0 || log.indexOf(SERIES,offset)>=0)return NONE;
        return closed?ACK:SHOW;
    }
    static boolean receipt(String title,String message,String button) {
        return "獲得歌曲".equals(title) && "已獲得歌曲".equals(message) && "關閉".equals(button);
    }
    static boolean concert(String title,String show,String prompt,String left,String right) {
        return "演唱會確認".equals(title) && "閉幕演唱會".equals(show) &&
                "確定要前往演唱會嗎?".equals(prompt) && "跳過".equals(left) && "前往演唱會".equals(right);
    }
    static boolean accepted(int phase,boolean wide,boolean tap,int x,int y,String label) {
        if(SKIPPED.equals(label))return phase==SHOW && !wide && tap && x==202 && y==919;
        if(!wide)return !CLOSED.equals(label);
        return phase==SHOW && tap && x==640 && y==555 && CLOSED.equals(label);
    }
    private long began=-1,first=-1;
    private boolean issued;
    void interrupted(){first=-1;}
    boolean expired(long now) {
        if(began<0)began=now;
        return now<began || now-began>=LIMIT;
    }
    boolean ready(long now,boolean match) {
        if(expired(now) || issued || !match) {interrupted();return false;}
        if(first<0 || now<first || now-first>2800) {first=now;return false;}
        if(now-first<200)return false;
        issued=true;
        return true;
    }
}
