package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Follow the sale interrupt from a completed race through the next independent job. */
public final class DailyCheckoutTest {
    private static final DailyChecklist ALL=new DailyChecklist(255,5,0,0,0,0);
    private static final DailyChecklist OFF=new DailyChecklist(255 & ~(1<<SHOP),5,0,0,0,0);
    private static void check(boolean ok) {if(!ok)throw new AssertionError("checkout exit");}
    private static DailyFlow offered() {
        DailyFlow flow=new DailyFlow();
        flow.routeSale=true;
        flow.completed(ARENA);
        flow.completed(CLUB);
        flow.completed(RACE);
        Step offer=flow.offer(LEGEND,12);
        check(offer.type==OFFER_OPEN && flow.eligible(offer,ALL,15));
        flow.submitted(offer);
        return flow;
    }
    private static void otherJobs(DailyFlow flow) {
        check(!flow.eligible(cancelOrder(),ALL,15));
        check(!flow.eligible(DailyPanels.storeStep(SHOP_RETURN),ALL,15));
        check(!flow.eligible(new Step(SOLD,SHOP,0,0,0,"coins"),ALL,15));
        check(flow.eligible(DailyPanels.cancelUnread(LEGEND),ALL,15));
        check(flow.eligible(DailyLegend.cancelPreview(),ALL,15));
        flow.submitted(DailyLegend.cancelPreview());
        flow.completed(LEGEND);
        check(flow.eligible(new Step(CLAIM,REWARD,360,1080,1,"claim_daily"),ALL,15));
        check(!flow.eligible(DailyNavigation.home(RACE,DailyNavigation.DAILY),ALL,15));
    }
    public static void main(String[] args) {
        DailyFlow f=new DailyFlow();
        f.routeSale=true;
        // No provenance after restart. An already open prompt is read-only.
        check(!f.deferUnsentOrder() && !f.eligible(cancelOrder(),ALL,15));
        check(!f.pair(oldOrder(),ALL,15,100,120) && f.pair(oldOrder(),ALL,15,700,790));
        check(oldOrder().x==0 && oldOrder().y==0);
        check(!f.eligible(new Step(SHOP_EXISTING,SHOP,518,1181,0,oldOrder().key),ALL,15));
        check(!f.eligible(oldOrder(),OFF,15));
        // An outstanding ledger entry disables buying but does not hide the read-only warning.
        f.routeSale=false;
        f.pendingClaim=1;
        check(f.eligible(oldOrder(),ALL,15) && !f.eligible(cancelOrder(),ALL,15));
        f=offered();
        check(!f.deferUnsentOrder() && !f.eligible(cancelOrder(),ALL,15));
        f.saleDecisionDelivered();
        check(f.reviewOnExit()==1<<SHOP);
        check(!f.eligible(DailyPanels.storeStep(SHOP_SOLD_OUT),ALL,15));
        check(!f.eligible(new Step(CLAIM,REWARD,360,1080,1,"claim_daily"),ALL,15));
        check(f.deferUnsentOrder() && !f.deferUnsentOrder());
        check(!f.eligible(cancelOrder(),OFF,15));
        check(!f.eligible(new Step(SHOP_CANCEL,SHOP,518,1181,0,cancelOrder().key),ALL,15));
        check(!f.eligible(new Step(SOLD,SHOP,0,0,0,"coins"),ALL,15));
        check(!f.eligible(DailyLegend.cancelPreview(),ALL,15));
        for(int type:new int[]{SHOP_OPEN,SHOP_CLOSE,SHOP_RETURN,SHOP_SOLD_OUT,NO_SALE})
            check(!f.eligible(DailyPanels.storeStep(type),ALL,15));
        check(!f.pair(cancelOrder(),ALL,15,1000,1010));
        f.interrupted();
        check(!f.pair(cancelOrder(),ALL,15,1500,1550));
        check(f.pair(cancelOrder(),ALL,15,2010,2120));
        f.submitted(cancelOrder());
        check(!f.eligible(cancelOrder(),ALL,15) && !f.eligible(oldOrder(),ALL,15));
        check(!f.pair(DailyPanels.storeStep(SHOP_RETURN),ALL,15,3000,3100));
        check(f.pair(DailyPanels.storeStep(SHOP_RETURN),ALL,15,3500,3640));
        f.submitted(DailyPanels.storeStep(SHOP_RETURN));
        check(!f.eligible(DailyPanels.storeStep(SHOP_RETURN),ALL,15));
        f.completed(SHOP);
        check(!f.cancellingOrder() && !f.saleVerified && f.reviewOnExit()==1<<SHOP);
        otherJobs(f);
        for(boolean verified:new boolean[]{true,false}) {
            f=offered();
            f.saleDecisionDelivered();
            f.saleReserved=true;
            check(!f.deferUnsentOrder() && !f.reviewExchange());
            f.exchangeDispatched();
            if (verified) f.saleVerified=true;
            else check(f.reviewExchange());
            check(!f.deferUnsentOrder() && !f.eligible(cancelOrder(),ALL,15));
            check(!f.eligible(DailyPanels.storeStep(SHOP_RETURN),ALL,15));
            check(f.eligible(DailyPanels.storeStep(SHOP_CLOSE),ALL,15));
            f.submitted(DailyPanels.storeStep(SHOP_CLOSE));
            check(f.eligible(DailyPanels.storeStep(SHOP_RETURN),ALL,15));
            f.submitted(DailyPanels.storeStep(SHOP_RETURN));
            f.completed(SHOP);
            check(f.reviewOnExit()==(verified?0:1<<SHOP));
            otherJobs(f);
        }
        f=offered();
        f.submitted(DailyPanels.storeStep(SHOP_SOLD_OUT));
        f.completed(SHOP);
        otherJobs(f);
        System.out.println("Shop exits, unsubmitted order, restart and next jobs OK");
    }
}
