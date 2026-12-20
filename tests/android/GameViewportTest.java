package io.github.umafarm.local;

import java.util.Arrays;

/** Synthetic ARGB rows only. No Android graphics, OCR or screenshots required. */
public final class GameViewportTest {
    private static final int BLACK = 0xff000000, PANEL = 0xffeeeeee;
    private static int cases;

    private static GameViewport.Source frame(int height, int above, int below) {
        return (y, row) -> {
            if (y < 0 || y >= height) throw new AssertionError("row outside image");
            Arrays.fill(row, y < above || y >= height - below ? BLACK : PANEL);
        };
    }

    private static void accept(int width, int height, int pad) {
        GameViewport view = GameViewport.find(width, height, frame(height, pad, pad));
        if (view == null || view.width != width || view.top != pad || view.height != height - 2 * pad)
            throw new AssertionError("wrong crop for " + width + "x" + height);
        cases++;
    }

    private static void reject(int width, int height, GameViewport.Source source, String reason) {
        if (GameViewport.find(width, height, source) != null) throw new AssertionError(reason);
        cases++;
    }

    private static void startup() {
        GameViewport.Source black = (y, row) -> Arrays.fill(row, BLACK);
        GameViewport.Startup loading = new GameViewport.Startup();
        if (!loading.waitForFirstFrame(720, 1280, black)
                || !loading.waitForFirstFrame(720, 1280, black)
                || loading.waitForFirstFrame(720, 1280, black))
            throw new AssertionError("expected exactly two retries for black frames");
        cases++;

        for (int pixel : new int[]{0xff000001, 0}) {
            GameViewport.Source last = (y, row) -> {
                Arrays.fill(row, BLACK);
                if (y == 1279) row[719] = pixel;
            };
            GameViewport.Startup first = new GameViewport.Startup();
            if (first.waitForFirstFrame(720, 1280, last)
                    || first.waitForFirstFrame(720, 1280, black))
                throw new AssertionError("treated non-black or transparent pixels as loading");
            cases++;
        }

        GameViewport.Startup ready = new GameViewport.Startup();
        if (!ready.waitForFirstFrame(720, 1600, black)
                || ready.waitForFirstFrame(720, 1600, frame(1600, 160, 160))
                || ready.waitForFirstFrame(720, 1600, black))
            throw new AssertionError("discarded the first or second observation");
        cases++;
    }

    public static void main(String[] args) {
        startup();
        accept(720, 1280, 0);
        accept(1080, 1920, 0);
        accept(720, 1282, 1);
        accept(720, 1600, 160);
        accept(1080, 2400, 240);
        accept(1440, 3200, 320);

        GameViewport.Source unused = (y, row) -> { throw new AssertionError("invalid geometry read"); };
        if (new GameViewport.Startup().waitForFirstFrame(1280, 720, unused)
                || new GameViewport.Startup().waitForFirstFrame(720, 1601, unused)
                || new GameViewport.Startup().waitForFirstFrame(720, 1280, null))
            throw new AssertionError("retried an invalid screenshot");
        cases++;
        reject(540, 960, unused, "too small");
        reject(1280, 720, unused, "landscape");
        reject(720, 1279, unused, "short frame");
        reject(722, 1284, unused, "rounding a fractional game height");
        reject(720, 1601, unused, "fractional offset");
        reject(0, 0, unused, "empty frame");
        reject(720, Integer.MAX_VALUE - 1, unused, "impossible bitmap size");
        reject(720, 1280, null, "missing pixels");

        reject(720, 1600, frame(1600, 0, 0), "unboxed tall layout");
        reject(720, 1600, frame(1600, 320, 0), "top bar only");
        reject(720, 1600, frame(1600, 0, 320), "bottom bar only");
        reject(720, 1600, frame(1600, 159, 161), "off center");
        reject(720, 1600, frame(1600, 161, 161), "extra black inside crop");
        reject(720, 1280, frame(1280, 1, 0), "black edge inside native frame");
        reject(720, 1280, (y, row) -> Arrays.fill(row, BLACK), "all black");
        GameViewport.Source boxed = frame(1600, 160, 160);
        reject(720, 1600, (y, row) -> {
            boxed.getRow(y, row);
            if (y == 159) row[719] = 0xff000001;
        }, "one tinted pixel at end of top bar");
        reject(720, 1600, (y, row) -> {
            boxed.getRow(y, row);
            if (y == 1539) row[3] = 0xffffffff;
        }, "system icon in bottom bar");
        reject(720, 1600, (y, row) -> {
            boxed.getRow(y, row);
            if (y == 1599) row[0] = 0;
        }, "transparent border");
        reject(720, 1600, (y, row) -> {
            boxed.getRow(y, row);
            if (y == 160) Arrays.fill(row, 0, 700, BLACK);
        }, "sparse icons cannot establish the content boundary");
        reject(720, 1600, (y, row) -> {
            boxed.getRow(y, row);
            row[0] = BLACK;
        }, "left bar inside crop");
        System.out.println("GameViewport OK: " + cases + " synthetic layout cases");
    }
}
