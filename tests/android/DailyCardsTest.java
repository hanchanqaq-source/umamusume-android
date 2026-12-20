package io.github.umafarm.local;

import java.util.HashSet;
import java.util.Set;

public final class DailyCardsTest {
    private static void check(boolean value) { if (!value) throw new AssertionError("daily cards"); }
    public static void main(String[] args) {
        Set<Integer> ids=new HashSet<>();
        for (String name : TourPlan.items()) check(TourPlan.icon(name)>0 && ids.add(TourPlan.icon(name)));
        check(ids.size()==40 && ids.contains(44) && ids.contains(179));
        for (int i=0;i<TourPlan.SITES.length;i++) for (String item : TourPlan.rewards(i))
            check(ids.contains(TourPlan.icon(item)));
        for (int i=0;i<TourPlan.SITES.length;i++) for (int j=0;j<TourPlan.SITES.length;j++) {
            String first=TourPlan.SITES[i]+" · "+TourPlan.rewards(i).get(0);
            String second=TourPlan.SITES[j]+" · "+TourPlan.rewards(j).get(1);
            int[] chosen={-1,-1,-1};
            String[] values={"","",""};
            check(TourPlan.choose(chosen,values,0,i,first));
            check(!TourPlan.choose(chosen,values,1,i,first));
            check(TourPlan.choose(chosen,values,1,j,second)!=TourPlan.SITES[i].equals(TourPlan.SITES[j]));
            check(values[0].equals(first));
            check(TourPlan.resolve(-1,second)>=0);
            check(TourPlan.choose(chosen,values,0,i,TourPlan.SITES[i]+" · "+TourPlan.rewards(i).get(1)));
            check(!TourPlan.choose(chosen,values,2,i,"未知"));
        }
        for (int mask=0;mask<256;mask++) {
            DailyChecklist d=new DailyChecklist(mask,1,0,0,0,0);
            check(!d.greeting().isEmpty() && !d.following().isEmpty());
            if ((mask&16)!=0) check(d.greeting().contains("活动"));
            else if ((mask&4)!=0) check(d.greeting().contains("竞技场"));
            check(d.permits("race_daily")==((mask&128)!=0));
            check(d.permits("daily_flow")==(mask!=0));
            check(d.permits("club_stream")==((mask&1)!=0));
            check(d.permits("legend_bind")==((mask&2)!=0));
            check(d.permits("stadium")==((mask&4)!=0));
            check(d.permits("shop")==((mask&8)!=0));
            check(d.permits("mission_stream")==((mask&16)!=0));
            check(d.permits("claim_daily")==((mask&64)!=0));
        }
        check(new DailyChecklist(7,1,0,0,0,0).following().contains("社团"));
        check(new DailyChecklist(7,1,3,1,0,0).greeting().contains("已完成"));
        System.out.println("Daily greeting, permissions and material mapping OK");
    }
}
