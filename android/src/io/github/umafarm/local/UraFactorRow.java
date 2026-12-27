package io.github.umafarm.local;

/** An old result has its first star at x493. The wide list has its first at
 * x564. A wide first star partially overlaps the OLD third star at x556. */
final class UraFactorRow {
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
