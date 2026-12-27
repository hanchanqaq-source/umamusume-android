package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyFramesTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("daily frames");}
    private static boolean visible(GameViewport.Source s) {return GameViewport.daily(720,1280,s)!=null;}
    private static void arenaLimits() {
        DailyFrames.ArenaTaps taps=new DailyFrames.ArenaTaps();
        int count=9; // other daily tasks must stay charged
        for (int round=0;round<250;round++) {
            for (int i=0;i<16;i++) {
                check(taps.allows(count,100,false));
                taps.delivered(i==7);
                count++;
            }
            check(taps.spent(count)==25);
            taps.result(true);
            check(taps.spent(count)==9);
        }
        taps.delivered(false);
        taps.result(true); // resumed at the results without a delivered join
        check(taps.spent(++count)==10);
        taps.delivered(true);
        taps.result(false); // plain text, no verified lobby
        check(taps.spent(++count)==11);
        for (int i=0;i<89;i++) {taps.delivered(i==5);count++;}
        check(!taps.allows(count,100,false));
        check(taps.allows(count,100,true)); // the last tap returned to the lobby
        check(!taps.allows(count+1,100,true));
        taps.result(true);
        check(taps.spent(count)==11);
        taps.reset();
        check(taps.spent(0)==0 && !taps.allows(32,32,true));
        taps.delivered(true);
        taps.reset();
        check(!taps.allows(100,100,true));
    }
    public static void main(String[] args) {
        arenaLimits();
        FrameHealth.Pixels stripe=(x,y)->y>=80 && y<84 && x>=70 && x<118 ?
                DailyFrames.stripe((x-70)/4,9751) : 0;
        check(DailyFrames.sameScreen(stripe,70,80,9751));
        check(!DailyFrames.sameScreen(stripe,70,80,9750));
        check(!DailyFrames.sameScreen(stripe,70,90,9751));
        check(!DailyFrames.sameScreen(stripe,680,80,9751));
        check(!DailyFrames.sameScreen((x,y)->0,70,80,9751));
        check(!DailyFrames.sameScreen((x,y)->x==72?0:stripe.getPixel(x,y),70,80,9751));
        check(DailyFrames.displayAllowed(-1,0,false,true,false,true,true,true));
        for (int id:new int[]{1,3,11}) {
            check(DailyFrames.displayAllowed(-1,id,true,true,false,true,true,true));
            check(DailyFrames.displayAllowed(id,id,true,true,false,true,true,true));
            check(!DailyFrames.displayAllowed(0,id,true,true,false,true,true,true));
            check(!DailyFrames.displayAllowed(id,0,true,true,false,true,true,true));
            check(!DailyFrames.displayAllowed(id,id+1,true,true,false,true,true,true));
            check(!DailyFrames.displayAllowed(-1,id,false,true,false,true,true,true));
            check(!DailyFrames.displayAllowed(-1,id,true,true,true,true,true,true));
            check(!DailyFrames.displayAllowed(-1,id,true,false,false,true,true,true));
            check(!DailyFrames.displayAllowed(-1,id,true,true,false,false,true,true));
            check(!DailyFrames.displayAllowed(-1,id,true,true,false,true,false,true));
            check(!DailyFrames.displayAllowed(-1,id,true,true,false,true,true,false));
        }
        DailyFrames.Dock dock=new DailyFrames.Dock();
        check(!dock.shouldSearch(false,true));
        check(!dock.shouldSearch(true,false));
        check(dock.shouldSearch(true,true));
        dock.moved();
        check(!dock.shouldSearch(true,true));
        dock.progress();
        check(dock.shouldSearch(true,true));
        dock.moved();
        check(!dock.shouldSearch(true,true));
        DailyFrames.Recovery recovery=new DailyFrames.Recovery();
        check(recovery.retry(new SecurityException())==0 && recovery.retry(new LinkageError())==0);
        check(recovery.retry(new InterruptedException())==0);
        check(recovery.retry(new IllegalStateException())==400);
        check(recovery.retry(new java.io.IOException())==800);
        check(recovery.retry(new Exception())==1200 && recovery.retry(new Exception())==0);
        recovery.accepted();
        check(recovery.reconnect());
        check(recovery.retry(new Exception())==400);
        recovery.accepted();
        check(recovery.retry(new Exception())==400 && recovery.retry(new Exception())==800);
        recovery.accepted();
        check(recovery.retry(new Exception())==0);
        check(recovery.reconnect() && !recovery.reconnect());
        check(!recovery.recheckHome(115,15000));
        check(recovery.recheckHome(115,15001) && !recovery.recheckHome(115,21501));
        check(recovery.recheckHome(10115,15500));
        DailyFrames.StreamWatch watch=new DailyFrames.StreamWatch();
        DailyFrames.StreamWatch cold=new DailyFrames.StreamWatch();
        check(!cold.missing(0,true) && !cold.missing(13445,true) && !cold.missing(19999,true));
        check(cold.missing(20000,true) && cold.reconnect(true));
        cold.reset();
        check(!cold.missing(22000,true) && !cold.missing(33999,true) && cold.missing(34000,true));
        check(!cold.reconnect(true));
        cold.frameAccepted();
        check(!cold.missing(35000,true) && cold.missing(39000,true));
        check(cold.redraw(0) && !cold.redraw(449) && cold.redraw(450));
        DailyFrames.StreamWatch ready=new DailyFrames.StreamWatch();
        check(!ready.missing(0,true) && !ready.missing(13445,true));
        ready.frameAccepted();
        ready.reset();
        check(!ready.missing(14500,true) && ready.missing(18500,true) && ready.reconnect(true));
        check(watch.reconnect(false)); // login
        check(watch.reconnect(true));  // frozen stream
        watch.reset();
        check(!watch.reconnect(true));
        check(watch.reconnect(false)); // separate burst of login activities
        check(watch.reconnect(false));
        check(!watch.reconnect(false));
        check(!watch.missing(5));
        check(!watch.missing(4004));
        watch.reset();
        check(!watch.missing(6800));
        check(watch.missing(10800));
        watch.reset();
        check(!watch.missing(25000));
        check(watch.intervalRetry());
        check(watch.intervalRetry());
        check(!watch.intervalRetry());
        watch.reset();
        check(watch.intervalRetry());
        // Daily, standalone claim and the two dock positions share one measured footprint.
        for (int[] region : new int[][]{
            {584,470,649,501}, {548,477,551,492}, {400,233,712,268},
            {541,241,575,269}, {250,266,466,327}, {248,208,491,267},
            {268,269,420,316}, {260,303,450,352}, {286,327,286,327},
            {144,336,144,336}, {105,348,393,436}, {151,338,681,366},
            {318,331,548,365}, {590,473,590,473}
        }) for (boolean left : new boolean[]{true,false})
            check(!DailyFrames.overlapsStop(left,region[0],region[1],region[2],region[3]));
        check(DailyFrames.STOP_Y+DailyFrames.STOP_H<336);
        check(DailyFrames.SALE_Y>229 && DailyFrames.SALE_Y+DailyFrames.STOP_H<316);
        check(DailyFrames.overlapsStop(true,15,262,90,289));
        check(DailyFrames.overlapsStop(false,563,280,654,318));
        check(DailyFrames.overlapsStop(false,false,610,321,610,321));
        check(DailyFrames.overlapsStop(true,false,89,299,89,299));
        for (boolean left:new boolean[]{true,false}) {
            // List item, use, confirmation, receipt, and empty RP lobby.
            for (int[] r:new int[][]{{55,271,397,374},{575,305,649,349},{150,316,602,347},
                    {79,896,630,954},{145,683,620,868},{18,28,601,192},{219,715,426,865},
                    {46,1063,114,1097},{314,1160,410,1204}})
                check(!DailyFrames.overlapsStop(left,true,r[0],r[1],r[2],r[3]));
            check(DailyFrames.overlapsStop(left,true,0,990,720,1044));
            check(!DailyFrames.overlapsStop(left,false,0,990,720,1044));
        }
        check(!DailyFrames.overlapsStop(true,453,354,654,379));
        check(!DailyFrames.overlapsStop(false,15,262,90,289));
        for (int[] region : new int[][]{
            {94,253,173,295},{60,266,79,278},{126,320,126,320},{27,320,138,347},{177,195,534,311}
        }) check(!DailyFrames.overlapsStop(false,region[0],region[1],region[2],region[3]));
        DailyFlow active=new DailyFlow();
        check(!active.needsLeftClear());
        for (int type : new int[]{COURSE,EXTREME,RACE_DETAIL,SORT_OPEN}) active.race.submit(active.race.step(type,3));
        check(active.needsLeftClear());
        active.race.submit(active.race.step(SORT_SCORE,3));
        check(active.needsLeftClear());
        active.race.submit(active.race.step(SORT_OK,3));
        check(!active.needsLeftClear());
        DailyLegend legend=new DailyLegend("测试","测试","测试",true);
        active.legendEntered=true;
        active.legendRun=legend;
        for (int type : new int[]{LEGEND_LINEUP,LEGEND_TICKET,LEGEND_STANDING,LEGEND_BONUS}) {
            legend.submit(legend.step(type));
            check(active.needsLeftClear()==(type==LEGEND_LINEUP || type==LEGEND_STANDING));
        }
        dock.progress();
        check(dock.shouldMove(true,true,false,false,false));
        check(!dock.shouldMove(false,true,true,true,false));
        check(dock.shouldMove(true,false,true,true,false));
        dock.moved();
        check(!dock.shouldMove(true,false,true,true,false));
        check(dock.shouldMove(true,true,true,true,false));
        check(dock.shouldMove(false,false,false,false,true));
        check(!dock.shouldMove(false,false,true,false,false));
        for (boolean left:new boolean[]{false,true}) {
            check(!DailyFrames.overlapsStop(left,305,260,401,349));
            check(!DailyFrames.overlapsStop(left,5,1200,710,1250));
            check(!DailyFrames.overlapsStop(left,0,0,720,240));
            check(DailyFrames.overlapsStop(left,0,270,720,370));
            check(!visible((y,row)->{
                Arrays.fill(row,0xff000000);
                if (y>=270 && y<=370) Arrays.fill(row,left?0:449,left?271:720,0xfffefefe);
            }));
        }
        for (int c:new int[]{0,0xff000000,0xff080808,0xffffffff,0xffcdcdcd}) check(!visible((y,row)->Arrays.fill(row,c)));
        check(!visible((y,row)->{
            Arrays.fill(row,0xff000000);
            if (y>=270 && y<=390) Arrays.fill(row,447,719,0xffefefef);
        }));
        check(!visible((y,row)->{
            Arrays.fill(row,0xff000000);
            if (y<32 || y>1250) Arrays.fill(row,0xffffffff);
        }));
        for (int k=0;k<48;k++) {
            final int offset=k*5;
            GameViewport.Source moving=(y,row)->{
                Arrays.fill(row,0xff000000);
                if (y>=160 && y<1210) {
                    Arrays.fill(row,30,689,0xfff6f6f8);
                    Arrays.fill(row,80+offset,392+offset,y%100<40 ? 0xff50778a : 0xff70abcd);
                }
            };
            check(visible(moving) && GameViewport.find(720,1280,moving)==null);
            check(GameViewport.daily(719,1280,moving)==null && GameViewport.daily(720,1281,moving)==null);
        }
        check(!DailyFrames.supported("probe") && !DailyFrames.supported("mission_stream"));
        check(!DailyFrames.supported("daily_probe") && !DailyFrames.supported("daily_probe_stream"));
        check(DailyFrames.observe("daily_probe") && DailyFrames.observe("daily_probe_stream"));
        check(!DailyFrames.observe("daily_flow") && !DailyFrames.observe("mission_pages"));
        for (int n=600;n<=620;n++)
            check(DailyFrames.supported(DailyFrames.action(n))==(n==613 || n==614 || n==615 || n==617 || n==619));
        check("ura_full".equals(DailyFrames.action(619)) && !DailyFrames.batch(DailyFrames.action(619)));
        check("run".equals(DailyFrames.action(617)) && !DailyFrames.supported("native"));
        check(!DailyFrames.supported("observe") && DailyFrames.action(618).isEmpty());
        DailyFlow f=new DailyFlow();
        DailyChecklist d=new DailyChecklist(1<<REWARD,1,0,0,0,0);
        check(!f.pair(new Step(CLAIM,REWARD,416,1140,1,"daily"),d,15,120,200));
        f.interrupted();
        check(!f.pair(new Step(CLAIM,REWARD,416,1140,1,"daily"),d,15,520,600));
        check(!f.pair(new Step(CLAIM,REWARD,426,1140,1,"daily"),d,15,800,900));
        check(f.pair(new Step(CLAIM,REWARD,426,1140,1,"daily"),d,15,1060,1110));
        MissionBook.Pages p=new MissionBook.Pages();
        check(p.read(1,"完成培育3次",false)==0);
        p.interrupted();
        check(p.read(1,"完成培育3次",false)==0);
        check(p.read(1,"完成培育3次",false)==1);
        System.out.println("Daily vision: dark borders, moving background, overlay, first pair after interruption OK");
    }
}
