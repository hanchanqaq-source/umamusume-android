package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Only leave a recognized, unobscured tab via the game's own central home button. */
final class DailyNavigation {
    static final int X=358, Y=1216;
    private static final String DRAW="转蛋", FORM="编组强化";
    static final String SOCIETY="社团大厅", TASKS="任务列表", TEAM_LOBBY="竞技场大厅";
    static final String HUB="竞赛大厅", CHALLENGE_MENU="每日挑战", COURSES="赛事列表";
    static final String LEGEND_CARD="传奇对手";
    static final String TEAM="竞技场", DAILY="每日竞赛";
    interface Text { String read(int x,int y,int right,int bottom) throws Exception; }

    static boolean at(FrameHealth.Pixels p,int x,int y,int rgb) {
        int c=p.getPixel(x,y);
        return Math.abs((c>>16&255)-(rgb>>16&255))<=18 &&
                Math.abs((c>>8&255)-(rgb>>8&255))<=18 && Math.abs((c&255)-(rgb&255))<=18;
    }

    static final String START="TAP TO START", BLINK="启动动画";
    // The movie and the logo change with the event. Both corner controls and the
    // version are fixed. A dim/partial prompt identifies the page but grants no tap.
    static String title(int w,int h,FrameHealth.Pixels p,Text t) throws Exception {
        if (w!=720 || h!=1280 || !at(p,54,1221,0x005aad) || !at(p,64,1226,0xffffff) ||
                !at(p,671,1219,0xb9713b) || !at(p,665,1229,0x9f5d2c) ||
                !at(p,661,1243,0x7c4218) || !at(p,680,1206,0xffffff)) return "";
        String version=normalize(t.read(27,9,228,43));
        if (!version.matches("Ver[.]\\d+[.]\\d+[.]\\d+(-\\d+)?")) return "";
        return normalize(t.read(199,1101,521,1150)).equals("TAPTOSTART") ? START : BLINK;
    }
    static Step start(int job) {return new Step(START_TITLE,job,360,1125,0,START);}
    static boolean validStart(Step s) {return routable(s.job) && start(s.job).same(s);}

    static boolean homeIcon(FrameHealth.Pixels p) {
        return at(p,271,1255,0xf0eff3) && at(p,358,1205,0x6598cb) && at(p,302,1205,0xa0d342) &&
                at(p,407,1224,0x9ec844) && at(p,422,1233,0xafe249);
    }
    // Festival labels can shift the glyph under the old single-pixel test.
    // Check the two inactive edges independently of the moving sign above it.
    static boolean raceLabel(FrameHealth.Pixels p,Text t) throws Exception {
        return at(p,474,1255,0xe3dee5) && at(p,580,1250,0xefeef1)
                && t.read(496,1238,554,1264).matches("[競竞][賽赛]");
    }
    static boolean festivalCart(FrameHealth.Pixels p) {
        if (!at(p,240,1095,0xe6e6e6) || !at(p,230,1099,0xffffff)) return false;
        // NEW and the event badge overlap the cart handle. The basket base
        // and both wheels remain visible. This never proves a sale is open.
        return at(p,230,1084,0x7b4022) && at(p,238,1098,0x7a3e1e) && at(p,256,1098,0x7a3e1e)
                && at(p,227,1109,0x4988db) && at(p,264,1109,0x458ae3);
    }

    static String source(int width,int height,FrameHealth.Pixels p,Text t) throws Exception {
        // The main tab is grey when inactive. Check the school building, trees and
        // neighbouring tabs. Do not match the animated banner or any draw controls.
        if (width!=720 || height!=1280 || !homeIcon(p)) return "";
        if (!at(p,152,1255,0xe3dfe3) || !at(p,474,1255,0xe3dee5)) return "";
        boolean draw=at(p,592,1255,0xe93bcc) && at(p,28,1255,0xe3dfe3);
        boolean form=at(p,28,1255,0xfd508a) && at(p,592,1255,0xe3dfe6);
        if (!draw && !form) return "";
        // The offline character set has no 頁. Check the outside glyphs independently.
        if (!"主".equals(t.read(313,1238,348,1263)) || !"面".equals(t.read(368,1238,400,1265)) ||
                !"故事".equals(t.read(138,1229,237,1269)) ||
                !t.read(496,1238,554,1264).matches("[競竞][賽赛]")) return "";
        if (draw && !t.read(50,17,134,60).matches("[轉转]蛋")) return "";
        return draw ? DRAW : FORM;
    }

    static boolean routable(int job) {
        return job==ARENA || job==CLUB || job==LEGEND || job==RACE || job==REWARD || job==EVENT || job==SHOP;
    }

    static Step home(int job,String from) {
        return TASKS.equals(from) ? new Step(RETURN_HOME,job,79,1081,0,from) : new Step(RETURN_HOME,job,X,Y,0,from);
    }

    static boolean valid(Step s) {
        if (TASKS.equals(s.key)) return routable(s.job) && s.job!=EVENT && s.job!=REWARD && home(s.job,TASKS).same(s);
        return routable(s.job) && s.type==RETURN_HOME && s.x==X && s.y==Y && s.value==0 &&
                (DRAW.equals(s.key) || FORM.equals(s.key) || TEAM.equals(s.key) || DAILY.equals(s.key) ||
                        LEGEND_CARD.equals(s.key) && s.job!=LEGEND ||
                        SOCIETY.equals(s.key) && (s.job==REWARD || s.job==EVENT || s.job==SHOP) ||
                        HUB.equals(s.key) && s.job!=ARENA && s.job!=RACE && s.job!=LEGEND ||
                        CHALLENGE_MENU.equals(s.key) && s.job!=RACE && s.job!=LEGEND ||
                        COURSES.equals(s.key) && s.job!=RACE || TEAM_LOBBY.equals(s.key) && s.job!=ARENA);
    }
    private DailyNavigation() {}
}
