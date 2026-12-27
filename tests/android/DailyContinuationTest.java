package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/**
 * A single DailyFlow across six synthetic jobs. The fixture supplies the
 * observations normally made by DailyRoutine, including empty pages.
 * No OCR, device actions, SharedPreferences or actual game receipts.
 */
public final class DailyContinuationTest {
    private static final int JOBS=1<<ARENA | 1<<CLUB | 1<<RACE | 1<<LEGEND | 1<<SHOP | 1<<REWARD;
    private final DailyChecklist d=new DailyChecklist(JOBS,1,0,0,0,0,false,false,0,0);
    private final DailyFlow flow=new DailyFlow(true,0);
    private long now;
    private int review,skipped,finished;
    private static void check(boolean pass,String stage) {
        if (!pass) throw new AssertionError(stage);
    }
    private static Step again(Step s) {return new Step(s.type,s.job,s.x,s.y,s.value,s.key);}
    private void pair(Step s) {
        check(s!=null && flow.eligible(s,d,15),"unexpected step "+(s==null?"null":s.key));
        now+=700;
        check(!flow.pair(s,d,15,now,now+50),"accepted first read");
        flow.interrupted();
        now+=710;
        check(!flow.pair(again(s),d,15,now,now+50),"reused frame across transition");
        now+=350;
        check(flow.pair(again(s),d,15,now,now+50),"pair failed "+s.key);
        if (s.x!=0) {
            flow.submitted(s);
            flow.entryDelivered(s,now+90);
        }
    }
    private void reject(Step s) {check(!flow.eligible(s,d,15),"should reject "+s.key);}
    private void done(int job) {
        flow.completed(job);
        finished|=1<<job;
        reject(new Step(HOME,job,360,1216,0,"home"));
    }
    private void enter(int job) {pair(new Step(HOME,job,515,1222,0,NAMES[job]));}
    private void arena(int rp) {
        flow.arena.configure(1,true);
        enter(ARENA);
        pair(new Step(TRIALS,ARENA,360,301,0,"trials"));
        for (int n=rp;n>0;n--) {
            pair(new Step(MATCH,ARENA,360,1111,n,"match"));
            pair(flow.arena.opponent(n));
            pair(new Step(LINEUP,ARENA,520,1123,n,"lineup"));
            Step join=new Step(ARENA_JOIN,ARENA,518,1123,n,"entry:0");
            pair(join);
            reject(join);
            check(flow.reviewOnExit()==1<<ARENA,"missing arena bill");
            pair(new Step(SHORT,ARENA,120,1060,0,"short"));
            pair(new Step(ALL_RESULTS,ARENA,360,1120,0,"results"));
            pair(new Step(SCOREBOARD,ARENA,360,1112,0,"五场总表"));
            if (n%2==0) pair(DailyPanels.closeStory());
            pair(new Step(RETURN_TEAM,ARENA,520,1205,0,"返回竞技场"));
            Step lobby=new Step(RESULT,ARENA,0,0,n-1,"队伍竞技场");
            pair(lobby);
            check(flow.arena.completedHere(lobby),"arena lobby");
            flow.arena.submit(lobby);
        }
        Step empty=new Step(EMPTY_RP,ARENA,0,0,0,"RP");
        pair(empty);
        flow.arena.submit(empty);
        reject(ArenaRound.openRp());
        reject(ArenaRound.restoreOne(99));
        if (rp==0) skipped|=1<<ARENA;
        done(ARENA);
    }
    private void club(boolean missing) {
        pair(DailyNavigation.home(CLUB,DailyNavigation.TEAM));
        enter(CLUB);
        String shoe="短距離運動鞋";
        pair(new Step(ITEM,CLUB,328,242,0,shoe));
        Step send=new Step(SEND,CLUB,517,832,0,shoe);
        pair(send);
        reject(send);
        check(flow.reviewOnExit()==1<<CLUB,"club awaiting receipt");
        if (missing) {
            Step absent=new Step(UNVERIFIED,CLUB,0,0,0,shoe);
            check(!flow.pair(absent,d,15,now+400,now+450),"premature deferral");
            now+=12500;
            pair(absent);
            review|=1<<CLUB;
        } else pair(new Step(SENT,CLUB,0,0,0,shoe));
        done(CLUB);
        reject(send);
    }
    private void challenge(int job) {
        pair(new Step(CHALLENGE,job,198,1074,0,"challenge"));
        pair(new Step(CHALLENGE_RACE,job,job==RACE?211:509,970,0,"course"));
    }
    private void race(int held) {
        enter(RACE);
        challenge(RACE);
        reject(new DailyRace(false,0).step(COURSE,held));
        for (int action:new int[]{COURSE,EXTREME,RACE_DETAIL,RUNNER}) pair(flow.race.step(action,held));
        Step consume=flow.race.amount(held+"/"+held,held+"/6","0/6","消耗"+held);
        pair(consume);
        reject(consume);
        check(flow.reviewOnExit()==1<<RACE,"tickets awaiting receipt");
        pair(DailyPanels.closeResult());
        reject(new Step(RACED,RACE,0,0,1,"木星盃"));
        pair(new Step(RACED,RACE,0,0,0,"木星盃"));
        done(RACE);
        reject(consume);
    }
    private void preview() {
        pair(DailyNavigation.home(LEGEND,DailyNavigation.DAILY));
        enter(LEGEND);
        challenge(LEGEND);
        pair(new Step(LEGEND_OPEN,LEGEND,145,688,0,"sample"));
        pair(new Step(LEGEND_SAMPLE,LEGEND,204,1180,0,"sample"));
        review|=1<<LEGEND;
        done(LEGEND);
        reject(new Step(LEGEND_ENTER,LEGEND,519,1182,1,"sample"));
    }
    private void remain() {
        pair(DailyNavigation.home(SHOP,DailyNavigation.LEGEND_CARD));
        pair(DailyPanels.storeStep(NO_SALE));
        skipped|=1<<SHOP;
        done(SHOP);
        enter(REWARD);
        for (int bit:new int[]{1,2}) {
            pair(DailyPanels.rewardNav(TASK_TAB,bit));
            Step claim=new Step(CLAIM,REWARD,360,1130,bit,"claim");
            pair(claim);
            reject(claim);
            check(flow.reviewOnExit()==1<<REWARD,"reward awaiting receipt");
            pair(DailyPanels.receiptStep(bit,bit==1?0:286));
            flow.emptyPages|=bit;
            reject(claim);
        }
        pair(DailyPanels.rewardNav(NO_EVENT_TAB,8));
        flow.emptyPages|=8;
        pair(DailyPanels.rewardNav(MAIL_HOME,4));
        pair(DailyPanels.rewardNav(MAIL_OPEN,4));
        pair(DailyPanels.rewardNav(MAIL_EMPTY,4));
        flow.emptyPages|=4;
        done(REWARD);
    }
    private void run(int rp,int tickets,boolean missing) {
        flow.routeSale=true;
        pair(DailyNavigation.start(ARENA));
        reject(DailyNavigation.start(ARENA));
        pair(DailyPanels.loginPreview(ARENA));
        reject(DailyPanels.loginPreview(ARENA));
        pair(DailyPanels.loginCards(ARENA));
        reject(DailyPanels.loginCards(ARENA));
        pair(DailyPanels.loginCalendar(ARENA));
        pair(DailyPanels.loginGift(ARENA));
        pair(DailyRecovery.failedNotice(ARENA));
        pair(DailyRecovery.declinePass(ARENA));
        reject(DailyRecovery.declinePass(ARENA));
        check(flow.beforeFirstJob(),"login booked a job");
        arena(rp);
        check(!flow.beforeFirstJob(),"still in login");
        reject(DailyPanels.loginPreview(ARENA));
        club(missing);
        race(tickets);
        preview();
        remain();
        check(finished==JOBS && flow.reviewOnExit()==0,"incomplete run");
        String report=DailyChecklist.runReport(JOBS,finished,JOBS,review,skipped,true);
        check(report.contains(missing?"待核对 · 社团、传奇":"待核对 · 传奇"),"review lost");
        check(report.contains(rp==0?"已跳过 · 竞技场、特卖":"已跳过 · 特卖"),"skip lost");
        check(report.contains("支援 Pt") && report.contains("领奖") && !report.contains("金币赛"),"wrong job");
    }
    public static void main(String[] args) {
        for (int rp=0;rp<=5;rp++) for (int tickets=1;tickets<=6;tickets++)
            for (boolean missing:new boolean[]{false,true}) new DailyContinuationTest().run(rp,tickets,missing);
        System.out.println("DailyFlow: 72 synthetic sequences with six jobs, fresh pairs and no refills.");
    }
}
