package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

public final class DailyRecoveryPolicyTest {
    static void check(boolean b) { if(!b) throw new AssertionError("recovery"); }
    static DailyRecovery dialog(String head,String button) {
        DailyRecovery page=new DailyRecovery();
        page.add(head,360,62);
        page.add(button,360,1180);
        return page;
    }
    private static void draw(DailyChecklist d) throws Exception {
        int[][] points={{96,405,0x84d00a},{553,411,0x7fcd0a},{637,827,0x93d404},
                {115,817,0xfbfafc},{87,851,0xe8e5ed},{612,860,0x89ce04},
                {203,871,0x625d7d},{517,871,0x346a00}};
        String[] words={"轉蛋保留次數通知","能夠以每日免費10連抽轉蛋保留次數，","抽取2次的10連抽免費轉蛋。",
                "使用期限","前往轉蛋","關閉"};
        DailyNavigation.Text t=(x,y,r,b)->words[y==383?0:y==558?1:y==589?2:y==696?3:y==807?4:5];
        FrameHealth.Pixels p=(x,y)->{
            for(int[] pt:points) if(pt[0]==x && pt[1]==y) return pt[2];
            return 0;
        };
        DailyPanels panel=new DailyPanels(p,t,t);
        check(panel.drawReminder() && !panel.passReminder() && !panel.premiumInvitation());
        check(!new DailyPanels(p,(x,y,r,b)->"前往轉蛋",t).drawReminder());
        for(int i=0;i<words.length;i++) {
            String old=words[i];words[i]="購買";check(!panel.drawReminder());words[i]=old;
        }
        for(int[] pt:points) {
            int old=pt[2]; pt[2]=0; check(!panel.drawReminder());pt[2]=old;
        }
        DailyFlow f=new DailyFlow();
        f.submitted(DailyRecovery.failedNotice(ARENA));
        Step close=DailyRecovery.drawReminder(ARENA);
        check(!f.eligible(new Step(CLOSE_NOTICE,ARENA,517,834,6,close.key),d,15));
        check(!f.pair(close,d,15,110,140) && f.pair(DailyRecovery.drawReminder(ARENA),d,15,610,730));
        f.submitted(close);
        check(!f.eligible(close,d,15) && f.eligible(DailyRecovery.passReminder(ARENA),d,15));
        String[] guide={"訓練員引導使用確認","要使用訓練員引導嗎？","不再顯示此視窗","使用","不使用"};
        DailyNavigation.Text g=(x,y,r,b)->guide[y==383?0:y==537?1:y==682?2:y==804?3:4];
        DailyPanels q=new DailyPanels(p,g,g);
        check(q.trainerGuide() && !q.drawReminder());
        for (int i=0;i<guide.length;i++) {
            String old=guide[i];guide[i]="確認";check(!q.trainerGuide());guide[i]=old;
        }
        check(!new DailyPanels(p,(x,y,r,b)->"使用",g).trainerGuide());
    }
    private static void consecutiveNotices(DailyChecklist d) throws Exception {
        draw(d);
        premium(d);
        int[][] points={{96,405,0x84d00a},{553,411,0x7fcd0a},{637,827,0x93d404},
                {115,817,0xfbfafc},{87,851,0xe8e5ed},{612,860,0x89ce04}};
        String[] lines={"訓練通行證","訓練通行證的統計期間就快重置了！","關閉","前往訓練通行證"};
        DailyNavigation.Text text=(x,y,r,b)-> y==386 ? lines[0] : y==465 ? lines[1] :
                y==810 ? lines[2] : y==809 ? lines[3] : "";
        DailyPanels panel=new DailyPanels((x,y)->{
            for(int[] pt:points) if(pt[0]==x && pt[1]==y) return pt[2];
            return 0;
        },text,text);
        check(panel.passReminder() && !panel.failedNotice() && panel.saleNotice()==0);
        for (String bad:new String[]{"取消","確認","購買","前往",""}) {
            for(int i=0;i<4;i++){
                String old=lines[i];lines[i]=bad;check(!panel.passReminder());lines[i]=old;
            }
        }
        for(int[] pt:points) {
            int old=pt[2];pt[2]=0;check(!panel.passReminder());pt[2]=old;
        }
        Step pass=DailyRecovery.passReminder(ARENA);
        check(pass.x==202 && pass.y==834);
        for (Step notice:new Step[]{dialog("公告","關閉").close(ARENA,true), DailyRecovery.failedNotice(ARENA)}) {
            DailyFlow flow=new DailyFlow();
            flow.submitted(DailyNavigation.start(ARENA));
            flow.submitted(notice);
            check(!flow.eligible(DailyRecovery.failedNotice(ARENA),d,15));
            check(!flow.eligible(new Step(CLOSE_NOTICE,ARENA,519,834,2,pass.key),d,15));
            check(!flow.pair(pass,d,15,100,130));
            check(flow.pair(DailyRecovery.passReminder(ARENA),d,15,800,850));
            flow.submitted(pass);
            check(!flow.eligible(pass,d,15) && flow.attempted==0 && flow.beforeFirstJob());
            check(flow.eligible(new Step(HOME,ARENA,525,1220,0,"竞技场"),d,15));
        }
    }
    private static void premium(DailyChecklist d) throws Exception {
        int[][] points={{96,405,0x84d00a},{553,411,0x7fcd0a},{637,827,0x93d404},{115,817,0xfbfafc},
                {87,851,0xe8e5ed},{612,860,0x89ce04},{203,871,0x625d7d},{517,871,0x346a00}};
        String[] words={"可購買高級通行證","高級通行證","現在可以購買高級通行證了！","購買","取消","取消"};
        DailyNavigation.Text caption=(x,y,r,b)->y==384?words[0]:y==633?words[1]:y==728?words[2]:
                y==810?words[3]:y==811?words[4]:"";
        DailyPanels p=new DailyPanels((x,y)->{
            for(int[] pt:points) if(pt[0]==x && pt[1]==y) return pt[2];
            return 0;
        },(x,y,r,b)->y==811?words[5]:"",caption);
        check(p.premiumInvitation() && !p.passReminder() && !p.downloadTimeout() && p.saleNotice()==0);
        for(int[] pt:points) {
            int old=pt[2];pt[2]=0;check(!p.premiumInvitation());pt[2]=old;
        }
        for(int i=0;i<words.length;i++) {
            String old=words[i];
            for(String bad:new String[]{"確認購買","消耗寶石","同意","",i==3?"取消":"購買"}) {
                words[i]=bad;
                check(!p.premiumInvitation());
            }
            words[i]=old;
        }
        DailyFlow flow=new DailyFlow();
        Step decline=DailyRecovery.declinePass(ARENA);
        check(decline.x==202 && decline.y==834);
        for(int x:new int[]{360,518,519})check(!flow.eligible(new Step(CLOSE_NOTICE,ARENA,x,834,3,decline.key),d,15));
        check(!flow.pair(decline,d,15,100,130));
        flow.interrupted();
        check(!flow.pair(DailyRecovery.declinePass(ARENA),d,15,350,390));
        check(flow.pair(DailyRecovery.declinePass(ARENA),d,15,800,850));
        flow.submitted(decline);
        check(!flow.eligible(decline,d,15) && flow.beforeFirstJob());
        check(flow.eligible(DailyRecovery.passReminder(ARENA),d,15));
    }
    private static void failedNotice(DailyChecklist d) throws Exception {
        String[] lines={"公告","關閉","連線發生錯誤。","請在連線環境良好的地方再試一次。"};
        int[][] points={{90,57,0x83cf0a},{612,57,0x84cf0a},{188,283,0xf9f9f9},{361,1080,0xf9f9f9},
                {219,1180,0x625d7d},{500,1180,0x625d7d},{359,1144,0x625d7d},{360,1219,0x625d7d}};
        DailyNavigation.Text labels=(x,y,r,b)->y==36 ? lines[0] : y==1157 ? lines[1] :
                y==556 ? lines[2] : y==592 ? lines[3] : "";
        DailyPanels page=new DailyPanels((x,y)->{
            for (int[] pt:points) if (pt[0]==x && pt[1]==y) return pt[2];
            return 0;
        },labels,labels);
        check(page.failedNotice() && !page.datedNotice());
        for(int[] pt:points) {
            int color=pt[2];pt[2]=0;check(!page.failedNotice());pt[2]=color;
        }
        String[] unsafe={"登入","重試","是否購買","請先同意條款"};
        for(int i=0;i<lines.length;i++){
            String prev=lines[i];lines[i]=unsafe[i];check(!page.failedNotice());lines[i]=prev;
        }
        DailyRecovery generic=dialog(lines[0],lines[1]);
        generic.add(lines[2],360,576);
        check(generic.close(ARENA,true)==null && generic.reason().contains("网络"));
        DailyFlow flow=new DailyFlow();
        flow.submitted(DailyNavigation.start(ARENA));
        Step failure=DailyRecovery.failedNotice(ARENA);
        check(!flow.pair(dialog("公告","關閉").close(ARENA,true),d,15,100,130));
        check(!flow.pair(failure,d,15,800,830));
        check(flow.pair(DailyRecovery.failedNotice(ARENA),d,15,1500,1540));
        check(!flow.eligible(new Step(CLOSE_NOTICE,ARENA,360,1070,1,failure.key),d,15));
        flow.submitted(failure);
        check(!flow.eligible(failure,d,15) && flow.beforeFirstJob() && flow.attempted==0);
        check(flow.eligible(new Step(HOME,ARENA,525,1220,0,"竞技场"),d,15));
        flow=new DailyFlow();
        flow.submitted(new Step(HOME,ARENA,525,1220,0,"竞技场"));
        check(!flow.eligible(failure,d,15));
    }
    public static void main(String[] a) throws Exception {
        DailyChecklist d=new DailyChecklist(255,5,0,0,0,0);
        failedNotice(d);
        consecutiveNotices(d);
        DailyFlow f=new DailyFlow();
        DailyRecovery p=dialog("公告","關閉");
        Step close=p.close(ARENA,true);
        check(close!=null && !f.pair(close,d,15,100,140));
        check(f.pair(p.close(ARENA,true),d,15,830,900));
        check(!f.eligible(new Step(CLOSE_NOTICE,ARENA,603,1081,0,"公告"),d,15));
        f.submitted(close);
        check(!f.eligible(close,d,15) && f.attempted==0 && !f.arena.inProgress());
        check(p.close(ARENA,false)==null);
        check(dialog("公告","確定").close(ARENA,true)==null);
        check(dialog("活動","關閉").close(ARENA,true)==null);
        p.add("購買",480,1140);
        check(p.close(ARENA,true)==null);
        p=dialog("最新消息","关闭");
        p.add("取消",138,1180);
        check(p.close(ARENA,true)==null);
        p=new DailyRecovery();
        p.add("抽卡",644,654);
        p.add("每日競賽",204,993);
        check(p.reason().isEmpty());
        p.add("消耗RP1",478,918);
        check(p.reason().contains("消耗"));
        p=dialog("登入獎勵","TAP");
        check(p.close(ARENA,true)==null && p.reason().contains("登录"));
        p=dialog("限時特賣開放","取消");
        check(p.close(ARENA,true)==null && p.reason().contains("特卖"));
        p=dialog("無法連線","重試");
        check(p.close(ARENA,true)==null && p.reason().contains("网络"));
        f=new DailyFlow();
        f.submitted(DailyNavigation.start(ARENA));
        check(f.eligible(close,d,15));
        f.submitted(new Step(CLAIM,REWARD,300,1050,1,"task"));
        check(!f.eligible(close,d,15));
        check(f.eligible(new Step(HOME,ARENA,525,1220,0,"竞技场"),d,15));
        f=new DailyFlow();
        for (String from:new String[]{DailyNavigation.HUB,DailyNavigation.CHALLENGE_MENU,DailyNavigation.COURSES}) {
            Step back=DailyNavigation.home(CLUB,from);
            check(f.eligible(back,d,15));
        }
        check(!f.eligible(DailyNavigation.home(CLUB,"未知页"),d,15));
        System.out.println("Recovery state and non-transactional notices OK");
    }
}
