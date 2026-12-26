package io.github.umafarm.local;

import static io.github.umafarm.local.DailyLogin.*;

/** Synthetic window service. A stale server list survives client cache clears. */
public final class DailyWindowRecoveryTest {
    private static final int WINDOWS=64, ORIGINAL=WINDOWS|8|256;
    private static final String GAME="com.buma.appiconchanger.UmamusumeActivityAlias3";
    private static final String WELCOME="com.gs.android.menu.WelcomeActivity";
    private static void check(boolean ok) {if (!ok) throw new AssertionError("window handoff");}

    private static final class Windows {
        int flags=ORIGINAL,drops,lists;
        boolean stale=true,failDrop,failOnce,ignoreOnce;
        int removeOn;
        Windows(int removeOn) {this.removeOn=removeOn;}
        boolean subscribed() {return (flags & WINDOWS)!=0;}
        void set(int next) {
            check((next & ~WINDOWS)==(ORIGINAL & ~WINDOWS));
            if ((next & WINDOWS)!=0) {
                if (ignoreOnce) {ignoreOnce=false;return;}
                if (failOnce) {failOnce=false;throw new IllegalStateException("restore failed");}
            }
            flags=next;
            if ((next & WINDOWS)==0) {
                drops++;
                if (failDrop) throw new IllegalStateException("subscription interrupted");
            } else {
                check(drops==lists+1);
                if (++lists==removeOn) stale=false;
            }
        }
    }
    private static DailyLogin sequence() {
        DailyLogin login=new DailyLogin();
        login.begin(1,0);
        login.window("com.gs.android.menu.contracts.PreLoginContractsActivity",2);
        login.window("com.gs.android.accountloginlib.activity.CacheLoginActivity",3);
        login.window(WELCOME,4);
        login.window(GAME,1);
        return login;
    }
    private static void replay(int removeOn) {
        DailyLogin login=sequence();
        Windows windows=new Windows(removeOn);
        long firstClear=-1;
        int resets=0,decision=WAIT;
        for(long t=6600;t<91000 && decision==WAIT;t+=300) {
            boolean blocked=windows.stale;
            decision=login.poll(t,GAME_WINDOW,1,!blocked,blocked);
            if (blocked) check(decision!=RESUME);
            else if (firstClear<0) firstClear=t;
            if (decision!=WAIT || !login.refresh.due(t,blocked)) continue;
            if (login.refresh.cycleOutput()) resets++;
            check(login.refresh.relist(windows.flags,WINDOWS,windows::set,windows::subscribed));
            check(login.accountWindow(4) && windows.flags==ORIGINAL);
            check(!mirrorCandidate(true,true,!login.accountWindow(4),true,true,false,false));
            // Even a successful re-registration cannot clear the current poll.
            check(decision==WAIT && firstClear<0);
        }
        check(windows.lists==(removeOn==0 ? 4 : removeOn));
        check(resets==windows.lists/2);
        check(removeOn==0 ? decision==OVERLAP_TIMEOUT : decision==RESUME && firstClear>0);
    }
    public static void main(String[] args) {
        // First list rebuilt, output cycle needed, later retries, another observer
        // keeps a duplicate alive, or an actual login window remains present.
        for(int i=0;i<=4;i++) replay(i);
        DailyLogin login=sequence();
        Windows interrupted=new Windows(0);
        interrupted.failDrop=true;
        try {
            login.refresh.relist(ORIGINAL,WINDOWS,interrupted::set,interrupted::subscribed);
            throw new AssertionError("unbind failure lost");
        } catch(IllegalStateException expected) {
            check(interrupted.flags==ORIGINAL && interrupted.lists==1);
        }
        check(!login.refresh.relist(8,WINDOWS,interrupted::set,interrupted::subscribed));
        check(interrupted.drops==1);
        for(boolean silent:new boolean[]{true,false}) {
            Windows w=new Windows(0);
            w.ignoreOnce=silent;
            w.failOnce=!silent;
            check(login.refresh.relist(ORIGINAL,WINDOWS,w::set,w::subscribed));
            check(w.flags==ORIGINAL && w.drops==1 && w.lists==1);
        }
        int[] writes={0};
        try {
            login.refresh.relist(ORIGINAL,WINDOWS,f->writes[0]++,()->false);
            throw new AssertionError("lost service treated as restored");
        } catch(IllegalStateException expected) {check(writes[0]==3);}
        // Removed events, empty lists and an interrupted stable interval prove nothing.
        check(login.poll(9000,GAME_WINDOW,1,true)==WAIT);
        check(login.poll(10000,GAME_WINDOW,1,false)==WAIT);
        check(login.poll(11000,GAME_WINDOW,1,true)==WAIT);
        login.window(WELCOME,5);
        check(login.poll(13000,GAME_WINDOW,5,true)==WAIT);
        check(login.accountWindow(4) && login.accountWindow(5));
        login.window(GAME,1);
        check(login.poll(14000,GAME_WINDOW,1,true)==WAIT);
        check(login.poll(15199,GAME_WINDOW,1,true)==WAIT);
        check(login.poll(15200,GAME_WINDOW,1,true)==RESUME);
        check(login.poll(16000,OTHER,1,true)==STOP);
        login.interrupted();
        check(login.poll(16500,GAME_WINDOW,1,true)==WAIT);
        check(!mirrorCandidate(true,true,true,true,false,true,false));
        // A second launch using the same gate must have a fresh bounded budget.
        login.begin(1,17000);
        check(!login.refresh.due(17000,true) && login.refresh.due(18500,true));
        login.begin(1,19000);
        check(!login.refresh.due(19000,true) && login.refresh.due(20500,true));
        check(!login.refresh.cycleOutput());
        System.out.println("Window subscription recovery and fail-closed login checks OK");
    }
}
