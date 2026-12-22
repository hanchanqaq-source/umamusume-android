package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Only the verified course can lead into a batch dialog. Never resume at a nameless bill. */
final class DailyRace {
    final boolean pt;
    final int limit;
    final String target;
    private int stage,available,next;
    boolean preferHigh=true;
    int candidate,tries;
    private int sort;
    boolean sorting() {return sort==SORT_OPEN || sort==SORT_SCORE;}
    Step order(String by,String direction) {
        if (!choosing() || !preferHigh || candidate>0 || !direction.matches("升序|降序")) return null;
        if (by.equals("評價")) {
            if (!direction.equals("升序") || sort!=0 && sort!=SORT_OK) return null;
            return step(SORT_DESC,available);
        }
        if (sort!=0 || !by.matches("登錄日期|技能數|場地資質|距離資質|腳質資質|備忘錄|我的最愛圖示")) return null;
        return step(SORT_OPEN,available);
    }
    boolean choosing() {return stage==RACE_DETAIL;}
    DailyRace(boolean pt,int limit) {
        this.pt=pt;this.limit=limit;
        target=pt ? "木星盃" : "月光賞";
    }
    static boolean matchesBill(boolean pt,int limit,String savedRace,int savedLimit,int before,int charge) {
        return (pt?"木星盃":"月光賞").equals(savedRace) && limit==savedLimit &&
                before>=1 && before<=6 && charge>0 && charge==tickets(limit,before);
    }
    int remaining() {return billed() ? available-tickets(limit,available) : -1;}
    boolean active() {return stage!=0;}
    boolean billed() {return stage==SKIP;}
    int available() {return available;}
    String hint() {
        String goal=pt ? "支援 Pt · 木星盃" : "金币 · 月光赏";
        switch(stage) {
            case COURSE:return goal+"难度";
            case EXTREME:return goal+"详情";
            case RACE_DETAIL:return goal+(preferHigh ? "评分和适性" : "原选手");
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
            case SORT_OPEN:x=501;y=994;break;
            case SORT_SCORE:x=70;y=272;break;
            case SORT_OK:x=519;y=1180;break;
            case SORT_DESC:x=641;y=994;break;
            case RUNNER:x=360;y=1081;break;
            case FEWER:x=196;y=646;break;
            case SKIP:x=514;y=826;break;
            default:return null;
        }
        return new Step(type,RACE,x,y,value,target);
    }
    boolean accepts(Step s) {
        if (s.type>=SORT_OPEN && s.type<=SORT_DESC) {
            if (!preferHigh || !choosing() || candidate>0 || !s.same(step(s.type,available))) return false;
            switch(s.type) {
                case SORT_OPEN:return sort==0;
                case SORT_SCORE:return sort==SORT_OPEN;
                case SORT_OK:return sort==SORT_SCORE;
                case SORT_DESC:return sort==0 || sort==SORT_OK;
                default:return false;
            }
        }
        if (sorting()) return false;
        if (s.type==PICK_RUNNER) return preferHigh && choosing() && s.job==RACE && s.key.equals(target) &&
                tries<5 && s.value>=1000 && s.value<=99999 && (candidate==0 || s.value<candidate) &&
                s.x>=87 && s.x<=631 && (s.x-87)%136==0 && s.y>=650 && s.y<=895;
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
        if (s.type>=SORT_OPEN && s.type<=SORT_DESC) {sort=s.type;return;}
        if (s.type==PICK_RUNNER) {candidate=s.value;tries++;return;}
        if (s.type==COURSE || s.type==EXTREME) available=next=s.value;
        if (s.type==FEWER) next--;
        stage=s.type;
    }
}
