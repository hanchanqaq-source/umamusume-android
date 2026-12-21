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
    private DailyShortcut stadium=new DailyShortcut();
    private final LegendTarget approved;
    private final String approvedButton;
    private final int grade;
    private final boolean met;
    private boolean waitingJelly;
    private long legendOpened,enteredAt;
    private LegendTarget.Frame pendingLegend;
    private String pendingButton="";
    private final int original;
    private final int rewards;
    private final SharedPreferences p;
    int visited;
    private int started,review,skipped;
    private boolean arenaSettled;
    String report(String result) {
        int pending=review | flow.attempted;
        if (flow.picked!=0) pending|=1<<SHOP;
        String lines=DailyChecklist.runReport(original | visited,visited,started,pending,skipped,support);
        return lines.isEmpty() ? result : result+"\n"+lines;
    }
    String last="",waiting="";
    volatile boolean stopLeft;
    private int unknown;
    private String issue="";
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
        if (ClubRequestDialog.selected(c).isEmpty()) bits&=~(1<<CLUB);
        if (LegendTargetDialog.selected(c).isEmpty()) bits&=~(1<<LEGEND);
        if ((p.getInt("rewardMask",15)&15)==0) bits&=~(1<<REWARD);
        if (SaleDialog.policy(p)==0) bits&=~(1<<SHOP);
        return bits;
    }
    static boolean runnable(Context c,SharedPreferences p,DailyChecklist d) {return mask(c,p,d)!=0;}

    DailyRoutine(Context c,SharedPreferences p,String mode) {
        this.p=p;
        DailyChecklist d=DailyDialog.read(p);
        day=d.day;
        int available=mask(c,p,d);
        original=DailyFrames.observe(mode) ? available : DailyFrames.scope(mode,available);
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
        flow=new DailyFlow(support,requested,previous ? request : "");
        rewards=p.getInt("rewardMask",15)&15;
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
        return (original & (1<<job))!=0 && DailyDialog.read(p).pending(job) && (visited & (1<<job))==0;
    }
    boolean enabled(Step s) {
        return enabled(s.job) || s.type==SENT && s.job==CLUB && s.x==0 && s.y==0 && flow.recheckClub() &&
                p.getLong("requestedDay",-1)==day && request.equals(s.key) && DailyDialog.read(p).pending(CLUB);
    }
    boolean current(Context c) {
        long now=System.currentTimeMillis();
        return items(p)==loadout && approvedButton.equals(LegendTargetDialog.button(c)) && saleMode==SaleDialog.policy(p) && day==DailyChecklist.day(now) && Math.floorMod(now+10800000L,86400000L)<86370000L &&
                request.equals(ClubRequestDialog.selected(c)) && legend.equals(LegendTargetDialog.selected(c)) &&
                support==p.getBoolean("dailySupport",false) && requested==p.getInt("dailyTickets",0);
    }

    boolean awaitingHome() {return flow.awaitingHome()>=0;}
    void delivered(Step s,long now) {
        if (s.type!=START_TITLE && s.type!=CLOSE_NOTICE) started|=1<<s.job;
        flow.entryDelivered(s,now);
    }
    boolean arenaActive() {return enabled(ARENA) && flow.arena.inProgress();}

    String hint() {
        if (leavingMissions || flow.awaitingHome()>=0) return "游戏主页";
        if (waitingJelly && enabled(ARENA)) return "小果冻确认页";
        if (flow.choosingItem) return "核对社团请求";
        if (flow.waitingFor(CLUB)) return "社团请求回执";
        if (flow.waitingFor(RACE)) return "每日竞赛结果";
        if (flow.waitingFor(LEGEND)) return "每日传奇结果";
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
        boolean checked,recordFading;
        String source="",reason="";
        boolean title() {return DailyNavigation.START.equals(source) || DailyNavigation.BLINK.equals(source);}
        MissionRoute.Page page;
        ShopPolicy.Frame shop;
        DailyShortcut.Frame arena;
        LegendTarget.Frame sample;
        String button="";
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
                case CLOSE_NOTICE:return "游戏公告 · 已找到关闭按钮";
                case EVENT_LIMITED:return "任务 · 可查看限定活动";
                case EVENT_OPEN:case EVENT_EXIT:return "限定活动 · 已识别 "+seen.page.rows.size()+" 组";
                case EVENT_SCROLL:case EVENT_BACK:return "活动任务 · 已识别 "+seen.page.rows.size()+" 条";
                case RETURN_HOME:return s.key+" · 可回主页做"+NAMES[s.job];
                case TRIALS:return "竞赛大厅 · 可进入队伍竞技场";
                case MATCH:return "竞技场 · 剩 "+s.value+" RP · 可用原队参赛";
                case ARENA_JOIN:return "竞技场 · 参赛需 1 RP";
                case HIGH_SCORE:return "新高分记录 · 可继续结算";
                case LATER:return "竞技场特卖提醒 · 可关闭并继续结算";
                case SENT:return "社团 · 已核对自己的道具请求";
                case CLUB_OPEN:return "社团大厅 · 可打开要求道具";
                case CLUB_CLOSE:return "上次道具请求已结束 · 可关闭提示";
                case CLUB_TAB:return "要求道具 · 可切到"+s.key;
                case CHALLENGE:return "竞赛大厅 · 每日挑战 → "+NAMES[s.job];
                case CHALLENGE_RACE:return "每日挑战 · 可选"+NAMES[s.job];
                case COURSE:return "每日竞赛 · 持有 "+s.value+" 张券 · 目标"+s.key;
                case EXTREME:return s.key+" · 已通关的 EXTREME";
                case RACE_DETAIL:case RUNNER:return s.key+" · 请从每日竞赛列表开始核对";
                case NO_TICKETS:return "每日竞赛 · 券已用完";
                case EMPTY_RP:return "竞技场 · RP 已用完";
                case HOME:return "游戏主页 · "+NAMES[s.job]+"入口";
                case ARENA_RESULT:return "竞技场第 "+s.value+" 场 · 觀看結果";
                case SHARDS:return "所选版本碎片 · 持有 "+s.value;
                case LEGEND_SAMPLE:return "传奇竞赛详情 · 请核对版本";
                case LEGEND_OPEN:return "传奇对手页 · 挑战券 1/1";
                case SKIP:return s.key+" · 计划用 "+s.value+" 张券";
                case WRONG_RACE:return "当前赛事不符合选择 · 目标"+s.key;
                case CLAIM:return RewardPolicy.NAMES[Integer.numberOfTrailingZeros(s.value)]+" · 全部领取";
                case PICK:case SOLD:return "限时特卖 · 商品列表";
                case ITEM:return "社团 · 已找到"+s.key;
                default:return NAMES[s.job]+" · "+(s.type>=TRIALS ? s.key : "已识别页面");
            }
        }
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
            if (i==LEGEND && (met || p.getLong("legendAttemptDay",-1)>=day)) continue;
            return (flow.routes & 1<<i)==0 || flow.retryReady(i,android.os.SystemClock.elapsedRealtime()) ? i : -1;
        }
        return -1;
    }

    private Step fromHome(Bitmap image,Ocr reader,int job) throws Exception {
        boolean mail=job==REWARD && (allowed() & ~flow.claimed)==4;
        int[] at=DailyHome.locate(image,reader,job,mail);
        // Also valid on restart after today's request has already been reserved.
        if (at==null && !enabled(CLUB) && !awaitingHome() && DailyHome.raceTab(image,job)!=null &&
                panels(image,reader).clubRaceTab()) at=DailyHome.raceTab(image,job);
        int retry=(flow.routes & 1<<job)==0 ? 0 : 1;
        return at==null ? null : new Step(HOME,job,at[0],at[1],retry,NAMES[job]);
    }

    private static DailyPanels panels(Bitmap image,Ocr reader) {
        return new DailyPanels(image::getPixel,(x,y,r,b)->reader.readEvent(image,x,y,r,b),
                (x,y,r,b)->reader.readCaption(image,x,y,r,b));
    }

    Screen read(Bitmap image,Ocr reader,long stamp) throws Exception {
        Screen result=fast(image,reader,stamp);
        if (result.step!=null || result.recordFading || !result.source.isEmpty() || result.page!=null) return result;
        // Probe the full screen only on repeated misses. Do not continually run
        // a detector during animations. A proposed close needs a second fresh scan.
        if (!flow.checkingNotice() && unknown%6!=2) return result;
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

    private Screen fast(Bitmap image,Ocr reader,long stamp) throws Exception {
        Screen result=new Screen();
        int job=routeJob();
        result.source=DailyNavigation.title(image.getWidth(),image.getHeight(),image::getPixel,
                (x,y,r,b)->reader.read(image,x,y,r,b));
        if (result.title()) {
            if (DailyNavigation.START.equals(result.source) && job>=0 && flow.canStart(job))
                result.step=DailyNavigation.start(job);
            return result;
        }
        DailyPanels panels=panels(image,reader);
        if (flow.waitingFor(CLUB) || flow.recheckClub()) {
            Step receipt=panels.clubReceipt(request);
            if (flow.waitingFor(CLUB) || receipt!=null && receipt.type==SENT) {
                result.step=receipt;
                return result;
            }
        }
        if (flow.waitingFor(RACE)) {
            result.step=panels.raceReceipt(flow.race);
            if (result.step==null) {
                for (String line:DailyTextReader.lines(image,reader,"",true)) {
                    String v=DailyFlow.normalize(line);
                    if (v.matches("每日競賽(已完成|完成|結果)[。!！]?")) {
                        result.step=new Step(RACED,RACE,0,0,0,v);
                        break;
                    }
                }
            }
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
        if ((job==EVENT || job==REWARD) && !enabled(CLUB) && flow.canReturn(job) && panels.clubHome()) {
            result.step=DailyNavigation.home(job,DailyNavigation.SOCIETY);
            return result;
        }
        if (job>=0 && job!=RACE && flow.canReturn(job) && DailyNavigation.homeIcon(image::getPixel)) {
            if (panels.canLeaveRace()) {
                result.step=DailyNavigation.home(job,(visited & 1<<RACE)!=0 ? DailyNavigation.DAILY : DailyNavigation.COURSES);
                return result;
            }
            if (job!=LEGEND) {
                Step lobby=panels.hub(RACE);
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
            // Never dispatch unrelated jobs or generic OCR buttons mid-match.
            if (flow.arena.inProgress()) return result;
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
        if (flow.legendEntered && !flow.legendViewed && enabled(LEGEND) && age(enteredAt)<45000) {
            String title=LegendReader.viewResult(image,reader);
            if (!title.isEmpty()) {result.step=new Step(LEGEND_VIEW,LEGEND,251,1175,0,title);return result;}
        }
        if (enabled(LEGEND) && !flow.legendEntered && !met && p.getLong("legendAttemptDay",-1)<day) {
            if (flow.legendCourse.isEmpty()) {
                String course=LegendReader.card(image,reader);
                if (!course.isEmpty() && (approved==null || approved.sample.course.equals(course))) {
                    result.step=new Step(LEGEND_OPEN,LEGEND,145,688,0,course);
                    return result;
                }
            }
            LegendTarget.Frame sample=LegendReader.read(image,reader);
            if (sample!=null) {
                String button=LegendReader.button(image);
                if (button.isEmpty() || !legend.startsWith(sample.name+"［")) return result;
                result.sample=sample;
                result.button=button;
                if (approved==null) {
                    result.step=new Step(LEGEND_SAMPLE,LEGEND,0,0,0,sample.course);
                } else if (approvedButton.equals(button) && age(legendOpened)<14000 && flow.legendCourse.equals(sample.course)) {
                    result.step=new Step(LEGEND_ENTER,LEGEND,519,1182,1,sample.course);
                }
                return result;
            }
        }
        if (enabled(SHOP) && saleMode>0) {
            int[] choice=ShopReader.pick(image,reader,saleMode & ~flow.picked,products);
            if (choice!=null) {
                result.step=new Step(PICK,SHOP,611,choice[1],1<<choice[0],SaleItems.LABELS[choice[0]]+" · "+choice[2]);
                return result;
            }
        } else if (enabled(SHOP) && saleMode==SaleItems.ALL) {
            ShopPolicy.Frame sale=ShopReader.read(image,reader);
            if (sale!=null && sale.stage==ShopPolicy.Stage.EMPTY) {
                result.shop=sale;
                result.step=new Step(SOLD,SHOP,0,0,0,"coins");
                return result;
            }
        }
        if (enabled(ARENA)) {
            result.arena=StadiumReader.read(image,reader,stamp,true);
            if (result.arena!=null) {
                result.step=new Step(ARENA_RESULT,ARENA,StadiumReader.RESULT_X,StadiumReader.RESULT_Y,result.arena.raceNumber(),"stadium");
                return result;
            }
        }
        if (enabled(REWARD)) {
            int index=RewardReader.current(image,reader);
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
        if (enabled(RACE) && (flow.attempted & 1<<RACE)==0) {
            result.step=race(image,reader,rows,support,requested);
            if (result.step!=null) return result;
        }
        if (enabled(ARENA)) {
            String title=ArenaRound.clean(reader.readEvent(image,244,41,476,88));
            if (title.isEmpty()) title=ArenaRound.clean(reader.readEvent(image,9,7,180,51));
            if (title.equals("隊伍競技場結果")) {
                Step receipt=new Step(RESULT,ARENA,0,0,0,title);
                if (flow.arena.accepts(receipt,DailyDialog.read(p))) {result.step=receipt;return result;}
            }
            if (!title.isEmpty()) {
                int[] control=RewardReader.find(image,920,1260,145);
                if (control!=null) {
                    String text=RewardReader.control(reader,image,control,23,null);
                    Step candidate=ArenaRound.button(title,rows,text,control[0],control[1],waitingJelly && p.getBoolean("arenaUseSmall",false));
                    if (candidate!=null && candidate.type==ARENA_REFILL && flow.arena.accepts(candidate,DailyDialog.read(p))) {
                        result.step=candidate;return result;
                    }
                }
            }
        }
        for (String line:rows) {
            String v=DailyFlow.normalize(line);
            if (enabled(LEGEND) && flow.legendEntered && v.matches("每日傳奇競賽(已完成|結果)[。!！]?"))
                result.step=new Step(LEGEND_DONE,LEGEND,0,0,0,v);
            if (enabled(ARENA) && v.matches("(隊伍)?競技場(比賽|競賽)?結果"))
                result.step=new Step(RESULT,ARENA,0,0,0,v);
            if (enabled(ARENA) && !waitingJelly && v.matches("RP(不足|已用完)[。!！]?"))
                result.step=new Step(EMPTY_RP,ARENA,0,0,0,v);
        }
        return result;
    }

    static Step race(Bitmap image,Ocr reader,List<String> rows,boolean support,int requested) throws Exception {
        String title=DailyFlow.normalize(reader.readEvent(image,269,42,451,88));
        if (!title.equals("每日競賽")) return null;
        int n=ticketBatch(rows,support,requested);
        if (n==0) return new Step(NO_TICKETS,RACE,0,0,0,title);
        if (n<1) return null;
        int[] button=RewardReader.find(image,920,1260,165);
        if (button==null || !RewardReader.control(reader,image,button,23,null).matches("略過|略过|略過競賽|跳過")) return null;
        return new Step(SKIP,RACE,button[0],button[1],n,support ? "木星盃" : "月光賞");
    }

    private static long age(long at) {return at==0 ? Long.MAX_VALUE : android.os.SystemClock.elapsedRealtime()-at;}

    void interrupted() {
        recognized();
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
        if (screen.sample!=null) {
            LegendTarget.Verdict verdict=LegendTarget.compare(approved,pendingLegend,screen.sample);
            pendingLegend=screen.sample;
            boolean same=screen.button.equals(pendingButton);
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
                    .putBoolean("autoScanPartial",!missions.finished).apply();
        }
        if (missions.finished) {
            if (n==0) p.edit().putString("autoMissions","").putLong("autoScanDay",day)
                    .putBoolean("autoScanPartial",false).apply();
            complete(EVENT);
            leavingMissions=routeJob()>=0;
            return n==0 ? "本次未读到活动进度" : "活动 · 已读 "+n+" 条，回「查看活动」核对";
        }
        return screen.step.type==EVENT_LIMITED ? "正在打开限定活动" : "活动 · 已读 "+n+" 条";
    }

    boolean reserve(Step step,Screen screen) {
        if (step.type>=EVENT_LIMITED && step.type<=EVENT_EXIT && (!step.same(missions.next(screen.page)) ||
                !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==HOME) leavingMissions=false;
        if ((step.type==START_TITLE || step.type==CLOSE_NOTICE || step.type==RETURN_HOME || step.type==HOME) &&
                (step.job!=routeJob() || !flow.eligible(step,DailyDialog.read(p),allowed()))) return false;
        if (step.type==LATER && !flow.arena.accepts(step,DailyDialog.read(p))) return false;
        if (step.type>=CLUB_OPEN && step.type<=FEWER && !flow.eligible(step,DailyDialog.read(p),allowed())) return false;
        if (step.type==CLUB_TAB && (step.x==195)!=request.endsWith(ClubReader.SHOES)) return false;
        if (step.type==SKIP && (!step.key.equals(flow.race.target) ||
                flow.race.active() && !flow.race.accepts(step))) return false;
        if (step.type==SUPPLY && (step.value&loadout)==0) return false;
        if (step.type==ARENA_JOIN && (!flow.arena.picking() || flow.arena.picked()!=loadout)) return false;
        if (step.type==ARENA_REFILL) {
            if (!waitingJelly) return false;
            DailyChecklist d=DailyDialog.read(p);
            if (!p.getBoolean("arenaUseSmall",false) || !flow.arena.accepts(step,d) ||
                    !p.edit().putLong("jobsDay",day).putInt("jobsDone",d.done).putInt("arenaRounds",d.rounds)
                        .putInt("arenaRefills",d.refills+1).commit()) return false;
        }
        if (step.type==LEGEND_OPEN) legendOpened=android.os.SystemClock.elapsedRealtime();
        if (step.type==LEGEND_ENTER) {
            if (age(legendOpened)>=14000 || met || approved==null || !step.key.equals(approved.sample.course)) return false;
            enteredAt=android.os.SystemClock.elapsedRealtime();
        }
        if (step.type==LEGEND_VIEW && age(enteredAt)>=45000) return false;
        String key=step.type==LEGEND_ENTER ? "legendAttemptDay" : step.type==SEND ? "requestedDay" : step.type==SKIP ? "ticketsDay" : null;
        if (key!=null) {
            if (p.getLong(key,-1)>=day) return false;
            SharedPreferences.Editor reservation=p.edit().putLong(key,day);
            if (step.type==SEND) reservation.putString("requestedItem",request);
            if (!reservation.commit()) return false;
        }
        if (step.type==PICK && (saleMode<=0 || step.x!=611 || step.y<500 || step.y>900 || (saleMode & step.value)==0)) return false;
        if (step.type==ARENA_REFILL || step.type==ARENA_JOIN || step.type==ARENA_RESULT) waitingJelly=false;
        flow.submitted(step);
        if (step.type==PICK && flow.picked==saleMode) visited|=1<<SHOP;
        return true;
    }

    void observed(Context context,Step step) {
        started|=1<<step.job;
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
        if (step.type==RECEIVED) {
            flow.claimed|=step.value;
            flow.emptyPages|=step.value;
            int confirmed=(p.getLong("rewardDay",-1)==day ? p.getInt("noRewards",0) : 0)|step.value;
            e.putLong("rewardDay",day).putInt("noRewards",confirmed).apply();
            last="该页暂无奖励";
            if ((confirmed & allowed())!=allowed()) return;
        } else if (step.type==LEGEND_SAMPLE) {
            LegendTargetDialog.remember(legend,pendingLegend,pendingButton);
            complete(LEGEND);
            last="已读到 "+legend+" 的同名对手，2 分钟内回来核对版本，未参赛";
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
                boolean refill=d.limited && d.refills<d.budget && p.getBoolean("arenaUseSmall",false);
                waitingJelly=refill;
                last=refill ? "RP 用完，请打开小果冻确认页" : "RP 用完，等自然恢复";
                if (!refill) {
                    if (!arenaSettled) skipped|=1<<ARENA;
                    complete(ARENA);
                }
            }
            e.putLong("jobsDay",day).putInt("jobsDone",d.done).putInt("arenaRefills",d.refills).putBoolean("arenaEmpty",false).apply();
            return;
        } else last=step.type==NO_TICKETS ? "今日竞赛券已用完" : NAMES[step.job]+" · 已核对回执";
        e.putLong("jobsDay",day).putInt("jobsDone",d.done|(1<<step.job)).putInt("arenaRounds",d.rounds).putInt("arenaRefills",d.refills).apply();
        complete(step.job);
    }
}
