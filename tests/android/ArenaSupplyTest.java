package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.ARENA;
import static io.github.umafarm.local.DailyFlow.*;

public final class ArenaSupplyTest {
    static void check(boolean v) { if (!v) throw new AssertionError(); }
    static DailyChecklist day(int spent, int budget, boolean event) {
        return new DailyChecklist(1<<ARENA,5,0,1,0,0,event,false,spent,budget);
    }
    static Step empty() {return new Step(EMPTY_RP,ARENA,0,0,0,"RP");}
    public static void main(String[] args) {
        DailyChecklist active=day(1,2,true),used=day(2,2,true),natural=day(0,2,false);
        check(active.arenaStatus(false,true,false).contains("不补 RP"));
        check(active.arenaStatus(true,false,false).contains("手动补给"));
        check(active.arenaStatus(true,true,false).contains("小果冻 1 / 2"));
        check(active.arenaStatus(true,true,true).contains("待核对"));
        check(used.arenaStatus(true,true,false).contains("补给已达上限"));
        ArenaRound a=new ArenaRound();
        Step back=new Step(RETURN_TEAM,ARENA,520,1205,0,"返回竞技场");
        Step result=new Step(RESULT,ARENA,0,0,0,"队伍竞技场");
        a.submit(new Step(ALL_RESULTS,ARENA,360,1207,0,""));
        a.submit(back);
        check(!a.completedHere(result));
        a.submit(result);
        a.submit(new Step(ARENA_JOIN,ARENA,511,901,1,"entry:0"));
        check(!a.completedHere(result));
        a.submit(back);
        check(!a.completedHere(new Step(RESULT,ARENA,0,0,0,"隊伍競技場結果")));
        check(a.completedHere(result));
        a.submit(result);
        check(!a.completedHere(result));
        DailyFlow pending=new DailyFlow(false,0);
        pending.pendingClaim=1;
        pending.arena.submit(empty());
        check(!pending.eligible(ArenaRound.openRp(),active,0));
        pending.pendingClaim=0;
        check(pending.eligible(ArenaRound.openRp(),active,0));
        for (int n: new int[]{1,9,10,100,999,1000,1023,99999}) {
            ArenaRound r=new ArenaRound();
            Step open=ArenaRound.openRp(),list=ArenaRound.selectSmall(n);
            Step confirm=ArenaRound.restoreOne(n),receipt=ArenaRound.closeReceipt(n-1);
            check(!r.accepts(open,active) && !r.accepts(list,active) && !r.accepts(confirm,active));
            r.submit(new Step(EMPTY_RP,ARENA,0,0,0,"RP不足"));
            check(!r.accepts(open,active));
            r.submit(empty());
            check(!r.accepts(open,used) && !r.accepts(open,natural) && r.accepts(open,active));
            r.submit(open);
            check(r.inProgress() && r.restoring() && !r.accepts(open,active) && !r.accepts(confirm,active));
            check(!r.accepts(ArenaRound.selectSmall(0),active) && !r.accepts(ArenaRound.selectSmall(100000),active));
            check(r.accepts(list,active) && !r.accepts(list,used));
            r.submit(list);
            check(!r.accepts(ArenaRound.restoreOne(n+1),active));
            check(!r.accepts(new Step(ARENA_REFILL,ARENA,519,918,1,confirm.key),active));
            check(!r.accepts(new Step(ARENA_REFILL,ARENA,518,918,2,confirm.key),active));
            check(!r.accepts(list,active) && !r.accepts(receipt,active));
            check(r.accepts(confirm,active) && !r.accepts(confirm,used) && !r.accepts(confirm,natural));
            r.submit(confirm);
            check(r.needsReceipt() && !r.accepts(confirm,active) && !r.accepts(empty(),active));
            check(!r.accepts(ArenaRound.closeReceipt(n),active) && r.accepts(receipt,used));
            Step match=new Step(MATCH,ARENA,360,842,1,"现有队伍");
            check(!r.accepts(match,active));
            r.submit(receipt);
            check(!r.restoring() && r.accepts(match,used) && !r.accepts(receipt,active));
            check(!r.accepts(open,active) && !r.accepts(confirm,active));
            r.submit(empty());
            check(!r.accepts(open,active));
        }
        DailyFlow f=new DailyFlow(false,0);
        f.arena.submit(empty());
        check(!f.pair(ArenaRound.openRp(),active,0,100,101));
        check(f.pair(ArenaRound.openRp(),active,0,200,201));
        f.submitted(ArenaRound.openRp());
        check(!f.pair(ArenaRound.selectSmall(999),active,0,300,301));
        check(!f.pair(ArenaRound.selectSmall(998),active,0,400,401));
        check(f.pair(ArenaRound.selectSmall(998),active,0,500,501));
        f.submitted(ArenaRound.selectSmall(998));
        check(!f.pair(ArenaRound.restoreOne(998),active,0,600,601));
        check(!f.pair(ArenaRound.restoreOne(999),active,0,700,701));
        check(!f.pair(ArenaRound.restoreOne(998),active,0,800,801));
        check(f.pair(ArenaRound.restoreOne(998),active,0,900,901));
        f.submitted(ArenaRound.restoreOne(998));
        check((f.reviewOnExit() & 1<<ARENA)!=0);
        check(!f.pair(ArenaRound.closeReceipt(997),used,0,1000,1001));
        check(f.pair(ArenaRound.closeReceipt(997),used,0,1100,1101));
        System.out.println("Arena supply continuity, daily cap and receipt OK");
    }
}
