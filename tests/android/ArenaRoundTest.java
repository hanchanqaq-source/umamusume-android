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
    private static void story() throws Exception {
        int[][] points={{186,411,0x7fcc0b},{566,411,0x7ecc0b},{340,468,0x77c90b},{635,468,0x77c90b},
            {219,835,0x625d7d},{500,835,0x625d7d},{269,870,0x625d7d},{449,870,0x625d7d},
            {180,835,0xfafafa},{546,835,0xfafafa},{30,28,0xdbdae1},{114,30,0xdcdae2},
            {138,1220,0xfcb5cf},{221,1228,0xf9a3c2},{501,1224,0xb3e085},{561,1224,0xbbe489}};
        String[] labels={"開放賽馬娘故事","已開放賽馬娘故事","關閉"};
        DailyPanels p=new DailyPanels((x,y)->{
            for(int[] dot:points) if(x==dot[0] && y==dot[1]) return dot[2];
            return 0;
        },(x,y,r,b)->"",(x,y,r,b)->x==240?labels[0]:x==257?labels[1]:x==315?labels[2]:"");
        check(p.storyPanel() && p.storyText());
        for(int[] dot:points) {
            int color=dot[2];dot[2]=0;
            check(!p.storyPanel());dot[2]=color;
        }
        for(int i=0;i<3;i++) {
            String before=labels[i];labels[i]=i==2?"觀看":"開放";
            check(!p.storyText());labels[i]=before;
        }
        DailyChecklist d=new DailyChecklist(4,5,0,5,0,0,false,false,0,2);
        Step story=DailyPanels.closeStory();
        Step back=new Step(RETURN_TEAM,ARENA,520,1205,0,"返回竞技场");
        for(int stage:new int[]{0,SCOREBOARD,BONUS,PRESENT}) {
            DailyFlow f=new DailyFlow();
            if(stage!=0)f.submitted(new Step(stage,ARENA,360,1177,0,""));
            check(!f.eligible(new Step(STORY_CLOSE,ARENA,655,562,0,story.key),d,15));
            check(!f.eligible(story,new DailyChecklist(0,5,0,0,0,0),15));
            check(!f.pair(story,d,15,1000,1100));
            f.interrupted();
            check(!f.pair(story,d,15,2000,2100));
            check(!f.pair(story,d,15,2700,2850)); // A reused object is not a fresh reading.
            check(f.pair(DailyPanels.closeStory(),d,15,3400,3500));
            f.submitted(story);
            check(!f.eligible(story,d,15) && !f.eligible(new Step(PRESENT,ARENA,360,1177,0,""),d,15));
            check(f.arena.needsReceipt() && f.eligible(back,d,15));
            f.submitted(back);
            check(!f.eligible(story,d,15));
            f.arena.submit(new Step(RESULT,ARENA,0,0,2,""));
            f.submitted(new Step(PRESENT,ARENA,360,1177,0,""));
            check(f.eligible(story,d,15));
        }
        ArenaRound a=new ArenaRound();
        a.submit(a.opponent(3));
        check(!a.accepts(story,d));
    }
    private static void resumeEntry() {
        DailyChecklist d=new DailyChecklist(1<<ARENA,5,0,1,0,0,false,false,0,0);
        String scores="123123/123456";
        Step cancel=ArenaRound.cancelEntry(4),back=ArenaRound.backToOpponents(4,scores);
        Step join=new Step(ARENA_JOIN,ARENA,511,901,4,"entry:0");
        DailyFlow f=new DailyFlow();
        f.arena.configure(1,true);
        check(!f.eligible(join,d,15) && !f.eligible(ArenaRound.cancelEntry(0),d,15));
        check(!f.eligible(new Step(ENTRY_CANCEL,ARENA,511,901,4,cancel.key),d,15));
        check(!f.eligible(cancel,new DailyChecklist(0,5,0,0,0,0),15));
        check(!f.pair(cancel,d,15,100,101) && f.pair(ArenaRound.cancelEntry(4),d,15,400,401));
        f.submitted(cancel);
        check(!f.eligible(cancel,d,15) && !f.eligible(join,d,15));
        check(f.eligible(back,d,15) && !f.eligible(ArenaRound.backToOpponents(3,scores),d,15));
        check(!f.eligible(ArenaRound.backToOpponents(4,""),d,15));
        f.submitted(back);
        check(!f.eligible(back,d,15) && !f.eligible(cancel,d,15));
        Step opponent=f.arena.opponent(4);
        check(f.eligible(opponent,d,15) && opponent.y==336);
        f.submitted(opponent);
        check(!f.eligible(join,d,15) && !f.eligible(back,d,15));
        Step lineup=new Step(LINEUP,ARENA,360,1080,4,"双方阵容");
        check(f.eligible(lineup,d,15));
        f.submitted(lineup);
        check(f.eligible(join,d,15) && !f.eligible(cancel,d,15));
        f.submitted(join);
        check(!f.eligible(cancel,d,15) && !f.eligible(join,d,15) && !f.eligible(back,d,15));
        f=new DailyFlow();
        f.attempted=1<<CLUB;
        check(!f.eligible(cancel,d,15) && !f.eligible(back,d,15));
        f.attempted=0;
        check(f.eligible(back,d,15));
        f.submitted(back);
        check(!f.eligible(cancel,d,15));
        Step locked=ArenaRound.locked(4,scores);
        check(!f.eligible(locked,d,15));
        Step lobby=new Step(MATCH,ARENA,360,842,4,"现有队伍");
        check(f.eligible(lobby,d,15));
        f.submitted(lobby);
        check(!f.eligible(lineup,d,15) && !f.eligible(join,d,15));
        check(!f.eligible(ArenaRound.locked(3,scores),d,15) &&
                !f.eligible(ArenaRound.locked(4,"123123/123457"),d,15));
        check(f.eligible(locked,d,15));
        f.submitted(locked);
        check(!f.eligible(locked,d,15) && f.eligible(join,d,15));
        f.submitted(join);
        check(!f.eligible(locked,d,15) && !f.eligible(join,d,15));
        f=new DailyFlow();
        f.submitted(lobby);
        check(!f.eligible(locked,d,15));
    }
    public static void main(String[] args) throws Exception {
        resumeEntry();
        story();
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
