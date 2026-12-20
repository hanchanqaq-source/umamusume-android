package io.github.umafarm.local;

import io.github.umafarm.local.ScreenClassifier.Page;
import io.github.umafarm.local.EventPolicy.Frame;

public final class ScreenReviewTest {
    private static int checks;
    private static final String[] ROWS = {"A", "B"};
    private static final EventPolicy.Entry[] RULES = {
            new EventPolicy.Entry("T", ROWS, "B", "test")
    };
    private static ScreenReview review() { return new ScreenReview(1, RULES); }
    private static Frame frame() { return new Frame(true, "T", ROWS, new int[]{100, 300}); }
    private static String read(ScreenReview review, Page page, int n, Frame f) {
        return review.accept(n, n + 5, n, true, page, "same", 720, 1280, 0, f);
    }
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
        checks++;
    }
    private static ScreenReview first() {
        ScreenReview r = review();
        check(read(r, Page.EVENT, 10, frame()) == null, "published after one frame");
        return r;
    }
    private static void pause(String value) {
        check(value != null && value.contains("暂停") && !value.contains("对应第"), "expected hold: " + value);
    }
    public static void main(String[] args) {
        for (Page p : new Page[]{Page.HOME, Page.CAREER, Page.RACE, Page.RESULT}) {
            ScreenReview r = review();
            check(read(r, p, 10, null) == null, "first frame " + p);
            String label = read(r, p, 12, null);
            check(label != null && !label.contains("暂停"), "failed stable " + p);
            if (p == Page.RESULT) check(label.contains("未计入"), "premature completion");
            check(read(r, p, 14, null).contains("结束"), "stale review reused");
        }
        pause(read(review(), Page.UNKNOWN, 10, null));
        pause(read(review(), Page.EVENT, 10, null));
        pause(read(first(), Page.HOME, 20, null));
        pause(first().accept(20, 25, 10, true, Page.EVENT, "same", 720, 1280, 0, frame()));
        pause(first().accept(20, 25, 20, false, Page.EVENT, "same", 720, 1280, 0, frame()));
        pause(first().accept(20, 25, 20, true, Page.EVENT, "same", 720, 1280, 32, frame()));
        pause(first().accept(20, 25, 20, true, Page.EVENT, "same", 1080, 1920, 0, frame()));
        pause(first().accept(20, 25, 20, true, Page.EVENT, "different", 720, 1280, 0, frame()));
        pause(first().accept(20, 6011, 20, true, Page.EVENT, "same", 720, 1280, 0, frame()));
        pause(read(first(), Page.EVENT, 20, new Frame(true, "T", ROWS, new int[]{101, 300})));
        Frame repeated = frame();
        ScreenReview reused = review();
        read(reused, Page.EVENT, 10, repeated);
        pause(read(reused, Page.EVENT, 20, repeated));
        ScreenReview blank = new ScreenReview(2, null);
        read(blank, Page.EVENT, 10, frame());
        pause(read(blank, Page.EVENT, 20, frame()));
        check(read(first(), Page.EVENT, 20, frame()).contains("对应第 2 项"), "wrong suggestion");
        System.out.println("ScreenReview OK: " + checks + " checks");
    }
}
