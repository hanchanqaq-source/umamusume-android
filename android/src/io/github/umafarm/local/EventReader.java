package io.github.umafarm.local;

import android.graphics.Bitmap;
import android.graphics.Rect;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Read-only event replay. The caller owns the software bitmap and the OCR session. */
final class EventReader {
    // Example for a synthetic panel. Real frames need user-supplied calibration.
    static final String EXAMPLE_REGIONS = "70,225,650,295\n70,480,650,900";
    private static final int WIDTH = 720, HEIGHT = 1280;
    private static final int MARGIN = 7;
    private final Ocr ocr;
    private final Rect titleArea, optionsArea;

    /** Two lines of left,top,right,bottom at 720x1280. Include every option in the second box. */
    EventReader(Ocr ocr, String regions) {
        this.ocr = ocr;
        Rect[] boxes = parse(regions);
        titleArea = boxes == null ? null : boxes[0];
        optionsArea = boxes == null ? null : boxes[1];
    }

    static boolean valid(String regions) {
        return parse(regions) != null;
    }

    private static Rect[] parse(String regions) {
        if (regions == null || regions.length() > 128) return null;
        String[] lines = regions.trim().split("[\n;；]", -1);
        if (lines.length != 2) return null;
        Rect[] boxes = new Rect[2];
        for (int i = 0; i < 2; i++) {
            String[] parts = lines[i].split("[,，]", -1);
            if (parts.length != 4) return null;
            int[] edge = new int[4];
            for (int j = 0; j < 4; j++) {
                String token = parts[j].trim();
                if (!token.matches("[0-9]{1,4}")) return null;
                edge[j] = Integer.parseInt(token);
            }
            Rect box = new Rect(edge[0], edge[1], edge[2], edge[3]);
            if (box.right > WIDTH || box.bottom > HEIGHT || box.width() < 40 ||
                    box.height() < (i == 0 ? 26 : 90)) return null;
            boxes[i] = box;
        }
        return boxes[0].bottom <= boxes[1].top ? boxes : null;
    }

    EventPolicy.Frame read(Bitmap bitmap, boolean foreground) throws Exception {
        EventPolicy.Frame unknown = new EventPolicy.Frame(foreground, "", new String[0], new int[0]);
        if (!foreground || titleArea == null || bitmap == null || bitmap.isRecycled() ||
                bitmap.getConfig() == Bitmap.Config.HARDWARE || bitmap.getWidth() < WIDTH ||
                bitmap.getWidth() * 16L != bitmap.getHeight() * 9L) return unknown;
        Bitmap screen = Bitmap.createScaledBitmap(bitmap, WIDTH, HEIGHT, true);
        try {
            List<Rect> titles = lines(screen, titleArea, 1);
            if (titles.size() != 1) return unknown;
            List<Rect> options = lines(screen, optionsArea, 3);
            if (options.size() < 2) return unknown;
            String title = readLine(screen, titles.get(0));
            if (title.isEmpty()) return unknown;
            String[] rows = new String[options.size()];
            int[] y = new int[rows.length];
            for (int i = 0; i < rows.length; i++) {
                Rect line = options.get(i);
                rows[i] = readLine(screen, line);
                if (rows[i].isEmpty()) return unknown;
                y[i] = line.centerY();
            }
            return new EventPolicy.Frame(true, title, rows, y);
        } finally {
            if (screen != bitmap) screen.recycle();
        }
    }

    // The recognizer suppresses low-confidence lines. Require agreement under two crops too.
    private String readLine(Bitmap screen, Rect line) throws Exception {
        String text = ocr.readEvent(screen, line.left - 4, line.top - 4, line.right + 4, line.bottom + 4);
        if (text.isEmpty()) return "";
        String check = ocr.readEvent(screen, line.left - MARGIN, line.top - MARGIN,
                line.right + MARGIN, line.bottom + MARGIN);
        return text.equals(check) ? text : "";
    }

    // Only accept dark single-line labels on light panels. A panel may contain all choices.
    // Derive y from the ink in this frame, never from the configured rectangle or a rule.
    private static List<Rect> lines(Bitmap screen, Rect area, int maxLines) {
        List<Rect> found = new ArrayList<>();
        int[] pixels = new int[area.width()];
        Rect line = null;
        int clear = 0, panelHeight = 0, panelLines = 0;
        for (int y = area.top; y <= area.bottom; y++) {
            int light = 0, left = area.right, right = area.left;
            if (y < area.bottom) {
                screen.getPixels(pixels, 0, pixels.length, area.left, y, pixels.length, 1);
                for (int i = 0; i < pixels.length; i++) {
                    int c = pixels[i];
                    if ((c >>> 24) != 255) return Collections.emptyList();
                    int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    if (r >= 215 && g >= 215 && b >= 215) light++;
                    if (r + g + b < 480) {
                        left = Math.min(left, area.left + i);
                        right = area.left + i + 1;
                    }
                }
            }
            if (light * 2 < pixels.length) {
                // The final sentinel row also checks the trailing margin and empty panels.
                if (line != null || (panelHeight >= 26 && panelLines == 0)) return Collections.emptyList();
                clear = panelHeight = panelLines = 0;
                continue;
            }
            panelHeight++;
            if (left < right) {
                if (left - area.left < MARGIN || area.right - right < MARGIN) return Collections.emptyList();
                if (line == null) {
                    if (clear < MARGIN || found.size() == maxLines) return Collections.emptyList();
                    line = new Rect(left, y, right, y + 1);
                } else {
                    line.union(left, y, right, y + 1);
                }
                clear = 0;
            } else if (++clear == MARGIN && line != null) {
                if (line.height() < 12 || line.height() > 55 || line.width() < 16 ||
                        (!found.isEmpty() && line.centerY() - found.get(found.size() - 1).centerY() < 65))
                    return Collections.emptyList();
                found.add(line);
                panelLines++;
                line = null;
            }
        }
        return found;
    }
}
