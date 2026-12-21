package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyFramesTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("daily frames");}
    private static boolean visible(GameViewport.Source s) {return GameViewport.daily(720,1280,s)!=null;}
    public static void main(String[] args) {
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
        check(DailyFrames.overlapsStop(true,15,262,90,289));
        check(DailyFrames.overlapsStop(false,453,354,654,379));
        check(!DailyFrames.overlapsStop(true,453,354,654,379));
        check(!DailyFrames.overlapsStop(false,15,262,90,289));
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
            check(DailyFrames.supported(DailyFrames.action(n))==(n==613 || n==614 || n==615 || n==617));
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
