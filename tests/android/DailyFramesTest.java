package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyFramesTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("daily frames");}
    private static boolean visible(GameViewport.Source s) {return GameViewport.daily(720,1280,s)!=null;}
    public static void main(String[] args) {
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
