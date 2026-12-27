package io.github.umafarm.local;

/** One run. Validate the chosen scenario, runner, parents and deck before arming TP. */
final class UraSetup {
    private final UraProfile profile;
    private final UraScenario scenario;
    private final UraRoster roster=new UraRoster();
    private final UraParents selector;
    private final boolean matchParents;
    private boolean checkedRunner,returnedToRunner,returnedToPair;
    private UraDeckPool pool;
    UraSetup(HallBook hall,UraProfile profile) {
        this(hall,profile,UraScenario.NORMAL);
    }
    UraSetup(HallBook hall,UraProfile profile,UraScenario scenario) {
        this(hall,profile,scenario,false);
    }
    UraSetup(HallBook hall,UraProfile profile,UraScenario scenario,boolean matchParents) {
        this.matchParents=matchParents;
        this.profile=profile;
        this.scenario=scenario;
        selector=new UraParents(hall,profile);
    }
    private boolean autoPair,sawExcellent,shortened,skippedIntro;
    private int loginNotices;
    private boolean savedOpened;
    private boolean saveConfirmed;
    private boolean guideClosed;
    private RosterScan savedScanner;
    private boolean resetPairDialog,disabledRental,acceptedPairDialog,returnedFromBill;
    private String confirmation="";
    String confirmation() {return confirmation;}
    private UraTeam.Pair parents,pairPreview;
    private UraTeam.Deck deck,bestDeck,preview;
    private int origin=-1,best=-1,goingBack=-1,lastPage=-1,reviewPage=-1,visited;
    private long pageAt,reviewAt;
    private boolean ready,reviewEmpty,sawReadyButton;
    private int turns,guide;
    private String last="",candidate="";
    private long sent,seen;
    void interrupted() {
        candidate="";
        seen=0;
        preview=null;
        pairPreview=null;
        reviewPage=-1;
        selector.interrupted();
        roster.interrupted();
    }
    private UraStep tap(UraFrame f,int x,int y,String label,int delay) {
        if(last.equals(label) && (label.contains("登录") || label.contains("标题") || f.receiptTime-sent<15000)) return UraStep.waitFor("等待 · "+label,350);
        if (!label.equals(candidate) || f.now<=seen || f.now-seen>5500) {
            candidate=label;seen=f.now;
            return UraStep.waitFor("复核 · "+label,145);
        }
        candidate="";last=label;sent=f.receiptTime;
        return UraStep.tap(x,y,label,delay);
    }
    private UraStep cards(UraFrame f) throws Exception {
        int slot=UraTeam.slot(f);
        boolean preset=UraTeam.presetPage(f);
        if ((!preset && !UraTeam.deckPage(f)) || slot==lastPage) {
            candidate="";
            reviewPage=-1;
            if (slot>0 && slot==lastPage && f.receiptTime-pageAt>12000)
                return UraStep.stop("牌组分页未变化，未重复翻页或开局");
            return UraStep.waitFor("等待支援卡分页稳定",340);
        }
        if (parents==null) {
            if (f.text(45,1050,116,1106).equals("返回"))
                return tap(f,76,1077,"返回双亲页重新核对编组",1200);
            candidate="";
            return UraStep.waitFor("核对返回双亲页的按钮",420);
        }
        boolean empty=!preset && UraTeam.emptyFriend(f);
        UraTeam.Deck team=preset || empty ? null : UraTeam.deck(f);
        if(pool==null)pool=UraDeckPool.from(f.context,profile);
        boolean canStart=!preset && UraTeam.deckAction(f,true)
                && (f.text(316,1055,448,1100).equals("開始培育")
                || f.text(289,1046,441,1103).equals("開始培育"));
        boolean complete=team!=null && canStart;
        if(canStart)sawReadyButton=true;
        // A page dot can change before the artwork, levels or action button.
        // Never score a single frame or interpret a missing OCR line as empty.
        if (reviewPage!=slot || ready!=complete || reviewEmpty!=empty ||
                (team==null ? preview!=null : !team.same(preview))) {
            candidate="";
            reviewPage=slot;
            reviewEmpty=empty;
            reviewAt=f.now;
            preview=team;
            ready=complete;
            return UraStep.waitFor("核对第 "+slot+" 套支援卡",200);
        }
        if (!preset && !complete && (goingBack<0 || slot==goingBack) &&
                f.now-reviewAt<(empty && goingBack<0?400:2400))
            return UraStep.waitFor("等待第 "+slot+" 套支援卡完整显示",350);
        if (origin<0) origin=slot;
        if (goingBack<0) {
            visited|=1<<slot;
            if (complete)pool.observe(slot,team);
            if (complete && pool.better(team,bestDeck)) {
                best=slot;
                bestDeck=team;
            }
            if (Integer.bitCount(visited)==11 || pool.perfect(bestDeck))
                goingBack=bestDeck==null ? origin : best;
        }
        if (slot==goingBack) {
            if (bestDeck==null)return UraStep.stop(sawReadyButton?
                    "未找到可核实的牌组，请检查卡种、等级或本机满突卡表，未扣 TP":
                    "没有可开始的牌组，请确认六张卡已选齐，含好友卡，未扣 TP");
            if (!complete || !bestDeck.same(team)) {
                candidate="";
                if (f.now-reviewAt<3000)return UraStep.waitFor("复核原牌组六张卡和等级或突破",360);
                return UraStep.stop("未能确认原牌组六张卡和等级或突破，未开局");
            }
            UraStep step=tap(f,365,1076,"牌组 "+slot+" · "+team.summary(),1290);
            if (step.kind==UraStep.TAP)deck=bestDeck;
            return step;
        }
        if (turns>=22)return UraStep.stop("牌组分页与预期不符，未开局");
        // Browse existing sets. Auto-build would overwrite one of the user's decks.
        if (!UraTeam.nextArrow(f)) {
            // A moving chevron can disappear for one frame. Keep a matching
            // candidate for this page only, still requiring two visible reads.
            return UraStep.waitFor("等待牌组右侧翻页箭头",350);
        }
        UraStep step=tap(f,693,571,preset ? "跳过租借预设，查看下一套" : empty?
                "第 "+slot+" 套缺好友卡，查看下一套":
                (complete?"已核对第 ":"未核实，跳过第 ")+slot+" 套，查看下一套",1150);
        if (step.kind==UraStep.TAP) {turns++;lastPage=slot;pageAt=f.receiptTime;}
        return step;
    }
    private UraStep pair(UraFrame f) throws Exception {
        boolean excellent=UraTeam.excellent(f);
        if (excellent)sawExcellent=true;
        if (!f.text(36,683,153,724).equals("第1人") || !f.text(368,683,477,724).equals("第2人")) {
            candidate="";
            return UraStep.waitFor("核对双亲位置",350);
        }
        if (excellent) {
            UraTeam.Pair active=UraTeam.pair(f);
            if (active==null || !f.green(250,1070) || !f.text(315,1050,402,1100).equals("繼續")) {
                candidate="";
                return UraStep.waitFor("已见相性◎，等待双亲头像和继续按钮",350);
            }
            if(!active.same(pairPreview)) candidate="";
            if(!selector.complete(active)) {
                candidate="";
                return UraStep.waitFor("等待本人双亲的编组回执，未开局",400);
            }
            pairPreview=active;
            UraStep step=tap(f,356,1078,autoPair?"自动双亲 · 相性◎":"当前双亲 · 相性◎",1200);
            if (step.kind==UraStep.TAP)parents=active;
            return step;
        }
        // Failing to detect the double ring is not proof of lower affinity.
        // In particular, never replace a pair after a positive observation.
        if (!autoPair && !sawExcellent && f.green(492,952) && f.green(675,952)
                && f.text(502,932,665,975).equals("自動選擇") && needsAutoPair(f)) {
            UraStep step=tap(f,586,955,"按游戏相性自动选择双亲",1490);
            if(step.kind==UraStep.TAP) autoPair=true;
            return step;
        }
        candidate="";
        return UraStep.waitFor(autoPair?"自动选择后尚未核实双亲相性◎，不重复选人":
                "等待双亲空位或契合度，未确认租借",450);
    }
    // The current client puts the two-line prompt beside the plus, not inside it.
    // A green pixel, one text line or a disabled Continue alone is insufficient.
    private static boolean emptyParent(UraFrame f,int dx) throws Exception {
        return f.green(107+dx,792) && f.green(116+dx,802)
                && f.text(165+dx,774,243+dx,801).equals("請選擇")
                && f.text(165+dx,798,273+dx,827).equals("繼承賽馬娘");
    }
    private static boolean needsAutoPair(UraFrame f) throws Exception {
        if (!f.green(250,1070) && !f.green(471,1070)) {
            return emptyParent(f,0) || emptyParent(f,340)
                    || f.text(42,730,158,812).matches("未選擇|未設定|未編組")
                    || f.text(383,728,505,821).matches("未選擇|未設定|未編組");
        }
        String mark=f.text(522,150,573,201);
        return (mark.equals("○") || mark.equals("△")) && mark.equals(f.alt(522,150,573,201))
                && f.text(383,146,576,199).startsWith("契合度");
    }
    private UraStep autoDialog(UraFrame f) throws Exception {
        if(acceptedPairDialog || (resetPairDialog && !autoPair)) {
            candidate="";
            return UraStep.waitFor("已处理双亲弹窗，等待返回编组",360);
        }
        if(!f.text(214,532,514,578).startsWith("確定要重置目前的選擇") ||
                !f.text(202,570,521,613).equals("並自動選擇繼承賽馬娘嗎?") ||
                !f.text(295,688,494,739).equals("包含租借賽馬娘") ||
                !f.text(245,741,504,785).equals("租借賽馬娘需要消耗金幣") ||
                !f.text(128,809,278,862).equals("取消") ||
                !f.text(478,816,555,853).equalsIgnoreCase("OK")) {
            candidate="";
            return UraStep.waitFor("等待完整的双亲选择提示和租借说明",380);
        }
        // After a restart, the previous selection is unknown. Inspect the
        // actual slots before authorizing the game to replace anyone.
        if(!autoPair) {
            UraStep step=tap(f,200,834,"返回核对双亲空位",850);
            if(step.kind==UraStep.TAP) resetPairDialog=true;
            return step;
        }
        int[] box=new int[GameTick.WIDTH*GameTick.HEIGHT];
        f.b.getPixels(box,0,GameTick.WIDTH,247,688,GameTick.WIDTH,GameTick.HEIGHT);
        GameTick.State tick=GameTick.read(box);
        if(tick==GameTick.State.ON && !disabledRental) {
            UraStep step=tap(f,269,709,"关闭双亲租借",680);
            if(step.kind==UraStep.TAP)disabledRental=true;
            return step;
        }
        if(tick!=GameTick.State.OFF) {
            candidate="";
            return UraStep.waitFor("未确认租借已关闭，不选择付费双亲",360);
        }
        UraStep step=tap(f,518,834,"仅从自己的马库自动选双亲",1150);
        if(step.kind==UraStep.TAP)acceptedPairDialog=true;
        return step;
    }
    private UraStep confirm(UraFrame f) throws Exception {
        String title=scenario==UraScenario.MECHA
                ?scenario.confirmedTitle(f.text(126,108,374,146),f.text(126,146,376,183))
                :scenario.confirmedTitle(f.text(122,119,421,174),"");
        String mode=f.text(119,184,246,240);
        String runner=f.text(166,363,309,410),costume=f.text(169,326,304,370);
        if (!profile.matches(runner,costume)) {
            runner=f.text(168,367,344,408);
            costume=f.text(167,331,385,371);
        }
        if (!UraEntry.matches(scenario,profile,title,mode,f.green(83,211),runner,costume)) {
            candidate="";
            return UraStep.waitFor(!scenario.matches(title) ? "未核实"+scenario.label+"剧本，未开局" :
                    "核对一般培育和"+profile.label()+"，未开局",390);
        }
        if (parents==null || deck==null) {
            // Resuming before the TP reservation has no usable team in memory.
            // Dismiss only this exact, unsent bill, then re-read both pages.
            if(returnedFromBill)return UraStep.waitFor("已取消开局预览，等待支援卡页",380);
            if(parents!=null || deck!=null || pool!=null || !confirmation.isEmpty())
                return UraStep.stop("编组核对中断，未提交开局");
            if(!f.text(145,1149,260,1205).equals("取消") || !f.green(405,1180) ||
                    !f.text(416,1154,616,1205).startsWith("開始培育") ||
                    UraEntry.fee(f.text(312,1084,405,1125),f.text(419,1085,494,1127),
                            f.text(147,1036,554,1080))==0) {
                candidate="";
                return UraStep.waitFor("等待核对开局预览与取消按钮，未扣 TP",360);
            }
            UraStep back=tap(f,200,1179,"取消开局预览，重新核对双亲和牌组",1050);
            if(back.kind==UraStep.TAP)returnedFromBill=true;
            return back;
        }
        if (!selector.complete(parents) || !parents.matches(f) || !deck.matches(f)) {
            candidate="";
            return UraStep.waitFor("复核确认页双亲和支援卡是否改变",400);
        }
        String style=f.text(510,362,576,414);
        if (!style.equals("前列")) {
            if (style.matches("居中|後追|領頭") && f.text(567,360,679,404).equals("變更"))
                return tap(f,631,383,"调整作战为前列",750);
            return UraStep.waitFor("核对本局作战",360);
        }
        String a=f.text(312,1084,405,1125),b=f.text(419,1085,494,1127);
        int cost=UraEntry.fee(a,b,f.text(147,1036,554,1080));
        if (cost>0 &&
                f.green(405,1180) && f.text(416,1154,616,1205).startsWith("開始培育")) {
            String lineage=selector.summary();
            if(lineage.isEmpty())lineage=autoPair?"游戏自选双亲":"沿用当前双亲";
            confirmation="最后确认 · "+title+" · "+mode+" · "+style+"\n"+
                    lineage+" · 相性◎ · 牌组 "+best+" · "+pool.summary(deck)+"\n";
            return tap(f,510,1181,profile.name+" · "+scenario.label+" · 使用 "+cost+" TP（"+a+" → "+b+"）",1700).opening();
        }
        candidate="";
        return UraStep.waitFor("仅允许 15 或 30 TP，未核实费用和余额，不使用宝石",420);
    }
    private boolean returnedHome;
    private int trailersSent;
    private UraStep fromDaily(UraFrame f,DailyPanels panels) throws Exception {
        if (returnedHome || guide!=0 || parents!=null || pool!=null) return null;
        String source=DailyNavigation.source(720,1280,f::pixel,
                (x,y,r,b)->f.ocr.readEvent(f.b,x,y,r,b));
        int x=DailyNavigation.X,y=DailyNavigation.Y;
        if (source.isEmpty() && MissionCards.tab(f.b,f.ocr)>=0) {
            source=DailyNavigation.TASKS;
            x=79;y=1081;
        }
        if (source.isEmpty() && DailyNavigation.homeIcon(f::pixel)) {
            DailyFlow.Step arena=ArenaScreen.read(f.b,f.ocr,new ArenaRound(),0,null);
            if (arena!=null && (arena.type==DailyFlow.EMPTY_RP || arena.type==DailyFlow.MATCH))
                source=DailyNavigation.TEAM_LOBBY;
            else if (panels.canLeaveRace()) source=DailyNavigation.COURSES;
            else if (panels.menu(DailyChecklist.RACE)!=null) source=DailyNavigation.HUB;
            else if (panels.clubHome()) source=DailyNavigation.SOCIETY;
        }
        if (source.isEmpty()) return null;
        UraStep step=tap(f,x,y,source+" · 回主页核对培育入口",1300);
        if (step.kind==UraStep.TAP) returnedHome=true;
        return step;
    }
    static final String TITLE="游戏标题 · 进入";
    private int navigatedPage;
    private UraStep scenario(UraFrame f) throws Exception {
        if(!f.green(237,1079) || !f.text(308,1049,419,1102).equals("繼續")) {
            candidate="";
            return UraStep.waitFor("等待剧本和继续按钮",350);
        }
        String counter=f.alt(318,997,407,1028);
        int page=scenario.pageNumber(counter);
        if(page==0)page=scenario.pageNumber(f.text(318,997,407,1028));
        if(page==0 && scenario==UraScenario.NORMAL && f.diff("uraIcon",189,600,494,786)<.28)page=1;
        if(page==0) {
            candidate="";
            return UraStep.waitFor("核对剧本页码，未翻页",350);
        }
        if(page==scenario.page)
            return tap(f,360,1079,"剧本第 "+page+" 页 · 最后确认再核对"+scenario.label,1190);
        if(guide>=23)return UraStep.stop("未见"+scenario.label+"，未开局");
        if(navigatedPage==page)return UraStep.waitFor("等待剧本翻页",340);
        int x=page>scenario.page?26:694;
        UraStep step=tap(f,x,582,"查找"+scenario.label+" · 当前第 "+page+" 页",1050);
        if(step.kind==UraStep.TAP) {guide++;navigatedPage=page;}
        return step;
    }
    // A paid-in run can reuse login only. Keep selection, rental and start
    // confirmations unreachable on this path.
    UraStep login(UraFrame f) throws Exception {
        if (DailyNavigation.START.equals(DailyNavigation.title(720,1280,f.b::getPixel,f::alt)))
            return tap(f,360,1125,TITLE,1500);
        DailyPanels panels=DailyRoutine.panels(f.b,f.ocr);
        if (parents==null && pool==null && guide==0) {
            DailyFlow.Step notice=DailyRoutine.openingNotice(f.b,panels,DailyChecklist.REWARD);
            if (notice!=null) {
                int bit=DailyRecovery.noticeBit(notice);
                if ((loginNotices & bit)!=0) return UraStep.waitFor(notice.key+"仍在，未重复点击",430);
                UraStep close=tap(f,notice.x,notice.y,"关闭"+notice.key,1350);
                if (close.kind==UraStep.TAP) loginNotices|=bit;
                return close;
            }
        }
        if (panels.loginCalendar()) return tap(f,656,1214,"今日登录奖励 · 继续",1500);
        if (panels.loginReceipt()) return tap(f,656,1214,"登录奖励已到账 · 继续",1210);
        if (guide==0 && parents==null && pool==null) {
            DailyFlow.Step trailer=panels.trailer(0);
            if (trailer!=null) {
                int flag=1<<trailer.value;
                if ((trailersSent & flag)!=0) return UraStep.waitFor("已点登录宣传片快进，等待离开",430);
                UraStep step=tap(f,trailer.x,trailer.y,trailer.key,1400);
                if (step.kind==UraStep.TAP) trailersSent|=flag;
                return step;
            }
        }
        return null;
    }
    private boolean savedScenario(UraFrame f) throws Exception {
        if (scenario==UraScenario.MECHA)
            return f.text(93,393,278,449).equals("奔跑吧!") &&
                    f.text(42,495,262,541).matches("一?連結夢想的發明一?");
        // The ordinary URA carousel logo is not a template for this dialog.
        return false;
    }
    private UraStep resumePrompt(UraFrame f,String trace) throws Exception {
        if (saveConfirmed) return UraStep.waitFor("已点继续，等待本局存档加载",550);
        String day=UraRecap.resumeDate(trace);
        // The top right action deletes the save. Only the lower-right continue
        // button on this exact panel is ever eligible. No new run or TP path.
        if (day.isEmpty() || !trace.trim().endsWith("  查看本局存档 · "+day) ||
                !day.equals(f.text(297,437,535,494)) || !day.equals(f.alt(302,441,528,490)) ||
                !savedScenario(f) || !f.text(32,696,209,744).equals("培育中賽馬娘") ||
                !f.text(550,388,685,426).equals("刪除資料") || !f.text(23,535,157,584).equals("培育目標") ||
                !f.text(132,887,268,949).equals("取消") || !f.text(436,886,594,952).equals("繼續") ||
                !f.text(449,891,583,945).equals("繼續") || !f.green(404,917) || !f.green(630,917) ||
                !DailyNavigation.at(f::pixel,81,917,0xf3f2f5) || !DailyNavigation.at(f::pixel,320,917,0xffffff)) {
            candidate="";
            return UraStep.waitFor("本局存档的日期、剧本或继续按钮未核实，未操作",520);
        }
        if (savedScanner==null) {
            savedScanner=RosterImport.liveTemplates(f.context);
            return UraStep.waitFor("核对本局存档头像",170);
        }
        int[] crop=new int[102*112];
        f.b.getPixels(crop,0,102,25,730,102,112);
        if (!profile.id.equals(savedScanner.savedPortrait(crop))) {
            candidate="";
            return UraStep.waitFor("本局存档头像与衣装未核实，未操作",480);
        }
        UraStep step=tap(f,517,919,resumeLabel(day),1850);
        if(step.kind==UraStep.TAP) saveConfirmed=true;
        return step;
    }
    private String resumeLabel(String day) {
        return "继续本局存档 · "+profile.name+" · "+scenario.label+" · "+day;
    }
    private UraStep guidePrompt(UraFrame f,DailyPanels panels,String paidTrace) throws Exception {
        if (!panels.trainerGuide()) return null;
        if (guideClosed) return UraStep.waitFor("等待训练员引导提示关闭",440);
        if (paidTrace!=null) {
            String day=UraRecap.resumeDate(paidTrace);
            if (day.isEmpty() || !paidTrace.trim().endsWith("  "+resumeLabel(day)))
                return UraStep.waitFor("未核实本局存档接续记录，未操作引导",510);
        }
        UraStep step=tap(f,203,836,"不启用训练员引导",1100);
        if (step.kind==UraStep.TAP) guideClosed=true;
        return step;
    }
    UraStep saved(UraFrame f,String trace) throws Exception {
        if (f.green(225,326) && f.green(574,326) && f.text(272,302,448,350).equals("繼續培育"))
            return resumePrompt(f,trace);
        UraStep guideStep=guidePrompt(f,DailyRoutine.panels(f.b,f.ocr),trace);
        if (guideStep!=null) return guideStep;
        if (!DailyHome.savedTag(f.b) || !DailyHome.lobby(f.b,f.ocr)) return null;
        if (savedOpened) return UraStep.waitFor("等待打开本局存档",500);
        String day=UraRecap.resumeDate(trace);
        if (day.isEmpty() || !day.equals(f.text(432,955,663,1010)) || !day.equals(f.alt(440,961,651,1001)) ||
                !f.text(584,45,711,107).equals("選單") || !f.text(532,1067,682,1131).equals("培育") ||
                !f.green(680,1113) || !f.green(533,1110)) {
            candidate="";
            return UraStep.waitFor("本局存档日期或培育按钮未核实，未进入",530);
        }
        UraStep s=tap(f,603,1094,"查看本局存档 · "+day,1350);
        if(s.kind==UraStep.TAP)savedOpened=true;
        return s;
    }
    UraStep read(UraFrame f) throws Exception {
        if(selector.selecting())return selector.read(f);
        if(parents==null && pool==null && f.green(412,832) && f.green(636,832)
                && f.text(242,386,487,442).equals("確認自動選擇"))return autoDialog(f);
        UraStep entry=login(f);
        if(entry!=null)return entry;
        if (DailyHome.savedTag(f.b) && DailyHome.lobby(f.b,f.ocr))
            return UraStep.stop("主页有未完成的培育，未开始新局");
        DailyPanels panels=DailyRoutine.panels(f.b,f.ocr);
        if (f.green(24,74) && f.text(264,36,462,88).equals("最後確認")) return confirm(f);
        if (f.green(390,917) && f.text(291,302,425,356).equals("作戰") &&
                f.text(405,749,490,804).equals("前列A") && f.text(451,895,591,944).equals("決定")) {
            if (f.green(378,735) && f.text(298,362,412,405).equals("前列"))
                return tap(f,510,920,"确认前列 A",820);
            return tap(f,437,780,"选择前列",500);
        }
        UraStep guideStep=guidePrompt(f,panels,null);
        if (guideStep!=null) return guideStep;
        // A pre-TP restart may land on an in-progress draft. Re-enter via
        // the runner page so a partial selection never bypasses both checks.
        if(matchParents && !checkedRunner && (UraParentGrid.showing(f,0) || UraParentGrid.showing(f,1))) {
            if(returnedToPair)return UraStep.waitFor("等待本人列表返回双亲页",410);
            UraStep back=tap(f,76,1077,"退出上次未决定的本人列表，重新核对双亲",1170);
            if(back.kind==UraStep.TAP)returnedToPair=true;
            return back;
        }
        if(matchParents && !checkedRunner && UraParents.pairPage(f)!=null) {
            if(returnedToRunner || !f.text(35,1054,115,1102).equals("返回"))
                return UraStep.waitFor("等待从双亲页返回核对主马",410);
            UraStep back=tap(f,76,1077,"开局前返回核对主马和衣装",1120);
            if(back.kind==UraStep.TAP)returnedToRunner=true;
            return back;
        }
        UraStep choice=selector.read(f);
        if(choice!=null)return choice;
        if (f.text(6,148,151,197).equals("編組支援")) return cards(f);
        if (f.text(3,148,188,198).contains("選擇繼承")) return pair(f);
        if (f.text(14,149,184,197).equals("選擇培育賽馬娘")) {
            boolean selected=profile.matches(f.text(40,408,154,442),f.text(42,386,155,415))
                    || profile.matches(f.text(36,411,194,444),f.text(38,385,211,416));
            if(selected && f.green(255,1072) && f.text(304,1049,410,1106).equals("繼續")) {
                UraStep step=tap(f,360,1079,profile.label(),1110);
                if(matchParents && step.kind==UraStep.TAP) {
                    checkedRunner=true;
                    selector.arm();
                }
                return step;
            }
            candidate="";
            return selected?UraStep.waitFor("等待角色确认按钮",380):roster.find(f,profile);
        }
        if (f.text(12,150,158,194).equals("選擇劇本"))return scenario(f);
        if(f.text(474,1067,611,1131).equals("培育") && f.text(584,45,711,107).equals("選單"))
            return tap(f,543,1098,"主页进入培育",1180);
        return fromDaily(f,panels);
    }
    UraStep intro(UraFrame f,boolean fresh) throws Exception {
        if (f.green(255,922) && f.text(241,302,494,352).equals("事件縮短設定")
                && f.text(140,555,395,599).equals("縮短所有事件長度")) {
            if (!f.green(64,576)) return tap(f,64,576,"缩短所有事件",500);
            if (f.text(302,891,412,942).equals("決定")) {
                UraStep step=tap(f,360,916,"确认事件缩短",1250);
                if(step.kind==UraStep.TAP) shortened=true;
                return step;
            }
        }
        if (f.green(25,326) && f.text(285,300,446,355).equals("選單")
                && f.text(136,532,330,585).equals("保存後中斷") && f.text(298,887,417,950).equals("關閉"))
            return tap(f,360,918,"关闭暂停菜单",950);
        if (!fresh || shortened || skippedIntro) return null;
        int white=0,ink=0;
        for(int y=1181;y<1252;y+=2) for(int x=621;x<692;x+=2) {
            int c=f.pixel(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
            if (r>236 && g>236 && b>236) white++;
            if (r>110 && b<117 && g<170 && r>g+20) ink++;
        }
        if (white<555 || ink<24) return null;
        int n=0;
        for(int y=1199;y<=1229;y+=2) for(int x=632;x<681;x+=2) {
            int c=f.pixel(x,y);
            if ((c>>16&255)>100 && (c&255)<105 && (c>>8&255)<150) n++;
        }
        if (n<93) return null;
        UraStep step=tap(f,656,1214,"跳过开场演出",1300);
        if(step.kind==UraStep.TAP) skippedIntro=true;
        return step;
    }
}
