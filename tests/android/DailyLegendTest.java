package io.github.umafarm.local;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;
public final class DailyLegendTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("legend sequence");}
    public static void main(String[] args) {
        String track="某地草地2500m(長距離)順·內";
        DailyLegend l=new DailyLegend("測試",track,"測試賽",true);
        Step pay=l.step(LEGEND_TICKET);
        check(!l.accepts(pay) && !l.accepts(l.step(LEGEND_VIEW)));
        check(DailyLegend.gap(4,"距離★5還有137")==137);
        check(DailyLegend.gap(4,"距離★4還有137")==0 && DailyLegend.gap(-1,"距離★5還有137")==0);
        check(DailyLegend.gap(4,"距離開放還剩137")==0 && DailyLegend.gap(4,"距離★5還有0")==0);
        check(DailyLegend.gap(4,"距離★5還有301")==0);
        Step pick=l.asLegend(l.race.order("登錄日期","降序"));
        check(pick.job==LEGEND && l.accepts(pick));l.submit(pick);
        check(!l.accepts(pick) && !l.accepts(pay));
        for(int action:new int[]{SORT_SCORE,SORT_OK,RUNNER}) {
            Step s=l.asLegend(l.race.step(action,1));
            check(l.accepts(s));l.submit(s);check(!l.accepts(s));
        }
        check(!l.accepts(pay));
        Step go=l.step(LEGEND_LINEUP);
        check(l.accepts(go));l.submit(go);
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,pay.x,pay.y,2,pay.key)));
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,200,899,1,pay.key)));
        check(!l.accepts(new Step(LEGEND_TICKET,LEGEND,pay.x,pay.y,1,"別的場次")));
        check(!l.accepts(new Step(LEGEND_TICKET,RACE,pay.x,pay.y,1,pay.key)));
        for(int action:new int[]{LEGEND_TICKET,LEGEND_VIEW,LEGEND_TAP,LEGEND_STANDING,LEGEND_BONUS,LEGEND_DONE}) {
            Step s=l.step(action);
            check(l.accepts(s));l.submit(s);check(!l.accepts(s) && !l.accepts(pay));
        }
        DailyFlow f=new DailyFlow();
        DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
        check(!f.eligible(pay,d,15) && !f.eligible(go,d,15) && !f.eligible(pick,d,15));
        System.out.println("Legend grid, linked course, one ticket and ordered receipts OK");
    }
}
