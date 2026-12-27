package io.github.umafarm.local;
import static io.github.umafarm.local.DailyFlow.*;
import static io.github.umafarm.local.DailyChecklist.*;

public final class DailyRunnerTest {
    static void ok(boolean value) {if (!value) throw new AssertionError("race runner or receipt");}
    static final DailyChecklist plan=new DailyChecklist(255,4,0,0,0,0);
    private static void checkWrappedGift() throws Exception {
        FrameHealth.Pixels pixels=(x,y)->x==194 && y==54 ? 0x86d10a : x==496 && y==66 ? 0x7ccb0a :
                x==238 && y==1185 ? 0xf0eff4 : x==471 && y==1173 ? 0xfdfdfe : 0;
        DailyNavigation.Text label=(x,y,r,b)->y==40 ? "領取完畢" : y==1090 ? "已領取選擇的禮物" :
                y==1156 ? "關閉" : y==202 || y==195 ? "領取數" : "";
        DailyPanels p=new DailyPanels(pixels,label,label);
        Step close=p.rewardReceipt(4);
        ok(close!=null && close.type==REWARD_CLOSE && close.y==1182 && close.value==4);
        ok(p.rewardReceipt(2)==null && p.rewardReceipt(1)==null);
        for(int top:new int[]{40,1090,1156,202,195})
            ok(new DailyPanels(pixels,label,(x,y,r,b)->y==top ? "確認" : label.read(x,y,r,b)).rewardReceipt(4)==null);
        DailyFlow f=new DailyFlow();
        f.pendingClaim=f.claimed=4;
        ok(!f.eligible(p.rewardReceipt(0),plan,15));
        ok(!f.pair(close,plan,15,1100,1200) && f.pair(p.rewardReceipt(4),plan,15,1600,1800));
        f.submitted(close);
        ok(!f.eligible(p.rewardReceipt(4),plan,15) && f.pendingClaim==4);
    }
    private static void mailBatches() {
        Step next=DailyPanels.rewardNav(MAIL_MORE,4);
        Step close=DailyPanels.receiptStep(4,0);
        Step old=new Step(CLAIM,REWARD,516,1182,4,RewardPolicy.MODES[2]);
        DailyFlow f=new DailyFlow();
        ok(!f.eligible(next,plan,15));
        f.submitted(old);
        for(int i=0;i<5;i++) {
            ok(!f.eligible(next,plan,15) && !f.eligible(old,plan,15));
            ok(f.eligible(close,plan,15));
            f.submitted(close);
            ok(!f.eligible(close,plan,15) && !f.eligible(next,plan,11));
            ok(!f.eligible(new Step(MAIL_MORE,REWARD,205,1182,4,next.key),plan,15));
            ok(!f.eligible(new Step(MAIL_MORE,REWARD,516,1182,1,next.key),plan,15));
            ok(!f.pair(next,plan,15,3000*i+100,3000*i+250));
            ok(f.pair(DailyPanels.rewardNav(MAIL_MORE,4),plan,15,3000*i+750,3000*i+800));
            f.submitted(next);
            ok(!f.mailReceipt && f.pendingClaim==4 && !f.eligible(next,plan,15));
        }
        f.submitted(close);
        Step end=DailyPanels.rewardNav(MAIL_EMPTY,4);
        ok(f.eligible(end,plan,15));
        f.submitted(end);
        ok(!f.eligible(next,plan,15) && !f.eligible(end,plan,15));
    }
    private static void checkShortReceipt() throws Exception {
        int[][] points={{194,380,0xb4f022},{194,402,0x86d10a},{496,414,0x7ccb0a},
            {238,837,0xf0eff4},{471,825,0xfdfdfe},{220,822,0x89859d},{501,857,0xd3d2da}};
        FrameHealth.Pixels pixels=(x,y)->{
            for(int[] point:points) if(x==point[0] && y==point[1]) return point[2];
            return 0;
        };
        DailyNavigation.Text text=(x,y,r,b)-> y==388 ? "領取完畢" : y==695 ? "已領取以上報酬" :
                y==569 ? "領取數" : y==808 ? "關閉" : "";
        DailyPanels panel=new DailyPanels(pixels,text,text);
        Step s=panel.rewardReceipt(2);
        ok(s!=null && s.y==834 && s.x==360 && s.type==REWARD_CLOSE && s.value==2);
        ok(panel.rewardReceipt(4)==null);
        for(int[] point:points)
            ok(new DailyPanels((x,y)->x==point[0] && y==point[1] ? 0 : pixels.getPixel(x,y),text,text).rewardReceipt(2)==null);
        for(int top:new int[]{388,695,569,808})
            ok(new DailyPanels(pixels,text,(x,y,r,b)->y==top ? "確認" : text.read(x,y,r,b)).rewardReceipt(2)==null);
        DailyFlow restart=new DailyFlow();
        restart.pendingClaim=restart.claimed=2;
        ok(!restart.eligible(panel.rewardReceipt(0),plan,15));
        ok(!restart.eligible(new Step(REWARD_CLOSE,REWARD,360,1182,2,s.key),plan,15));
        ok(!restart.pair(s,plan,15,100,110));
        ok(!restart.pair(DailyPanels.rewardNav(REWARD_CLOSE,2),plan,15,600,630));
        ok(!restart.pair(s,plan,15,900,930));
        ok(restart.pair(panel.rewardReceipt(2),plan,15,1200,1280));
        restart.submitted(s);
        ok(restart.pendingClaim==0 && !restart.eligible(s,plan,15));
    }
    static final class Card {
        boolean masked;
        String title="參賽結果",close="關閉",total="合計報酬";
        int pixel(int x,int y) {
            int[][] p={{194,54,0x86d10a},{496,66,0x7ccb0a},{238,1185,0xf0eff4},{471,1173,0xfdfdfe},
                    {136,538,0xff911c},{633,542,0xff911c},{630,583,0xf3b82b},{366,512,0xf2f2f2}};
            for(int[] d:p) if (!masked && d[0]==x && d[1]==y) return d[2];
            return 0;
        }
        String label(int x,int y,int r,int b){return x==280?title:x==298?close:x==310?total:"";}
        Step check() throws Exception {return new DailyPanels(this::pixel,this::label,this::label).resultDialog();}
    }
    static DailyRace race() {
        DailyRace race=new DailyRace(true,0);
        for(int type:new int[]{COURSE,EXTREME,RACE_DETAIL}) race.submit(race.step(type,6));
        return race;
    }
    private static void legendAptitude() {
        DailyLegend l=new DailyLegend("測試","草地2500m","測試賽",true);
        int[] scores={32000,31000,30000,29000,28000},rows={799};
        Step top=l.asLegend(DailyRunner.choose(l.race,scores,rows,1,"A","A"));
        ok(l.accepts(top) && top.type==PICK_RUNNER && top.value==32000 && top.x==87);
        l.submit(top);
        ok(DailyRunner.choose(l.race,scores,rows,1,"A","A")==null);
        Step next=l.asLegend(DailyRunner.choose(l.race,scores,rows,0,"A","B"));
        ok(l.accepts(next) && next.type==PICK_RUNNER && next.value==31000 && next.x==223);
        l.submit(next);
        ok(DailyRunner.choose(l.race,scores,rows,0,"A","B")==null);
        Step confirm=l.asLegend(DailyRunner.choose(l.race,scores,rows,1,"A","A"));
        ok(l.accepts(confirm) && confirm.type==RUNNER && !l.accepts(l.step(LEGEND_TICKET)));
        l.submit(confirm);
        ok(l.accepts(l.step(LEGEND_LINEUP)) && !l.accepts(l.step(LEGEND_TICKET)));
    }
    public static void main(String[] args) throws Exception {
        checkWrappedGift();
        mailBatches();
        checkShortReceipt();
        legendAptitude();
        DailyRace ordering=race();
        Step open=ordering.order("登錄日期","降序");
        ok(open.type==SORT_OPEN && ordering.accepts(open));
        ok(!ordering.accepts(ordering.step(SORT_OK,6)));
        ok(!ordering.accepts(new Step(SORT_OPEN,RACE,470,994,6,ordering.target)));
        ordering.submit(open);
        ok(!ordering.accepts(open) && !ordering.accepts(ordering.step(RUNNER,6)));
        Step first=ordering.step(SORT_SCORE,6);
        ok(ordering.accepts(first));ordering.submit(first);
        ok(!ordering.accepts(first));
        Step apply=ordering.step(SORT_OK,6);
        ok(ordering.accepts(apply));ordering.submit(apply);
        ok(!ordering.accepts(apply) && !ordering.accepts(open));
        Step reverse=ordering.order("評價","升序");
        ok(reverse.type==SORT_DESC && ordering.accepts(reverse));
        ordering.submit(reverse);
        ok(!ordering.accepts(reverse) && ordering.order("評價","升序")==null);
        ok(ordering.order("技能數","降序")==null && ordering.order("","降序")==null);
        ok(DailyPanels.finished(LEGEND,"0/1","0/1","本日分結束!"));
        ok(!DailyPanels.finished(LEGEND,"0/1","1/1","本日分結束!"));
        ok(!DailyPanels.finished(LEGEND,"0/1","0/1","參賽中"));
        ok(!DailyPanels.finished(LEGEND,"0/6","0/6","本日分結束!"));
        ok(DailyPanels.finished(RACE,"0/6","0/6","本日分結束!"));
        ok(!DailyPanels.finished(RACE,"0/6","0/1","本日分結束!"));
        DailyFlow rewards=new DailyFlow();
        Step tab=DailyPanels.rewardNav(TASK_TAB,2);
        ok(!rewards.eligible(tab,plan,1) && rewards.eligible(tab,plan,3));
        rewards.submitted(tab);
        ok(!rewards.eligible(tab,plan,3));
        Step receipt=DailyPanels.rewardNav(REWARD_CLOSE,2);
        ok(!rewards.eligible(receipt,plan,15));
        rewards.submitted(new Step(CLAIM,REWARD,360,1081,2,"claim_limited"));
        ok(rewards.eligible(receipt,plan,15));
        ok(!rewards.eligible(DailyPanels.rewardNav(REWARD_CLOSE,1),plan,15));
        ok(!rewards.eligible(new Step(REWARD_CLOSE,REWARD,519,1181,2,receipt.key),plan,15));
        rewards.submitted(receipt);
        ok(!rewards.eligible(receipt,plan,15));
        Step toHome=DailyPanels.rewardNav(MAIL_HOME,4);
        ok(!rewards.eligible(toHome,plan,7));
        rewards.emptyPages|=3;
        ok(rewards.eligible(toHome,plan,7));
        rewards.submitted(toHome);
        ok(!rewards.eligible(toHome,plan,7));
        Step mail=DailyPanels.rewardNav(MAIL_OPEN,4);
        ok(rewards.eligible(mail,plan,7) && !rewards.eligible(mail,plan,3));
        rewards.submitted(mail);
        ok(!rewards.eligible(mail,plan,7));
        Step emptyMail=DailyPanels.rewardNav(MAIL_EMPTY,4);
        ok(emptyMail.x==203 && emptyMail.y==1182 && rewards.eligible(emptyMail,plan,7));
        ok(!rewards.eligible(emptyMail,plan,3));
        rewards.submitted(emptyMail);
        ok(!rewards.eligible(emptyMail,plan,7));
        DailyFlow gifts=new DailyFlow();
        gifts.submitted(new Step(CLAIM,REWARD,511,1181,4,"claim_mail"));
        Step message=DailyPanels.rewardNav(REWARD_CLOSE,4);
        ok(gifts.eligible(message,plan,4));
        gifts.submitted(message);
        ok(!gifts.eligible(message,plan,4) && gifts.pendingClaim==4);
        ok((gifts.reviewOnExit() & 1<<REWARD)!=0 && gifts.eligible(emptyMail,plan,4));
        ok(!gifts.eligible(tab,plan,7));
        DailyFlow shop=new DailyFlow();
        Step entry=DailyPanels.storeStep(SHOP_LIST);
        ok(!shop.eligible(entry,plan,15));
        shop.routeSale=true;
        ok(!shop.eligible(DailyPanels.storeStep(SHOP_OPEN),plan,15));
        ok(shop.eligible(entry,plan,15));shop.submitted(entry);
        ok(!shop.eligible(entry,plan,15));
        ok(!shop.eligible(DailyPanels.storeStep(NO_SALE),plan,15));
        Step down=DailyPanels.storeStep(SHOP_SCROLL);
        ok(shop.eligible(down,plan,15));shop.submitted(down);
        ok(!shop.eligible(down,plan,15));
        Step sale=DailyPanels.storeStep(SHOP_OPEN);
        ok(!shop.eligible(new Step(SHOP_OPEN,SHOP,532,953,0,sale.key),plan,15));
        ok(shop.eligible(sale,plan,15));shop.submitted(sale);ok(!shop.eligible(sale,plan,15));
        ok(!shop.eligible(DailyPanels.storeStep(SHOP_CLOSE),plan,15));
        shop.saleVerified=true;
        ok(shop.eligible(DailyPanels.storeStep(SHOP_CLOSE),plan,15));
        Card card=new Card();
        Step close=card.check();
        ok(close.type==RACE_CLOSE && close.x==360 && close.y==1180 && close.job==RACE);
        ok(!new DailyFlow().eligible(close,plan,15));
        DailyFlow f=new DailyFlow(true,0,"",true);
        ok(!f.pair(close,plan,15,1,10));
        ok(f.pair(card.check(),plan,15,500,530));
        ok(!f.eligible(new Step(RACE_CLOSE,RACE,0,0,0,close.key),plan,15));
        ok(!f.eligible(close,new DailyChecklist(1<<CLUB,5,0,0,0,0),15));
        f.submitted(close);ok(!f.eligible(card.check(),plan,15));
        f.completed(RACE);ok(f.canReturn(LEGEND));
        DailyFlow billed=new DailyFlow(true,0);
        for(int type:new int[]{COURSE,EXTREME,RACE_DETAIL,RUNNER,SKIP}) billed.submitted(billed.race.step(type,6));
        ok(billed.eligible(close,plan,15));
        card.close="決定";ok(card.check()==null);
        card.close="關閉";card.total="";ok(card.check()==null);
        card.total="合計報酬";card.title="競賽詳情";ok(card.check()==null);
        card.title="參賽結果";card.masked=true;ok(card.check()==null);
        ok(DailyRunner.score("31,410")==31410 && DailyRunner.score("9,008")==9008);
        for(String bad:new String[]{"","30,92","300,000","3,0000","1:23","-1","15OOO","0","0000","5.5"}) ok(DailyRunner.score(bad)<0);
        DailyRace r=race();
        int[] scores={12000,18400,29100,29050,30012,30111,31410,31130,30602,30205};
        int[] rows={799,955};
        Step pick=DailyRunner.choose(r,scores,rows,0,"A","A");
        ok(pick.type==PICK_RUNNER && pick.x==223 && pick.y==885 && pick.value==31410 && r.accepts(pick));
        r.submit(pick);
        ok(!r.accepts(pick));
        ok(DailyRunner.choose(r,scores,rows,0,"A","A")==null);
        ok(DailyRunner.choose(r,scores,rows,6,"","A")==null);
        Step use=DailyRunner.choose(r,scores,rows,6,"S","A");
        ok(use.type==RUNNER && use.value==6 && r.accepts(use));
        Step next=DailyRunner.choose(r,scores,rows,6,"A","C");
        ok(next.type==PICK_RUNNER && next.value==31130 && next.x==359);
        ok(!r.accepts(new Step(PICK_RUNNER,RACE,360,1081,31130,r.target)));
        int[] tie={31000,20000,31000,11000,12000};
        ok(DailyRunner.choose(race(),tie,new int[]{799},2,"A","S").type==RUNNER);
        ok(DailyRunner.choose(race(),tie,new int[]{799},-1,"A","S").type==PICK_RUNNER);
        ok(DailyRunner.choose(race(),new int[]{-1,-1,-1,-1,-1},new int[]{799},-1,"A","S")==null);
        System.out.println("Daily runner scoring, aptitude, stale selection and receipt recovery OK");
    }
}
