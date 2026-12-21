package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyRecoveryTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("daily recovery");}
    static final DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
    static Step s(int type) {return new Step(type,ARENA,1,2,0,"verified");}
    static Step score() {return new Step(HIGH_SCORE,ARENA,360,1092,0,"更新高分");}
    public static void main(String[] args) throws Exception {
        for (int plain:new int[]{0xffffff,0x80d000,0x000000}) {
            check(DailyWait.detect((x,y)->plain,(l,t,r,b)->{throw new AssertionError("no label");})==0);
        }
        check(DailyWait.detect((x,y)->0xb08238,(l,t,r,b)->"领取")==0);
        check(DailyWait.detect((x,y)->0xb08238,(l,t,r,b)->t<100?"Connecting...":"Now Loading")==DailyWait.NET);
        check(DailyWait.detect((x,y)->y>1200?0xb08238:0xffffff,(l,t,r,b)->"Now Loading...")==DailyWait.LOAD);
        check(DailyWait.detect((x,y)->y<100?0xb08238:0xffffff,(l,t,r,b)->"Now Loading...")==0);
        check(DailyWait.identify("Connecting...","")==DailyWait.NET);
        check(DailyWait.identify("","Now Loading...")==DailyWait.LOAD);
        check(DailyWait.identify("Reconnect","AP")==0);
        // A fading banner can be pale but still legible. Never infer a wait from tint alone.
        check(DailyWait.detect((x,y)->y>1200?0xdfd1cc:0xffffff,(l,t,r,b)->"Now Loading...")==DailyWait.LOAD);
        check(DailyWait.detect((x,y)->0xdfd1cc,(l,t,r,b)->"")==0);
        DailyWait wait=new DailyWait();
        wait.seen(DailyWait.NET,2000);
        wait.seen(DailyWait.NET,5000);
        check(wait.elapsed(1000,6000)==1000);
        wait.resume(6500);
        check(wait.elapsed(1000,10000)==4500);
        wait.seen(DailyWait.LOAD,12000);
        check(wait.elapsed(1000,200000)>=139000);
        wait.reset();check(wait.elapsed(0,200)==200);
        DailyFlow f=new DailyFlow();
        check(!f.pair(score(),d,15,200,220)); f.interrupted();
        check(!f.pair(score(),d,15,400,430));
        check(f.pair(score(),d,15,600,640));
        check(!f.eligible(new Step(HIGH_SCORE,ARENA,360,1092,0,"TAP"),d,15));
        check(!f.eligible(new Step(HIGH_SCORE,ARENA,360,1092,1,"更新高分"),d,15));
        check(!f.eligible(new Step(HIGH_SCORE,ARENA,360,1092,0,"更新高分"),new DailyChecklist(1,4,0,0,0,0),15));
        for(int mask=0;mask<8;mask++) {
            ArenaRound a=new ArenaRound();
            if((mask&1)!=0){a.submit(s(ALL_RESULTS));a.submit(s(SCOREBOARD));}
            check(a.accepts(score(),d));a.submit(score());
            check(!a.accepts(score(),d) && !a.accepts(s(RESULT),d));
            check(!a.accepts(new Step(MATCH,ARENA,360,842,3,"match"),d));
            if((mask&2)!=0){check(a.accepts(s(BONUS),d));a.submit(s(BONUS));}
            if((mask&4)!=0){check(a.accepts(s(PRESENT),d));a.submit(s(PRESENT));}
            check(a.accepts(s(RETURN_TEAM),d));a.submit(s(RETURN_TEAM));
            check(a.accepts(s(RESULT),d));a.submit(s(RESULT));
            check(!a.accepts(s(RESULT),d) && !a.inProgress());
        }
        ArenaRound a=new ArenaRound();
        a.submit(s(MATCH));check(!a.accepts(score(),d));
        a=new ArenaRound();a.submit(s(TRIALS));
        a.submit(s(EMPTY_RP));check(!a.inProgress());
        DailyFlow run=new DailyFlow();
        run.submitted(s(TRIALS));
        check(!run.eligible(DailyNavigation.home(CLUB,"竞技场"),d,15));
        run.arena.submit(s(EMPTY_RP));
        check(!run.eligible(DailyNavigation.home(CLUB,"竞技场"),d,15));
        run.completed(ARENA);
        check(run.eligible(DailyNavigation.home(CLUB,"竞技场"),d,15));
        check(!run.eligible(s(TRIALS),d,15));
        run.submitted(new Step(ITEM,CLUB,328,242,0,"shoes"));
        run.submitted(new Step(SEND,CLUB,517,832,0,"shoes"));
        check(!run.canReturn(RACE));
        run.completed(CLUB);
        check(run.canReturn(RACE) && !run.eligible(new Step(ITEM,CLUB,328,242,0,"shoes"),d,15));
        Step later=new Step(LATER,ARENA,199,833,0,"竞技场特卖提醒");
        Step wrong=new Step(LATER,ARENA,520,833,0,"竞技场特卖提醒");
        Step unknown=new Step(LATER,ARENA,199,833,0,"跳过本次特卖提醒");
        for (int mask=0;mask<16;mask++) {
            DailyFlow cycle=new DailyFlow();
            if ((mask&1)!=0) {cycle.submitted(s(ALL_RESULTS));cycle.submitted(s(SCOREBOARD));}
            if ((mask&2)!=0) cycle.submitted(score());
            if ((mask&4)!=0) cycle.submitted(s(BONUS));
            if ((mask&8)!=0) {
                if ((mask&6)==0) continue;
                cycle.submitted(s(PRESENT));
            }
            check(!cycle.eligible(wrong,d,15));
            if (mask==0) check(!cycle.eligible(unknown,d,15));
            check(!cycle.pair(later,d,15,100,200));
            check(cycle.pair(new Step(LATER,ARENA,199,833,0,later.key),d,15,300,450));
            cycle.submitted(later);
            check(!cycle.eligible(later,d,15) && !cycle.eligible(s(RESULT),d,15));
            check(!cycle.eligible(new Step(PICK,SHOP,611,620,1,"x"),d,15));
            check(cycle.eligible(s(RETURN_TEAM),d,15));
            cycle.submitted(s(RETURN_TEAM));
            check(cycle.eligible(s(RESULT),d,15));cycle.arena.submit(s(RESULT));
            check(cycle.eligible(new Step(PICK,SHOP,611,620,1,"x"),d,15));
        }
        DailyFlow play=new DailyFlow();
        Step skip=new Step(FAST_FORWARD,ARENA,658,1166,0,"跳过逐场动画");
        Step retry=new Step(FAST_FORWARD,ARENA,658,1166,1,skip.key);
        play.submitted(s(ALL_RESULTS));play.submitted(skip);
        check(!play.eligible(skip,d,15));
        check(!play.pair(retry,d,15,4000,4050));
        play.entryDelivered(skip,5000);
        check(!play.pair(retry,d,15,7100,7150));
        check(!play.pair(retry,d,15,8100,8150));
        check(play.pair(new Step(FAST_FORWARD,ARENA,658,1166,1,skip.key),d,15,8400,8450));
        play.submitted(retry);play.entryDelivered(retry,8450);
        check(!play.eligible(retry,d,15) && play.eligible(s(SCOREBOARD),d,15));
        System.out.println("Loading and 8 arena paths including restart, record, win and loss OK");
    }
}
