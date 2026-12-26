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
    private static void exitOnly() throws Exception {
        int[][] popup={{194,54,0x86d10a},{496,66,0x7ccb0a},{117,1198,0xe9e6ee},{202,1181,0xf3f1f6},
                {295,1173,0xf5f4f7},{444,1171,0x94d808},{591,1183,0x6fbd02},{193,1098,0xf9bc01},
                {204,1107,0xffe235},{204,1111,0xac5e0f}};
        String[] words={"確認兌換","確定要使用金幣兌換選擇的道具嗎？","確定要使用金幣","取消","兌換"};
        DailyNavigation.Text prompt=(x,y,r,b)->x==286 ? words[0] : x==146 ? words[1] :
                x==161 ? words[2] : x==142 ? words[3] : x==457 ? words[4] : "";
        DailyPanels question=new DailyPanels((x,y)->sample(popup,x,y),prompt,prompt);
        ok(question.saleCancelPrompt() && !question.saleBackAfterCancel());
        for(int[] p:popup) {
            int saved=p[2];p[2]=0;ok(!question.saleCancelPrompt());p[2]=saved;
        }
        String[] wrong={"兌換完畢","確定要使用寶石兌換選擇的道具嗎？","確定要使用寶石","兌換","取消"};
        for(int i=0;i<words.length;i++) {
            String saved=words[i];words[i]=wrong[i];ok(!question.saleCancelPrompt());words[i]=saved;
        }
        ok(!new DailyPanels((x,y)->sample(popup,x,y),(x,y,r,b)->x==142 ? "確定" :
                prompt.read(x,y,r,b),prompt).saleCancelPrompt());

        int[][] list={{150,28,0x615c7d},{271,1255,0xf0eff3},{358,1205,0x6598cb},{302,1205,0xa0d342},
                {407,1224,0x9ec844},{422,1233,0xafe249},{344,1235,0x916026},{353,1235,0xfffff6},
                {376,1003,0xfebe03},{590,948,0x578305},{680,945,0x588103},
                {245,1070,0x93d708},{471,1082,0x8fd104}};
        String[] labels={"商店","返回","全選","金幣","金幣","目前正在限時特賣中。","",""};
        DailyNavigation.Text shop=(x,y,r,b)->x==12 ? labels[0] : x==44 ? labels[1] : x==591 ? labels[2] :
                x==73 ? labels[3] : x==411 ? labels[4] : x==318 ? labels[5] : x==508 ? labels[6] :
                x==534 ? labels[7] : "";
        DailyPanels page=new DailyPanels((x,y)->sample(list,x,y),shop,shop);
        ok(page.saleBackAfterCancel() && !page.saleCancelPrompt());
        for(int[] p:list) {
            int saved=p[2];p[2]=0;ok(!page.saleBackAfterCancel());p[2]=saved;
        }
        for(int i=0;i<6;i++) {
            String saved=labels[i];labels[i]="寶石";ok(!page.saleBackAfterCancel());labels[i]=saved;
        }
        labels[5]="";labels[6]="本日開放次數";labels[7]="還剩1次";
        ok(page.saleBackAfterCancel());
        list[11][2]=0x5d8605;list[12][2]=0x5b8203;
        ok(!page.saleBackAfterCancel());
        list[9][2]=0x89d208;list[10][2]=0x8bcf04;
        ok(page.saleBackAfterCancel());
        labels[7]="還剩8次";ok(!page.saleBackAfterCancel());
    }
    private static int sample(int[][] palette,int x,int y) {
        for (int[] p:palette) if(p[0]==x && p[1]==y) return p[2];
        return 0;
    }
    public static void main(String[] args)throws Exception {
        exitOnly();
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
