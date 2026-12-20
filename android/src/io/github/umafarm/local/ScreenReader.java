package io.github.umafarm.local;

import android.graphics.Bitmap;

/** Read-only, single-frame adapter. The caller owns the input bitmap and the OCR session. */
final class ScreenReader {
    private final Ocr ocr;
    private final EventReader events;
    private final Library.Snapshot data;

    ScreenReader(Ocr ocr, String regions) {
        this(ocr, regions, null);
    }

    ScreenReader(Ocr ocr, String regions, Library.Snapshot data) {
        this.ocr = ocr;
        this.events = new EventReader(ocr, regions);
        this.data = data;
    }

    static final class Observation {
        final ScreenClassifier.Page page;
        final String signature;
        final EventPolicy.Frame event;
        final int width, height, top;

        private Observation(GameViewport view, ScreenClassifier match, EventPolicy.Frame frame, String detail) {
            page = match.page;
            signature = match.signature + detail;
            event = page == ScreenClassifier.Page.EVENT ? frame : null;
            width = view == null ? 0 : view.width;
            height = view == null ? 0 : view.height;
            top = view == null ? -1 : view.top;
        }
    }

    private static final Observation INVALID = new Observation(null, ScreenClassifier.UNKNOWN, null, "");

    Observation read(Bitmap full, boolean foreground) throws Exception {
        return read(full, foreground, null, null);
    }

    interface TurnReader { String details(Bitmap screen) throws Exception; }

    Observation read(Bitmap full, boolean foreground, int[] crop, TurnReader turn) throws Exception {
        if (!foreground || ocr == null || full == null || full.isRecycled() ||
                full.getConfig() == Bitmap.Config.HARDWARE) return INVALID;
        GameViewport view = GameViewport.find(full.getWidth(), full.getHeight(),
                (y, row) -> full.getPixels(row, 0, row.length, 0, y, row.length, 1));
        if (view == null) return INVALID;
        Bitmap screen = EventReader.normalize(full, view);
        try {
            if (screen.getWidth() != GameViewport.WIDTH || screen.getHeight() != GameViewport.HEIGHT)
                return INVALID;
            EventPolicy.Frame cached = events.automatic && crop == null && data != null && data.hasMasks()
                    ? TwEventReader.lookup(screen, view.top, data) : null;
            EventPolicy.Frame frame = cached != null ? cached : events.readNormalized(screen, view.top);
            String label = crop == null ? "" : ocr.readEvent(screen, crop[0], crop[1], crop[2], crop[3]);
            if (crop != null && label.isEmpty()) return INVALID;
            // The TW choice overlay retains the turn counter behind its banner.
            boolean tw = events.automatic && frame.usable();
            ScreenClassifier match = tw
                    ? ScreenClassifier.twEvent(r -> r == ScreenClassifier.Region.TURN ? "" : r == ScreenClassifier.Region.BANNER
                            ? TwEventReader.banner(screen, ocr) : marker(screen, r), frame, label)
                    : ScreenClassifier.classify(r -> marker(screen, r), frame, label);
            String detail = turn != null && (match.page == ScreenClassifier.Page.CAREER
                    || match.page == ScreenClassifier.Page.PREVIEW)
                    ? turn.details(screen) : "";
            return new Observation(view, match, frame, detail);
        } finally {
            if (screen != full) screen.recycle();
        }
    }

    // A blank high-confidence result can come from a very wide label with large margins.
    // Keep the whole ink extent, including punctuation. Never choose a substring by its meaning.
    private String marker(Bitmap screen, ScreenClassifier.Region region) throws Exception {
        if (region == ScreenClassifier.Region.REST && Coach.summerButton(screen,ocr)) return "休息";
        if (region == ScreenClassifier.Region.TRAIN && Coach.trainingButton(screen,ocr)) return "訓練";
        String full = ocr.readEvent(screen, region.left, region.top, region.right, region.bottom);
        if (!full.isEmpty()) return full;
        int width = region.right - region.left, height = region.bottom - region.top;
        int[] pixels = new int[width * height];
        screen.getPixels(pixels, 0, width, region.left, region.top, width, height);
        int left = width, right = 0, top = height, bottom = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int c = pixels[y * width + x];
                if ((c >>> 24) != 255) return "";
                int shade = ((c >>> 16) & 255) + ((c >>> 8) & 255) + (c & 255);
                if (shade >= 630) continue;
                left = Math.min(left, x);
                top = Math.min(top, y);
                right = Math.max(right, x + 1);
                bottom = Math.max(bottom, y + 1);
            }
        }
        if (right - left < 12 || bottom - top < 12 ||
                Math.min(Math.min(left, width - right), Math.min(top, height - bottom)) < 3) return "";
        // Re-read the same complete line twice with different whitespace on either side.
        int x0 = left + region.left, x1 = right + region.left;
        int y0 = top + region.top, y1 = bottom + region.top;
        String compact = ocr.readEvent(screen, x0 - 3, y0 - 3, x1 + 3, y1 + 3);
        if (compact.isEmpty()) return "";
        String check = ocr.readEvent(screen, Math.max(region.left, x0 - 5), Math.max(region.top, y0 - 5),
                Math.min(region.right, x1 + 5), Math.min(region.bottom, y1 + 5));
        return compact.equals(check) ? compact : "";
    }
}
