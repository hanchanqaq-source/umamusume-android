package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Known TW 720x1280 menu routes. No searching for a generic accept/close button. */
final class DailyPanels {
    private final FrameHealth.Pixels pixels;
    private final DailyNavigation.Text text,caption;
    DailyPanels(FrameHealth.Pixels pixels,DailyNavigation.Text text,DailyNavigation.Text caption) {
        this.pixels=pixels;this.text=text;this.caption=caption;
    }
    String label(int x,int y,int r,int b) throws Exception {
        return ArenaRound.clean(caption.read(x,y,r,b)).replace('内','內').replace('决','決');
    }
    private String venue(int x,int y,int r,int b,boolean runner) throws Exception {
        String name=label(x,y,r,b);
        if (runner) {
            if (!name.endsWith("EXTREME")) return "";
            name=name.substring(0,name.length()-7);
        }
        return name.equals("木星盃") || name.equals("月光賞") ? name.substring(0,2) : "";
    }
    String read(int x,int y,int r,int b) throws Exception {
        return ArenaRound.clean(text.read(x,y,r,b));
    }
    boolean at(int x,int y,int rgb) {
        int c=pixels.getPixel(x,y);
        for (int n=0;n<=16;n+=8) if (Math.abs((c>>n&255)-(rgb>>n&255))>18) return false;
        return true;
    }
    static boolean valid(Step s) {
        if (s.value!=0) return false;
        switch(s.type) {
            case CLUB_OPEN:return s.job==CLUB && s.x==117 && s.y==1094;
            case CLUB_CLOSE:return s.job==CLUB && s.x==361 && s.y==1180;
            case CLUB_TAB:return s.job==CLUB && (s.x==195 || s.x==524) && s.y==135;
            case CHALLENGE:return (s.job==RACE || s.job==LEGEND) && s.x==198 && s.y==1074;
            case CHALLENGE_RACE:return (s.job==RACE && s.x==211 || s.job==LEGEND && s.x==509) && s.y==970;
            default:return false;
        }
    }
    boolean clubLobby() throws Exception {
        return at(101,1090,0xb74836) && at(115,1099,0xec7628) && at(126,1096,0x9dd43c) && at(128,1102,0x82c72d) &&
                at(611,59,0x99dd0e) && at(621,77,0x6cc30b) && at(310,1250,0x24a5f8) &&
                read(605,1072,677,1112).equals("送出") && read(500,1000,570,1034).equals("ALL") &&
                label(600,38,704,85).equals("社團選單");
    }
    boolean clubRaceTab() throws Exception {
        return at(580,1250,0xefeef1) && clubLobby() &&
                (at(506,1255,0x9b9bae) && read(496,1238,554,1264).equals("競賽") ||
                        DailyNavigation.raceLabel(pixels,caption));
    }
    boolean clubHome() throws Exception {
        return at(271,1246,0x2facf5) && at(422,1251,0x24a4f8) && clubLobby() &&
                read(313,1238,348,1263).equals("主") && read(368,1238,400,1265).equals("面");
    }
    // The caller has already reserved the request. Read the player's yellow card,
    // never the free-form chat, another member's donate button or a transient banner.
    Step clubReceipt(String expected) throws Exception {
        if (expected.isEmpty() || !clubLobby()) return null;
        for (int y=390;y<=840;y++) {
            if (!at(155,y,0xfc5c65) || at(155,y-1,0xfc5c65) || !at(310,y,0xfc5c65) ||
                    !at(257,y+31,0xfc5c65) || !at(537,y+45,0xfff4c7) || !at(240,y+143,0xfff4c7) ||
                    !at(429,y+111,0x81ce09) || !at(517,y+108,0x8ed104) || !at(498,y+123,0x82ca04)) continue;
            if (read(26,y+1,129,y+31).equals("要求道具") && label(444,y+91,519,y+130).equals("確認") &&
                    label(134,y+41,506,y+77).equals(ArenaRound.clean(expected)) &&
                    label(356,y+2,553,y+32).matches("剩[餘余馀][時时][間间][還还]剩([1-8]小[時时]|[1-5]?[0-9]分[鐘钟])"))
                return new Step(SENT,CLUB,0,0,0,expected);
        }
        return new Step(UNVERIFIED,CLUB,0,0,0,expected);
    }
    Step club(boolean shoes) throws Exception {
        if (clubLobby()) return new Step(CLUB_OPEN,CLUB,117,1094,0,"打开要求道具");
        if (!at(90,57,0x83cf0a) || !read(285,42,432,87).equals("要求道具")) return null;
        if (at(245,1181,0xf2f1f5) && at(435,1185,0xeeedf1) && at(310,1060,0xf2f2f2) &&
                read(128,1085,603,1122).matches("由於已超過限制時間,道具要求已結束[。.]?") &&
                label(296,1156,422,1205).equals("關閉"))
            return new Step(CLUB_CLOSE,CLUB,361,1180,0,"关闭上次已结束的请求");
        if (at(shoes?65:414,132,0xf9f8fb) && at(shoes?414:65,132,0x91d508) &&
                label(138,123,264,149).equals("運動鞋") && label(470,120,590,152).equals("優勝錦旗") &&
                read(305,1159,410,1204).equals("取消"))
            return new Step(CLUB_TAB,CLUB,shoes?195:524,135,0,shoes?"运动鞋":"优胜锦旗");
        return null;
    }
    static boolean finished(int job,String left,String again,String status) {
        return left.equals(again) && (job==RACE && left.matches("0/[36]") || job==LEGEND && left.equals("0/1"))
                && status.equals("本日分結束!");
    }
    Step hub(int job) throws Exception {
        Step step=menu(job);
        if (step==null || step.type!=CHALLENGE_RACE) return step;
        if (job==LEGEND && finished(job,read(569,826,633,860),read(573,831,628,859),label(443,947,576,975)))
            return new Step(NO_TICKETS,job,0,0,0,"传奇券已用完");
        if (job==RACE && finished(job,read(273,829,334,860),read(273,831,334,860),label(142,946,279,977)))
            return new Step(NO_TICKETS,job,0,0,0,"每日竞赛券已用完");
        return step;
    }
    Step menu(int job) throws Exception {
        if (job!=RACE && job!=LEGEND || !at(474,1255,0x3cc608)) return null;
        if (at(152,180,0x61c406) && at(98,917,0xffffff) && at(278,1078,0xfbfbff) &&
                label(119,1065,321,1096).equals("每日挑戰內容") &&
                (read(166,904,289,939).equals("伍競技場") || read(190,903,292,941).equals("競技場")))
            return new Step(CHALLENGE,job,198,1074,0,"每日挑战内容");
        if (at(99,1103,0x7ecc0a) && at(84,991,0xffffff) && at(411,994,0xffffff) &&
                read(104,1090,161,1123).equals("返回") && label(316,757,506,801).equals("每日挑戰內容") &&
                label(145,975,277,1027).equals("每日競賽") && label(408,977,609,1021).equals("每日傳奇競賽"))
            return new Step(CHALLENGE_RACE,job,job==RACE?211:509,970,0,NAMES[job]);
        return null;
    }
    private Step conflict(DailyRace race,String name) {
        if ("木星".equals(name) || "月光".equals(name)) {
            if (!race.target.startsWith(name)) return new Step(WRONG_RACE,RACE,0,0,0,race.target);
        }
        return null;
    }
    private boolean competitionList() throws Exception {
        return at(152,37,0x615c7d) && at(474,1255,0x3cc608) && at(572,24,0xffffff) &&
                read(11,14,124,42).equals("每日競賽") && read(45,1060,126,1096).equals("返回");
    }
    boolean canLeaveRace() throws Exception {
        return competitionList() && DailyNavigation.homeIcon(pixels) &&
                read(313,1238,348,1263).equals("主") && read(368,1238,400,1265).equals("面");
    }
    static Step closeResult() {return new Step(RACE_CLOSE,RACE,360,1180,0,"參賽結果");}
    Step resultDialog() throws Exception {
        if (at(194,54,0x86d10a) && at(496,66,0x7ccb0a) && at(238,1185,0xf0eff4) && at(471,1173,0xfdfdfe) &&
                at(136,538,0xff911c) && at(633,542,0xff911c) && at(366,512,0xf2f2f2) &&
                label(280,41,443,87).equals("參賽結果") && label(310,525,406,559).matches("合[計计][報报]酬") &&
                label(298,1158,429,1202).matches("[關关][閉闭]")) return closeResult();
        return null;
    }
    Step raceReceipt(DailyRace race) throws Exception {
        return raceReceipt(race,race.remaining());
    }
    Step raceReceipt(DailyRace race,int expected) throws Exception {
        if (expected<0 || !canLeaveRace()) return null;
        int n=DailyRace.held(read(597,8,698,42),read(613,8,683,40));
        return new Step(n>=0 && n==expected ? RACED : UNVERIFIED,RACE,0,0,n,race.target);
    }
    static Step cancelUnread(int job) {
        return new Step(UNREAD_CANCEL,job,202,834,0,"取消用户中心邮件提醒");
    }
    // Store-only upgrade screen on the TW client. Never follow the store link.
    boolean clientUpgrade() throws Exception {
        if (!at(100,404,0x85d009) || !at(600,404,0x85d009)
                || !at(25,581,0xfafafa) || !at(690,574,0xfafafa)
                || !at(359,871,0x625d7d)) return false;
        return read(246,386,473,435).matches("更新(應用程式|应用程式|应用程序)")
                && read(288,808,432,858).equals("前往商店")
                && (read(245,603,478,644).equals("目前已推出最新版本")
                    || read(240,642,482,676).matches("[請请]前往下[載载]更新"));
    }
    // This two-button resource prompt can involve several GB on a hotspot.
    // Return only a diagnostic. No download or dismissal gesture exists here.
    private boolean resourceDialog() {
        return at(100,404,0x85d009) && at(600,404,0x85d009)
                && at(25,581,0xfafafa) && at(690,574,0xfafafa)
                && at(200,871,0x625d7d) && at(521,871,0x346a00) && at(399,832,0x86d00a);
    }
    boolean downloadTimeout() throws Exception {
        return resourceDialog() && label(280,397,440,431).equals("下載錯誤")
                && label(284,604,430,642).matches("連線逾時[。.]?")
                && label(183,637,530,677).matches("請確認連線環境後再試一次[。.]?")
                && label(112,810,284,857).equals("返回標題")
                && label(459,808,574,858).equals("重試");
    }
    String downloadReason() throws Exception {
        if (!resourceDialog()
                || !read(280,397,440,431).matches("下[載载][資资]料")
                || !read(243,604,471,644).matches("[將将]下[載载]追加[資资]料[。.]?")
                || !read(145,808,256,858).equals("取消")
                || !read(484,820,550,848).equalsIgnoreCase("OK")) return "";
        java.util.regex.Matcher size=java.util.regex.Pattern.compile("\\(([0-9]{1,5}(?:\\.[0-9]{1,2})?)([KMG]B)\\)")
                .matcher(read(265,638,455,676));
        String amount=size.matches() ? " "+size.group(1)+" "+size.group(2)+" " : "";
        return "游戏需下载"+amount+"追加资料，请核对流量，在游戏内确认后再启动日常";
    }
    boolean datedNotice() throws Exception {
        return label(279,36,436,94).equals("公告") && label(65,106,232,151).matches("更新公告|最新公告")
                && label(302,1157,424,1204).equals("關閉");
    }
    // The announcement page can fail while the game itself stays online.
    // Only this full-page error has a single, wide, non-transactional close.
    boolean failedNotice() throws Exception {
        return at(90,57,0x83cf0a) && at(612,57,0x84cf0a) &&
                at(188,283,0xf9f9f9) && at(361,1080,0xf9f9f9) &&
                at(219,1180,0x625d7d) && at(500,1180,0x625d7d) &&
                at(359,1144,0x625d7d) && at(360,1219,0x625d7d) &&
                label(279,36,436,94).equals("公告") &&
                label(302,1157,424,1204).equals("關閉") &&
                label(267,556,453,592).matches("連線發生錯誤[。.]?") &&
                label(159,592,565,628).matches("請在連線環境良好的地方再試一次[。.]?");
    }
    static Step loginGift(int job) {
        return new Step(LOGIN_GIFT,job,656,1214,0,"已获得登录奖励");
    }
    static Step loginCalendar(int job) {
        return new Step(LOGIN_GIFT,job,656,1214,1,"今日登录奖励");
    }
    static Step loginPreview(int job) {
        return new Step(LOGIN_GIFT,job,656,1214,2,"快进角色宣传片");
    }
    static Step loginCards(int job) {
        return new Step(LOGIN_GIFT,job,656,1214,3,"快进支援卡宣传片");
    }
    // Full-screen runner previews can stay on their last frame indefinitely.
    // Check the two chevrons AND the stop bar, not just a round white control.
    private boolean fastForwardGlyph() {
        if (!hasFastForward() || !at(631,1214,0xffffff) || !at(678,1214,0xf8f8f8)
                || !at(653,1187,0xffffff) || !at(653,1242,0xf8f8f8)) return false;
        for (int x:new int[]{641,653,667})
            if (!at(x,1204,0xb86f3a) || !at(x,1224,0x82461b)) return false;
        for (int x:new int[]{648,659})
            if (!at(x,1204,0xffffff) || !at(x,1214,0x9c5b2a)) return false;
        return true;
    }
    Step trailer(int job) throws Exception {
        if (!fastForwardGlyph()) return null;
        if (label(126,58,587,126).equals("高級轉蛋舉辦中!")
                && label(289,1096,440,1138).equals("固有技能")
                && label(595,835,674,874).equals("附贈")) return loginPreview(job);
        if (label(361,94,689,173).equals("轉蛋舉辦中!")
                && label(12,973,85,1018).equals("SSR")
                && label(367,972,439,1018).equals("SSR")) return loginCards(job);
        return null;
    }
    boolean loginCalendar() throws Exception {
        return hasFastForward() && label(89,757,302,801).contains("今天的登入獎勵");
    }
    private boolean hasFastForward() {
        int white=0,ink=0;
        for (int y=1181;y<1252;y+=2) for (int x=621;x<692;x+=2) {
            int c=pixels.getPixel(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
            if (r>236 && g>236 && b>236) white++;
            if (r>110 && b<117 && g<170 && r>g+20) ink++;
        }
        return white>=555 && ink>=28;
    }
    private boolean pale(int x,int y) {
        int c=pixels.getPixel(x,y);
        return (c>>16&255)>=194 && (c>>8&255)>=194 && (c&255)>=194;
    }
    boolean loginReceipt() throws Exception {
        if (!hasFastForward()) return false;
        if (pale(83,697) && pale(625,697) &&
                label(181,694,546,733).matches("已[獲获]得以上[內内]容") &&
                label(184,669,547,709).length()>=2) return true;
        // Extra reward rows can move the receipt down. Reuse the line contrast
        // from DailyTextReader, confined to the pale login panel. The detected
        // text only confirms the page. It never changes where we tap.
        if (!fastForwardGlyph()) return false;
        int start=-1,end=0,previous=-1,reads=0;
        for (int y=580;y<=960;y++) {
            int ink=0,light=0;
            if (pale(83,y) && pale(625,y)) for (int x=182;x<546;x+=2) {
                int c=pixels.getPixel(x,y),g=c>>8&255;
                if (g>200) light++;
                if (g<142 && (c&255)<158 && (c>>16&255)<178) ink++;
            }
            if (ink>=2 && light>90) {
                if (start<0) start=y;
                end=y;
            } else if (start>=0 && y-end>=3) {
                if (end-start>=13 && end-start<=33) {
                    int middle=(start+end)/2;
                    if (previous>=0 && middle-previous>=26 && middle-previous<=45) {
                        if (++reads>7) return false;
                        if (label(181,middle-19,546,middle+20).matches("已[獲获]得以上[內内]容") &&
                                label(184,previous-19,547,previous+20).length()>=2) return true;
                    }
                    previous=middle;
                }
                start=-1;
            }
        }
        return false;
    }
    Step unread(int job) throws Exception {
        if (!at(96,405,0x84d00a) || !at(553,411,0x7fcd0a) || !at(100,824,0xf8f7fa) ||
                !at(283,840,0xf2f1f4) || !at(425,828,0x8dd408) || !at(605,820,0x76c203) ||
                !at(265,512,0xe8151d) || !at(322,604,0xffb228)) return null;
        return label(289,386,432,441).equals("確認") &&
                label(191,681,527,716).equals("您有一封新郵件或未讀郵件") &&
                label(229,715,507,753).equals("請前往用戶中心確認") &&
                label(138,810,266,859).equals("取消") && read(138,810,266,859).equals("取消")
                ? cancelUnread(job) : null;
    }

    private boolean twoButtonPrompt() {
        return at(96,405,0x84d00a) && at(553,411,0x7fcd0a) && at(637,827,0x93d404) &&
                at(115,817,0xfbfafc);
    }
    // This notice advertises a limited draw. Only the left, neutral close is used.
    boolean drawReminder() throws Exception {
        return twoButtonPrompt() && at(203,871,0x625d7d) && at(517,871,0x346a00) &&
                at(87,851,0xe8e5ed) && at(612,860,0x89ce04) &&
                label(202,383,519,439).equals("轉蛋保留次數通知") && read(202,383,519,439).equals("轉蛋保留次數通知") &&
                label(128,558,594,603).matches("能夠以每日免費10連抽轉蛋保留次數,?") &&
                label(168,589,551,635).matches("抽取[1-9][0-9]?次的10連抽免費轉蛋。?") &&
                label(149,696,290,741).equals("使用期限") &&
                label(440,807,611,861).equals("前往轉蛋") && read(440,807,611,861).equals("前往轉蛋") &&
                label(143,808,267,859).equals("關閉") && label(122,810,284,857).equals("關閉");
    }
    boolean trainerGuide() throws Exception {
        return twoButtonPrompt() && at(203,871,0x625d7d) && at(517,871,0x346a00) &&
                label(192,383,521,438).equals("訓練員引導使用確認") &&
                label(211,537,515,600).equals("要使用訓練員引導嗎?") &&
                label(285,682,493,732).equals("不再顯示此視窗") &&
                label(440,804,591,860).equals("使用") && read(440,804,591,860).equals("使用") &&
                label(139,807,265,860).equals("不使用") && read(139,807,265,860).equals("不使用");
    }
    boolean passReminder() throws Exception {
        return twoButtonPrompt() && at(87,851,0xe8e5ed) && at(612,860,0x89ce04) &&
                label(245,386,479,438).equals("訓練通行證") &&
                label(145,465,565,510).matches("訓練通行證的統計期間就快重置了[!！]?") &&
                label(138,810,266,859).equals("關閉") &&
                label(400,809,630,859).equals("前往訓練通行證");
    }
    // A post-login invitation, not a checkout or an existing order. Only
    // the left Cancel is eligible. Require both OCR passes on that button.
    boolean premiumInvitation() throws Exception {
        return twoButtonPrompt() && at(87,851,0xe8e5ed) && at(612,860,0x89ce04)
                && at(203,871,0x625d7d) && at(517,871,0x346a00)
                && label(191,384,536,439).equals("可購買高級通行證")
                && label(286,633,443,673).equals("高級通行證")
                && label(203,728,519,768).equals("現在可以購買高級通行證了!")
                && label(444,810,583,860).equals("購買")
                && label(135,811,265,858).equals("取消") && read(135,811,265,858).equals("取消");
    }
    // Both figures identify the prompt across two reads. Neither authorizes a purchase.
    int saleNotice() throws Exception {
        if (!twoButtonPrompt() || !at(300,526,0xe7141c) || !at(299,600,0xffb128) ||
                !at(350,451,0xfafafa) || !label(245,386,479,438).equals("限時特賣開放") ||
                !read(157,814,244,856).equals("取消") || !label(412,811,620,859).equals("前往限時特賣")) return 0;
        String body=label(139,660,585,711),remaining=label(230,743,492,786);
        if (!body.matches("限時特賣現在開放了[1-3]次[!！]?") ||
                !remaining.matches("本日開放次數還剩[0-2]次")) return 0;
        int opened=body.charAt("限時特賣現在開放了".length())-'0';
        int left=remaining.charAt("本日開放次數還剩".length())-'0';
        return opened+left<=3 ? opened*10+left : 0;
    }
    // A story unlock interrupts the arena payout. The story card itself opens a viewer.
    // Match the single centered close control and the underlying result, never the card.
    boolean storyPanel() {
        return at(186,411,0x7fcc0b) && at(566,411,0x7ecc0b) &&
                at(340,468,0x77c90b) && at(635,468,0x77c90b) &&
                at(219,835,0x625d7d) && at(500,835,0x625d7d) &&
                at(269,870,0x625d7d) && at(449,870,0x625d7d) &&
                at(180,835,0xfafafa) && at(546,835,0xfafafa) && arenaPayout();
    }
    boolean storyText() throws Exception {
        return label(240,392,480,436).equals("開放賽馬娘故事") &&
                label(257,694,463,730).equals("已開放賽馬娘故事") &&
                label(315,814,405,855).equals("關閉");
    }
    static Step closeStory() {return new Step(STORY_CLOSE,ARENA,360,835,0,"关闭故事开放提示");}

    boolean arenaPayout() {
        return at(30,28,0xdbdae1) && at(114,30,0xdcdae2) && at(138,1220,0xfcb5cf) &&
                at(221,1228,0xf9a3c2) && at(501,1224,0xb3e085) && at(561,1224,0xbbe489);
    }

    // Exit-only observations. Neither can authorize an exchange or prove its receipt.
    boolean saleCancelPrompt() throws Exception {
        return popup() && at(117,1198,0xe9e6ee) && at(202,1181,0xf3f1f6) && at(295,1173,0xf5f4f7) &&
                at(444,1171,0x94d808) && at(591,1183,0x6fbd02) &&
                at(193,1098,0xf9bc01) && at(204,1107,0xffe235) && at(204,1111,0xac5e0f) &&
                label(286,42,441,88).matches("確認[兑兌]換") &&
                label(146,1023,578,1067).matches("確定要使用金[幣币][兑兌]換選擇的道具嗎[?]") &&
                read(161,1036,343,1066).matches("確定要使用金[幣币]") &&
                label(142,1156,265,1206).equals("取消") && read(142,1156,265,1206).equals("取消") &&
                label(457,1157,577,1201).matches("[兌兑]換");
    }

    boolean saleBackAfterCancel() throws Exception {
        if (!at(150,28,0x615c7d) || !DailyNavigation.homeIcon(pixels) ||
                !at(344,1235,0x916026) || !at(353,1235,0xfffff6) || !at(376,1003,0xfebe03)) return false;
        // Cancelling may keep the selections or clear them. Reject transitions
        // and the already-exchanged list, where both controls are disabled.
        boolean selected=at(590,948,0x578305) && at(680,945,0x588103) &&
                at(245,1070,0x93d708) && at(471,1082,0x8fd104);
        boolean empty=at(590,948,0x89d208) && at(680,945,0x8bcf04) &&
                at(245,1070,0x5d8605) && at(471,1082,0x5b8203);
        return (selected || empty) && label(12,11,77,48).equals("商店") &&
                read(44,1059,116,1101).equals("返回") && label(591,930,662,971).equals("全選") &&
                label(73,994,125,1021).matches("金[幣币]") && label(411,994,463,1021).matches("金[幣币]") &&
                (label(318,331,548,365).equals("目前正在限時特賣中。") ||
                 ShopPolicy.saleHeader("商店",label(508,57,683,99),label(534,93,647,128)));
    }

    static Step storeStep(int type) {
        switch(type) {
            case SHOP_LIST:return new Step(type,SHOP,242,1095,0,"商店入口");
            case SHOP_SCROLL:return new Step(type,SHOP,531,975,0,"查找限时特卖");
            case SHOP_OPEN:return new Step(type,SHOP,202,963,0,"限时特卖");
            case SHOP_CLOSE:return new Step(type,SHOP,360,1182,0,"兑换完毕");
            case SHOP_RETURN:return new Step(type,SHOP,353,1235,0,"特卖回主页");
            case SHOP_SOLD_OUT:return new Step(type,SHOP,353,1235,0,"特卖已兑换，回主页");
            case NO_SALE:return new Step(type,SHOP,0,0,0,"未见限定标志");
            default:return null;
        }
    }
    Step store(DailyFlow f) throws Exception {
        if (f.leavingSale() && f.shopStep!=SHOP_CLOSE) {
            return popup() && at(238,1185,0xf0eff4) && at(471,1173,0xfdfdfe) &&
                    label(274,40,451,89).matches("[兑兌]換完畢") && label(303,1156,411,1200).equals("關閉") &&
                    label(253,1024,477,1064).matches("已[兑兌]換選擇的道具") ? storeStep(SHOP_CLOSE) : null;
        }
        if (!at(150,28,0x615c7d) || !label(12,11,77,48).equals("商店") || !read(44,1059,116,1101).equals("返回")) return null;
        if (DailyNavigation.homeIcon(pixels) && label(265,583,347,620).matches("已[兑兌]換") &&
                label(265,743,347,780).matches("已[兑兌]換")) {
            if (f.leavingSale() && f.shopStep==SHOP_CLOSE) return storeStep(SHOP_RETURN);
            if (!f.leavingSale() && at(590,948,0x578305) && at(680,945,0x588103) &&
                    at(245,1070,0x5d8605) && at(471,1082,0x5b8203) &&
                    label(591,930,662,971).equals("全選") && label(154,985,358,1018).equals("0") &&
                    ShopPolicy.saleHeader("商店",label(508,57,683,99),label(525,92,648,131)))
                return storeStep(SHOP_SOLD_OUT);
        }
        if (f.shopStep==SHOP_LIST && at(703,489,0x7c798d) && at(704,958,0xd3d1d9) &&
                label(141,531,293,572).matches("好友Pt[兑兌]換") && label(481,673,651,712).matches("四葉草[兑兌]換") &&
                label(140,817,298,866).matches("女神像[兑兌]換")) return storeStep(SHOP_SCROLL);
        if ((f.shopStep==SHOP_SCROLL || f.shopStep==SHOP_LIST) && at(320,949,0xffc956) && at(295,1005,0xfebd45) &&
                label(145,935,270,980).equals("限時特賣") && label(148,938,259,973).equals("限時特賣"))
            return storeStep(SHOP_OPEN);
        return null;
    }

    static Step rewardNav(int type,int bit) {
        switch(type) {
            case TASK_TAB:return bit==1 || bit==2 ? new Step(type,REWARD,bit==1?102:611,485,bit,"任务分类") : null;
            case REWARD_CLOSE:return bit==0 || bit==1 || bit==2 || bit==4 || bit==8 ?
                    new Step(type,REWARD,360,1182,bit,"领取完毕") : null;
            case MAIL_EMPTY:return bit==4 ? new Step(type,REWARD,203,1182,4,"关闭空礼物盒") : null;
            case MAIL_HOME:return bit==4 ? new Step(type,REWARD,79,1081,4,"返回主页") : null;
            case MAIL_OPEN:return bit==4 ? new Step(type,REWARD,651,917,4,"打开礼物盒") : null;
            case MAIL_MORE:return bit==4 ? new Step(type,REWARD,516,1182,4,"邮箱下一批") : null;
            case NO_EVENT_TAB:return bit==8 ? new Step(type,REWARD,0,0,8,"未见单独活动页") : null;
            default:return null;
        }
    }
    private boolean popup() {
        return at(194,54,0x86d10a) && at(496,66,0x7ccb0a);
    }
    static Step receiptStep(int bit,int inset) {
        Step full=rewardNav(REWARD_CLOSE,bit);
        if (inset==0 || full==null) return full;
        if (inset<1 || inset>348) return null;
        return new Step(REWARD_CLOSE,REWARD,360,1182-inset,bit,"领取完毕 · 居中"+inset);
    }
    // A short list is vertically centered. Find both ends of the title bar
    // and the corresponding single button before looking at receipt text.
    private int receiptInset() {
        if (popup() && at(238,1185,0xf0eff4) && at(471,1173,0xfdfdfe)) return 0;
        for (int d=348;d>0;d--) {
            if (at(194,32+d,0xb4f022) && at(194,54+d,0x86d10a) && at(496,66+d,0x7ccb0a) &&
                    at(238,1185-d,0xf0eff4) && at(471,1173-d,0xfdfdfe) &&
                    at(220,1170-d,0x89859d) && at(501,1205-d,0xd3d2da)) return d;
        }
        return -1;
    }
    Step rewardReceipt(int bit) throws Exception {
        int d=receiptInset();
        if (d<0) return null;
        String receipt=d==0 ? label(268,1090,452,1130) :
                label(bit==4 || bit==0 ? 236 : 267,1043-d,bit==4 || bit==0 ? 484 : 453,1078-d);
        boolean matches=bit!=4 && receipt.equals("已領取以上報酬") ||
                (bit==0 || bit==4) && receipt.equals("已領取選擇的禮物");
        if (!matches || !label(274,40+d,451,89+d).equals("領取完畢") ||
                !label(303,1156-d,411,1200-d).equals("關閉")) return null;
        String count=d==0 ? label(159,178,239,208) : label(162,221+d,248,258+d);
        // A two-line gift name moves the first count down. Keep the same receipt,
        // title, single close button and pending mailbox claim requirements.
        if (!count.equals("領取數") && d==0 && receipt.equals("已領取選擇的禮物") &&
                label(159,202,239,232).equals("領取數") && label(153,195,247,235).equals("領取數"))
            return receiptStep(bit,d);
        return count.equals("領取數") ? receiptStep(bit,d) : null;
    }
    Step task(int index,int remaining) throws Exception {
        if (index!=0 && index!=1 || !label(72,468,134,501).equals("每日") ||
                !label(584,470,649,501).equals("限定")) return null;
        if ((remaining & 1<<index)!=0) {
            if (!label(280,1060,436,1102).equals("一併領取")) return null;
            if (at(240,1093,0x487b07) && at(480,1083,0x5f8503) && at(266,1055,0x678b04) && at(395,1102,0x417808))
                return new Step(RECEIVED,REWARD,0,0,1<<index,RewardPolicy.MODES[index]);
            return null;
        }
        if ((remaining & 3)!=0) return rewardNav(TASK_TAB,1<<(1-index));
        if ((remaining & 8)!=0 && label(237,468,307,500).equals("主要") && label(402,464,479,507).equals("稱號"))
            return rewardNav(NO_EVENT_TAB,8);
        return remaining==4 ? rewardNav(MAIL_HOME,4) : null;
    }
    Step afterMailReceipt() throws Exception {
        Step next=gifts();
        if (next==null || next.type==MAIL_EMPTY) return next;
        if (next.type!=CLAIM || next.value!=4 || !label(548,230,668,285).equals("領取") ||
                !label(563,235,665,283).equals("領取")) return null;
        return rewardNav(MAIL_MORE,4);
    }
    Step gifts() throws Exception {
        if (!popup() || !at(70,141,0x76c80b) || !at(264,138,0x7ecd0a) || !at(379,133,0xf7f6fa) ||
                !at(117,1182,0xf2f1f5) || !label(277,38,440,90).equals("禮物盒") ||
                !label(474,112,601,154).equals("領取紀錄") || !label(141,1158,263,1200).equals("關閉") ||
                !label(203,1103,519,1140).equals("一次最多能領取100個禮物。") ||
                !label(445,1158,582,1203).equals("一併領取")) return null;
        if (!label(397,1007,592,1054).equals("篩選:OFF")) return null;
        if (at(588,1178,0x447401) && at(395,1185,0x518006) && at(628,1166,0x578103) &&
                label(250,597,471,645).equals("沒有可領取的禮物") && label(230,591,510,652).equals("沒有可領取的禮物"))
            return rewardNav(MAIL_EMPTY,4);
        if (at(588,1178,0x6cbb02) && at(395,1185,0x80cd0a) && at(628,1166,0x89ce04))
            return new Step(CLAIM,REWARD,516,1182,4,RewardPolicy.MODES[2]);
        return null;
    }

    private static boolean radio(int color) {
        int g=color>>8&255;
        return g>165 && g>(color>>16&255)+18 && (color&255)<80;
    }
    Step sortDialog(DailyRace race) throws Exception {
        if (!race.sorting() || !at(289,138,0x80cd09) || !at(436,1189,0x7aca0a) ||
                !at(118,1184,0xf1eff4) || !at(196,59,0x82cf0a) ||
                !label(275,40,453,88).equals("顯示設定") || !label(134,112,245,155).equals("排序") ||
                !label(94,253,173,295).equals("評價") || !label(139,1156,270,1201).equals("取消") ||
                !label(470,1160,555,1195).equals("OK")) return null;
        boolean active=radio(pixels.getPixel(65,266)) && radio(pixels.getPixel(60,274)) && radio(pixels.getPixel(79,278));
        if (!active && !(at(65,266,0xdcdce0) && at(60,274,0xd9d9dd) && at(79,278,0xd7d7db))) return null;
        Step s=race.step(active ? SORT_OK : SORT_SCORE,race.available());
        return race.accepts(s) ? s : null;
    }
    boolean runnerControls() throws Exception {
        return at(181,40,0x615c7d) && at(474,1255,0x3cc608) && at(244,1080,0x84cf09) && at(426,1080,0x6aba02) &&
                read(409,153,481,193).equals("資質") && read(46,1063,114,1097).equals("返回") &&
                label(321,1057,400,1105).equals("決定");
    }
    Step chooseRunner(DailyRace race) throws Exception {
        if (!race.choosing()) return null;
        return race.preferHigh ? DailyRunner.read(race,pixels,caption) : race.step(RUNNER,race.available());
    }
    Step race(DailyRace race) throws Exception {
        if (race.sorting()) return sortDialog(race);
        if (race.billed()) return null;
        if (competitionList()) {
            int n=DailyRace.held(read(597,8,698,42),read(613,8,683,40));
            if (n<0) return null;
            if (n==0) return new Step(NO_TICKETS,RACE,0,0,0,"每日竞赛券已用完");
            // Campaigns change both reward pictures. Verify each row's outer edges and
            // divider in the text column, then both race names and both distances.
            if (at(537,631,0xdedede) && at(537,677,0xe6e6e6) && at(537,757,0xb9b9c7) &&
                    at(537,774,0xdedede) && at(537,820,0xdedede) && at(537,900,0xb2b2c2) &&
                    label(256,637,352,678).equals("月光賞") && label(258,777,351,823).equals("木星盃") &&
                    read(262,691,489,738).equals("草地1600m(一哩)") && read(254,842,505,874).equals("草地2000m(中距離)"))
                return race.step(COURSE,n);
            if (at(74,707,0x28b38e) && at(294,657,0xdd9704) && read(91,716,208,759).equals("EXTREME") &&
                    read(253,667,343,700).matches("主要[報报]酬") && read(467,668,586,699).matches("首次第1[報报]酬")) {
                String prefix=venue(97,672,189,719,false);
                if (prefix.length()!=2 || !race.target.startsWith(prefix)) return conflict(race,prefix);
                if (read(329,640,505,676).equals(race.pt?"中山草地2000m":"京都草地1600m") &&
                        at(507,726,0xff4848) && at(517,744,0xff2828) && at(573,740,0xfe2a2a) && at(588,741,0xff1f1f))
                    return race.step(EXTREME,n);
            }
        }
        if (at(114,518,0x77c90b) && at(192,673,0x77c90b) && at(400,1184,0x81ce09) && at(629,1183,0x8fd104) &&
                read(274,43,446,89).matches("競賽[詳详]情") && read(266,159,445,189).equals("DAILYRACE") &&
                read(250,266,466,327).equals("EXTREME") && read(132,1152,254,1208).equals("取消")) {
            String prefix=venue(275,221,446,283,false);
            if (!race.matches(prefix,read(34,388,427,435))) return conflict(race,prefix);
            if (at(96,747,0xff2929) && at(189,750,0xff2929) && at(230,763,0xff2a2a) &&
                    at(291,1098,0x76c80b) && label(287,1071,434,1113).equals("一併參賽:ON") &&
                    label(462,1158,576,1206).equals("參賽!"))
                return race.step(RACE_DETAIL,race.available());
        }
        if (runnerControls()) {
            String prefix=venue(97,61,327,104,true);
            if (!race.matches(prefix,read(26,101,386,149))) return conflict(race,prefix);
            return chooseRunner(race);
        }
        if (batchDialog()) {
            String cost=read(476,837,553,865);
            if (!cost.equals(read(431,838,581,869))) return null;
            return race.amount(read(291,615,425,677),read(354,696,437,735),read(447,692,534,737),cost);
        }
        return null;
    }

    // A standalone bill has no course name. The probe can explain it, but only the
    // ordered course -> difficulty -> details -> runner path can authorize tickets.
    boolean batchDialog() throws Exception {
        return at(36,418,0x70c306) && at(575,422,0x75c70b) && at(383,825,0x91d608) && at(588,825,0x6bbb02) &&
                at(241,716,0x57af40) && at(434,852,0x3b6b1f) && at(416,851,0x87c772) &&
                at(195,647,0x794016) && at(207,647,0x794016) && read(145,809,255,859).equals("取消") &&
                read(177,699,271,738).equals("持有") && label(289,392,433,438).equals("一併參賽") &&
                label(457,799,579,836).equals("參賽!");
    }
}
