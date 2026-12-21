package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Only the verified course can lead into a batch dialog. Never resume at a nameless bill. */
final class DailyRace {
    final boolean pt;
    final int limit;
    final String target;
    private int stage,available,next;
    DailyRace(boolean pt,int limit) {
        this.pt=pt;this.limit=limit;
        target=pt ? "木星盃" : "月光賞";
    }
    boolean active() {return stage!=0;}
    boolean billed() {return stage==SKIP;}
    int available() {return available;}
    String hint() {
        String goal=pt ? "支援 Pt · 木星盃" : "金币 · 月光赏";
        switch(stage) {
            case COURSE:return goal+"难度";
            case EXTREME:return goal+"详情";
            case RACE_DETAIL:return goal+"原选手";
            case RUNNER:case FEWER:return goal+"用券数";
            case SKIP:return goal+"比赛结果";
            default:return goal;
        }
    }
    boolean matches(String name,String location) {
        return target.startsWith(name) && name.length()==2 &&
                location.matches((pt ? "中山草地2000m\\(中距離\\)" : "京都草地1600m\\(一哩\\)")+"[順顺][·・]"+(pt?"[內内]":"外"));
    }
    static int held(String a,String b) {
        if (!a.equals(b) || !a.matches("[0-6]/[36]") || a.charAt(0)>a.charAt(2)) return -1;
        return a.charAt(0)-'0';
    }
    Step step(int type,int value) {
        int x,y;
        switch(type) {
            case COURSE:x=384;y=pt?832:692;break;
            case EXTREME:x=161;y=697;break;
            case RACE_DETAIL:x=512;y=1182;break;
            case RUNNER:x=360;y=1081;break;
            case FEWER:x=196;y=646;break;
            case SKIP:x=514;y=826;break;
            default:return null;
        }
        return new Step(type,RACE,x,y,value,target);
    }
    boolean accepts(Step s) {
        if (s.job!=RACE || s.value<1 || s.value>6 || !s.same(step(s.type,s.value))) return false;
        switch(s.type) {
            case COURSE:return stage==0;
            case EXTREME:return stage==0 || stage==COURSE && available==s.value;
            case RACE_DETAIL:return stage==EXTREME && available==s.value;
            case RUNNER:return stage==RACE_DETAIL && available==s.value;
            case FEWER:case SKIP:
                int desired=tickets(limit,available);
                return (stage==RUNNER || stage==FEWER) && s.value==next && desired>0 &&
                        (s.type==FEWER ? next>desired : next==desired);
            default:return false;
        }
    }
    Step amount(String selection,String before,String after,String cost) {
        if (stage!=RUNNER && stage!=FEWER || held(before,before)!=available ||
                !selection.equals(next+"/"+available) || !after.equals((available-next)+before.substring(1)) ||
                !cost.equals("消耗"+next)) return null;
        Step result=step(next==tickets(limit,available) ? SKIP : FEWER,next);
        return accepts(result) ? result : null;
    }
    void submit(Step s) {
        if (s.type==COURSE || s.type==EXTREME) available=next=s.value;
        if (s.type==FEWER) next--;
        stage=s.type;
    }
}
