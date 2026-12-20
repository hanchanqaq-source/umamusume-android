package io.github.umafarm.local;

import java.util.Arrays;
import java.util.List;

/** Synthetic pixel rows exercise segmentation only. No OCR, screenshots or device required. */
public final class EventLinesTest {
    private static List<EventLines.Box> panel(int limit, int end, int dark, int... starts) {
        return EventLines.find(70, 480, 580, end, limit, (y, row) -> {
            Arrays.fill(row, 0xffffffff);
            for (int start : starts) {
                if (y >= start && y < start + 24) Arrays.fill(row, 60, 185, 0xff222222);
            }
            if (y >= dark && y < dark + 50) {
                Arrays.fill(row, 0xff101010);
                if (y >= dark + 10 && y < dark + 35) Arrays.fill(row, 60, 185, 0xffffffff);
            }
        });
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        List<EventLines.Box> three = panel(3, 900, 0, 510, 610, 710);
        check(three.size() == 3 && three.get(0).left == 130 && three.get(0).right == 255
                && three.get(2).centerY() == 722, "three rows and absolute coordinates");
        check(panel(3, 900, 0, 510, 610).size() == 2, "two rows");
        check(panel(3, 900, 600, 510, 710).isEmpty(), "inverted middle option");
        check(panel(3, 900, 490, 610, 710).isEmpty(), "inverted first option");
        check(panel(3, 900, 710, 510, 610).isEmpty(), "inverted last option");
        check(panel(3, 900, 0, 510, 610, 710, 810).isEmpty(), "unexpected fourth option");
        check(panel(3, 735, 0, 510, 610, 710).isEmpty(), "cropped final line");
        check(panel(3, 900, 0, 510, 570).isEmpty(), "overlapping options");
        check(panel(1, 900, 0, 510, 610).isEmpty(), "ambiguous title");
        System.out.println("EventLines OK: 9 synthetic layout cases");
    }
}
