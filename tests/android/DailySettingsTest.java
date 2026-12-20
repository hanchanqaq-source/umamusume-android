package io.github.umafarm.local;
import java.util.EnumSet;
import static io.github.umafarm.local.DailyChecklist.*;

public final class DailySettingsTest {
    private static void check(boolean result) { if (!result) throw new AssertionError("daily settings"); }
    public static void main(String[] args) {
        long reset=21*3600000L;
        DailyChecklist none=new DailyChecklist(0,3,0,0,0,reset);
        for (String op : new String[]{"club","club_stream","legend","legend_bind","shop","shop_preview",
                "shop_stream","claim_event","claim_mail","stadium"}) check(!none.permits(op));
        check(none.permits("run") && none.permits("roster_stream"));
        DailyChecklist normal=new DailyChecklist(127,5,1,10,1,reset,false,false,0,1);
        check(normal.next()==EVENT && normal.pending(ARENA) && !normal.canRefill());
        check(!normal.permits("club") && normal.permits("legend") && normal.permits("shop_preview"));
        DailyChecklist empty=new DailyChecklist(4,5,0,1,1,reset,false,true,0,2);
        check(empty.next()<0 && !empty.permits("stadium") && !empty.canRefill());
        DailyChecklist activity=new DailyChecklist(4,5,0,2,1,reset,true,true,1,2);
        check(activity.canRefill() && activity.next()==ARENA && !activity.permits("stadium"));
        check(!new DailyChecklist(4,5,0,2,1,reset,true,true,2,2).canRefill());
        check(!new DailyChecklist(4,5,0,5,1,reset,true,true,0,2).canRefill());
        DailyChecklist fresh=new DailyChecklist(127,5,123,5,0,reset,true,true,2,2);
        check(fresh.done==0 && fresh.rounds==0 && fresh.refills==0 && !fresh.empty && fresh.budget==2);
        check(fresh.selected(SHOP) && fresh.pending(REWARD) && fresh.permits("stadium"));
        ClockPolicy c=new ClockPolicy();
        c.configure(true,true,3,EnumSet.of(ClockPolicy.Race.G1,ClockPolicy.Race.CLIMAX));
        c.confirm(new ClockPolicy.Input("A",ClockPolicy.Race.G1,true,true,false,12,false),"retry");
        ClockPolicy next=ClockPolicy.restore(c.rules());
        check(c.used()==1 && next.used()==0 && next.enabled() && next.oncePerRace());
        check(next.limit()==3 && next.allowed().equals(c.allowed()));
        check(!ClockPolicy.restore("1,1,2,UNKNOWN").enabled() && !ClockPolicy.restore("invalid").enabled());
        check(ClockPolicy.warning(11,10).isEmpty() && ClockPolicy.warning(-1,10).isEmpty());
        check(!ClockPolicy.warning(10,10).isEmpty() && !ClockPolicy.warning(0,10).isEmpty());
        check(ShardCount.next(3)==200 && ShardCount.next(4)==300 && ShardCount.next(0)==0);
        check(ShardCount.describe(101,3,0).contains("差 99") && ShardCount.describe(212,3,0).contains("已够"));
        check(ShardCount.describe(3,5,99).contains("满星") && ShardCount.describe(-1,2,0).contains("待读取"));
        for (int i=0;i<TourPlan.SITES.length;i++) check(TourPlan.rewards(i).size()>=2);
        check(TourPlan.rewards(0).contains(TourPlan.SHOES[3]) && TourPlan.rewards(2).contains(TourPlan.SHOES[2]));
        System.out.println("Daily settings OK");
    }
}
