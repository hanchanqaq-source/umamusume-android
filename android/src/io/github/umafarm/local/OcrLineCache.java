package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Arrays;

/** Per OCR session. The owner serializes reads and clears on the recognition worker. */
final class OcrLineCache {
    static final int MAX_ENTRIES = 24;
    static final int MAX_PIXELS = 256 * 1024; // 1 MiB of ARGB, plus bounded text and metadata
    static final int MAX_TEXT = 512;

    interface Inference<E extends Exception> {
        String run() throws E;
    }

    private static final class Entry {
        final int left, top, right, bottom, screenWidth, screenHeight;
        final float threshold;
        final int[] pixels;
        final String text;

        Entry(int left, int top, int right, int bottom, int screenWidth, int screenHeight,
              float threshold, int[] source, int count, String text) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.screenWidth = screenWidth;
            this.screenHeight = screenHeight;
            this.threshold = threshold;
            this.pixels = Arrays.copyOf(source, count);
            this.text = text;
        }

        boolean samePixels(int[] source, int count) {
            if (pixels.length != count) return false;
            for (int i = 0; i < count; i++) if (pixels[i] != source[i]) return false;
            return true;
        }
    }

    private final ArrayList<Entry> recent = new ArrayList<>(MAX_ENTRIES);
    private int pixelCount;

    /** The model height is fixed. The active pixel count determines width and all zero padding. */
    <E extends Exception> String read(int left, int top, int right, int bottom,
            int screenWidth, int screenHeight, float threshold, int[] source, int count,
            Inference<E> inference) throws E {
        if (count <= 0 || count > source.length || count > MAX_PIXELS ||
                !(threshold >= 0 && threshold <= 1)) return inference.run();
        for (int i = recent.size() - 1; i >= 0; i--) {
            Entry e = recent.get(i);
            if (e.left != left || e.top != top || e.right != right || e.bottom != bottom ||
                    e.screenWidth != screenWidth || e.screenHeight != screenHeight ||
                    e.threshold != threshold || !e.samePixels(source, count)) continue;
            if (i != recent.size() - 1) recent.add(recent.remove(i));
            return e.text;
        }
        // Commit only after inference and resource cleanup both returned normally.
        String text = inference.run();
        if (text == null || text.length() > MAX_TEXT) return text;
        while (recent.size() >= MAX_ENTRIES || pixelCount + count > MAX_PIXELS) discardOldest();
        recent.add(new Entry(left, top, right, bottom, screenWidth, screenHeight,
                threshold, source, count, text));
        pixelCount += count;
        return text;
    }

    private void discardOldest() {
        int[] pixels = recent.remove(0).pixels;
        pixelCount -= pixels.length;
        Arrays.fill(pixels, 0);
    }

    void clear() {
        while (!recent.isEmpty()) discardOldest();
    }
}
