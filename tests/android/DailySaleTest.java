package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailySaleTest {
    private static void ok(boolean b) {if (!b) throw new AssertionError("sale interrupt");}
    private boolean covered;
    private String title="限時特賣開放", cancel="取消", visit="前往限時特賣", body="限時特賣現在開放了2次!",rest="本日開放次數還剩0次";
    private int pixel(int x,int y) {
        int[][] palette={{637,827,0x93d404},{115,817,0xfbfafc},{300,526,0xe7141c},{299,600,0xffb128},
                {350,451,0xfafafa},{96,405,0x84d00a},{553,411,0x7fcd0a}};
        for(int[] p:palette) if (!covered && x==p[0] && y==p[1]) return p[2];
        return 0;
    }
    private String text(int x,int y,int r,int b) {
        return x==245?title:x==157?cancel:x==412?visit:x==139?body:x==230?rest:"";
    }
    public static void main(String[] args)throws Exception {
        DailySaleTest t=new DailySaleTest();
        DailyPanels p=new DailyPanels(t::pixel,t::text,t::text);
        int id=p.saleNotice();
        ok(id==20);
        DailyChecklist d=new DailyChecklist(255,5,0,0,0,0);
        DailyFlow f=new DailyFlow();
        f.completed(RACE);
        Step cancel=f.offer(LEGEND,id);
        ok(cancel.type==OFFER_CANCEL && cancel.job==LEGEND && cancel.x==199);
        ok(f.eligible(cancel,d,15));
        f.routeSale=true;
        Step go=f.offer(LEGEND,id);
        ok(go.type==OFFER_OPEN && go.job==SHOP && go.x==518);
        ok(!f.eligible(cancel,d,15) && !f.eligible(go,new DailyChecklist(1<<LEGEND,1,0,0,0,0),15));
        ok(!f.eligible(new Step(OFFER_OPEN,SHOP,199,833,id,go.key),d,15));
        ok(!f.pair(go,d,15,100,120) && !f.pair(f.offer(LEGEND,12),d,15,500,600));
        ok(!f.pair(f.offer(LEGEND,id),d,15,850,940) && f.pair(f.offer(LEGEND,id),d,15,1100,1210));
        f.submitted(go);
        ok(f.shopStep==SHOP_OPEN && !f.saleVerified && !f.eligible(go,d,15));
        ok(!f.eligible(DailyPanels.storeStep(SHOP_CLOSE),d,15));
        ok(f.eligible(DailyPanels.storeStep(SHOP_SOLD_OUT),d,15));
        f.saleVerified=true;
        ok(!f.eligible(DailyPanels.storeStep(SHOP_SOLD_OUT),d,15));
        ok(f.eligible(DailyPanels.storeStep(SHOP_CLOSE),d,15));
        f.submitted(DailyPanels.storeStep(SHOP_CLOSE));
        ok(f.eligible(DailyPanels.storeStep(SHOP_RETURN),d,15));
        f.submitted(DailyPanels.storeStep(SHOP_RETURN));f.completed(SHOP);
        ok(f.canReturn(LEGEND));
        ok(f.offer(LEGEND,20)==null && f.offer(LEGEND,10)!=null && f.offer(LEGEND,10).type==OFFER_CANCEL);
        f=new DailyFlow();
        f.saleReserved=true;
        ok((f.reviewOnExit() & 1<<SHOP)!=0);
        ok(!f.reviewExchange());
        f.routeSale=true;
        ok(!f.reviewExchange() && !f.leavingSale());
        f.exchangeDispatched();
        ok(f.reviewExchange() && !f.reviewExchange() && !f.saleVerified);
        ok(!f.eligible(new Step(SOLD,SHOP,0,0,0,"coins"),d,15));
        ok(!f.eligible(new Step(PICK,SHOP,611,602,1,"test"),d,15));
        ok(!f.eligible(new Step(CLAIM,REWARD,370,1068,1,"claim_daily"),d,15));
        for (int type:new int[]{SHOP_LIST,SHOP_SCROLL,SHOP_OPEN,SHOP_SOLD_OUT,NO_SALE,SHOP_RETURN})
            ok(!f.eligible(DailyPanels.storeStep(type),d,15));
        ok(!f.pair(DailyPanels.storeStep(SHOP_CLOSE),d,15,1200,1230));
        ok(f.pair(DailyPanels.storeStep(SHOP_CLOSE),d,15,1510,1540));
        f.submitted(DailyPanels.storeStep(SHOP_CLOSE));
        ok(!f.eligible(DailyPanels.storeStep(SHOP_CLOSE),d,15));
        ok(f.eligible(DailyPanels.storeStep(SHOP_RETURN),d,15));
        f.submitted(DailyPanels.storeStep(SHOP_RETURN));f.completed(SHOP);
        ok(f.canReturn(REWARD) && (f.reviewOnExit() & 1<<SHOP)!=0);
        ok(f.eligible(new Step(CLAIM,REWARD,370,1068,1,"claim_daily"),d,15));
        f=new DailyFlow();f.saleReserved=true;
        f.saleVerified=true;
        ok((f.reviewOnExit() & 1<<SHOP)==0);
        f=new DailyFlow();
        f.submitted(cancel);
        ok(!f.eligible(cancel,d,15) && f.canReturn(LEGEND));
        f=new DailyFlow();f.routeSale=true;
        f.submitted(new Step(CLAIM,REWARD,370,1068,1,"claim_daily"));
        ok(!f.eligible(go,d,15));
        f=new DailyFlow();f.routeSale=true;
        f.submitted(new Step(SKIP,RACE,514,826,1,"木星盃"));
        ok(!f.eligible(go,d,15));
        t.covered=true;ok(p.saleNotice()==0);
        t.covered=false;t.title="確認";ok(p.saleNotice()==0);
        t.title="限時特賣開放";t.cancel="購買";ok(p.saleNotice()==0);
        t.cancel="取消";t.visit="確認兌換";ok(p.saleNotice()==0);
        t.visit="前往限時特賣";t.rest="本日開放次數還剩2次";ok(p.saleNotice()==0);
        t.body="限時特賣現在開放了1次!";ok(p.saleNotice()==12);
        t.rest="";ok(p.saleNotice()==0);
        System.out.println("Sale notification across jobs, double reads, policy and receipt checks OK");
    }
}
