package io.github.umafarm.local;

import io.github.umafarm.local.DailyShortcut.Action;
import io.github.umafarm.local.DailyShortcut.Frame;
import io.github.umafarm.local.DailyShortcut.ShortMode;
import static io.github.umafarm.local.DailyShortcut.Action.*;
import static io.github.umafarm.local.DailyShortcut.ShortMode.*;

public final class DailyShortcutTest {
    private static int checks;

    private static Frame frame(long stamp, String page, boolean started, ShortMode mode, boolean result) {
        return new Frame(stamp, page, true, true, started, mode, result, false, false);
    }

    private static void expect(Action expected, Action actual) {
        if (actual != expected) throw new AssertionError("daily check " + checks +
                " expected " + expected + " got " + actual);
        checks++;
    }

    private static void stable(boolean started, ShortMode mode, boolean result, Action expected) {
        expect(expected, new DailyShortcut().decide(frame(1,"A",started,mode,result),
                                                   frame(2,"A",started,mode,result)));
    }

    private static Frame blocked(long stamp, int reason) {
        return new Frame(stamp, "A", reason != 0, reason != 1, true, ON, true,
                reason == 2, reason == 3);
    }

    public static void main(String[] args) {
        stable(false, OFF, true, TURN_ON_SHORT_MODE);
        stable(false, OFF, false, TURN_ON_SHORT_MODE);
        stable(false, ON, true, VIEW_RESULT);
        stable(false, ON, false, MANUAL);
        stable(false, MISSING, true, MANUAL);
        stable(false, MISSING, false, MANUAL);
        for (ShortMode mode : ShortMode.values()) {
            stable(true, mode, true, VIEW_RESULT);
            stable(true, mode, false, MANUAL);
        }

        Frame a = frame(1,"A",true,ON,true), b = frame(2,"A",true,ON,true);
        for (int reason = 0; reason < 4; reason++) {
            expect(HOLD, new DailyShortcut().decide(blocked(1,reason), blocked(2,reason)));
            expect(HOLD, new DailyShortcut().decide(a, blocked(2,reason)));
            expect(HOLD, new DailyShortcut().decide(blocked(1,reason), b));
        }
        for (String page : new String[]{null, "", "  "}) {
            expect(HOLD, new DailyShortcut().decide(frame(1,page,true,ON,true),
                                                    frame(2,page,true,ON,true)));
        }
        for (Frame other : new Frame[]{null, a, frame(2,"B",true,ON,true),
                frame(2,"A",false,ON,true), frame(2,"A",true,OFF,true),
                frame(2,"A",true,ON,false), frame(2,"A",true,null,true)}) {
            expect(HOLD, new DailyShortcut().decide(a, other));
        }
        expect(HOLD, new DailyShortcut().decide(null, b));
        expect(HOLD, new DailyShortcut().decide(b, a));
        expect(HOLD, new DailyShortcut().decide(frame(-1,"A",true,ON,true), b));
        stable(true, null, true, HOLD);

        DailyShortcut task = new DailyShortcut();
        expect(TURN_ON_SHORT_MODE, task.decide(frame(1,"A",false,OFF,true), frame(2,"A",false,OFF,true)));
        expect(HOLD, task.decide(frame(3,"A",false,OFF,true), frame(4,"A",false,OFF,true)));
        expect(VIEW_RESULT, task.decide(frame(5,"A",false,ON,true), frame(6,"A",false,ON,true)));
        expect(HOLD, task.decide(frame(7,"A",true,ON,true), frame(8,"A",true,ON,true)));
        expect(HOLD, task.decide(frame(8,"B",true,ON,true), frame(9,"B",true,ON,true)));
        expect(VIEW_RESULT, task.decide(frame(10,"B",true,ON,true), frame(11,"B",true,ON,true)));
        expect(HOLD, task.decide(frame(12,"A",true,ON,true), frame(13,"A",true,ON,true)));
        expect(HOLD, task.decide(frame(14,"B",false,OFF,true), frame(15,"B",false,OFF,true)));
        System.out.println("DailyShortcut OK: " + checks + " checks");
    }
}
