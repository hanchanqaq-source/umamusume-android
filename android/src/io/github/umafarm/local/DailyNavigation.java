package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;
import static io.github.umafarm.local.DailyFlow.*;

/** Only leave a recognized, unobscured tab via the game's own central home button. */
final class DailyNavigation {
    private static final int X=358, Y=1216;
    private static final String DRAW="转蛋", FORM="编组强化";
    static final String TEAM="竞技场", DAILY="每日竞赛";
    interface Text { String read(int x,int y,int right,int bottom) throws Exception; }

    private static boolean at(FrameHealth.Pixels p,int x,int y,int rgb) {
        int c=p.getPixel(x,y);
        return Math.abs((c>>16&255)-(rgb>>16&255))<=18 &&
                Math.abs((c>>8&255)-(rgb>>8&255))<=18 && Math.abs((c&255)-(rgb&255))<=18;
    }

    static boolean homeIcon(FrameHealth.Pixels p) {
        return at(p,271,1255,0xf0eff3) && at(p,358,1205,0x6598cb) && at(p,302,1205,0xa0d342) &&
                at(p,407,1224,0x9ec844) && at(p,422,1233,0xafe249);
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
        return job==ARENA || job==CLUB || job==LEGEND || job==RACE || job==REWARD;
    }

    static Step home(int job,String from) {return new Step(RETURN_HOME,job,X,Y,0,from);}

    static boolean valid(Step s) {
        return routable(s.job) && s.type==RETURN_HOME && s.x==X && s.y==Y && s.value==0 &&
                (DRAW.equals(s.key) || FORM.equals(s.key) || TEAM.equals(s.key) || DAILY.equals(s.key));
    }
    private DailyNavigation() {}
}
