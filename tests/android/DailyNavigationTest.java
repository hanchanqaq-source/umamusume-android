package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyNavigationTest {
    private static void check(boolean pass) {if (!pass) throw new AssertionError("daily navigation");}
    private static final int[] colors = new int[720*1280];
    private static void at(int x,int y,int color) {colors[y*720+x]=color|0xff000000;}
    private static String first="主",last="面",title="轉蛋";
    private static String read(int x,int y,int r,int b) {
        if (x==313) return first;
        if (x==368) return last;
        if (x==138) return "故事";
        if (x==496) return "競赛";
        if (x==50) return title;
        return "";
    }
    private static String source() throws Exception {
        return DailyNavigation.source(720,1280,(x,y)->colors[y*720+x],DailyNavigationTest::read);
    }
    private static void nav(int tab) {
        for (int x:new int[]{28,152,474,592}) at(x,1255,0xe3dfe3);
        at(271,1255,0xf0eff3); at(302,1205,0xa0d342); at(358,1205,0x6598cb);
        at(407,1224,0x9ec844); at(422,1233,0xafe249);
        if (tab==1) at(592,1255,0xe93bcc);
        if (tab==2) at(28,1255,0xfd508a);
    }
    public static void main(String[] args) throws Exception {
        FrameHealth.Pixels screen=(x,y)->colors[y*720+x];
        at(474,1255,0xe3dee6); at(580,1250,0xefedf1); at(506,1255,0xe6e6e9);
        check(DailyNavigation.raceLabel(screen,DailyNavigationTest::read));
        for(String wrong:new String[]{"轉蛋","競","任務","故事",""}) {
            check(!DailyNavigation.raceLabel(screen,(x,y,r,b)->wrong));
        }
        for(int x:new int[]{474,580}) {
            int y=x==474?1255:1250, old=colors[y*720+x];
            at(x,y,0x2355d0);
            check(!DailyNavigation.raceLabel(screen,DailyNavigationTest::read));
            at(x,y,old);
        }
        int[][] shop={{240,1095,0xe6e6e6},{230,1099,0xffffff},{230,1084,0x7b4022},
                {238,1098,0x7a3e1e},{256,1098,0x7a3e1e},{227,1109,0x4988db},{264,1109,0x458ae3}};
        for(int[] pt:shop)at(pt[0],pt[1],pt[2]);
        check(DailyNavigation.festivalCart(screen));
        for(int[] pt:shop){
            at(pt[0],pt[1],0);check(!DailyNavigation.festivalCart(screen));at(pt[0],pt[1],pt[2]);
        }
        java.util.Arrays.fill(colors,0);
        check(source().isEmpty());
        nav(1);
        check(source().equals("转蛋"));
        check(DailyNavigation.source(720,1200,(x,y)->{throw new AssertionError();},DailyNavigationTest::read).isEmpty());
        first=""; check(source().isEmpty());first="主";
        last="取消"; check(source().isEmpty());last="面";
        title="購買確認";check(source().isEmpty());title="转蛋";
        check(source().equals("转蛋"));
        at(358,1205,0x334c65);check(source().isEmpty());
        nav(1);at(28,1255,0xfd508a);check(source().isEmpty());
        nav(0);check(source().isEmpty());
        nav(2);check(source().equals("编组强化"));
        at(271,1255,0x28a6f7);check(source().isEmpty());

        DailyChecklist d=new DailyChecklist(255,4,0,0,0,0);
        DailyFlow f=new DailyFlow();
        Step afterRace=DailyNavigation.home(LEGEND,DailyNavigation.DAILY);
        check(!f.eligible(afterRace,d,15));
        f.completed(RACE);
        check(f.eligible(afterRace,d,15));
        check(!f.eligible(DailyNavigation.home(RACE,DailyNavigation.DAILY),d,15));
        f=new DailyFlow();
        Step back=DailyNavigation.home(ARENA,"转蛋");
        check(back.x==358 && back.y==1216 && back.type==RETURN_HOME);
        Step again=DailyNavigation.home(ARENA,"转蛋");
        Step other=DailyNavigation.home(ARENA,"编组强化");
        Step route=new Step(HOME,ARENA,525,1220,0,"竞技场");
        check(!f.pair(back,d,15,100,120));
        check(!f.pair(other,d,15,200,220));
        check(!f.pair(back,d,15,300,310));
        check(f.pair(again,d,15,500,520));
        check(!f.eligible(new Step(RETURN_HOME,ARENA,360,1010,0,"转蛋"),d,15));
        check(!f.eligible(new Step(RETURN_HOME,ARENA,358,1216,0,"未知"),d,15));
        f.submitted(again);
        check(f.awaitingHome()==ARENA && f.attempted==0 && f.routes==0 && !f.arena.inProgress());
        check(!f.eligible(back,d,15) && !f.eligible(new Step(HOME,CLUB,65,1090,0,"社团"),d,15));
        check(!f.eligible(new Step(TRIALS,ARENA,209,920,0,"队伍竞技场"),d,15));
        check(!f.pair(route,d,15,600,610));
        check(f.pair(new Step(HOME,ARENA,525,1220,0,"竞技场"),d,15,700,720));
        f.submitted(route);
        check(f.awaitingHome()==-1 && f.routes==1<<ARENA && f.attempted==0);
        check(!f.eligible(back,d,15) && !f.eligible(route,d,15));
        f.entryDelivered(route,800);
        check(!f.retryReady(ARENA,3799) && !f.retryReady(CLUB,4000));
        check(f.retryReady(ARENA,3800) && !f.retryReady(ARENA,11000));
        Step retry=new Step(HOME,ARENA,525,1220,1,"竞技场");
        check(!f.eligible(new Step(HOME,ARENA,525,1010,1,"竞技场"),d,15));
        check(!f.eligible(new Step(HOME,ARENA,525,1220,1,"其他"),d,15));
        check(!f.pair(retry,d,15,3600,3650));
        check(!f.pair(new Step(HOME,ARENA,525,1220,1,"竞技场"),d,15,3900,3960));
        check(f.pair(retry,d,15,4500,4600));
        f.submitted(retry);f.entryDelivered(retry,4700);
        check(!f.retryReady(ARENA,8000) && !f.eligible(retry,d,15) && !f.arena.inProgress());
        Step trial=new Step(TRIALS,ARENA,209,920,0,"队伍竞技场");
        check(f.eligible(trial,d,15));f.submitted(trial);
        check(!f.eligible(DailyNavigation.home(CLUB,"转蛋"),d,15));
        f=new DailyFlow();
        f.submitted(route);f.entryDelivered(route,800);f.submitted(trial);
        check(!f.retryReady(ARENA,4000));
        f=new DailyFlow();
        f.submitted(new Step(ITEM,CLUB,328,242,0,"短距離運動鞋"));
        check(!f.eligible(back,d,15));
        f=new DailyFlow();
        check(!f.eligible(back,new DailyChecklist(1<<CLUB,4,0,0,0,0),15));
        check(!f.eligible(back,new DailyChecklist(255,1,0,1,0,0),15));
        check(!f.eligible(DailyNavigation.home(SHOP,"转蛋"),d,15));
        System.out.println("Two-frame return, blocked surfaces and fresh job handoff OK");
    }
}
