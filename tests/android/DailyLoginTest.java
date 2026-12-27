package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyLogin.*;

public final class DailyLoginTest {
    static void check(boolean b) {if(!b) throw new AssertionError("login handoff");}
    private static void trailer() throws Exception {
        FrameHealth.Pixels icon=(x,y)->{
            if (y>=1200 && y<1230 && x>=638 && x<671) {
                if ((x==648 || x==659) && y==1204) return 0xffffff;
                return y<1209 ? 0xb86f3a : y>1219 ? 0x82461b : 0x9c5b2a;
            }
            return 0xffffff;
        };
        DailyNavigation.Text banner=(x,y,r,b)->y==58?"高級轉蛋舉辦中！":
                y==1096?"固有技能":y==835?"附贈":"";
        check(DailyPanels.loginPreview(ARENA).same(new DailyPanels(icon,banner,banner).trailer(ARENA)));
        DailyNavigation.Text cards=(x,y,r,b)->x==361?"轉蛋舉辦中！":x==12||x==367?"SSR":"";
        check(DailyPanels.loginCards(ARENA).same(new DailyPanels(icon,cards,cards).trailer(ARENA)));
        for (int missing:new int[]{361,12,367}) {
            DailyNavigation.Text partial=(x,y,r,b)->x==missing?"":cards.read(x,y,r,b);
            check(new DailyPanels(icon,partial,partial).trailer(ARENA)==null);
        }
        for (int missing:new int[]{58,835,1096}) {
            DailyNavigation.Text partial=(x,y,r,b)->y==missing?"轉蛋":banner.read(x,y,r,b);
            check(new DailyPanels(icon,partial,partial).trailer(ARENA)==null);
        }
        for (int missing:new int[]{641,653,667}) {
            FrameHealth.Pixels partial=(x,y)->x==missing?0xffffff:icon.getPixel(x,y);
            check(new DailyPanels(partial,banner,banner).trailer(ARENA)==null);
            check(new DailyPanels(partial,cards,cards).trailer(ARENA)==null);
        }
        check(new DailyPanels((x,y)->0xffffff,banner,banner).trailer(ARENA)==null);
        for (int center:new int[]{688,726,759,791,836}) {
            FrameHealth.Pixels rewards=(x,y)->x>=280 && x<=438 &&
                    (Math.abs(y-center)<=10 || Math.abs(y-center+34)<=10)?0x89401c:icon.getPixel(x,y);
            DailyNavigation.Text receipt=(x,y,r,b)->y==center-19?"已獲得以上內容":y==center-53?"寶石":"";
            check(new DailyPanels(rewards,receipt,receipt).loginReceipt());
            DailyNavigation.Text partial=(x,y,r,b)->y==center-19?"已獲得以上內容":"";
            check(!new DailyPanels(rewards,partial,partial).loginReceipt());
            check(!new DailyPanels(rewards,banner,banner).loginReceipt());
            check(!new DailyPanels((x,y)->y>1000?0xffffff:rewards.getPixel(x,y),receipt,receipt).loginReceipt());
        }
    }
    public static void main(String[] args) throws Exception {
        trailer();
        // The user closed the game after the first lobby tap. A missing window
        // or a different app must never authorize an automatic launch.
        ReturnGate gate=new ReturnGate();
        check(gate.poll(0,MISSING)==WAIT && gate.poll(1500,MISSING)==WAIT);
        check(gate.poll(1700,HELPER)==WAIT && gate.poll(4000,HELPER)==WAIT);
        check(gate.poll(4200,HELPER)==REOPEN);
        gate.sent(4200);
        check(gate.poll(9600,HELPER)==WAIT && gate.poll(10000,MISSING)==WAIT);
        check(gate.poll(10400,GAME_WINDOW)==RESUME);
        gate.resumed();
        check(gate.poll(12500,HELPER)==WAIT && gate.poll(14300,HELPER)==WAIT);
        check(gate.poll(14400,MISSING)==WAIT && gate.poll(16900,HELPER)==WAIT);
        check(gate.poll(19300,HELPER)==REOPEN);
        gate.sent(19300);
        check(gate.poll(19301,OTHER)==STOP);
        gate.resumed();
        check(gate.poll(20000,HELPER)==WAIT && gate.poll(22400,HELPER)==EXHAUSTED);
        gate=new ReturnGate();
        check(gate.poll(0,HELPER)==WAIT && gate.poll(2400,OTHER)==STOP);
        gate=new ReturnGate();
        check(gate.poll(120,MISSING)==WAIT && gate.poll(9500,MISSING)==STOP);
        gate=new ReturnGate();
        gate.sent(110);
        check(gate.poll(15110,HELPER)==TIMEOUT);
        gate=new ReturnGate();
        check(gate.poll(500,HELPER)==WAIT && gate.poll(750,GAME_WINDOW)==RESUME);

        DailyFlow route=new DailyFlow();
        route.submitted(new Step(HOME,ARENA,525,1220,0,"竞技场"));
        check(route.reviewOnExit()==0);
        route.submitted(new Step(TRIALS,ARENA,120,120,0,""));
        check(route.reviewOnExit()==0);
        route.submitted(new Step(ARENA_JOIN,ARENA,120,120,1,""));
        check(route.reviewOnExit()==1<<ARENA);
        route.arena.submit(new Step(RESULT,ARENA,0,0,0,""));
        check(route.reviewOnExit()==0);
        route.submitted(new Step(ARENA_REFILL,ARENA,120,120,1,""));
        check(route.reviewOnExit()==1<<ARENA);
        for (int[] pair:new int[][]{{CLAIM,REWARD},{SKIP,RACE},{SEND,CLUB},{LEGEND_ENTER,LEGEND},{PICK,SHOP}}) {
            route=new DailyFlow();
            route.submitted(new Step(pair[0],pair[1],100,100,1,"test"));
            check(route.reviewOnExit()==1<<pair[1]);
        }
        DailyLogin wait=new DailyLogin();
        DailyFlow flow=new DailyFlow();
        check(flow.beforeFirstJob());
        Step start=DailyNavigation.start(ARENA);
        flow.submitted(start);
        check(flow.beforeFirstJob());
        // Relative times from a cold boot. The original window appears briefly
        // between the contract and cached account activities.
        wait.begin(12,0);
        check(wait.window("com.gs.android.menu.contracts.PreLoginContractsActivity",13));
        check(!wait.mayRead(13));
        check(wait.poll(0,GAME_WINDOW,13,true)==WAIT);
        check(wait.poll(2858,GAME_WINDOW,12,true)==WAIT);
        check(wait.window("com.gs.android.accountloginlib.activity.CacheLoginActivity",14));
        check(wait.poll(3338,GAME_WINDOW,14,true)==WAIT);
        check(wait.window("com.gs.android.menu.WelcomeActivity",15));
        check(wait.poll(4590,GAME_WINDOW,15,true)==WAIT);
        check(wait.poll(7613,GAME_WINDOW,12,true)==WAIT);
        check(wait.poll(8550,GAME_WINDOW,12,true)==WAIT);
        check(wait.poll(8813,GAME_WINDOW,12,true)==RESUME);
        check(!flow.eligible(start,new DailyChecklist(255,4,0,0,0,0),15));
        flow.submitted(new Step(HOME,ARENA,525,1220,0,"竞技场"));
        check(!flow.beforeFirstJob());
        flow=new DailyFlow();
        flow.submitted(new Step(CLAIM,REWARD,360,1081,1,"task"));
        check(!flow.beforeFirstJob());
        flow=new DailyFlow();flow.completed(ARENA);check(!flow.beforeFirstJob());

        wait.begin(1,0);
        check(wait.poll(30,OTHER,1,true)==STOP);
        wait.begin(1,0);
        check(wait.poll(300,MISSING,-1,false)==WAIT && wait.poll(3000,MISSING,-1,false)==STOP);
        wait.begin(1,10);
        check(wait.poll(20,GAME_WINDOW,2,true)==WAIT);
        check(!wait.mayRead(2));
        check(!wait.window("android.app.Dialog",2) && !wait.mayRead(2));
        wait.window("jp.co.cygames.umamusume_activity.UmamusumeActivity",2);
        check(wait.mayRead(2));
        check(wait.poll(900,GAME_WINDOW,2,true)==WAIT);
        check(wait.poll(2400,GAME_WINDOW,2,false)==WAIT);
        check(wait.poll(2600,GAME_WINDOW,2,true)==WAIT);
        check(wait.poll(3900,GAME_WINDOW,2,true)==RESUME);
        wait.begin(2,0);
        wait.window("com.gs.android.menu.WelcomeActivity",2);
        check(!wait.mayRead(2));
        check(wait.poll(90000,GAME_WINDOW,2,true)==TIMEOUT);
        wait.begin(2,0);
        wait.window("com.buma.appiconchanger.UmamusumeActivityAlias3",3);
        check(wait.mayRead(3));
        check(!wait.mayRead(-1));
        // A full-screen secondary application surface survived the login
        // lifecycle until projection ended. Never resume while it still exists.
        wait.begin(12,0);
        check(wait.poll(100,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(1100,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(2200,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(4300,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(4900,GAME_WINDOW,12,true,false)==WAIT);
        check(wait.poll(6250,GAME_WINDOW,12,true,false)==RESUME);
        wait.begin(12,0);
        check(wait.poll(100,GAME_WINDOW,14,false,true)==WAIT);
        check(wait.poll(5000,GAME_WINDOW,14,false,true)==WAIT);
        check(wait.poll(5300,GAME_WINDOW,12,false,false)==WAIT);
        check(wait.poll(9500,GAME_WINDOW,12,false,false)==WAIT);
        check(wait.poll(10100,OTHER,12,false,true)==STOP);
        wait.begin(12,0);
        wait.poll(200,GAME_WINDOW,12,false,true);
        wait.poll(500,GAME_WINDOW,12,false,false);
        check(wait.poll(2300,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(90010,GAME_WINDOW,12,false,true)==OVERLAP_TIMEOUT);
        wait.begin(12,0);
        wait.poll(100,GAME_WINDOW,12,false,true);
        wait.window("com.gs.android.menu.WelcomeActivity",17);
        check(wait.poll(2000,GAME_WINDOW,17,false,true)==WAIT);
        check(wait.poll(3000,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(4800,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(5000,GAME_WINDOW,12,true,false)==WAIT);
        check(wait.poll(6250,GAME_WINDOW,12,false,true)==WAIT);
        check(wait.poll(8100,GAME_WINDOW,12,true,false)==WAIT);
        check(wait.poll(9320,GAME_WINDOW,12,true,false)==RESUME);
        // Earlier cold boot: contracts -> cached login -> welcome -> game.
        // A duplicate must not reroute to a different capture source.
        wait.begin(10,0);
        wait.window("com.gs.android.menu.contracts.PreLoginContractsActivity",11);
        check(wait.poll(3196,GAME_WINDOW,10,true)==WAIT);
        wait.window("com.gs.android.accountloginlib.activity.CacheLoginActivity",12);
        wait.window("com.gs.android.menu.WelcomeActivity",13);
        wait.window("com.buma.appiconchanger.UmamusumeActivityAlias3",10);
        check(wait.poll(8100,GAME_WINDOW,10,false,true)==WAIT);
        check(wait.poll(9986,GAME_WINDOW,10,false,true)==WAIT);
        check(wait.poll(10200,GAME_WINDOW,10,true,false)==WAIT);
        check(wait.poll(11400,GAME_WINDOW,10,true,false)==RESUME);
        wait.begin(10,0);
        check(wait.poll(8100,GAME_WINDOW,10,false,true)==WAIT);
        check(wait.poll(16099,GAME_WINDOW,10,false,true)==WAIT);
        check(wait.poll(16100,GAME_WINDOW,10,false,true)==WAIT);
        check(wait.poll(27000,GAME_WINDOW,10,true,false)==WAIT);
        check(wait.poll(28200,GAME_WINDOW,10,true,false)==RESUME);
        wait.begin(12,0);
        check(wait.poll(90000,GAME_WINDOW,12,false,true)==OVERLAP_TIMEOUT);
        check(!DailyLogin.verifiedTwin(false,true,true,true));
        check(!DailyLogin.verifiedTwin(true,true,false,true));
        check(!DailyLogin.verifiedTwin(true,true,true,false));
        check(!DailyLogin.verifiedTwin(true,false,true,true));
        check(DailyLogin.verifiedTwin(true,true,true,true));
        check(!sameSurface(" "," ",true,true,false,false));
        check(sameSurface("game","game",true,true,false,false));
        check(!sameSurface("game","game",true,true,true,false));
        check(!sameSurface("game","game",true,true,false,true));
        check(!sameSurface("game","game",true,false,false,false));
        check(!sameSurface("game","other",true,true,false,false));
        check(!sameSurface(null,null,true,true,false,false));
        check(!sameSurface("game","game",false,true,false,false));
        String game="AccessibilityWindowInfo[title=game, displayId=0, id=7, taskId=136, type=TYPE_APPLICATION]";
        check(sameTask(game,game.replace("id=7","id=15")));
        check(!sameTask(game,game.replace("136","137")));
        check(sameTask(game,game.replace(", type=",", displayId=0, type=")));
        check(!sameTask(game,game.replace("136","136, taskId=136")));
        check(!sameTask(game,game.replace("136","136x")));
        check(!sameTask(game,game.replace("TYPE_APPLICATION","TYPE_SYSTEM")));
        check(mirrorCandidate(true,true,true,true,false,true,true));
        check(mirrorCandidate(true,true,true,true,true,false,false));
        check(!mirrorCandidate(true,true,true,true,false,false,true));
        check(!mirrorCandidate(true,true,true,true,false,true,false));
        check(!mirrorCandidate(true,true,false,true,true,false,false));
        check(!mirrorCandidate(true,true,true,false,true,false,false));
        check(!mirrorCandidate(true,false,true,true,true,false,false));
        check(!mirrorCandidate(false,true,true,true,false,true,true));
        DailyLogin identities=new DailyLogin();
        identities.begin(33,0);
        identities.window("com.gs.android.accountloginlib.activity.CacheLoginActivity",34);
        identities.window("com.gs.android.menu.WelcomeActivity",35);
        identities.window("com.buma.appiconchanger.UmamusumeActivityAlias3",33);
        check(identities.accountWindow(34) && identities.accountWindow(35) && !identities.accountWindow(33));
        identities.begin(36,1);
        check(!identities.accountWindow(34));
        Refresh fresh=new Refresh();
        check(!fresh.due(0,true) && !fresh.due(1100,true) && fresh.due(1500,true));
        check(!fresh.due(1900,false) && !fresh.due(4000,true) && fresh.due(7000,true));
        check(fresh.due(13000,true) && fresh.due(25000,true) && !fresh.due(56000,true));
        check(!sameTask(game,""));
        check(!sameTask(game.replace("136","-1"),game.replace("136","-1")));
        DailyLogin.Mirror m=new DailyLogin.Mirror();
        check(!m.accept(0,7,15) && !m.accept(2100,7,15));
        check(m.accept(2600,7,15));
        check(!m.accept(2700,7,16) && !m.accept(5000,8,16));
        m.reset();check(!m.accept(8000,8,16));
        flow=new DailyFlow();
        Step gift=DailyPanels.loginGift(ARENA);
        check(flow.eligible(gift,new DailyChecklist(255,4,0,0,0,0),15));
        flow.submitted(gift);
        check(flow.beforeFirstJob() && !flow.eligible(gift,new DailyChecklist(255,4,0,0,0,0),15));
        Step calendar=DailyPanels.loginCalendar(ARENA);
        check(flow.eligible(calendar,new DailyChecklist(255,4,0,0,0,0),15));
        flow.submitted(calendar);
        check(!flow.eligible(calendar,new DailyChecklist(255,4,0,0,0,0),15) && flow.beforeFirstJob());
        long later=System.nanoTime()+5000000000L;
        check(flow.loginReady(1,later) && flow.loginReady(0,later));
        check(!flow.loginReady(4,later) && !flow.loginReady(-1,later));
        Step promo=DailyPanels.loginPreview(ARENA);
        check(flow.loginReady(2,later) && flow.eligible(promo,new DailyChecklist(255,4,0,0,0,0),15));
        check(!flow.eligible(new Step(LOGIN_GIFT,ARENA,360,1080,2,promo.key),new DailyChecklist(255,4,0,0,0,0),15));
        flow.submitted(promo);
        check(flow.beforeFirstJob() && !flow.loginReady(2,later) && flow.exhaustedLoginPage(2));
        check(flow.loginReady(3,later));
        flow.submitted(DailyPanels.loginCards(ARENA));
        check(flow.beforeFirstJob() && !flow.loginReady(3,later) && flow.exhaustedLoginPage(3));
        for(int i=1;i<4;i++) flow.submitted(calendar);
        check(!flow.loginReady(1,later) && flow.loginReady(0,later));
        check(flow.exhaustedLoginPage(1) && !flow.exhaustedLoginPage(0));
        System.out.println("Login window replay and foreign focus guards OK");
    }
}
