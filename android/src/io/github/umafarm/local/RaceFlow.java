package io.github.umafarm.local;

import io.github.umafarm.local.RacePageReader.Page;

/** One entered race. The Android adapter owns focus, window and gesture callbacks. */
final class RaceFlow {
    static final int LIMIT = 6;
    enum Step {
        WAIT(0,0), STOP(0,0), WATCH(248,1174), FIRST(355,1046), RIVAL(318,758),
        SCORE(360,830), NEXT(520,1176), REWARD(525,1214);
        final int x, y;
        Step(int x, int y) { this.x = x; this.y = y; }
    }

    private Page previous = Page.UNKNOWN, candidate;
    private long lastCapture = -1, lastStamp = -1, lastNow = -1, waitingSince = -1;
    private int count;
    private boolean closed;

    Step observe(Page page, long capture, long stamp, long now, boolean foreground) {
        if (closed || !foreground || page == null || capture < 0 || stamp < 0 ||
                now < capture || now < lastNow ||
                capture <= lastCapture || stamp <= lastStamp || count >= LIMIT) return stop();
        long gap = capture - lastCapture;
        lastCapture = capture;
        lastStamp = stamp;
        lastNow = now;
        if (waitingSince < 0) waitingSince = now;
        // Resuming a background game can take longer than an in-game transition.
        // The game may show Connecting on the same WATCH page while fetching results.
        if (now - waitingSince > (count == 0 ? 15000 : previous == Page.WATCH ? 22000 : 8500)) return stop();
        // Discard a slow resume or a transient old surface, never act on it.
        // Require two fresh observations after it. In-race guards are unchanged.
        if (count == 0 && (page == Page.UNKNOWN || now - capture > 1200)) {
            candidate = null;
            return Step.WAIT;
        }
        if (now - capture > 1200) return stop();
        if (page == Page.UNKNOWN || page == previous) {
            // Blank animation or previous button still visible. Never tap it again.
            if (candidate != null) return stop();
            return Step.WAIT;
        }
        if (RacePageReader.confirm(previous, page, page) != page) return stop();
        if (candidate == null) {
            candidate = page;
            return Step.WAIT;
        }
        if (gap > 2000 || RacePageReader.confirm(previous, candidate, page) != page) return stop();
        previous = page;
        candidate = null;
        count++;
        waitingSince = now;
        switch (page) {
            case WATCH: return Step.WATCH;
            case FIRST: return Step.FIRST;
            case RIVAL: return Step.RIVAL;
            case SCORE: return Step.SCORE;
            case NEXT: return Step.NEXT;
            case REWARD:
                closed = true; // The next event requires its own strategy and evidence.
                return Step.REWARD;
            default: return stop();
        }
    }

    private Step stop() {
        closed = true;
        return Step.STOP;
    }
}
