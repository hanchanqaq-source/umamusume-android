package io.github.umafarm.local;

import static io.github.umafarm.local.DailyFlow.*;

/** Detect the animated arena record banner independently of team, points and rank. */
final class ArenaRecord {
    static final int NONE=0, FADING=1, READY=2;
    static final long PAIR_MS=2000;
    private ArenaRecord() {}

    private static boolean at(FrameHealth.Pixels frame,int x,int y,int rgb) {
        int pixel=frame.getPixel(x,y);
        return Math.abs((pixel>>16&255)-(rgb>>16&255))<=18 &&
                Math.abs((pixel>>8&255)-(rgb>>8&255))<=18 &&
                Math.abs((pixel&255)-(rgb&255))<=18;
    }

    static int read(int width,int height,FrameHealth.Pixels p,DailyNavigation.Text text) throws Exception {
        // Sample all three stripes in the center corridor. Both possible stop
        // docks cover the outside of the upper ribbon, even at normal font size.
        if (width!=720 || height!=1280 || !at(p,312,282,0xd1fb42) ||
                !at(p,360,323,0x2dcc70) || !at(p,403,349,0xadeb04) ||
                !at(p,40,779,0xadeb04) || !at(p,79,817,0x42d17f) || !at(p,619,787,0xd1fb42) ||
                !at(p,135,563,0xffffff) || !at(p,619,603,0xffffff) || !at(p,605,936,0x77c90b) ||
                !"更新高分".equals(ArenaRound.clean(text.read(171,386,417,481)))) return NONE;
        return "TAP".equals(ArenaRound.clean(text.read(294,1054,447,1129))) ? READY : FADING;
    }

    static Step step() {
        return new Step(HIGH_SCORE,DailyChecklist.ARENA,360,1092,0,"更新高分");
    }
}
