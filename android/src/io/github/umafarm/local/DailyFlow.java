package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.umafarm.local.DailyChecklist.*;

/** One bounded foreground session. A submitted gesture is not a receipt. */
final class DailyFlow {
    static final int ITEM=1, SEND=2, CLAIM=3, SKIP=4, SHARDS=5, ARENA_RESULT=6,
            SOLD=7, RECEIVED=8, SENT=9, RACED=10, EMPTY_RP=11, RESULT=12, NO_TICKETS=13, PICK=14,
            HOME=15, LEGEND_OPEN=16, LEGEND_SAMPLE=17, LEGEND_ENTER=18, LEGEND_VIEW=19, LEGEND_DONE=20,
            ARENA_JOIN=21, ARENA_REFILL=22, ARENA_NEXT=23,
            TRIALS=24, MATCH=25, OPPONENT=26, LINEUP=27, SUPPLY=28, SHORT=29, ALL_RESULTS=30,
            FAST_FORWARD=31, SCOREBOARD=32, BONUS=33, PRESENT=34, RETURN_TEAM=35, LATER=36, RETURN_HOME=37, PROMOTION=38, HIGH_SCORE=39,
            CLUB_OPEN=40,CLUB_CLOSE=41,CLUB_TAB=42,CHALLENGE=43,CHALLENGE_RACE=44,
            COURSE=45,EXTREME=46,RACE_DETAIL=47,RUNNER=48,FEWER=49,WRONG_RACE=50, START_TITLE=51,
            EVENT_LIMITED=52, EVENT_OPEN=53, EVENT_SCROLL=54, EVENT_BACK=55, EVENT_EXIT=56, CLOSE_NOTICE=57,
            UNVERIFIED=58,RACE_CLOSE=59,PICK_RUNNER=60, SORT_OPEN=61, SORT_SCORE=62, SORT_OK=63, SORT_DESC=64,
            TASK_TAB=65,REWARD_CLOSE=66,MAIL_HOME=67,MAIL_OPEN=68,NO_EVENT_TAB=69,
            SHOP_LIST=70, SHOP_SCROLL=71, SHOP_OPEN=72, SHOP_CLOSE=73, SHOP_RETURN=74, NO_SALE=75, MAIL_EMPTY=76,
            LEGEND_GRID=77, LEGEND_LINEUP=78, LEGEND_TICKET=79, LEGEND_TAP=80, LEGEND_STANDING=81, LEGEND_BONUS=82, UNREAD_CANCEL=83,
            OFFER_OPEN=84,OFFER_CANCEL=85,SHOP_SOLD_OUT=86,STORY_CLOSE=87,LEGEND_CANCEL=88,LOGIN_GIFT=89,
            SHOP_CANCEL=90,SHOP_EXISTING=91,RP_OPEN=92,RP_SELECT=93,RP_RECEIPT=94,DOWNLOAD_RETRY=95,
            ENTRY_CANCEL=96,LINEUP_BACK=97,MAIL_MORE=98;
    static boolean roster(int type) {return type>=PICK_RUNNER && type<=SORT_DESC;}
    static final class Step {
        final int type,job,x,y,value;
        final String key;
        Step(int type,int job,int x,int y,int value,String key) {
            this.type=type;this.job=job;this.x=x;this.y=y;this.value=value;this.key=key;
        }
        boolean same(Step other) {
            return other!=null && other!=this && type==other.type && job==other.job &&
                    x==other.x && y==other.y && value==other.value && key.equals(other.key);
        }
    }

    private boolean submittedAny,unreadClosed,taskStarted;
    private int noticesClosed;
    boolean beforeFirstJob() {return !taskStarted && completed==0;}
    // Never accept the download itself. Only an already moving transfer observed
    // in this session can arm this exact, non-transactional timeout button.
    private int transferHigh=-1,transferRetried=-1,transferTries;
    private long transferAt=-1;
    void transfer(DailyLoading.Reading progress,long captured) {
        if(progress==null || !progress.download || !beforeFirstJob() || captured<=transferAt ||
                progress.hundredth<=transferHigh)return;
        transferHigh=progress.hundredth;
        transferAt=captured;
    }
    Step downloadRetry(int job) {
        if(!beforeFirstJob() || transferHigh<=0 || transferHigh>=10000 || transferHigh<=transferRetried ||
                transferTries>=3 || !canReturn(job) || race.active() || !shopInactive() ||
                claimed!=0 || pendingClaim!=0 || picked!=0)return null;
        return new Step(DOWNLOAD_RETRY,job,517,833,transferHigh,"追加资料连线超时");
    }
    private boolean retryFresh(long now) {return transferAt>=0 && now>transferAt && now-transferAt<120000;}
    boolean atOrderEntry() {return !submittedAny && !taskStarted && shopInactive() && !shopComplete();}
    boolean titleSent;
    private boolean titleAfterUpdate;
    // Multiple calendars and receipts can follow each other. Runner and
    // support trailers may follow in sequence. Each can be skipped once.
    private static final int[] LOGIN_LIMIT={4,4,1,1};
    private final int[] loginTaps=new int[LOGIN_LIMIT.length];
    private final long[] loginAt=new long[LOGIN_LIMIT.length];
    boolean exhaustedLoginPage(int page) {
        return page>=0 && page<LOGIN_LIMIT.length && loginTaps[page]>=LOGIN_LIMIT[page];
    }
    boolean loginReady(int page,long nanos) {
        return page>=0 && page<LOGIN_LIMIT.length && !exhaustedLoginPage(page) &&
                (loginTaps[page]==0 || nanos-loginAt[page]>=4000000000L);
    }
    boolean canStart(int job) {
        return (!submittedAny || titleAfterUpdate && beforeFirstJob()) && completed==0 && canReturn(job) && !race.active();
    }
    boolean needsLeftClear() {
        return race.sorting() || (legendEntered && legendRun!=null && legendRun.needsLeftClear());
    }
    boolean checkingNotice() {return prior!=null && prior.type==CLOSE_NOTICE;}
    private Step prior;
    private long when;
    int attempted, claimed, emptyPages, picked;
    int pendingClaim,switched,missingTabs;
    boolean mailReturning,mailOpened,coldReceipt,mailClosed,mailReceipt;
    private boolean rewardNav(Step s,int mask) {
        if (s.job!=REWARD || attempted!=0 || choosingItem || legendEntered || !legendCourse.isEmpty()) return false;
        Step valid=s.type==REWARD_CLOSE ? DailyPanels.receiptStep(s.value,1182-s.y) : DailyPanels.rewardNav(s.type,s.value);
        if (valid==null || !valid.same(s)) return false;
        if (s.type==REWARD_CLOSE) return s.value==0 ? pendingClaim==0 && beforeFirstJob() && !coldReceipt :
                s.value==pendingClaim && (s.value!=4 || !mailReceipt) && (mask & s.value)!=0;
        if ((mask & ~emptyPages & s.value)==0) return false;
        if (s.type==MAIL_EMPTY) return !mailClosed && (pendingClaim==0 || pendingClaim==4);
        if (s.type==MAIL_MORE) return !mailClosed && pendingClaim==4 && mailReceipt && (claimed&4)!=0;
        if (pendingClaim!=0) return false;
        if (s.type==TASK_TAB) return (switched&s.value)==0 && !mailReturning;
        if (s.type==NO_EVENT_TAB) return (mask & ~emptyPages & 3)==0 && missingTabs==0;
        return (mask & ~emptyPages)==4 && !mailOpened && (s.type==MAIL_HOME ? !mailReturning : mailReturning);
    }
    boolean routeSale,saleReserved,saleVerified;
    private boolean saleSent,reviewSale,decisionDelivered,cancelling;
    void saleDecisionDelivered() {
        if (routeSale && !saleReserved && !saleVerified && !leavingSale() && !shopComplete())
            decisionDelivered=true;
    }
    private boolean shopComplete() {return (completed & 1<<SHOP)!=0;}
    private boolean shopInactive() {return shopComplete() || shopStep==0 && !saleReserved && !saleVerified && !decisionDelivered;}
    private boolean canCancelOrder() {
        return routeSale && decisionDelivered && !shopComplete() && !saleReserved && !saleSent &&
                !saleVerified && !reviewSale && attempted==0 && pendingClaim==0 &&
                !choosingItem && !legendEntered && !arena.inProgress() && homeJob<0;
    }
    // Only this run's own completed Decide gesture proves ownership of the
    // dialog. An unreserved ledger alone is never permission to cancel it.
    boolean deferUnsentOrder() {
        if (cancelling || !canCancelOrder()) return false;
        cancelling=true;
        interrupted();
        return true;
    }
    boolean cancellingOrder() {return cancelling && !shopComplete();}
    boolean reviewedBeforePayment() {return cancelling;}
    static Step cancelOrder() {return new Step(SHOP_CANCEL,SHOP,202,1181,0,"取消未提交的特卖");}
    static Step oldOrder() {return new Step(SHOP_EXISTING,SHOP,0,0,0,"已有兑换确认页");}
    void exchangeDispatched() {if(saleReserved)saleSent=true;}
    boolean reviewExchange() {
        if(!routeSale || !saleReserved || !saleSent || saleVerified || reviewSale)return false;
        reviewSale=true;
        return true;
    }
    boolean leavingSale() {return saleVerified || reviewSale || cancelling;}
    int shopStep;
    private int lastOffer;
    Step offer(int next,int id) {
        if (id<10 || id>30 || id/10+id%10>3 || id==lastOffer || pendingClaim!=0 || choosingItem ||
                picked!=0 || arena.inProgress() || homeJob>=0 ||
                (shopStep!=0 || saleReserved || saleVerified) && (completed & 1<<SHOP)==0) return null;
        // Never leave a submitted race before its receipt. Closing an offer leaves the race pending.
        if (waitingFor(RACE) && race.billed()) next=RACE;
        else if (waitingFor(LEGEND) && legendRun!=null && legendRun.checkingReward()) next=LEGEND;
        else {
            if (attempted!=0 || legendEntered || !legendCourse.isEmpty() || !gridVenue.isEmpty() ||
                    race.active() && (completed & 1<<RACE)==0) return null;
            if (routeSale && (completed & 1<<SHOP)==0)
                return new Step(OFFER_OPEN,SHOP,518,833,id,"前往限时特卖");
            if (!DailyNavigation.routable(next)) return null;
        }
        return new Step(OFFER_CANCEL,next,199,833,id,"关闭特卖提醒");
    }
    private boolean storeNav(Step s) {
        if (!routeSale || s.job!=SHOP || attempted!=0 || choosingItem || legendEntered ||
                !legendCourse.isEmpty() || !s.same(DailyPanels.storeStep(s.type))) return false;
        switch(s.type) {
            case SHOP_LIST:case NO_SALE:return shopStep==0 && !leavingSale();
            case SHOP_SOLD_OUT:return !leavingSale() && (shopStep==0 || shopStep==SHOP_OPEN);
            case SHOP_SCROLL:return !leavingSale() && shopStep==SHOP_LIST;
            case SHOP_OPEN:return !leavingSale() && (shopStep==SHOP_LIST || shopStep==SHOP_SCROLL);
            case SHOP_CLOSE:return leavingSale() && shopStep!=SHOP_CLOSE && shopStep!=SHOP_RETURN;
            case SHOP_RETURN:return leavingSale() && shopStep==SHOP_CLOSE;
            default:return false;
        }
    }
    boolean choosingItem,legendEntered;
    final ArenaRound arena=new ArenaRound();
    final DailyRace race;
    DailyFlow() {this(false,0);}
    private final String priorClub;
    private long receiptSince=-1;
    DailyFlow(boolean support,int requested) {this(support,requested,"");}
    private final boolean priorTickets;
    private boolean resultClosed;
    int priorRemaining=-1;
    void restoreBill(int left,long now) {
        if (priorTickets && left>=0 && priorRemaining<0) {
            priorRemaining=left;
            receiptSince=now;
        }
    }
    boolean checkingBill() {return priorTickets && canCloseRace() && priorRemaining>=0;}
    DailyFlow(boolean support,int requested,String priorClub) {this(support,requested,priorClub,false);}
    DailyFlow(boolean support,int requested,String priorClub,boolean priorTickets) {
        this.priorTickets=priorTickets;
        race=new DailyRace(support,requested);
        this.priorClub=priorClub;
    }
    int reviewOnExit() {
        return attempted | (arena.needsReceipt() ? 1<<ARENA : 0) |
                (pendingClaim!=0 ? 1<<REWARD : 0) |
                (picked!=0 || (saleReserved || decisionDelivered) && !saleVerified ? 1<<SHOP : 0);
    }
    boolean waitingFor(int job) {return (attempted & 1<<job)!=0;}
    boolean canCloseRace() {
        return !resultClosed && (waitingFor(RACE) || priorTickets && beforeFirstJob() && !submittedAny);
    }
    boolean recheckClub() {return !priorClub.isEmpty() && beforeFirstJob() && !submittedAny;}
    private boolean pendingReceipt(Step s) {
        if (s.x!=0 || s.y!=0 || !waitingFor(s.job)) return false;
        return s.job==CLUB && !chosen.isEmpty() && chosen.equals(s.key) ||
                s.job==RACE && race.billed() && race.target.equals(s.key);
    }
    private int opened,challenge,clubOpens;
    boolean inChallenge(int job) {return (opened & 1<<job)!=0;}
    private boolean clubClosed,clubTab;
    private boolean routeStep(Step s) {
        if (!DailyPanels.valid(s)) return false;
        switch (s.type) {
            case CLUB_OPEN:return clubOpens==(clubClosed ? 1 : 0) && !clubTab;
            case CLUB_CLOSE:return !clubClosed && !clubTab;
            case CLUB_TAB:return !clubTab;
            case CHALLENGE:return (challenge & 1<<s.job)==0 && (opened & 1<<s.job)==0;
            case CHALLENGE_RACE:return (opened & 1<<s.job)==0;
            default:return false;
        }
    }
    int routes;
    String legendCourse="",gridVenue="";
    DailyLegend legendRun;
    // Only lobby navigation and the animation shortcut may retry. Never carry a retry through
    // another submitted action, or reuse frames from before the navigation settled.
    private Step entry;
    private long entryTime;
    void entryDelivered(Step s,long now) {
        if (s.type==SEND || s.type==SKIP) receiptSince=now;
        if (s.value==0 && (s.type==HOME && (routes & 1<<s.job)!=0 || s.type==FAST_FORWARD && arena.skipAttempt()==1)) {
            entry=s;
            entryTime=now;
        }
    }
    boolean retryReady(int job,long now) {
        return entry!=null && entry.type==HOME && entry.job==job && inWindow(now);
    }
    private boolean inWindow(long now) {
        return now-entryTime>=3000 && now-entryTime<=10000;
    }
    private int completed;
    // Release only the resolved job. A submitted action by itself is never a receipt.
    void completed(int job) {
        completed|=1<<job;
        attempted&=~(1<<job);
        if (job==CLUB || job==RACE) receiptSince=-1;
        if (homeJob==job) homeJob=-1;
        if (job==CLUB) chosen="";
        if (job==LEGEND) {legendEntered=false;legendCourse=gridVenue="";legendRun=null;}
        prior=entry=null;
    }
    private int homeJob=-1;
    int awaitingHome() {return homeJob;}
    boolean canReturn(int job) {
        return homeJob<0 && (job!=SHOP || routeSale) && DailyNavigation.routable(job) && (routes & 1<<job)==0 && attempted==0 &&
                !choosingItem && !legendEntered && legendCourse.isEmpty() && !arena.inProgress();
    }
    private String chosen="";
    boolean eligible(Step s, DailyChecklist d, int rewardMask) {
        if (s==null || !d.pending(s.job) || (completed & 1<<s.job)!=0) return false;
        if (cancellingOrder()) {
            if (!canCancelOrder()) return false;
            if (shopStep==SHOP_CANCEL) return s.same(DailyPanels.storeStep(SHOP_RETURN));
            return shopStep!=SHOP_RETURN && s.same(cancelOrder());
        }
        if (s.type==SHOP_CANCEL) return false;
        if (s.type==DOWNLOAD_RETRY) return s.same(downloadRetry(s.job));
        if ((decisionDelivered || saleReserved) && !shopComplete() && !leavingSale()) return false;
        if (s.type==SHOP_EXISTING) return atOrderEntry() && s.same(oldOrder());
        if (leavingSale() && (completed & 1<<SHOP)==0 &&
                s.type!=SHOP_CLOSE && s.type!=SHOP_RETURN) return false;
        if (arena.inProgress() && s.job!=ARENA) return false;
        boolean racing=race.active() && (completed & 1<<RACE)==0;
        if (racing && s.job!=RACE) return false;
        if (s.type==OFFER_OPEN || s.type==OFFER_CANCEL) return s.same(offer(s.job,s.value));
        if (s.type==LOGIN_GIFT) return beforeFirstJob() && !racing && canReturn(s.job)
                && pendingClaim==0 && loginReady(s.value,System.nanoTime()) &&
                (DailyPanels.loginGift(s.job).same(s) || DailyPanels.loginCalendar(s.job).same(s) ||
                        DailyPanels.loginPreview(s.job).same(s) || DailyPanels.loginCards(s.job).same(s));
        if (s.type==UNREAD_CANCEL) return !unreadClosed && pendingClaim==0 && attempted==0 &&
                !choosingItem && !legendEntered && legendCourse.isEmpty() && gridVenue.isEmpty() &&
                !racing && !arena.inProgress() && shopInactive() &&
                (homeJob==s.job || canReturn(s.job)) && DailyPanels.cancelUnread(s.job).same(s);
        if (homeJob>=0 && (s.job!=homeJob || s.type!=HOME && s.type!=SHOP_LIST && s.type!=NO_SALE)) return false;
        if (s.type==SHOP_SOLD_OUT || s.type>=SHOP_LIST && s.type<=NO_SALE) return storeNav(s);
        if (legendEntered) return legendRun!=null && legendRun.accepts(s);
        if (s.type==LEGEND_CANCEL) return attempted==0 && !choosingItem && pendingClaim==0 &&
                shopInactive() && DailyLegend.cancelPreview().same(s);
        if (s.type==LEGEND_GRID) return attempted==0 && !choosingItem && gridVenue.isEmpty() &&
                legendCourse.isEmpty() && DailyLegend.tile(s);
        if (s.type==MAIL_MORE || s.type==MAIL_EMPTY || s.type>=TASK_TAB && s.type<=NO_EVENT_TAB) return rewardNav(s,rewardMask);
        if (s.type==RACE_CLOSE) return canCloseRace() && DailyPanels.closeResult().same(s);
        if (s.type==RACED) {
            int expected=checkingBill() ? priorRemaining : waitingFor(RACE) ? race.remaining() : -1;
            return expected>=0 && s.job==RACE && s.x==0 && s.y==0 &&
                    race.target.equals(s.key) && s.value==expected;
        }
        if (s.job==RACE && priorTickets) return s.type==UNVERIFIED && checkingBill() &&
                s.x==0 && s.y==0 && s.value!=priorRemaining && race.target.equals(s.key) && receiptSince>=0;
        if (roster(s.type)) return attempted==0 && race.accepts(s);
        if (s.type==SENT) return s.job==CLUB && s.x==0 && s.y==0 && s.value==0 &&
                (pendingReceipt(s) || recheckClub() && priorClub.equals(s.key));
        if (s.job==CLUB && !priorClub.isEmpty()) return false;
        if (s.type==UNVERIFIED) return pendingReceipt(s) && receiptSince>=0;
        if (s.type==NO_TICKETS) return (s.job==LEGEND && !legendEntered && legendCourse.isEmpty() && s.key.equals("传奇券已用完") ||
                s.job==RACE && !race.billed()) && attempted==0 && s.x==0 && s.y==0 && s.value==0;
        if (s.type==CLOSE_NOTICE)
            return (noticesClosed & DailyRecovery.noticeBit(s))==0 && claimed==0 && picked==0 && !racing && canReturn(s.job) &&
                    (s.value==0 || beforeFirstJob() && pendingClaim==0 && attempted==0) && DailyRecovery.valid(s);
        if (s.type==START_TITLE) return canStart(s.job) && DailyNavigation.validStart(s);
        if (s.type==RETURN_HOME) return canReturn(s.job) && DailyNavigation.valid(s) &&
                (!DailyNavigation.TEAM.equals(s.key) || (completed & 1<<ARENA)!=0) &&
                (!DailyNavigation.DAILY.equals(s.key) || (completed & 1<<RACE)!=0) &&
                (!DailyNavigation.LEGEND_CARD.equals(s.key) || (completed & 1<<LEGEND)!=0);
        if (choosingItem) return s.type==SEND && s.job==CLUB && !chosen.isEmpty() && chosen.equals(s.key);
        if (s.type==SEND) return false;
        if (s.type==HOME) {
            if (s.job==SHOP || !DailyNavigation.routable(s.job) || attempted!=0 || arena.inProgress() || legendEntered ||
                    !legendCourse.isEmpty()) return false;
            if (s.value==0) return (routes & 1<<s.job)==0;
            return s.value==1 && entry!=null && entry.job==s.job && entry.x==s.x && entry.y==s.y && entry.key.equals(s.key);
        }
        if (s.type==STORY_CLOSE) return arena.accepts(s,d);
        if (s.type==ENTRY_CANCEL || s.type==LINEUP_BACK)
            return attempted==0 && pendingClaim==0 && !choosingItem && !legendEntered && legendCourse.isEmpty() &&
                    (beforeFirstJob() || s.type==LINEUP_BACK && arena.cancelledEntry()) && arena.accepts(s,d);
        if (s.type==RP_OPEN || s.type==RP_SELECT || s.type==RP_RECEIPT || s.type==ARENA_REFILL)
            return attempted==0 && pendingClaim==0 && !choosingItem && arena.accepts(s,d);
        if (s.job==EVENT || s.type>=EVENT_LIMITED)
            return attempted==0 && !legendEntered && legendCourse.isEmpty() && MissionRoute.valid(s);
        if (s.type==FAST_FORWARD && s.value==1 && (entry==null || entry.type!=FAST_FORWARD ||
                entry.x!=s.x || entry.y!=s.y || !entry.key.equals(s.key))) return false;
        if (s.job==ARENA) return arena.accepts(s,d);
        if (s.type>=CLUB_OPEN && s.type<=CHALLENGE_RACE) return attempted==0 && !racing && routeStep(s);
        if (s.type==WRONG_RACE) return s.job==RACE && !race.billed() && s.x==0 && s.y==0;
        if (s.type>=COURSE && s.type<=FEWER || s.type==SKIP) return attempted==0 && race.accepts(s);
        if (s.type==LEGEND_OPEN) return s.job==LEGEND && !legendEntered && legendCourse.isEmpty() && !s.key.isEmpty();
        if (s.type==LEGEND_SAMPLE) return s.job==LEGEND && !legendEntered && attempted==0 && s.value==0 &&
                (s.x==0 && s.y==0 || s.x==204 && s.y==1180 && !s.key.isEmpty() && (s.key.equals(legendCourse) ||
                        legendCourse.isEmpty() && gridVenue.isEmpty() && beforeFirstJob()));
        if (s.type==LEGEND_ENTER) return s.job==LEGEND && !legendEntered && !legendCourse.isEmpty() && legendCourse.equals(s.key);
        if (s.type==LEGEND_VIEW || s.type==LEGEND_DONE) return false;
        if (s.type==SOLD && saleReserved)return false;
        if (s.type==PICK) return s.job==SHOP && !saleReserved && s.value>0 && Integer.bitCount(s.value)==1 && (picked & s.value)==0;
        if (s.type==RECEIVED) return s.job==REWARD && pendingClaim==0 && s.x==0 && s.y==0 &&
                s.value!=4 && Integer.bitCount(s.value)==1 && (rewardMask & 15 & ~emptyPages & s.value)!=0;
        if (s.type==CLAIM) return s.job==REWARD && attempted==0 && pendingClaim==0 &&
                Integer.bitCount(s.value)==1 && (rewardMask & 15 & ~claimed & ~emptyPages & s.value)!=0;
        return (attempted & (1<<s.job))==0;
    }

    boolean pair(Step s,DailyChecklist d,int mask,long captured,long now) {
        if (!eligible(s,d,mask) || now<captured || now-captured>1800 ||
                s.type==DOWNLOAD_RETRY && (!retryFresh(captured) || !retryFresh(now)) ||
                // Two new readings of the unobscured lobby after the grace period.
                s.type==UNVERIFIED && captured-receiptSince<12000 ||
                s.type==FAST_FORWARD && s.value==1 && (!inWindow(captured) || !inWindow(now)) ||
                s.type==HOME && s.value==1 && (!retryReady(s.job,captured) || !retryReady(s.job,now))) {prior=null;return false;}
        if (!s.same(prior) || captured<=when || now-when>(s.type==HIGH_SCORE ? ArenaRecord.PAIR_MS : 5200)) {prior=s;when=captured;return false;}
        prior=null;
        return true;
    }

    // Only the identical, independently verified ribbon may bridge the blink.
    // A dim frame is never a match and never refreshes the time of the first read.
    void recordFaded(long captured,long now) {
        if (prior==null || prior.type!=HIGH_SCORE || captured<=when || now<captured ||
                now-when>ArenaRecord.PAIR_MS) prior=null;
    }

    void interrupted() {
        prior=null;
    }

    void submitted(Step s) {
        if (s.type==DOWNLOAD_RETRY) {
            transferRetried=transferHigh;
            transferTries++;
            prior=null;
            return;
        }
        transferRetried=transferHigh;
        submittedAny=true;
        titleAfterUpdate=s.type==CLOSE_NOTICE && s.value==5 && DailyRecovery.valid(s) && beforeFirstJob();
        if (titleAfterUpdate) titleSent=false;
        if (s.type==LOGIN_GIFT) {
            loginAt[s.value]=System.nanoTime();
            loginTaps[s.value]++;
            entry=null;
            return;
        }
        if (s.type==UNREAD_CANCEL) {unreadClosed=true;entry=null;return;}
        if (s.type==OFFER_CANCEL || s.type==OFFER_OPEN) {
            lastOffer=s.value;
            entry=null;
            if (s.type==OFFER_OPEN) {shopStep=SHOP_OPEN;routes|=1<<SHOP;taskStarted=true;}
            return;
        }
        if (s.type==SHOP_SOLD_OUT) {shopStep=SHOP_RETURN;entry=null;return;}
        if (s.type!=START_TITLE && s.type!=CLOSE_NOTICE) taskStarted=true;
        entry=null;
        if (s.type==LEGEND_SAMPLE) return;
        if (s.type==LEGEND_GRID) {gridVenue=s.key;return;}
        if (legendEntered && s.job==LEGEND && legendRun!=null) {legendRun.submit(s);return;}
        if (s.type==SHOP_CANCEL || s.type>=SHOP_LIST && s.type<=SHOP_RETURN) {
            shopStep=s.type;
            if (s.type==SHOP_LIST) {homeJob=-1;routes|=1<<SHOP;}
            return;
        }
        if (s.type==TASK_TAB) {switched|=s.value;return;}
        if (s.type==REWARD_CLOSE) {
            if (s.value==0) coldReceipt=true;
            if (s.value==4) mailReceipt=true;
            else pendingClaim=0;
            return;
        }
        if (s.type==MAIL_EMPTY) {mailClosed=true;return;}
        if (s.type==MAIL_MORE) {mailReceipt=false;return;}
        if (s.type==MAIL_HOME) {mailReturning=true;return;}
        if (s.type==MAIL_OPEN) {mailOpened=true;return;}
        if (s.type==RACE_CLOSE) {resultClosed=true;return;}
        if (roster(s.type)) {race.submit(s);return;}
        if (s.type==CLOSE_NOTICE) {noticesClosed|=DailyRecovery.noticeBit(s);return;}
        if (s.type==START_TITLE) {titleSent=true;return;}
        if (s.type==RETURN_HOME) {homeJob=s.job;return;}
        if (s.type==HOME) {homeJob=-1;routes|=1<<s.job;return;}
        if (s.job==EVENT) return;
        if (s.job==ARENA) {arena.submit(s);return;}
        if (s.type==CLUB_OPEN) {clubOpens++;return;}
        if (s.type==CLUB_CLOSE) {clubClosed=true;clubOpens=1;return;}
        if (s.type==CLUB_TAB) {clubTab=true;return;}
        if (s.type==CHALLENGE) {challenge|=1<<s.job;return;}
        if (s.type==CHALLENGE_RACE) {opened|=1<<s.job;return;}
        if (s.type>=COURSE && s.type<=FEWER) {race.submit(s);return;}
        if (s.type==SKIP && race.active()) race.submit(s);
        if (s.type==LEGEND_OPEN) {legendCourse=s.key;return;}
        if (s.type==LEGEND_ENTER) {legendEntered=true;attempted|=1<<LEGEND;return;}
        if (s.type==PICK) {picked|=s.value;return;}
        if (s.type==ITEM) {choosingItem=true;chosen=s.key;return;}
        if (s.type==SEND) choosingItem=false;
        if (s.type==CLAIM) {claimed|=s.value;pendingClaim=s.value;}
        else attempted|=1<<s.job;
    }

    static int tickets(int desired,int held) {
        return desired<0 || desired>999 || held<1 || held>999 ? 0 : desired==0 ? held : Math.min(desired,held);
    }

    static String normalize(String s) {
        return Normalizer.normalize(s,Normalizer.Form.NFKC).replaceAll("[\\s　]","")
                .replace('竞','競').replace('赛','賽').replace('赏','賞').replace('杯','盃')
                .replace('数','數').replace('领','領').replace('礼','禮').replace('奖','獎')
                .replace('励','勵').replace('务','務').replace('过','過').replace('张','張');
    }
    static int ticketBatch(List<String> rows,boolean support,int desired) {
        String race=support ? "木星盃" : "月光賞";
        boolean matched=false;
        int owned=-1,cost=-1;
        for (String row:rows) {
            String v=normalize(row);
            if (v.matches(".*(寶石|宝石|購買|购买|追加|補充|補足|回復|恢復|兌換|轉移|付費|充值|儲值).*")) return -1;
            if (v.contains("月光") || v.contains("木星")) {
                if (!v.matches(race+"(?:EASY|NORMAL|HARD|VERYHARD|EXTREME)?")) return -1;
                matched=true;
            }
            Matcher m=Pattern.compile("(?:每日競賽券持有數|持有每日競賽券)[:×x]?([0-9]{1,3})張?").matcher(v);
            if (m.matches()) {
                int n=Integer.parseInt(m.group(1));
                if (owned>=0 && owned!=n) return -1;
                owned=n;
            }
            m=Pattern.compile("(?:消耗|使用)每日競賽券[:×x]?([1-9][0-9]{0,2})張?").matcher(v);
            if (m.matches()) {
                int n=Integer.parseInt(m.group(1));
                if (cost>=0 && cost!=n) return -1;
                cost=n;
            }
        }
        if (!matched || owned<0) return -1;
        if (owned==0 && cost<0) return 0;
        return cost>0 && tickets(desired,owned)==cost ? cost : -1;
    }

    static int fragments(String target,List<String> rows) {
        String label=normalize(target);
        int cut=label.indexOf('[');
        if (cut<=0 || cut>=label.length()-2 || !label.endsWith("]")) return -1;
        String reverse=label.substring(cut)+label.substring(0,cut);
        boolean exact=false;
        for (String raw:rows) {
            String v=normalize(raw);
            if (!v.endsWith("碎片")) continue;
            String name=v.substring(0,v.length()-2).replaceFirst("的$","");
            if (name.equals(label) || name.equals(reverse)) exact=true;
            else if (!label.endsWith(name) && !reverse.endsWith(name)) return -1;
        }
        if (!exact) return -1;
        int result=-1;
        for (String raw:rows) {
            String v=normalize(raw);
            if (v.contains("主要報酬") || v.contains("首次第1") || v.contains("報酬一覽")) return -1;
            if (!v.matches("(?:持有數量?|所持數|持有量).*")) continue;
            String amount=DailyText.find(java.util.Collections.singletonList(v),false,false);
            if (!amount.startsWith("\n")) return -1;
            int n=Integer.parseInt(amount.substring(1));
            if (result!=-1 && n!=result) return -1;
            result=n;
        }
        return result;
    }
}
