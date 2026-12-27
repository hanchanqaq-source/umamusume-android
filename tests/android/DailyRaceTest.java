package io.github.umafarm.local;
import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyRaceTest {
    private static void ok(boolean valid) {if (!valid) throw new AssertionError("daily race");}
    private static void courseRows() throws Exception {
        // Two rows without any artwork. Campaign reward illustrations change independently.
        int[][] dots={{152,37,0x615c7d},{474,1255,0x3cc608},{572,24,0xffffff},
                {537,631,0xdedede},{537,677,0xe6e6e6},{537,757,0xb9b9c7},
                {537,774,0xdedede},{537,820,0xdedede},{537,900,0xb2b2c2}};
        String[] labels={"每日競賽","返回","6/6","6/6","月光賞","木星盃","草地1600m(一哩)","草地2000m(中距離)"};
        int[] keys={11,45,597,613,256,258,262,254};
        DailyNavigation.Text reader=(x,y,r,b)->{
            for(int i=0;i<keys.length;i++)if(x==keys[i])return labels[i];
            return "";
        };
        DailyPanels p=new DailyPanels((x,y)->{
            for(int[] pt:dots) if(pt[0]==x && pt[1]==y) return pt[2];
            return 0;
        },reader,reader);
        for(boolean pt:new boolean[]{true,false}) {
            DailyRace race=new DailyRace(pt,0);
            ok(race.step(COURSE,6).same(p.race(race)));
            for(int[] point:dots) {
                int prev=point[2];point[2]=0;
                ok(p.race(race)==null);
                point[2]=prev;
            }
            for(int i=0;i<labels.length;i++) {
                String prev=labels[i];labels[i]=i==3?"3/3":i==5?"月光賞":"";
                ok(p.race(race)==null);
                labels[i]=prev;
            }
        }
    }
    public static void main(String[] args) throws Exception {
        courseRows();
        for(boolean pt:new boolean[]{true,false}) for(int held=1;held<=6;held++) for(int limit=0;limit<=7;limit++) {
            String target=pt?"木星盃":"月光賞";
            DailyRace r=new DailyRace(pt,limit);
            String course=pt?"中山草地2000m(中距離)顺·内":"京都草地1600m(一哩)顺·外";
            ok(r.matches(target.substring(0,2),course));
            ok(!r.matches(pt?"月光":"木星",course));
            ok(!r.matches(target.substring(0,2),pt?"京都草地1600m(一哩)顺·外":"中山草地2000m(中距離)顺·内"));
            ok(r.amount("6/6","6/6","0/6","消耗6")==null);
            Step choice=r.step(COURSE,held);
            ok(choice.y==(pt?832:692) && r.accepts(choice));r.submit(choice);
            ok(!r.accepts(new DailyRace(!pt,limit).step(EXTREME,held)));
            ok(!r.accepts(r.step(COURSE,held)) && !r.accepts(r.step(EXTREME,held+1)));
            for(int k:new int[]{EXTREME,RACE_DETAIL,RUNNER}) {
                Step s=r.step(k,held);
                ok(r.accepts(s));r.submit(s);ok(!r.accepts(s));
            }
            int n=tickets(limit,held);
            for(int i=held;i>=n;i--) {
                String selected=i+"/"+held,before=held+"/6",after=(held-i)+"/6",fee="消耗"+i;
                ok(r.amount(selected,before,after,"寶石"+i)==null);
                ok(r.amount(selected,before,after,fee+"0")==null);
                ok(r.amount(selected,before,"1/3",fee)==null);
                ok(r.amount(selected,before,"",fee)==null);
                Step s=r.amount(selected,before,after,fee);
                ok(s!=null && s.key.equals(target) && s.value==i && r.accepts(s));
                ok(s.type==(i==n?SKIP:FEWER));
                ok(!r.accepts(new Step(s.type,RACE,5,6,i,target)));
                r.submit(s);
                ok(!r.accepts(s) && r.amount(selected,before,after,fee)==null);
            }
        }
        ok(DailyRace.held("6/6","6/6")==6 && DailyRace.held("2/3","2/3")==2);
        for(String a:new String[]{"2/6","-1/6","6/3","2/7","7/6","66","3.0"}) ok(DailyRace.held(a,"6/6")==-1);
        DailyRace race=new DailyRace(true,0);
        ok(!race.accepts(race.step(RUNNER,6)));
        ok(!race.accepts(race.step(RACE_DETAIL,6)));
        ok(race.accepts(race.step(EXTREME,6)));
        ok(DailyRace.matchesBill(true,0,"木星盃",0,6,6));
        ok(DailyRace.matchesBill(false,2,"月光賞",2,3,2));
        ok(!DailyRace.matchesBill(true,2,"月光賞",2,3,2));
        ok(!DailyRace.matchesBill(false,0,"月光賞",2,3,2));
        ok(!DailyRace.matchesBill(true,0,"木星盃",0,3,1));
        ok(!DailyRace.matchesBill(true,0,"木星盃",0,0,0));
        ok(!DailyRace.matchesBill(true,0,"",0,3,3));
        DailyFlow route=new DailyFlow(true,0);
        DailyChecklist plan=new DailyChecklist((1<<RACE)|(1<<LEGEND),4,0,0,0,0);
        ok(!route.eligible(new Step(SKIP,RACE,514,826,3,"木星盃"),plan,15));
        ok(!route.eligible(new Step(SKIP,RACE,514,826,1,"月光賞"),plan,15));
        Step nextJob=new Step(CHALLENGE,LEGEND,198,1074,0,"每日挑战");
        Step nextPage=new Step(CHALLENGE_RACE,LEGEND,509,970,0,"每日传奇");
        for(int type:new int[]{COURSE,EXTREME,RACE_DETAIL,RUNNER,SKIP}) {
            Step step=route.race.step(type,3);
            ok(route.eligible(step,plan,15)); route.submitted(step);
            ok(!route.eligible(nextJob,plan,15));
        }
        ok(!route.eligible(new Step(RACED,RACE,0,0,0,"每日競賽結果"),plan,15));
        ok(!route.eligible(new Step(RACED,RACE,0,0,1,"木星盃"),plan,15));
        ok(!route.eligible(new Step(RACED,RACE,0,0,0,"月光賞"),plan,15));
        ok(route.eligible(new Step(RACED,RACE,0,0,0,"木星盃"),plan,15));
        route.completed(RACE);
        ok(route.eligible(nextJob,plan,15));
        route.submitted(nextJob);
        ok(!route.eligible(nextJob,plan,15) && route.eligible(nextPage,plan,15));
        ok(!route.eligible(route.race.step(SKIP,3),plan,15));
        System.out.println("96 daily race plans, crossed venues, ticket counts, limit and duplicate checks OK");
    }
}
