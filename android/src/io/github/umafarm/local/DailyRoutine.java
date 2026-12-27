package io.github.umafarm.local;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import java.util.List;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** A bounded foreground session. Only verified navigation and job controls imply an action. */
final class DailyRoutine {
    final DailyFlow flow;
    final DailyFrames.Recovery recovery;
    private boolean inspectNext;
    private final MissionRoute missions=new MissionRoute();
    private boolean leavingMissions;
    final long day;
    final String request,legend;
    final boolean support;
    final int requested;
    final int saleMode;
    private final int[][] products;
    private final int loadout;
    private final int[][] arenaIcons;
    private static int items(SharedPreferences p) {
        return p.getBoolean("arenaItemsEnabled",false) ? p.getInt("arenaItems",1) : 0;
    }
    private DailyShortcut.Frame stadiumFirst;
    ShopPolicy exitOrder;
    private ShopPolicy.Frame firstPrompt;
    private DailyShortcut stadium=new DailyShortcut();
    private final LegendTarget approved;
    private final String approvedButton;
    private final int grade;
    private final boolean met;
    private boolean waitingJelly;
    private final boolean autoSmall;
    private final int smallBudget,arenaGoal;
    private long legendOpened,enteredAt;
    private LegendTarget.Frame pendingLegend,matchedLegend;
    private String leavePreview="";
    private boolean previewCancelled,previewUnverified;
    private String pendingButton="",pendingVenue="";
    private final int original;
    private final int rewards;
    private final boolean receiptOnly;
    private final SharedPreferences p;
    int visited;
    private int started,review,skipped;
    private boolean arenaSettled;
    int reopens;
    String report(String result) {
        int pending=review | flow.reviewOnExit();
        if ((original & 1<<REWARD)!=0 && DailyLedger.open(p,day)!=0) pending|=1<<REWARD;
        if (flow.saleVerified) pending&=~(1<<SHOP);
        if (receiptOnly && (visited & 1<<RACE)==0) pending|=1<<RACE;
        boolean oldBill=(pending & 1<<RACE)!=0 && p.getLong("ticketsDay",-1)==day;
        String target=oldBill ? p.getString("ticketsTarget","") : "";
        boolean known=target.equals("木星盃") || target.equals("月光賞");
        int checked=flow.saleVerified ? visited | 1<<SHOP : visited;
        String lines=DailyChecklist.runReport(original | visited | review,checked,started,pending,skipped,
                known ? target.equals("木星盃") : support);
        if (flow.saleVerified && (visited & 1<<SHOP)==0)
            lines+="\n特卖已核对兑换，尚未核实离店";
        if (flow.shopStep==SHOP_RETURN && flow.reviewedBeforePayment())
            lines+="\n特卖未兑换，已取消本轮确认";
        if (oldBill && !known) lines=lines.replace(support ? "支援 Pt" : "金币赛","每日竞赛（旧记录缺少赛事）");
        if (oldBill && known && !target.equals(flow.race.target))
            lines+="\n上次预留给"+target+"，本次"+flow.race.target+"未用券";
        if (reopens>0) lines+="\n游戏已重开 "+reopens+" 次 · 按原计划接续";
        if (previewUnverified) lines+="\n传奇 · 版本或场次未核实，未用券";
        else if ((review & 1<<LEGEND)!=0 && approved==null) lines+="\n传奇 · 首次请核对版本后再参赛";
        if (flow.missingTabs!=0) lines+="\n任务页未见单独活动标签";
        if ((flow.emptyPages & ~flow.missingTabs)!=0) {
            java.util.ArrayList<String> names=new java.util.ArrayList<>();
            for (int i=0;i<4;i++) if ((flow.emptyPages & ~flow.missingTabs & 1<<i)!=0) names.add(RewardPolicy.NAMES[i]);
            lines+="\n已核对 · "+String.join("、",names);
        }
        return lines.isEmpty() ? result : result+"\n"+lines;
    }
    String last="",waiting="";
    volatile boolean stopLeft;
    private int unknown;
    private String issue="";
    private String lastEntryCheck="";
    private void entryCheck(String problem) {
        if (!problem.equals(lastEntryCheck)) {
            lastEntryCheck=problem;
            if (!problem.isEmpty()) android.util.Log.i("UmaDaily","arena check="+problem);
        }
    }
    String pendingPage(Screen screen) {
        if (screen.recordFading) {
            unknown=0;
            waiting=screen.reason;
        } else if (screen.title()) {
            unknown=0;
            waiting=flow.titleSent ? "已点开始，等待进入游戏" :
                    flow.canStart(routeJob()) ? "标题页 · 等待开始提示" : "已回标题页，请核对上一步";
        } else if (!screen.source.isEmpty()) {
            unknown=0;
            waiting=screen.source+"页 · 请回主页";
        } else {
            ++unknown;
            if (screen.checked) issue=screen.reason;
            waiting=!issue.isEmpty() ? issue : unknown<4 || arenaActive() || awaitingHome() ? "等待"+hint() : "页面未识别 · 目标"+hint();
        }
        return waiting;
    }
    void recognized() {unknown=0;waiting="";issue="";}

    static int blocked(SharedPreferences p,DailyChecklist d) {
        return (p.getLong("requestedDay",-1)==d.day ? 1<<CLUB : 0) |
                (p.getLong("ticketsDay",-1)==d.day ? 1<<RACE : 0) |
                (p.getLong("legendAttemptDay",-1)==d.day ? 1<<LEGEND : 0);
    }
    static int mask(Context c,SharedPreferences p,DailyChecklist d) {
        int bits=d.automatic(blocked(p,d));
        if (d.pending(RACE) && DailyLedger.remaining(p,d.day)>=0) bits|=1<<RACE;
        if (ClubRequestDialog.selected(c).isEmpty()) bits&=~(1<<CLUB);
        if (LegendTargetDialog.selected(c).isEmpty()) bits&=~(1<<LEGEND);
        if ((p.getInt("rewardMask",15)&15)==0) bits&=~(1<<REWARD);
        if (SaleDialog.policy(p)==0) bits&=~(1<<SHOP);
        return bits;
    }
    static boolean runnable(Context c,SharedPreferences p,DailyChecklist d) {return mask(c,p,d)!=0;}

    DailyRoutine(Context c,SharedPreferences p,String mode) {
        this.p=p;
        recovery=new DailyFrames.Recovery();
        DailyChecklist d=DailyDialog.read(p);
        day=d.day;
        autoSmall=p.getBoolean("arenaAutoSmall",false) && p.getBoolean("arenaUseSmall",false) && d.limited;
        smallBudget=d.budget;
        arenaGoal=d.goal;
        int available=mask(c,p,d);
        original=DailyFrames.observe(mode) ? available : DailyFrames.scope(mode,available);
        if ((original & 1<<SHOP)!=0 && !DailyFrames.observe(mode)) {
            SharedPreferences ledger=c.getSharedPreferences("shop_ledger",Context.MODE_PRIVATE);
            if(ledger.getLong("day",-1)==day && ledger.getInt("attempts",0)>ledger.getInt("receipts",0)) {
                // A restart cannot turn a reserved exchange into a new shopping
                // trip. Keep its review visible and let independent jobs run.
                review|=1<<SHOP;
                visited|=1<<SHOP;
            }
        }
        loadout=items(p);
        arenaIcons=loadout==0 ? null : DailyDialog.arenaIcons(c,loadout);
        saleMode=SaleDialog.policy(p);
        products=saleMode>0 && (original & 1<<SHOP)!=0 ? SaleDialog.icons(c) : null;
        request=ClubRequestDialog.selected(c);
        legend=LegendTargetDialog.selected(c);
        grade=LegendTargetDialog.grade(c,legend);
        SharedPreferences shards=c.getSharedPreferences("legend_shards",0);
        int have=shards.getInt("atStars."+legend,grade)==grade ? shards.getInt("have."+legend,-1) : -1;
        met=ShardCount.met(have,grade,shards.getInt("stars."+legend,-1)==grade ? shards.getInt("goal."+legend,0) : 0);
        approved=LegendTargetDialog.approved(c);
        approvedButton=LegendTargetDialog.button(c);
        support=p.getBoolean("dailySupport",false);
        requested=p.getInt("dailyTickets",0);
        // A previous attempt remains excluded from the executable mask. A restart
        // in the club may still reconcile its card without enabling another send.
        boolean previous="daily_flow".equals(mode) && d.pending(CLUB) && p.getLong("requestedDay",-1)==day &&
                request.equals(p.getString("requestedItem",request));
        boolean attemptedRace=d.pending(RACE) && p.getLong("ticketsDay",-1)==day &&
                DailyFrames.scope(mode,1<<RACE)!=0;
        int remaining=attemptedRace ? DailyLedger.remaining(p,day) : -1;
        receiptOnly=remaining>=0;
        if (attemptedRace && !receiptOnly) review|=1<<RACE;
        flow=new DailyFlow(support,requested,previous ? request : "",receiptOnly);
        if (receiptOnly) flow.restoreBill(remaining,android.os.SystemClock.elapsedRealtime());
        flow.routeSale=enabled(SHOP) && saleMode==SaleItems.ALL;
        flow.race.preferHigh=p.getBoolean("dailyHighScore",true);
        flow.arena.configure(p.getInt("arenaOpponent",3),p.getBoolean("arenaAutoShort",true));
        rewards=p.getInt("rewardMask",15)&15;
        if (enabled(REWARD)) {
            int pending=DailyLedger.open(p,day);
            flow.emptyPages=flow.claimed=DailyLedger.checked(p,day)&rewards;
            if (pending!=0 && (pending<0 || (pending&rewards)==0)) {
                review|=1<<REWARD;
                visited|=1<<REWARD;
            } else if (pending>0) {
                flow.pendingClaim=pending;
                flow.mailReceipt=pending==4 && DailyLedger.mailClosed(p,day);
                flow.claimed|=pending;
                flow.emptyPages&=~pending;
            } else if (flow.emptyPages==rewards) complete(REWARD);
        }
    }

    // The old OCR worker may still hold its routine. Carry only verified
    // progress and the original selection into a new, independent navigation.
    DailyRoutine(DailyRoutine old) {
        p=old.p;day=old.day;original=old.original;recovery=old.recovery;
        autoSmall=old.autoSmall;smallBudget=old.smallBudget;arenaGoal=old.arenaGoal;
        receiptOnly=old.receiptOnly;
        if (receiptOnly && (old.visited & 1<<RACE)==0) review|=1<<RACE;
        request=old.request;legend=old.legend;support=old.support;requested=old.requested;
        saleMode=old.saleMode;products=old.products;loadout=old.loadout;arenaIcons=old.arenaIcons;
        approved=old.approved;approvedButton=old.approvedButton;grade=old.grade;met=old.met;
        rewards=old.rewards;stopLeft=old.stopLeft;started=old.started;skipped=old.skipped;
        arenaSettled=old.arenaSettled;reopens=old.reopens+1;
        review|=old.review | old.flow.reviewOnExit();
        visited=old.visited | review;
        if (old.flow.saleVerified) visited|=1<<SHOP;
        flow=new DailyFlow(support,requested);
        flow.routeSale=enabled(SHOP) && saleMode==SaleItems.ALL;
        flow.race.preferHigh=old.flow.race.preferHigh;
        flow.arena.configure(old.flow.arena.opponent,old.flow.arena.autoShort);
        flow.emptyPages=old.flow.emptyPages;
        flow.claimed=old.flow.claimed;
        flow.missingTabs=old.flow.missingTabs;
        last="游戏已重开，已提交的项目不重复操作";
    }

    String selectedJobs() {
        StringBuilder names=new StringBuilder();
        for (int i:ORDER) if ((original & 1<<i)!=0) {
            if (names.length()>0) names.append("、");
            names.append(NAMES[i]);
        }
        return names.toString();
    }
    int allowed() {return rewards & p.getInt("rewardMask",15);}
    private void complete(int job) {
        visited|=1<<job;
        flow.completed(job);
    }
    boolean enabled(int job) {
        return !(job==RACE && receiptOnly) && (original & (1<<job))!=0 && DailyDialog.read(p).pending(job) && (visited & (1<<job))==0;
    }
    boolean enabled(Step s) {
        if (s.type==SHOP_EXISTING)
            return (original & 1<<SHOP)!=0 && DailyDialog.read(p).pending(SHOP) &&
                    flow.atOrderEntry() && DailyFlow.oldOrder().same(s);
        if (s.type==UNVERIFIED && s.job==RACE && receiptOnly)
            return flow.checkingBill() && DailyLedger.remaining(p,day)==flow.priorRemaining &&
                    DailyDialog.read(p).pending(RACE) && (visited & 1<<RACE)==0;
        if (s.type==RACE_CLOSE || s.type==RACED) {
            int left=DailyLedger.remaining(p,day);
            return left>=0 && left==(receiptOnly ? flow.priorRemaining : flow.race.remaining()) &&
                    flow.canCloseRace() && (s.type==RACE_CLOSE ? DailyPanels.closeResult().same(s) :
                    s.value==left && flow.race.target.equals(s.key)) && DailyDialog.read(p).pending(RACE);
        }
        return enabled(s.job) || s.type==SENT && s.job==CLUB && s.x==0 && s.y==0 && flow.recheckClub() &&
                p.getLong("requestedDay",-1)==day && request.equals(s.key) && DailyDialog.read(p).pending(CLUB);
    }
    boolean current(Context c) {
        long now=System.currentTimeMillis();
        return items(p)==loadout && approvedButton.equals(LegendTargetDialog.button(c)) && saleMode==SaleDialog.policy(p) && day==DailyChecklist.day(now) && Math.floorMod(now+10800000L,86400000L)<86370000L &&
                request.equals(ClubRequestDialog.selected(c)) && legend.equals(LegendTargetDialog.selected(c)) &&
                flow.race.preferHigh==p.getBoolean("dailyHighScore",true) &&
                flow.arena.opponent==ArenaRound.slot(p.getInt("arenaOpponent",3)) &&
                flow.arena.autoShort==p.getBoolean("arenaAutoShort",true) &&
                support==p.getBoolean("dailySupport",false) && requested==p.getInt("dailyTickets",0);
    }

    boolean routeSaleExit() {
        if (flow.routeSale && flow.saleVerified) return true;
        complete(SHOP);
        return !hint().isEmpty();
    }
    boolean awaitingHome() {return flow.awaitingHome()>=0;}
    void delivered(Step s,long now) {
        if (s.type==REWARD_CLOSE && s.value==4 && !DailyLedger.closeBatch(p,day)) {
            review|=1<<REWARD;
            last="上批邮箱回执保存失败，未继续领取";
        }
        if (s.type!=DOWNLOAD_RETRY && s.type!=LOGIN_GIFT && s.type!=START_TITLE && s.type!=CLOSE_NOTICE && s.type!=UNREAD_CANCEL && s.type!=OFFER_CANCEL) started|=1<<s.job;
        flow.entryDelivered(s,now);
    }
    boolean arenaActive() {return enabled(ARENA) && flow.arena.inProgress();}
    boolean supplying() {return waitingJelly && enabled(ARENA);}
    boolean confirmedArenaRound(Step s) {return enabled(ARENA) && flow.arena.completedHere(s);}

    String hint() {
        if (enabled(REWARD) && flow.pendingClaim==4 && flow.mailReceipt) return "邮箱 · 核对剩余礼物";
        if (enabled(REWARD) && flow.pendingClaim!=0 && !flow.mailReceipt)
            return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(flow.pendingClaim)]+"回执 · 不重领";
        if (leavingMissions || flow.awaitingHome()>=0) return "游戏主页";
        if (flow.cancellingOrder()) return flow.shopStep==SHOP_CANCEL ?
                "特卖未兑换 · 核对商品列表后返回" : "特卖未兑换 · 仅核对取消按钮";
        if (enabled(SHOP) && flow.leavingSale() && !flow.saleVerified) return "特卖待核对 · 等待兑换完毕和关闭按钮";
        if (flow.routeSale && enabled(SHOP) && flow.shopStep!=0)
            return flow.saleVerified ? "特卖已兑换 · 核对返回" : "限时特卖 · 核对商品和金币";
        if (flow.checkingBill() && (visited & 1<<RACE)==0) return "核对"+flow.race.target+"上次用券回执";
        if (enabled(REWARD) && flow.pendingClaim!=0 && routeJob()==REWARD)
            return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(flow.pendingClaim)]+"回执 · 不重领";
        if (waitingJelly && enabled(ARENA)) return flow.arena.restoring()?flow.arena.hint():
                autoSmall?"竞技场 · 核对 RP":"请手动补给后回竞技场大厅";
        if (flow.choosingItem) return "核对社团请求";
        if (flow.waitingFor(CLUB)) return "社团请求回执";
        if (flow.waitingFor(RACE)) return "每日竞赛结果";
        if (flow.waitingFor(LEGEND)) return "传奇 · "+(flow.legendRun==null ? "核对参赛" : flow.legendRun.hint());
        if (flow.race.active() && enabled(RACE)) return flow.race.hint();
        boolean verifying=false;
        for (int i:ORDER) if (enabled(i)) {
            if ((flow.attempted & 1<<i)!=0 || (i==REWARD && (allowed() & ~flow.claimed)==0)) {
                verifying=true;
                continue;
            }
            switch(i) {
                case EVENT:return "限定活动列表";
                case ARENA:return flow.arena.hint();
                case CLUB:return "社团要求道具";
                case LEGEND:return met || p.getLong("legendAttemptDay",-1)==day ? "碎片详情" : "传奇对手页";
                case RACE:return flow.race.hint();
                case SHOP:return saleMode==SaleItems.ALL ? "特卖金币全买" : "特卖 · 请滑动";
                case REWARD:return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(allowed() & ~flow.claimed)];
            }
        }
        return verifying ? "等待游戏回执" : "";
    }

    static final class Screen {
        Step step;
        boolean checked,recordFading,clientUpgrade;
        String source="",reason="",legendCheck="";
        boolean title() {return DailyNavigation.START.equals(source) || DailyNavigation.BLINK.equals(source);}
        MissionRoute.Page page;
        ShopPolicy.Frame shop;
        ShopPolicy.Frame prompt;
        DailyShortcut.Frame arena;
        LegendTarget.Frame sample;
        String button="",venue="";
    }

    String describe(Bitmap image,Ocr reader,long stamp) throws Exception {
        // No calls to reserve(), observed(), or any gesture path.
        Screen seen=read(image,reader,stamp);
        if (!seen.reason.isEmpty()) return seen.reason;
        if (seen.title()) return "游戏标题 · "+(seen.step!=null ? "可点击进入" : "正在播放启动动画");
        if (!seen.source.isEmpty()) return seen.source+"页 · "+(seen.step==null ? "找到主页入口" :
                "可回主页做"+NAMES[seen.step.job]);
        if (seen.step!=null) {
            Step s=seen.step;
            switch(s.type) {
                case CLOSE_NOTICE:return s.value>=4 ? s.key+" · 核对提示" : s.key+" · 已找到关闭按钮";
                case DOWNLOAD_RETRY:return "追加资料下载超时 · 可重试已开始的传输";
                case EVENT_LIMITED:return "任务 · 可查看限定活动";
                case EVENT_OPEN:case EVENT_EXIT:return "限定活动 · 已识别 "+seen.page.rows.size()+" 组";
                case EVENT_SCROLL:case EVENT_BACK:return "活动任务 · 已识别 "+seen.page.rows.size()+" 条";
                case RETURN_HOME:return s.key+" · 可回主页做"+NAMES[s.job];
                case TRIALS:return "竞赛大厅 · 可进入队伍竞技场";
                case MATCH:return "竞技场 · 剩 "+s.value+" RP · 可用原队参赛";
                case ARENA_JOIN:return "竞技场 · 参赛需 1 RP";
                case ENTRY_CANCEL:return "竞技场 · 取消未确认参赛";
                case LINEUP_BACK:return "竞技场 · 返回大厅核对对手";
                case STORY_CLOSE:return "竞技场 · 赛马娘故事已开放，可关闭提示";
                case HIGH_SCORE:return "新高分记录 · 可继续结算";
                case OFFER_OPEN:return "限时特卖开放 · 可前往核对商品";
                case OFFER_CANCEL:return "限时特卖开放 · 关闭提醒后继续";
                case SHOP_SOLD_OUT:return "特卖已兑换 · 不再购买";
                case LATER:return "竞技场特卖提醒 · 可关闭并继续结算";
                case SENT:return "社团 · 已核对自己的道具请求";
                case CLUB_OPEN:return "社团大厅 · 可打开要求道具";
                case CLUB_CLOSE:return "上次道具请求已结束 · 可关闭提示";
                case CLUB_TAB:return "要求道具 · 可切到"+s.key;
                case CHALLENGE:return "竞赛大厅 · 每日挑战 → "+NAMES[s.job];
                case CHALLENGE_RACE:return "每日挑战 · 可选"+NAMES[s.job];
                case COURSE:return "每日竞赛 · 持有 "+s.value+" 张券 · 目标"+s.key;
                case EXTREME:return s.key+" · 已通关的 EXTREME";
                case RACE_CLOSE:return "每日竞赛 · 已看到参赛结果";
                case PICK_RUNNER:return "每日竞赛 · 可预览 "+s.value+" 分的选手";
                case RACE_DETAIL:case RUNNER:return s.key+" · 请从每日竞赛列表开始核对";
                case NO_TICKETS:return NAMES[s.job]+" · 券已用完";
                case EMPTY_RP:return "竞技场 · RP 已用完";
                case HOME:return "游戏主页 · "+NAMES[s.job]+"入口";
                case ARENA_RESULT:return "竞技场第 "+s.value+" 场 · 觀看結果";
                case SHARDS:return "所选版本碎片 · 持有 "+s.value;
                case LEGEND_CANCEL:return "传奇预览 · 版本未核实，只可取消";
                case LEGEND_SAMPLE:return "传奇竞赛详情 · 请核对版本";
                case LEGEND_OPEN:return "传奇对手页 · 挑战券 1/1";
                case SKIP:return s.key+" · 计划用 "+s.value+" 张券";
                case WRONG_RACE:return "当前赛事不符合选择 · 目标"+s.key;
                case CLAIM:return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(s.value)]+" · 全部领取";
                case MAIL_MORE:return "已核对上批回执 · 邮箱还有礼物可领";
                case PICK:case SOLD:return "限时特卖 · 商品列表";
                case ITEM:return "社团 · 已找到"+s.key;
                default:return NAMES[s.job]+" · "+(s.type>=TRIALS ? s.key : "已识别页面");
            }
        }
        if (panels(image,reader).resultDialog()!=null) return "参赛结果 · 合计报酬";
        if (panels(image,reader).batchDialog())
            return "一并参赛 · 这里没有赛名，请从每日竞赛列表开始";
        int tab=RewardReader.current(image,reader);
        if (tab>=0) return RewardPolicy.NAMES[tab]+"页";
        if (DailyHome.locate(image,reader,RACE,false)!=null) return "游戏主页";
        if (!LegendReader.card(image,reader).isEmpty()) return "每日传奇 · 对手页";
        if (LegendReader.read(image,reader)!=null) return "每日传奇 · 竞赛详情";
        DailyShortcut.Frame team=StadiumReader.read(image,reader,stamp,true);
        if (team!=null) return "竞技场第 "+team.raceNumber()+" 场";
        return "";
    }

    private int routeJob() {
        if (waitingJelly || flow.race.active() && enabled(RACE) || flow.attempted!=0 || flow.choosingItem || !flow.legendCourse.isEmpty() ||
                flow.legendEntered || flow.arena.inProgress()) return -1;
        for (int i:ORDER) if (enabled(i) && DailyNavigation.routable(i)) {
            if (i==SHOP && !flow.routeSale) continue;
            if (i==LEGEND && (met || p.getLong("legendAttemptDay",-1)>=day)) continue;
            return (flow.routes & 1<<i)==0 || flow.retryReady(i,android.os.SystemClock.elapsedRealtime()) ? i : -1;
        }
        return -1;
    }

    private Step fromHome(Bitmap image,Ocr reader,int job) throws Exception {
        boolean mail=job==REWARD && (allowed() & ~flow.claimed)==4;
        int[] at=DailyHome.locate(image,reader,job,mail);
        if (job==SHOP) return at==null ? null : DailyPanels.storeStep(at[0]==0 ? NO_SALE : SHOP_LIST);
        // Also valid on restart after today's request has already been reserved.
        if (at==null && !enabled(CLUB) && !awaitingHome() &&
                (job==ARENA || job==LEGEND || job==RACE) &&
                panels(image,reader).clubRaceTab()) at=DailyHome.raceTab(image,reader,job);
        int retry=(flow.routes & 1<<job)==0 ? 0 : 1;
        return at==null ? null : new Step(HOME,job,at[0],at[1],retry,NAMES[job]);
    }

    static DailyPanels panels(Bitmap image,Ocr reader) {
        return new DailyPanels(image::getPixel,(x,y,r,b)->reader.readEvent(image,x,y,r,b),
                (x,y,r,b)->reader.readCaption(image,x,y,r,b));
    }

    Screen read(Bitmap image,Ocr reader,long stamp) throws Exception {
        Screen result=fast(image,reader,stamp);
        if (result.step!=null || result.checked || result.recordFading || !result.source.isEmpty() || result.page!=null) return result;
        // Probe the full screen only on repeated misses. Do not continually run
        // a detector during animations. A proposed close needs a second fresh scan.
        if (!inspectNext && !flow.checkingNotice() && unknown%6!=2) return result;
        inspectNext=false;
        DailyRecovery page=reader.inspect(image,stopLeft);
        result.checked=true;
        result.reason=page.reason();
        int y=page.closeY(),job=routeJob();
        if (job>=0 && y>0 && !missions.active() && !leavingMissions) {
            Step close=page.close(job,light(image,265,y) && light(image,454,y));
            if (flow.eligible(close,DailyDialog.read(p),allowed())) result.step=close;
        }
        return result;
    }
    private static boolean light(Bitmap b,int x,int y) {
        int c=b.getPixel(x,y);
        return (c>>16&255)>216 && (c>>8&255)>216 && (c&255)>216;
    }

    static Step openingNotice(Bitmap image,DailyPanels panels,int job) throws Exception {
        if (panels.passReminder()) return DailyRecovery.passReminder(job);
        if (panels.premiumInvitation()) return DailyRecovery.declinePass(job);
        if (panels.drawReminder()) return DailyRecovery.drawReminder(job);
        if (light(image,265,1180) && light(image,454,1180)) {
            if (panels.datedNotice()) return new Step(CLOSE_NOTICE,job,360,1180,0,"公告");
            if (panels.failedNotice()) return DailyRecovery.failedNotice(job);
        }
        return null;
    }

    private boolean consent(DailyChecklist d) {
        return autoSmall && d.day==day && d.pending(ARENA) && d.limited &&
                d.budget==smallBudget && d.goal==arenaGoal &&
                p.getBoolean("arenaUseSmall",false) && p.getBoolean("arenaAutoSmall",false);
    }

    // Never use the generic dialog closer or a background control during a refill.
    private Screen supply(Bitmap image,Ocr reader,Screen result) throws Exception {
        result.checked=true;
        result.reason=hint();
        DailyChecklist d=DailyDialog.read(p);
        if (!enabled(ARENA) || flow.pendingClaim!=0 || flow.attempted!=0 || flow.choosingItem) return result;
        if (!autoSmall) {
            // In manual mode allow only a verified return to the lobby with usable RP.
            Step lobby=ArenaScreen.read(image,reader,flow.arena,loadout,arenaIcons);
            if (lobby!=null && lobby.type==MATCH) result.step=lobby;
            return result;
        }
        if (!consent(d)) return result;
        if (!flow.arena.restoring()) {
            Step lobby=ArenaScreen.read(image,reader,flow.arena,loadout,arenaIcons);
            if (lobby!=null && lobby.type==MATCH) result.step=lobby;
            if (lobby!=null && lobby.type==EMPTY_RP && "RP".equals(lobby.key) &&
                    ArenaRefill.emptyBar(image.getWidth(),image.getHeight(),image::getPixel,
                            (x,y,r,b)->reader.readCaption(image,x,y,r,b))) result.step=ArenaRound.openRp();
            return result;
        }
        ArenaRefill.Evidence e=ArenaRefill.read(image.getWidth(),image.getHeight(),image::getPixel,
                (x,y,r,b)->reader.readEvent(image,x,y,r,b),(x,y,r,b)->reader.readCaption(image,x,y,r,b));
        if (e==null) return result;
        Step step=null;
        if (e.type==ArenaRefill.LIST) step=ArenaRound.selectSmall(e.before);
        if (e.type==ArenaRefill.CONFIRM && e.before-e.after==1) step=ArenaRound.restoreOne(e.before);
        if (e.type==ArenaRefill.RECEIPT && e.before-e.after==1) step=ArenaRound.closeReceipt(e.after);
        if (step!=null && step.x==e.x && step.y==e.y && flow.arena.accepts(step,d)) result.step=step;
        return result;
    }

    private Screen fast(Bitmap image,Ocr reader,long stamp) throws Exception {
        Screen result=new Screen();
        if (waitingJelly) return supply(image,reader,result);
        int job=routeJob();
        DailyPanels panels=panels(image,reader);
        DailyRecovery.DateNotice date=DailyRecovery.dateNotice(image.getWidth(),image.getHeight(),image::getPixel,
                (x,y,r,b)->reader.readCaption(image,x,y,r,b));
        if (date!=DailyRecovery.DateNotice.NONE) {
            result.checked=true;
            Step change=date==DailyRecovery.DateNotice.RETURN_TITLE ?
                    DailyRecovery.returnTitle(job) : DailyRecovery.dateChange(job);
            if (date!=DailyRecovery.DateNotice.CHECK && job>=0 && flow.beforeFirstJob() &&
                    flow.eligible(change,DailyDialog.read(p),allowed())) result.step=change;
            else result.reason="日期或资料更新，需核对当前日期和日常进度";
            return result;
        }
        if (flow.cancellingOrder()) {
            // Do not scan the background or route back into checkout.
            result.checked=true;
            result.reason=hint();
            if (flow.shopStep==SHOP_CANCEL) {
                if (panels.saleBackAfterCancel()) result.step=DailyPanels.storeStep(SHOP_RETURN);
            } else if (exitOrder!=null && panels.saleCancelPrompt()) {
                result.prompt=ShopReader.exitCandidate(image,reader);
                if (exitOrder.ownsPrompt(result.prompt)) result.step=DailyFlow.cancelOrder();
                else result.reason="无法确认是本次特卖的商品和金额，未点取消";
            }
            return result;
        }
        if (job>=0 && flow.beforeFirstJob()) {
            if(panels.downloadTimeout()) {
                result.checked=true;
                result.step=flow.downloadRetry(job);
                if(result.step==null) {
                    result.reason="追加资料下载超时，未见可接续的新进度或已达到重试上限，请检查网络";
                    result.clientUpgrade=true;
                }
                return result;
            }
            result.reason=panels.clientUpgrade() ? "游戏要求更新版本，请更新游戏后继续日常" : panels.downloadReason();
            if (!result.reason.isEmpty()) {
                result.checked=result.clientUpgrade=true;
                return result;
            }
        }
        result.source=DailyNavigation.title(image.getWidth(),image.getHeight(),image::getPixel,
                (x,y,r,b)->reader.read(image,x,y,r,b));
        if (result.title()) {
            if (DailyNavigation.START.equals(result.source) && job>=0 && flow.canStart(job))
                result.step=DailyNavigation.start(job);
            return result;
        }
        if (flow.atOrderEntry() && (original & 1<<SHOP)!=0 &&
                panels.saleCancelPrompt()) {
            result.checked=true;
            result.reason="已在兑换确认页，未操作。请先取消并回主页";
            result.step=DailyFlow.oldOrder();
            return result;
        }
        if (job>=0 && flow.beforeFirstJob()) {
            Step notice=openingNotice(image,panels,job);
            if (notice!=null) {
                result.checked=true;
                if (flow.eligible(notice,DailyDialog.read(p),allowed())) result.step=notice;
                else result.reason=notice.key+"仍在，未重复点击关闭";
                return result;
            }
        }
        Step gift=null;
        if (job>=0 && flow.beforeFirstJob()) {
            if (panels.loginReceipt()) gift=DailyPanels.loginGift(job);
            else if (panels.loginCalendar()) gift=DailyPanels.loginCalendar(job);
            else gift=panels.trailer(job);
        }
        if (gift!=null) {
            result.checked=true;
            if (flow.eligible(gift,DailyDialog.read(p),allowed())) result.step=gift;
            else result.reason=flow.exhaustedLoginPage(gift.value)
                    ? gift.key+"后仍未离开，等待游戏响应"
                    : "已点登录快进，等待游戏响应";
            return result;
        }
        if (panels.storyPanel()) {
            result.checked=true;
            Step close=DailyPanels.closeStory();
            if (enabled(ARENA) && !waitingJelly && !missions.active() &&
                    flow.eligible(close,DailyDialog.read(p),allowed()) && panels.storyText()) {
                result.step=close;
            } else result.reason="故事开放提示 · 等待核对或关闭";
            return result;
        }
        int offer=panels.saleNotice();
        if (offer>0) {
            // A modal owns the whole frame. Never match the blurred page behind it.
            boolean payout=panels.arenaPayout();
            if (enabled(ARENA) && (payout || flow.arena.inProgress())) {
                Step later=new Step(LATER,ARENA,199,833,0,payout ? "竞技场特卖提醒" : "跳过本次特卖提醒");
                if (flow.eligible(later,DailyDialog.read(p),allowed())) result.step=later;
            } else if (!waitingJelly && !missions.active() && !leavingMissions && leavePreview.isEmpty()) {
                Step next=flow.offer(job,offer);
                if (next!=null && enabled(next) && flow.eligible(next,DailyDialog.read(p),allowed())) result.step=next;
            }
            if (result.step==null) {result.checked=true;result.reason="特卖提醒 · 上一步未核实，未重复点击";}
            return result;
        }
        if ((!leavePreview.isEmpty() || previewCancelled) && job>=0 && flow.canReturn(job) &&
                DailyNavigation.homeIcon(image::getPixel)) {
            String card=LegendReader.card(image,reader);
            if (!card.isEmpty() && (previewCancelled || leavePreview.equals(card))) {
                result.step=DailyNavigation.home(job,DailyNavigation.LEGEND_CARD);
                return result;
            }
        }
        if (job>=0) {
            Step dismiss=panels.unread(job);
            if (dismiss!=null && flow.eligible(dismiss,DailyDialog.read(p),allowed())) {
                result.step=dismiss;
                return result;
            }
        }
        if (flow.legendEntered && enabled(LEGEND)) {
            DailyLegend run=flow.legendRun;
            if (run!=null && age(enteredAt)<180000) {
                result.step=run.read(panels,run.viewing() ? LegendReader.viewResult(image,reader) : "");
            }
            return result;
        }
        if (flow.routeSale && enabled(SHOP) && (flow.leavingSale() || flow.shopStep!=0 ||
                job>=0 && flow.canReturn(SHOP) && flow.pendingClaim==0 && !waitingJelly)) {
            result.step=panels.store(flow);
            if (result.step!=null && result.step.type==SHOP_CLOSE) {
                result.prompt=ShopReader.exitCandidate(image,reader);
                if (exitOrder==null || !exitOrder.ownsReceipt(result.prompt)) {
                    result.checked=true;
                    result.step=null;
                    result.reason="回执与本单商品或金额未核对，未关闭、未重买";
                    return result;
                }
            }
            if (result.step!=null || flow.leavingSale()) {
                if (result.step==null) {result.checked=true;result.reason=hint();}
                return result;
            }
            if (flow.shopStep!=0) {
                if (flow.shopStep==SHOP_OPEN) readSale(result,image,reader);
                return result;
            }
        }
        // Resolve known confirmations before looking for the next task behind a modal.
        if (enabled(REWARD) && flow.attempted==0 && !flow.arena.inProgress() &&
                !flow.choosingItem && !waitingJelly && !flow.legendEntered && flow.legendCourse.isEmpty()) {
            if (flow.pendingClaim!=0 || flow.beforeFirstJob()) {
                if (!flow.mailReceipt) result.step=panels.rewardReceipt(flow.pendingClaim);
                if (result.step!=null) return result;
                if (flow.pendingClaim==4) {
                    Step mail=flow.mailReceipt ? panels.afterMailReceipt() : panels.gifts();
                    if (mail!=null && (mail.type==MAIL_EMPTY || mail.type==MAIL_MORE)) {result.step=mail;return result;}
                    if (mail!=null && mail.type==CLAIM) {
                        result.checked=true;
                        result.reason="邮箱仍有礼物，上批缺少回执，请在助手核对领取";
                        return result;
                    }
                }
                if (flow.pendingClaim!=0 && job==REWARD) {
                    result.checked=true;
                    result.reason="领取待核对 · 请核对回执或在助手登记";
                    return result;
                }
            }
            if (flow.pendingClaim==0 && flow.mailReturning && !flow.mailOpened) {
                int[] pos=DailyHome.locate(image,reader,REWARD,true);
                if (pos!=null) result.step=DailyPanels.rewardNav(MAIL_OPEN,4);
                return result;
            }
            int remaining=flow.pendingClaim==0 ? allowed() & ~flow.emptyPages : 0;
            if ((remaining & 4)!=0) {
                result.step=panels.gifts();
                if (result.step!=null) return result;
            }
            int tab=MissionCards.tab(image,reader);
            if (flow.pendingClaim==0 && tab>=0 && (job==REWARD || job<0 && ((flow.routes & 1<<REWARD)!=0 || flow.mailOpened))) {
                result.step=panels.task(tab,remaining);
                if (result.step==null && (remaining & 1<<tab)!=0) {
                    RewardPolicy.Frame match=MissionCards.claim(image,reader,tab);
                    if (match!=null) result.step=new Step(CLAIM,REWARD,match.x,match.y,1<<tab,RewardPolicy.MODES[tab]);
                }
                return result;
            }
        }
        if (flow.canCloseRace()) {
            result.step=panels.resultDialog();
            if (result.step==null && flow.checkingBill()) {
                result.step=panels.raceReceipt(flow.race,flow.priorRemaining);
            }
            if (result.step!=null) return result;
        }
        if (flow.waitingFor(CLUB) || flow.recheckClub()) {
            Step receipt=panels.clubReceipt(request);
            if (flow.waitingFor(CLUB) || receipt!=null && receipt.type==SENT) {
                result.step=receipt;
                return result;
            }
        }
        if (flow.waitingFor(RACE)) {
            result.step=panels.raceReceipt(flow.race);
            return result;
        }
        if (leavingMissions && job>=0) {
            result.step=fromHome(image,reader,job);
            return result;
        }
        // After a tab switch, only the original job's verified lobby entry is admissible.
        if (flow.awaitingHome()>=0) {
            if (job==flow.awaitingHome()) result.step=fromHome(image,reader,job);
            return result;
        }
        if (enabled(EVENT) && !flow.arena.inProgress() && !flow.choosingItem && !flow.legendEntered &&
                flow.legendCourse.isEmpty() && flow.attempted==0 && !waitingJelly && !(flow.race.active() && enabled(RACE))) {
            result.page=MissionCards.scan(image,reader,p.getBoolean("eventSpecial",false));
            if (result.page!=null || missions.active()) {
                result.step=missions.next(result.page);
                return result;
            }
        }
        result.source=DailyNavigation.source(image.getWidth(),image.getHeight(),image::getPixel,
                (x,y,r,b)->reader.readEvent(image,x,y,r,b));
        if (!result.source.isEmpty()) {
            if (job>=0 && flow.canReturn(job)) result.step=DailyNavigation.home(job,result.source);
            return result;
        }
        if (job>=0 && flow.canReturn(job) && job!=EVENT && job!=REWARD && MissionCards.tab(image,reader)>=0) {
            result.step=DailyNavigation.home(job,DailyNavigation.TASKS);
            return result;
        }
        if (job>=0 && job!=ARENA && flow.canReturn(job) && DailyNavigation.homeIcon(image::getPixel)) {
            Step lobby=ArenaScreen.read(image,reader,flow.arena,0,null);
            if (lobby!=null && (lobby.type==EMPTY_RP || lobby.type==MATCH)) {
                result.step=DailyNavigation.home(job,(visited & 1<<ARENA)!=0 ? DailyNavigation.TEAM : DailyNavigation.TEAM_LOBBY);
                return result;
            }
        }
        if (flow.choosingItem) {
            if (ClubReader.confirmRequest(image,reader,request))
                result.step=new Step(SEND,CLUB,517,832,0,request);
            return result;
        }
        if ((job==EVENT || job==REWARD || job==SHOP) && !enabled(CLUB) && flow.canReturn(job) && panels.clubHome()) {
            result.step=DailyNavigation.home(job,DailyNavigation.SOCIETY);
            return result;
        }
        if (job>=0 && job!=RACE && flow.canReturn(job) && DailyNavigation.homeIcon(image::getPixel)) {
            if (panels.canLeaveRace()) {
                result.step=DailyNavigation.home(job,(visited & 1<<RACE)!=0 ? DailyNavigation.DAILY : DailyNavigation.COURSES);
                return result;
            }
            if (job!=LEGEND) {
                Step lobby=panels.menu(RACE);
                if (lobby!=null && (lobby.type==CHALLENGE_RACE || job!=ARENA)) {
                    result.step=DailyNavigation.home(job,lobby.type==CHALLENGE_RACE ?
                            DailyNavigation.CHALLENGE_MENU : DailyNavigation.HUB);
                    return result;
                }
            }
        }
        if (enabled(RACE) && flow.race.active() && !flow.race.billed()) {
            result.step=panels.race(flow.race);
            return result;
        }
        if (enabled(ARENA) && !flow.legendEntered && !waitingJelly) {
            int record=ArenaRecord.read(image.getWidth(),image.getHeight(),image::getPixel,
                    (x,y,r,b)->reader.readEvent(image,x,y,r,b));
            if (record!=ArenaRecord.NONE) {
                if (record==ArenaRecord.READY) result.step=ArenaRecord.step();
                else {
                    result.recordFading=true;
                    result.reason="新高分 · 等待 TAP 亮起";
                }
                return result;
            }
            Step match=ArenaScreen.read(image,reader,flow.arena,loadout,arenaIcons);
            if (match!=null) {result.step=match;return result;}
            if (!flow.arena.entryIssue.isEmpty()) {
                entryCheck(flow.arena.entryIssue);
                result.checked=true;
                result.reason="竞技场 · "+flow.arena.entryIssue+"，未参赛";
                return result;
            }
            // Never dispatch unrelated jobs or generic OCR buttons mid-match.
            if (flow.arena.inProgress()) {
                if (!flow.arena.autoShort) {
                    result.arena=StadiumReader.read(image,reader,stamp,true);
                    if (result.arena!=null) result.step=new Step(ARENA_RESULT,ARENA,StadiumReader.RESULT_X,
                            StadiumReader.RESULT_Y,result.arena.raceNumber(),"stadium");
                }
                return result;
            }
        }
        if (flow.attempted==0 && !flow.legendEntered && !waitingJelly) {
            if (enabled(CLUB)) {
                result.step=panels.club(request.endsWith(ClubReader.SHOES));
                if (result.step!=null) return result;
            }
            int challenge=enabled(RACE) ? RACE : enabled(LEGEND) && !met && p.getLong("legendAttemptDay",-1)<day ? LEGEND : -1;
            if (challenge>=0) {
                result.step=panels.hub(challenge);
                if (result.step!=null) return result;
                if (challenge==RACE) {
                    result.step=panels.race(flow.race);
                    if (result.step!=null) return result;
                }
            }
        }
        if (enabled(LEGEND) && !flow.legendEntered && !met && p.getLong("legendAttemptDay",-1)<day) {
            if (flow.legendCourse.isEmpty()) {
                if ((job==LEGEND || flow.inChallenge(LEGEND)) && flow.gridVenue.isEmpty()) {
                    result.step=DailyLegend.grid(panels,legend,grade);
                    if (result.step!=null) return result;
                }
                String course=LegendReader.card(image,reader);
                if (!course.isEmpty() && (approved==null || approved.sample.course.equals(course))) {
                    result.step=new Step(LEGEND_OPEN,LEGEND,145,688,0,course);
                    return result;
                }
            }
            LegendTarget.Frame sample=LegendReader.read(image,reader);
            boolean more=enabled(REWARD) || flow.routeSale && enabled(SHOP) || enabled(ARENA) ||
                    enabled(CLUB) || enabled(RACE) || enabled(EVENT);
            boolean fresh=flow.legendCourse.isEmpty() && flow.gridVenue.isEmpty() && flow.beforeFirstJob();
            boolean preview=DailyLegend.preview(panels);
            if (preview || !flow.legendCourse.isEmpty())
                result.legendCheck=sample==null ? "detail missing" : "detail read";
            if (sample!=null) {
                String button=LegendReader.button(image);
                result.venue=panels.label(248,208,491,267);
                boolean identity=!button.isEmpty() && legend.startsWith(sample.name+"［") &&
                        result.venue.matches("[一-鿿ぁ-ヿA-Za-z0-9·・]{2,22}") &&
                        (flow.gridVenue.isEmpty() || flow.gridVenue.equals(result.venue));
                boolean sameCourse=flow.legendCourse.equals(sample.course);
                result.legendCheck=button.isEmpty() ? "button" : !legend.startsWith(sample.name+"［") ? "name" :
                        !identity ? "venue" : !sameCourse && !fresh ? "course" : approved==null ? "preview" : "bound";
                if (identity && approved==null && (sameCourse || fresh)) {
                    boolean leave=more && (sameCourse || preview);
                    result.step=new Step(LEGEND_SAMPLE,LEGEND,leave?204:0,leave?1180:0,0,sample.course);
                } else if (identity && approved!=null && approvedButton.equals(button) &&
                        age(legendOpened)<14000 && sameCourse) {
                    result.step=new Step(LEGEND_ENTER,LEGEND,519,1182,1,sample.course);
                }
                if (result.step!=null) {
                    result.sample=sample;
                    result.button=button;
                    return result;
                }
            }
            // A failed costume match must never turn into a race. A verified Cancel
            // can release the remaining jobs without approving or saving a costume.
            if (preview || !flow.legendCourse.isEmpty()) {
                result.checked=true;
                result.reason=sample==null ? "传奇详情 · 角色或赛道未读全" : "传奇详情 · 版本或场次未核实";
                Step cancel=DailyLegend.cancelPreview();
                if (!preview) result.reason="传奇详情 · 等待确认取消按钮";
                if (preview && more && !waitingJelly && !missions.active() && (fresh || !flow.legendCourse.isEmpty()) &&
                        flow.eligible(cancel,DailyDialog.read(p),allowed())) result.step=cancel;
                return result;
            }
        }
        if (enabled(SHOP) && saleMode>0) {
            int[] choice=ShopReader.pick(image,reader,saleMode & ~flow.picked,products);
            if (choice!=null) {
                result.step=new Step(PICK,SHOP,611,choice[1],1<<choice[0],SaleItems.LABELS[choice[0]]+" · "+choice[2]);
                return result;
            }
        } else if (enabled(SHOP) && flow.routeSale && flow.pendingClaim==0 && !waitingJelly &&
                flow.canReturn(SHOP) && readSale(result,image,reader)) return result;
        if (enabled(ARENA)) {
            result.arena=StadiumReader.read(image,reader,stamp,true);
            if (result.arena!=null) {
                result.step=new Step(ARENA_RESULT,ARENA,StadiumReader.RESULT_X,StadiumReader.RESULT_Y,result.arena.raceNumber(),"stadium");
                return result;
            }
        }
        if (enabled(REWARD) && (job==REWARD || job<0)) {
            int index=RewardReader.current(image,reader);
            if (index==2 || flow.pendingClaim!=0) return result; // Mail is only actionable through gifts().
            if (index>=0 && (allowed() & 1<<index)!=0) {
                String mode=RewardPolicy.MODES[index];
                RewardPolicy.Frame match=RewardReader.read(image,reader,mode);
                if (match!=null) result.step=new Step(CLAIM,REWARD,match.x,match.y,1<<index,mode);
                else {
                    for (String line:DailyTextReader.lines(image,reader)) {
                        if (DailyFlow.normalize(line).matches("(目前|現在|尚)?(沒有|無|沒有可|無可)(可領取的|領取的|可收取的)?(任務獎勵|獎勵|禮物)[。!！]?"))
                            result.step=new Step(RECEIVED,REWARD,0,0,1<<index,mode);
                    }
                }
                return result;
            }
        }
        if (enabled(CLUB) && (flow.attempted & 1<<CLUB)==0) {
            int row=ClubReader.requestRow(image,reader,request);
            if (row>=0) {result.step=new Step(ITEM,CLUB,328,row,0,request);return result;}
        }
        if (job>=0) {
            result.step=fromHome(image,reader,job);
            if (result.step!=null) return result;
        }
        if (!enabled(LEGEND) && !enabled(RACE) && !enabled(ARENA) && flow.attempted==0) return result;
        List<String> rows=DailyTextReader.lines(image,reader,enabled(LEGEND) ? legend : "",enabled(RACE));
        if (enabled(LEGEND)) {
            int amount=fragments(legend,rows);
            if (amount>=0) {result.step=new Step(SHARDS,LEGEND,0,0,amount,legend);return result;}
        }
        if (enabled(ARENA)) {
            String title=ArenaRound.clean(reader.readEvent(image,244,41,476,88));
            if (title.isEmpty()) title=ArenaRound.clean(reader.readEvent(image,9,7,180,51));
            if (title.equals("隊伍競技場結果")) {
                Step receipt=new Step(RESULT,ARENA,0,0,0,title);
                if (flow.arena.accepts(receipt,DailyDialog.read(p))) {result.step=receipt;return result;}
            }
        }
        for (String line:rows) {
            String v=DailyFlow.normalize(line);
            if (enabled(ARENA) && v.matches("(隊伍)?競技場(比賽|競賽)?結果"))
                result.step=new Step(RESULT,ARENA,0,0,0,v);
            if (enabled(ARENA) && !waitingJelly && v.matches("RP(不足|已用完)[。!！]?"))
                result.step=new Step(EMPTY_RP,ARENA,0,0,0,v);
        }
        return result;
    }

    private boolean readSale(Screen result,Bitmap image,Ocr reader) throws Exception {
        ShopPolicy.Frame sale=ShopReader.read(image,reader);
        if (sale==null || sale.stage!=ShopPolicy.Stage.EMPTY) return false;
        result.shop=sale;
        result.step=new Step(SOLD,SHOP,0,0,0,"coins");
        return true;
    }

    // The OCR self-test can describe a detached dialog. It cannot issue an executable Step.
    static int previewTickets(Bitmap image,Ocr reader,List<String> rows,boolean support,int requested) throws Exception {
        String title=DailyFlow.normalize(reader.readEvent(image,269,42,451,88));
        return title.equals("每日競賽") ? ticketBatch(rows,support,requested) : -1;
    }

    private static long age(long at) {return at==0 ? Long.MAX_VALUE : android.os.SystemClock.elapsedRealtime()-at;}

    void recheckHome() {
        interrupted();
        inspectNext=true;
        waiting="重新检查主页和弹窗";
    }

    void interrupted() {
        recognized();
        firstPrompt=null;
        pendingLegend=null;
        stadiumFirst=null;
        flow.interrupted();
    }

    boolean pair(Screen screen,long captured,long now) {
        if (screen.recordFading) {
            pendingLegend=null;
            stadiumFirst=null;
            flow.recordFaded(captured,now);
            return false;
        }
        Step s=screen.step;
        boolean matched=flow.pair(s,DailyDialog.read(p),allowed(),captured,now);
        if (s!=null && (s.type==ENTRY_CANCEL || s.type==LINEUP_BACK || s.type==ARENA_JOIN || s.type==LINEUP)) {
            entryCheck(matched ? "" : !flow.eligible(s,DailyDialog.read(p),allowed()) ? "参赛步骤或余额不符" :
                    now-captured>1800 ? "参赛画面过期" : "等待参赛复核");
        }
        ShopPolicy.Frame previous=firstPrompt;
        firstPrompt=screen.prompt;
        if (s!=null && s.type==SHOP_CANCEL)
            return matched && exitOrder!=null && exitOrder.cancelPair(previous,screen.prompt);
        if (s!=null && s.type==SHOP_CLOSE)
            return matched && exitOrder!=null && exitOrder.receiptPair(previous,screen.prompt);
        if (screen.sample!=null) {
            LegendTarget.Verdict verdict=LegendTarget.compare(approved,pendingLegend,screen.sample);
            matchedLegend=verdict==LegendTarget.Verdict.MATCH && matched ? screen.sample : null;
            pendingLegend=screen.sample;
            boolean same=screen.button.equals(pendingButton) && screen.venue.equals(pendingVenue);
            pendingVenue=screen.venue;
            pendingButton=screen.button;
            return matched && same && s!=null && (s.type==LEGEND_SAMPLE && verdict==LegendTarget.Verdict.UNBOUND ||
                    s.type==LEGEND_ENTER && verdict==LegendTarget.Verdict.MATCH);
        }
        pendingLegend=null;
        if (screen.arena!=null) {
            DailyShortcut.Frame first=stadiumFirst;
            stadiumFirst=screen.arena;
            return matched && first!=null && stadium.decide(first,screen.arena)==DailyShortcut.Action.VIEW_RESULT;
        }
        stadiumFirst=null;
        return matched;
    }

    String missionResult(Context c,Screen screen) {
        missions.accept(screen.step,screen.page);
        int n=missions.book.items.size();
        if (n>0) {
            String data=missions.book.text();
            DailyScanDialog.store(DailyScanDialog.TASKS,data,c);
            p.edit().putString("autoMissions",data).putLong("autoScanDay",day)
                    .putBoolean("autoScanPartial",!missions.finished || missions.partial).apply();
        }
        if (missions.finished) {
            if (n==0) p.edit().putString("autoMissions","").putLong("autoScanDay",day)
                    .putBoolean("autoScanPartial",true).apply();
            if (n==0 || missions.partial) review|=1<<EVENT;
            complete(EVENT);
            leavingMissions=routeJob()>=0;
            return n==0 ? "未读到活动进度，待核对" :
                    (missions.partial?"部分活动待核对 · 已读 ":"活动 · 已读 ")+n+" 条，回「查看活动」核对";
        }
        return screen.step.type==EVENT_LIMITED ? "正在打开限定活动" : "活动 · 已读 "+n+" 条";
    }

    boolean reserve(Step step,Screen screen) {
        if (step.type==DOWNLOAD_RETRY &&
                (screen==null || !screen.checked || screen.step!=step || step.job!=routeJob() ||
                 !flow.eligible(step,DailyDialog.read(p),allowed())))return false;
        if (step.type==REWARD_CLOSE && (screen==null || screen.step!=step ||
                DailyLedger.open(p,day)!=step.value)) return false;
        if ((step.type==SHOP_CANCEL || step.type==SHOP_RETURN && flow.cancellingOrder()) &&
                (screen==null || !screen.checked || screen.step!=step || !enabled(step) ||
                 !flow.cancellingOrder() || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==CLOSE_NOTICE && step.value!=0 &&
                (screen==null || !screen.checked || screen.step!=step)) return false;
        if (step.type>=EVENT_LIMITED && step.type<=EVENT_EXIT && (!step.same(missions.next(screen.page)) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==HOME) {leavingMissions=false;leavePreview="";previewCancelled=false;}
        if ((step.type==LOGIN_GIFT || step.type==UNREAD_CANCEL || step.type==START_TITLE || step.type==CLOSE_NOTICE || step.type==RETURN_HOME || step.type==HOME) &&
                (step.job!=routeJob() || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if ((step.type==OFFER_OPEN || step.type==OFFER_CANCEL) &&
                (!enabled(step) || !step.same(flow.offer(routeJob(),step.value)) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if ((step.type==SHOP_SOLD_OUT || step.type>=SHOP_LIST && step.type<=SHOP_RETURN) &&
                (!enabled(step) || !flow.eligible(step,DailyDialog.read(p),allowed()) || !flow.routeSale)) return false;
        if ((step.type==MAIL_EMPTY || step.type==RACE_CLOSE || roster(step.type) || step.type>=TASK_TAB && step.type<=NO_EVENT_TAB) &&
                (!enabled(step) || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==LEGEND_CANCEL && (screen==null || !screen.checked || screen.step!=step ||
                !enabled(step) || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==STORY_CLOSE && (screen==null || !screen.checked || screen.step!=step ||
                !enabled(step) || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==LATER && !flow.arena.accepts(step,DailyDialog.read(p))) return false;
        if (step.type>=CLUB_OPEN && step.type<=FEWER && !flow.eligible(step,DailyDialog.read(p),allowed())) return false;
        if (step.type==CLUB_TAB && (step.x==195)!=request.endsWith(ClubReader.SHOES)) return false;
        if (step.type==SKIP && (!enabled(RACE) || !flow.race.active() || !flow.race.accepts(step) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==MAIL_MORE && (screen==null || screen.step!=step || !enabled(REWARD) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()) || !DailyLedger.nextBatch(p,day))) return false;
        if (step.type==CLAIM && (screen==null || screen.step!=step || !enabled(REWARD) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()) ||
                !DailyLedger.reserve(p,day,step.value))) return false;
        if (step.type==SUPPLY && (step.value&loadout)==0) return false;
        if (step.type==ARENA_JOIN && (!flow.arena.picking() || flow.arena.picked()!=loadout)) return false;
        if ((step.type==ENTRY_CANCEL || step.type==LINEUP_BACK) && (screen==null || screen.step!=step ||
                !enabled(ARENA) || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==RP_OPEN || step.type==RP_SELECT || step.type==RP_RECEIPT || step.type==ARENA_REFILL) {
            DailyChecklist d=DailyDialog.read(p);
            if (!waitingJelly || screen==null || !screen.checked || screen.step!=step ||
                    !enabled(ARENA) || !consent(d) || !flow.eligible(step,d,allowed())) return false;
            if (step.type==RP_RECEIPT) {
                if (p.getLong("arenaPendingSmall",-1)!=day ||
                        !p.edit().remove("arenaPendingSmall").commit()) return false;
                waitingJelly=false;
            } else if (p.getLong("arenaPendingSmall",-1)==day) return false;
        }
        if (step.type==ARENA_REFILL) {
            if (!waitingJelly || !autoSmall || !flow.arena.restoring()) return false;
            DailyChecklist d=DailyDialog.read(p);
            if (d.day!=day || !p.getBoolean("arenaUseSmall",false) || !flow.arena.accepts(step,d) ||
                    p.getLong("arenaPendingSmall",-1)==day) return false;
            SharedPreferences.Editor reservation=p.edit().putLong("jobsDay",day).putInt("jobsDone",d.done)
                    .putInt("arenaRounds",d.rounds).putInt("arenaRefills",d.refills+1);
            reservation.putLong("arenaPendingSmall",day);
            if (!reservation.commit()) return false;
        }
        if (step.type==LEGEND_SAMPLE && (approved!=null || screen.sample==null || screen.sample!=pendingLegend ||
                !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==LEGEND_GRID && (!flow.eligible(step,DailyDialog.read(p),allowed()) || grade<1 || grade>4)) return false;
        if (step.type!=OFFER_CANCEL && flow.legendEntered && (flow.legendRun==null || !flow.legendRun.accepts(step) || age(enteredAt)>=180000 ||
                approved==null || p.getLong("legendAttemptDay",-1)!=day)) return false;
        if (step.type==LEGEND_OPEN) legendOpened=android.os.SystemClock.elapsedRealtime();
        if (step.type==LEGEND_ENTER) {
            if (age(legendOpened)>=14000 || met || approved==null || !step.key.equals(approved.sample.course)) return false;
            if (screen.sample==null || !screen.button.equals(approvedButton) || screen.venue.isEmpty() ||
                    !screen.venue.equals(pendingVenue) ||
                    matchedLegend!=screen.sample) return false;
            matchedLegend=null;
            flow.legendRun=new DailyLegend(screen.sample.name,screen.sample.course,screen.venue,flow.race.preferHigh);
            enteredAt=android.os.SystemClock.elapsedRealtime();
        }
        String key=step.type==LEGEND_ENTER ? "legendAttemptDay" : step.type==SEND ? "requestedDay" : step.type==SKIP ? "ticketsDay" : null;
        if (key!=null) {
            if (p.getLong(key,-1)>=day) return false;
            SharedPreferences.Editor reservation=p.edit().putLong(key,day);
            if (step.type==SEND) reservation.putString("requestedItem",request);
            if (step.type==SKIP) reservation.putString("ticketsTarget",flow.race.target)
                    .putInt("ticketsLimit",requested).putInt("ticketsCharge",step.value)
                    .putInt("ticketsBefore",flow.race.available());
            if (!reservation.commit()) return false;
        }
        if (step.type==PICK && (saleMode<=0 || step.x!=611 || step.y<500 || step.y>900 || (saleMode & step.value)==0)) return false;
        if (step.type==MATCH || step.type==ARENA_JOIN || step.type==ARENA_RESULT) waitingJelly=false;
        flow.submitted(step);
        if (step.type==PICK && flow.picked==saleMode) visited|=1<<SHOP;
        return true;
    }

    void observed(Context context,Step step) {
        started|=1<<step.job;
        if (step.type==SHOP_EXISTING) {
            review|=1<<SHOP;
            last="启动前已有兑换确认页，未操作。请取消并回主页再启动";
            return;
        }
        if (step.type==REWARD_CLOSE && (step.value==0 || step.value==4)) return;
        if (step.type==NO_SALE || step.type==SHOP_RETURN || step.type==SHOP_SOLD_OUT) {
            if (step.type==SHOP_RETURN && !flow.saleVerified) {
                review|=1<<SHOP;
                last=flow.reviewedBeforePayment() ? "特卖未兑换，已取消确认并点返回" :
                        "已离开兑换页，金额或商品待核对，未重复兑换";
            }
            if (step.type==SHOP_SOLD_OUT) {skipped|=1<<SHOP;last="特卖列表已兑换，本轮未购买";}
            if (step.type==NO_SALE) {skipped|=1<<SHOP;last="商店未见限定标志，本轮跳过";}
            complete(SHOP);
            return;
        }
        if (step.type==LEGEND_CANCEL) {
            previewCancelled=previewUnverified=true;
            review|=1<<LEGEND;
            complete(LEGEND);
            last="传奇版本待核对，已点取消，未用券";
            return;
        }
        if (step.type==LEGEND_SAMPLE) review|=1<<LEGEND;
        if (step.type==NO_TICKETS || step.type==SHARDS) skipped|=1<<step.job;
        if (step.type==UNVERIFIED) {
            // Release only this session's route. Keep the day reservation and
            // never persist a jobsDone bit for an action without a receipt.
            review|=1<<step.job;
            complete(step.job);
            last=NAMES[step.job]+" · 未读到回执，暂时跳过";
            return;
        }
        DailyChecklist d=DailyDialog.read(p);
        SharedPreferences.Editor e=p.edit();
        if (step.type==NO_EVENT_TAB) {
            flow.missingTabs|=step.value;
            flow.claimed|=step.value;
            flow.emptyPages|=step.value;
            last="任务页无单独活动标签";
            if ((flow.emptyPages & allowed())==allowed()) {
                if ((flow.emptyPages & ~flow.missingTabs)==0) skipped|=1<<REWARD;
                complete(REWARD);
            }
            return;
        }
        if (step.type==MAIL_EMPTY || step.type==RECEIVED || step.type==REWARD_CLOSE) {
            if (!DailyLedger.confirm(p,day,step.value)) {
                review|=1<<REWARD;
                complete(REWARD);
                last="领取回执未能保存，请手动核对";
                return;
            }
            flow.pendingClaim=0;
            flow.claimed|=step.value;
            flow.emptyPages|=step.value;
            last=RewardPolicy.NAMES[Integer.numberOfTrailingZeros(step.value)]+
                    (step.type==REWARD_CLOSE ? " · 已核对领取回执" : " · 暂无可领奖励");
            if ((flow.emptyPages & allowed())!=allowed()) return;
            if (flow.missingTabs!=0) {complete(REWARD);return;}
        } else if (step.type==LEGEND_SAMPLE) {
            LegendTargetDialog.remember(context,legend,pendingLegend,pendingButton);
            if (step.x!=0) leavePreview=step.key;
            complete(LEGEND);
            last="已读到 "+legend+" 的同名对手，次日 05:00 前可核对版本，未参赛";
            return;
        } else if (step.type==SHARDS) {
            context.getSharedPreferences("legend_shards",0).edit().putInt("have."+legend,step.value).putInt("atStars."+legend,grade).apply();
            last=legend+" · 持有 "+step.value;
            complete(LEGEND);
            return;
        } else if (step.type==RESULT || step.type==EMPTY_RP) {
            if (step.type==RESULT) {
                arenaSettled=true;
                flow.arena.submit(step);
                stadium=new DailyShortcut();
                stadiumFirst=null;
                e.putInt("arenaRounds",d.rounds+1);
                last="竞技场 · 今天已核对 "+(d.rounds+1)+" 轮，剩余 "+step.value+" RP";
                if (d.limited && d.rounds+1>=d.goal) complete(ARENA);
            } else {
                flow.arena.submit(step);
                boolean unresolved=p.getLong("arenaPendingSmall",-1)==day;
                boolean requested=d.limited && d.refills<d.budget && p.getBoolean("arenaUseSmall",false);
                boolean blocked=requested && (flow.pendingClaim!=0 || flow.attempted!=0 || flow.choosingItem);
                boolean refill=!unresolved && requested && !blocked && "RP".equals(step.key) &&
                        (!autoSmall || consent(d) && flow.eligible(ArenaRound.openRp(),d,allowed()));
                waitingJelly=refill;
                last=unresolved?"上次小果冻回执待核对，未重复使用":blocked?"还有未核对的任务，已跳过补给":refill ?
                        (autoSmall?"RP 用完，核对 1 RP 小果冻":"请手动补给后回竞技场大厅"):requested?
                        "补给条件未核实，已跳过补给":"RP 用完，等自然恢复";
                if (unresolved) review|=1<<ARENA;
                if (!refill) {
                    if (!arenaSettled) skipped|=1<<ARENA;
                    complete(ARENA);
                }
            }
            e.putLong("jobsDay",day).putInt("jobsDone",d.done).putInt("arenaRefills",d.refills).putBoolean("arenaEmpty",false).apply();
            return;
        } else last=step.type==NO_TICKETS ? (step.job==LEGEND ? "今日传奇券已用完" : "今日竞赛券已用完") : NAMES[step.job]+" · 已核对回执";
        e.putLong("jobsDay",day).putInt("jobsDone",d.done|(1<<step.job)).putInt("arenaRounds",d.rounds).putInt("arenaRefills",d.refills).apply();
        complete(step.job);
    }
}
