package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;

public final class ArenaRoundTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("arena round");}
    static Step race(int n) {return new Step(ARENA_RESULT,ARENA,460,1207,n,"track");}
    static Step replenish(boolean opt,String extra) {
        return ArenaRound.button("RP回復",Arrays.asList("RP0/5","胡蘿蔔果凍（小）×1","RP回復1",extra),"使用",511,1100,opt);
    }
    public static void main(String[] args) {
        Step join=ArenaRound.button("隊伍競技場",Arrays.asList("RP3/5","消耗RP1"),"參賽！",510,1120,false);
        check(join!=null && join.value==3);
        for (String s:new String[]{"寶石","消耗RP2","使用道具","RP0/5","RP2/5","購買","補充TP"})
            check(ArenaRound.button("隊伍競技場",Arrays.asList(s,"RP3/5","消耗RP1"),"參賽！",510,1120,false)==null);
        check(ArenaRound.button("每日競賽",Arrays.asList("RP3/5","消耗RP1"),"參賽！",510,1120,false)==null);
        Step receipt=new Step(RESULT,ARENA,0,0,0,"隊伍競技場結果");
        Step refill=replenish(true,"");
        check(refill!=null && replenish(false,"")==null);
        for (String s:new String[]{"寶石","胡蘿蔔果凍（大）","RP1/5","RP回復5","胡蘿蔔果凍（小）×2","付費","購買"})
            check(replenish(true,s)==null);
        DailyChecklist normal=new DailyChecklist(4,5,0,5,0,0,false,false,0,2);
        for(int value=1;value<=3;value++) {
            ArenaRound choice=new ArenaRound();
            choice.configure(value,false);
            Step selected=choice.opponent(4);
            check(selected.x==158 && selected.y==336+270*(value-1) && selected.value==4);
            check(choice.accepts(selected,normal));
            check(!choice.accepts(new Step(OPPONENT,ARENA,158,selected.y+270,4,selected.key),normal));
            check(!choice.accepts(new Step(SHORT,ARENA,360,1064,0,"开启缩短版"),normal));
            check(choice.accepts(race(1),normal));
        }
        ArenaRound fallback=new ArenaRound();
        fallback.configure(-1,true);
        check(fallback.opponent(2).y==876 && fallback.autoShort);
        Step weekly=new Step(PROMOTION,ARENA,360,1080,0,"再次晋级奖励");
        Step tab=new Step(TRIALS,ARENA,209,920,0,"队伍竞技场");
        Step lobby=new Step(MATCH,ARENA,360,842,4,"现有队伍");
        ArenaRound promoted=new ArenaRound();
        check(promoted.accepts(weekly,normal));
        check(!promoted.accepts(weekly,new DailyChecklist(0,5,0,0,0,0)));
        check(!promoted.accepts(new Step(PROMOTION,ARENA,360,1080,1,"使用"),normal));
        promoted.submit(tab);
        check(promoted.accepts(weekly,normal));
        promoted.submit(weekly);
        check(!promoted.accepts(weekly,normal) && promoted.accepts(lobby,normal));
        check(promoted.accepts(new Step(EMPTY_RP,ARENA,0,0,0,"RP"),normal));
        ArenaRound inMatch=new ArenaRound();
        inMatch.submit(lobby);
        check(!inMatch.accepts(weekly,normal));
        ArenaRound a=new ArenaRound();
        check(!a.accepts(refill,normal) && !a.accepts(receipt,normal));
        for (int round=0;round<5;round++) {
            check(a.accepts(join,normal)); a.submit(join);
            check(!a.accepts(join,normal));
            for (int i=1;i<=5;i++) {
                check(a.accepts(race(i),normal));a.submit(race(i));
                check(!a.accepts(race(i),normal));
                check(a.accepts(receipt,normal)==(i==5));
            }
            a.submit(receipt);check(!a.accepts(receipt,normal));
        }
        DailyChecklist limited=new DailyChecklist(4,8,0,5,0,0,true,false,1,2);
        check(a.accepts(refill,limited));
        check(!a.accepts(refill,new DailyChecklist(4,8,0,5,0,0,true,false,2,2)));
        a.submit(refill);
        check(!a.accepts(refill,limited) && !a.accepts(join,new DailyChecklist(4,5,0,5,0,0)));
        check(ArenaRound.cost("3/5","2/5","消耗 RP 1",3,2)==3);
        check(ArenaRound.cost("3/5","2/5","消耗 RP 1",3,1)==0);
        check(ArenaRound.cost("3/5","2/5","消耗 RP 2",3,2)==0);
        check(ArenaRound.cost("0/5","0/5","消耗 RP 1",0,0)==0);
        check(ArenaRound.cost("1/5","0/5","消耗 RP 1",1,0)==1);
        check(ArenaRound.validItems(0) && ArenaRound.validItems(3) && ArenaRound.validItems(12));
        for(int bad:new int[]{6,24,7,31,32,-1}) check(!ArenaRound.validItems(bad));
        for (int supplies:new int[]{0,1,2,4,8,16,3,12}) {
            ArenaRound run=new ArenaRound();
            Step match=new Step(MATCH,ARENA,360,842,3,"match");
            Step enterRace=new Step(ARENA_JOIN,ARENA,511,901,3,"entry:"+supplies);
            check(!run.accepts(enterRace,normal));
            for(int type:new int[]{TRIALS,MATCH,OPPONENT,LINEUP}) {
                Step next=type==OPPONENT ? run.opponent(3) : new Step(type,ARENA,10,20,3,"route");
                check(run.accepts(next,normal));run.submit(next);
                check(!run.accepts(next,normal));
            }
            check(!run.accepts(new Step(ARENA_JOIN,ARENA,511,901,4,"entry:0"),normal));
            for(int flag=1;flag<=16;flag*=2) if ((supplies&flag)!=0) {
                Step choice=new Step(SUPPLY,ARENA,100,500,flag,"selection");
                check(!run.accepts(enterRace,normal) && run.accepts(choice,normal));
                run.submit(choice); check(!run.accepts(choice,normal));
            }
            check(run.accepts(enterRace,normal));run.submit(enterRace);
            check(!run.accepts(enterRace,normal) && !run.accepts(match,normal));
            Step offer=new Step(LATER,ARENA,199,833,0,"cancel sale");
            check(!run.accepts(offer,normal));
            for(int type:new int[]{SHORT,ALL_RESULTS,FAST_FORWARD,SCOREBOARD,BONUS,PRESENT,RETURN_TEAM}) {
                if (type==BONUS) {
                    check(run.accepts(offer,normal));run.submit(offer);
                    check(!run.accepts(offer,normal));
                }
                Step s=new Step(type,ARENA,10,20,0,"verified");
                check(!run.accepts(receipt,normal));
                check(run.accepts(s,normal));run.submit(s);
                check(!run.accepts(s,normal));
            }
            check(run.accepts(receipt,normal));run.submit(receipt);
            check(!run.accepts(receipt,normal) && run.accepts(match,normal) && run.picked()==0);
        }
        DailyFlow f=new DailyFlow();
        DailyChecklist d=new DailyChecklist(255,1,0,0,0,0);
        Step open=new Step(LEGEND_OPEN,LEGEND,145,688,0,"A");
        Step enter=new Step(LEGEND_ENTER,LEGEND,519,1182,1,"A");
        DailyLegend run=new DailyLegend("測試","A","測試賽",false);
        Step view=run.step(LEGEND_VIEW);
        check(!f.eligible(enter,d,15) && !f.eligible(view,d,15));
        check(f.eligible(open,d,15));f.submitted(open);
        check(!f.eligible(open,d,15) && !f.eligible(new Step(LEGEND_ENTER,LEGEND,519,1182,1,"B"),d,15));
        check(f.eligible(enter,d,15));f.legendRun=run;f.submitted(enter);
        // Enter now opens the roster. No result or ticket is valid before the lineup.
        check(!f.eligible(enter,d,15) && !f.eligible(view,d,15));
        Step runner=run.asLegend(run.race.step(RUNNER,1));
        check(f.eligible(runner,d,15));f.submitted(runner);
        Step lineup=run.step(LEGEND_LINEUP),ticket=run.step(LEGEND_TICKET);
        check(!f.eligible(ticket,d,15) && f.eligible(lineup,d,15));f.submitted(lineup);
        check(f.eligible(ticket,d,15) && !f.eligible(view,d,15));f.submitted(ticket);
        check(!f.eligible(ticket,d,15) && f.eligible(view,d,15));f.submitted(view);
        check(!f.eligible(view,d,15));
        check(ShardCount.met(-1,5,0) && ShardCount.met(300,4,0) && !ShardCount.met(139,4,0));
        System.out.println("Arena limits, single jelly confirmation, verified race sequence and legend guards OK");
    }
}
