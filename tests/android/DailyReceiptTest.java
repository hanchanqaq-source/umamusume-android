package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyReceiptTest {
    private static final String SHOE="短距離運動鞋";
    private static final DailyChecklist jobs=new DailyChecklist(255,5,0,0,0,0);
    private static void check(boolean ok) {if (!ok) throw new AssertionError("daily receipts");}
    private static final class Lobby {
        final int top;
        String name=SHOE,button="確認",clock="剩餘時間 還剩 7 小時",nav="競赛";
        boolean mask,own=true;
        Lobby(int y) {top=y;}
        int pixel(int x,int y) {
            if (mask) return 0;
            int[][] fixed={{101,1090,0xb74836},{115,1099,0xec7628},{126,1096,0x9dd43c},{128,1102,0x82c72d},
                {611,59,0x99dd0e},{621,77,0x6cc30b},{310,1250,0x24a5f8},{506,1255,0x9b9bae},{580,1250,0xefeef1}};
            for(int[] p:fixed) if(x==p[0] && y==p[1]) return p[2];
            if (y>=top && y<top+32 && x>=30 && x<=545) return 0xfc5c65;
            if (y>=top+88 && y<=top+128 && x>=410 && x<530) return 0x81ce09;
            return own && y>=top+32 && y<=top+150 && x<550 ? 0xfff4c7 : 0;
        }
        String text(int x,int y,int r,int b) {
            if (x==605) return "送出";
            if (x==500) return "ALL";
            if (x==600) return "社團選單";
            if (x==496) return nav;
            if (x==26 && y==top+1) return "要求道具";
            if (x==356 && y==top+2) return clock;
            if (x==134 && y==top+41) return name;
            return x==444 && y==top+91 ? button : "";
        }
        DailyPanels panel() {return new DailyPanels(this::pixel,this::text,this::text);}
    }
    static DailyFlow sent() {
        DailyFlow f=new DailyFlow(true,0);
        f.submitted(new Step(ITEM,CLUB,328,242,0,SHOE));
        Step send=new Step(SEND,CLUB,517,832,0,SHOE);
        check(f.eligible(send,jobs,15));
        f.submitted(send);
        f.entryDelivered(send,1000);
        check(!f.eligible(send,jobs,15) && !f.canReturn(RACE));
        return f;
    }
    static DailyPanels list(String a,String b,boolean clear) {
        FrameHealth.Pixels pixels=(x,y)->{
            int[][] p={{152,37,0x615c7d},{474,1255,0x3cc608},{572,24,0xffffff},{271,1255,0xf0eff3},
                {358,1205,0x6598cb},{302,1205,0xa0d342},{407,1224,0x9ec844},{422,1233,0xafe249}};
            for(int[] dot:p) if(clear && dot[0]==x && dot[1]==y) return dot[2];
            return 0;
        };
        return new DailyPanels(pixels,(x,y,r,t)->x==11?"每日競賽":x==45?"返回":x==313?"主":
                x==368?"面":x==597?a:x==613?b:"",(x,y,r,t)->"");
    }
    public static void main(String[] args) throws Exception {
        for(int top:new int[]{430,665,791,792,818}) {
            Lobby l=new Lobby(top);
            DailyPanels p=l.panel();
            Step s=p.clubReceipt(SHOE);
            check(s.type==SENT && s.job==CLUB && s.x==0 && s.y==0);
            check(!new DailyFlow().eligible(s,jobs,15));
            DailyFlow f=sent();
            check(!f.pair(s,jobs,15,2000,2030));
            check(f.pair(p.clubReceipt(SHOE),jobs,15,2500,2550));
            f.completed(CLUB);
            check(!f.eligible(s,jobs,15) && f.canReturn(RACE));
            check(p.clubRaceTab() && !f.eligible(new Step(SEND,CLUB,517,832,0,SHOE),jobs,15));
            DailyFlow restart=new DailyFlow(true,0,SHOE);
            check(restart.eligible(s,jobs,15) && !restart.eligible(new Step(ITEM,CLUB,328,242,0,SHOE),jobs,15));
            check(!new DailyFlow(true,0,"沙地運動鞋").eligible(s,jobs,15));
            check(!restart.eligible(new Step(SENT,CLUB,517,832,0,SHOE),jobs,15));
            check(!restart.eligible(s,new DailyChecklist(1<<RACE,5,0,0,0,0),15));
            l.name="有馬紀念優勝錦旗";
            check(p.clubReceipt(l.name).type==SENT && p.clubReceipt(SHOE).type==UNVERIFIED);
            l.name=SHOE;
            l.button="捐贈";
            check(p.clubReceipt(SHOE).type==UNVERIFIED);
            l.button="確認";l.own=false;
            check(p.clubReceipt(SHOE).type==UNVERIFIED);
            l.own=true;l.clock="已結束";
            check(p.clubReceipt(SHOE).type==UNVERIFIED);
            l.nav="";check(!p.clubRaceTab());
            l.mask=true;check(p.clubReceipt(SHOE)==null && !p.clubRaceTab());
        }
        Lobby hidden=new Lobby(792);
        hidden.own=false;
        DailyPanels p=hidden.panel();
        DailyFlow f=sent();
        check(!f.pair(p.clubReceipt(SHOE),jobs,15,12999,13100));
        check(!f.pair(p.clubReceipt(SHOE),jobs,15,13500,13600));
        f.interrupted();
        check(!f.pair(p.clubReceipt(SHOE),jobs,15,14000,14100));
        check(f.pair(p.clubReceipt(SHOE),jobs,15,14500,14600));
        check(!f.eligible(new Step(UNVERIFIED,CLUB,100,200,0,SHOE),jobs,15));
        check(!new DailyFlow(true,0,SHOE).eligible(p.clubReceipt(SHOE),jobs,15));
        f.completed(CLUB);
        check(jobs.pending(CLUB) && f.canReturn(RACE));
        check(!f.eligible(new Step(ITEM,CLUB,328,242,0,SHOE),jobs,15));
        check(f.race.pt && f.race.target.equals("木星盃"));
        check(f.eligible(new Step(HOME,RACE,525,1220,0,NAMES[RACE]),jobs,15));
        check(DailyNavigation.valid(DailyNavigation.home(REWARD,DailyNavigation.SOCIETY)));
        check(!DailyNavigation.valid(DailyNavigation.home(CLUB,DailyNavigation.SOCIETY)));
        for(int limit:new int[]{0,2}) {
            DailyFlow r=new DailyFlow(true,limit);
            check(list("0/3","0/3",true).raceReceipt(r.race)==null);
            for(int type:new int[]{COURSE,EXTREME,RACE_DETAIL,RUNNER}) r.submitted(r.race.step(type,3));
            if(limit==2) r.submitted(r.race.step(FEWER,3));
            Step bill=r.race.step(SKIP,limit==0?3:2);
            r.submitted(bill);r.entryDelivered(bill,1000);
            String after=limit==0?"0/3":"1/3";
            check(list(after,after,false).raceReceipt(r.race)==null);
            check(list("3/3",after,true).raceReceipt(r.race).type==UNVERIFIED);
            check(list("3/3","3/3",true).raceReceipt(r.race).type==UNVERIFIED);
            Step receipt=list(after,after,true).raceReceipt(r.race);
            check(receipt.type==RACED && r.eligible(receipt,jobs,15));
            check(!r.eligible(bill,jobs,15) && !r.eligible(new Step(SENT,RACE,0,0,0,SHOE),jobs,15));
        }
        int scope=(1<<CLUB)|(1<<ARENA)|(1<<RACE)|(1<<LEGEND)|(1<<REWARD)|(1<<SHOP);
        String report=DailyChecklist.runReport(scope,(1<<CLUB)|(1<<ARENA),1<<RACE,1<<CLUB,1<<LEGEND,true);
        check(report.equals("已核对 · 竞技场\n已跳过 · 传奇\n待核对 · 社团\n未完成 · 支援 Pt\n未开始 · 特卖、领奖"));
        check(DailyChecklist.runReport(1<<RACE,1<<RACE,255,0,0,false).equals("已核对 · 金币赛"));
        check(DailyChecklist.runReport(1<<RACE,0,1<<RACE,1<<RACE,0,true).equals("待核对 · 支援 Pt"));
        check(DailyChecklist.runReport(0,0,0,0,0,true).isEmpty());
        System.out.println("Daily receipts, masked screens, restart, no duplicate and deferred jobs OK");
    }
}
