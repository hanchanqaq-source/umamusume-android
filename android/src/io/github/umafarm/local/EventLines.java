package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Segment a calibrated light panel in reference coordinates, without Android dependencies. */
final class EventLines {
    static final int MARGIN = 7;
    interface Source { void getRow(int y, int[] pixels); }

    static final class Box {
        int left, right, bottom;
        final int top;
        Box(int left, int top, int right) {
            this.left = left;
            this.top = top;
            this.right = right;
            bottom = top + 1;
        }
        int centerY() { return (top + bottom) / 2; }
    }

    static List<Box> find(int x, int top, int width, int bottom, int maxLines, Source source) {
        if (width <= 0 || width > 720 || top >= bottom) return Collections.emptyList();
        List<Box> found = new ArrayList<>();
        int[] pixels = new int[width];
        Box line = null;
        int clear = 0;
        for (int y = top; y < bottom; y++) {
            source.getRow(y, pixels);
            int light = 0, left = width, right = 0;
            for (int i = 0; i < width; i++) {
                int c = pixels[i];
                if ((c >>> 24) != 255) return Collections.emptyList();
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                if (r >= 215 && g >= 215 && b >= 215) light++;
                if (r + g + b < 480) {
                    left = Math.min(left, i);
                    right = i + 1;
                }
            }
            // A dark strip could be an inverted/disabled option. Never silently skip it.
            if (light * 2 < width) return Collections.emptyList();
            if (left < right) {
                if (left < MARGIN || width - right < MARGIN) return Collections.emptyList();
                if (line == null) {
                    if (clear < MARGIN || found.size() == maxLines) return Collections.emptyList();
                    line = new Box(x + left, y, x + right);
                } else {
                    line.left = Math.min(line.left, x + left);
                    line.right = Math.max(line.right, x + right);
                    line.bottom = y + 1;
                }
                clear = 0;
            } else if (++clear == MARGIN && line != null) {
                int height = line.bottom - line.top;
                if (height < 12 || height > 55 || line.right - line.left < 16 ||
                        (!found.isEmpty() && line.centerY() - found.get(found.size() - 1).centerY() < 65))
                    return Collections.emptyList();
                found.add(line);
                line = null;
            }
        }
        return line == null ? found : Collections.emptyList();
    }
}
