package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyStartTest {
    private static void check(boolean pass) {if (!pass) throw new AssertionError("title or recovery");}
    private static final int[] frame=new int[720*1280];
    private static String title(String ver,String prompt) throws Exception {
        return DailyNavigation.title(720,1280,(x,y)->frame[y*720+x],(x,y,r,b)->y<100?ver:prompt);
    }
    public static void main(String[] args) throws Exception {
        String ver="Ver.2.18.7-10280";
        check(title(ver,"TAP TO START").isEmpty());
        int[][] fixed={{54,1221,0x005aad},{64,1226,0xffffff},{671,1219,0xb9713b},
                {665,1229,0x9f5d2c},{661,1243,0x7c4218},{680,1206,0xffffff}};
        for(int[] c:fixed) frame[c[1]*720+c[0]]=c[2];
        check(title(ver,"TAP TO START").equals(DailyNavigation.START));
        check(title("Ver.3.0.1-789","TAPTOSTART").equals(DailyNavigation.START));
        check(!title(ver,"TAP").equals(DailyNavigation.START));
        check(!title(ver,"").equals(DailyNavigation.START));
        check(!title("確定","TAP TO START").equals(DailyNavigation.START));
        check(DailyNavigation.title(720,1200,(x,y)->{throw new AssertionError();},null).isEmpty());
        frame[1229*720+665]=0x111111;
        check(title(ver,"TAP TO START").isEmpty());
        DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
        DailyFlow f=new DailyFlow();
        Step s=DailyNavigation.start(ARENA);
        check(s.x==360 && s.y==1125);
        check(!f.eligible(new Step(START_TITLE,ARENA,668,1230,0,s.key),d,15));
        check(!f.eligible(DailyNavigation.start(SHOP),d,15));
        check(!f.eligible(s,new DailyChecklist(1,1,0,0,0,0),15));
        check(!f.pair(s,d,15,10,20));
        f.interrupted();
        check(!f.pair(DailyNavigation.start(ARENA),d,15,230,330));
        check(f.pair(s,d,15,620,730));
        f.submitted(s);
        check(!f.eligible(s,d,15) && !f.eligible(DailyNavigation.start(CLUB),d,15));
        check(f.awaitingHome()<0 && !f.arena.inProgress() && f.routes==0);
        Step home=new Step(HOME,ARENA,525,1220,0,"竞技场");
        check(f.eligible(home,d,15));
        f=new DailyFlow(); f.submitted(home);
        check(!f.eligible(s,d,15));
        f=new DailyFlow(); f.submitted(new Step(CLAIM,REWARD,450,1000,1,"task"));
        check(!f.eligible(s,d,15));
        f=new DailyFlow(); f.completed(RACE);check(!f.eligible(s,d,15));
    }
}
