package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyFlow.*;

public final class MissionPlanTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("mission plan");}
    public static void main(String[] args) {
        MissionPlan p=new MissionPlan(Arrays.asList(
                "參加隊伍競技場3次吧  1/3","队伍竞技场参赛8次  3/8",
                "完成培育3次  1/3","完成育成2次吧  1/2","完成培育1次  1/1",
                "使用指定劇本完成育成8次  0/8","在隊伍競技場獲勝10次  1/10",
                "隊伍競技場累積分數  0/500","完成培育5次  1/8","完成育成1次  3/1",
                "转籍赛马娘  0/1","特別移籍  1/1","參加隊伍競技場80次"));
        check(p.arena==5 && p.training==2 && p.check==6 && p.done==1 && p.sensitive==2);
        check(p.summary().contains("差 5 次") && p.summary().contains("差得最多"));
        check(MissionBook.type("指定劇本完成培育8次")==5);
        check(MissionBook.advice("隊伍競技場獲勝3次  1/3").contains("胜利条件"));
        check(MissionBook.type("轉蛋1次")==8 && MissionBook.type("转籍一次")==8);
        MissionRoute r=new MissionRoute();
        for(int i=0;i<3;i++){
            MissionRoute.Page page=new MissionRoute.Page(3);
            page.add("目標"+i+"  0/5",600);
            Step step=r.next(page);
            check(step.type==(i==2?EVENT_BACK:EVENT_SCROLL));
            r.accept(step,page);
        }
        check(r.partial);
        System.out.println("Mission counter grouping, reminder and read limits OK");
    }
}
