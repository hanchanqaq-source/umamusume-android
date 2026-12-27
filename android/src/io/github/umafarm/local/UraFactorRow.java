package io.github.umafarm.local;

/** An old result has its first star at x493. The wide list has its first at
 * x564. A wide first star partially overlaps the OLD third star at x556. */
final class UraFactorRow {
    // At 720x1280 the wide name column starts at x73. The footer below the
    // list is empty at the left, well above the two decision buttons.
    static final int NORMAL_Y=228, CLEAR_Y=935;
    static int stopY(boolean clear) {return clear?CLEAR_Y:NORMAL_Y;}
    static boolean blocks(int x,int y,boolean clear) {
        int top=stopY(clear);
        return x<115 && y>=top-3 && y<=top+50;
    }
    private static int stopColour(int pixel) {
        int r=pixel>>>16&255,g=pixel>>>8&255,b=pixel&255;
        return r>=140 && r<=181 && g>=43 && g<=89 && b>=29 && b<=72 ? 1:0;
    }
    static boolean covered(int left,int middle,int right) {
        return stopColour(left)+stopColour(middle)+stopColour(right)>=2;
    }
    enum Layout { NARROW, WIDE, UNKNOWN }
    static Layout layout(boolean oldFirst,boolean wideFirst) {
        if(oldFirst)return Layout.NARROW;
        return wideFirst?Layout.WIDE:Layout.UNKNOWN;
    }
    static int stars(boolean first,boolean second,boolean third) {
        if(!first || (third && !second))return 0;
        return third?3:second?2:1;
    }
    private UraFactorRow() {}
}
