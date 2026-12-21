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
    private String label(int x,int y,int r,int b) throws Exception {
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
    private String read(int x,int y,int r,int b) throws Exception {
        return ArenaRound.clean(text.read(x,y,r,b));
    }
    private boolean at(int x,int y,int rgb) {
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
        return at(506,1255,0x9b9bae) && at(580,1250,0xefeef1) && clubLobby() &&
                read(496,1238,554,1264).equals("競賽");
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
    Step hub(int job) throws Exception {
        if (job!=RACE && job!=LEGEND || !at(474,1255,0x3cc608)) return null;
        if (at(152,180,0x61c406) && at(98,917,0xffffff) && at(278,1078,0xfbfbff) &&
                label(119,1065,321,1096).equals("每日挑戰內容") &&
                read(166,904,289,939).equals("伍競技場"))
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
    Step raceReceipt(DailyRace race) throws Exception {
        if (!race.billed() || !canLeaveRace()) return null;
        int n=DailyRace.held(read(597,8,698,42),read(613,8,683,40));
        int expected=race.available()-tickets(race.limit,race.available());
        return new Step(n>=0 && n==expected ? RACED : UNVERIFIED,RACE,0,0,n,race.target);
    }
    Step race(DailyRace race) throws Exception {
        if (race.billed()) return null;
        if (competitionList()) {
            int n=DailyRace.held(read(597,8,698,42),read(613,8,683,40));
            if (n<0) return null;
            if (n==0) return new Step(NO_TICKETS,RACE,0,0,0,"每日竞赛券已用完");
            if (at(83,694,0xffd00f) && at(94,821,0x2d5986) && at(523,820,0xdedede) &&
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
        if (at(181,40,0x615c7d) && at(474,1255,0x3cc608) && at(244,1080,0x84cf09) && at(426,1080,0x6aba02) &&
                read(409,153,481,193).equals("資質") && read(46,1063,114,1097).equals("返回") &&
                label(321,1057,400,1105).equals("決定")) {
            String prefix=venue(97,61,327,104,true);
            if (!race.matches(prefix,read(26,101,386,149))) return conflict(race,prefix);
            return race.step(RUNNER,race.available());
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
