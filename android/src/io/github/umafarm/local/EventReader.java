package io.github.umafarm.local;

import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.graphics.Rect;

import io.github.umafarm.local.EventLines.Box;
import static io.github.umafarm.local.EventLines.MARGIN;
import static io.github.umafarm.local.GameViewport.HEIGHT;
import static io.github.umafarm.local.GameViewport.WIDTH;
import java.util.List;

/** Read-only event replay. The caller owns the software bitmap and the OCR session. */
final class EventReader {
    // Explicit regions retain the light-panel reader. Empty settings use the TW layout.
    static final String EXAMPLE_REGIONS = "70,225,650,295\n70,480,650,900";
    private final Ocr ocr;
    private final Rect titleArea, optionsArea;
    final boolean automatic;

    /** Two lines of left,top,right,bottom at 720x1280. Include every option in the second box. */
    EventReader(Ocr ocr, String regions) {
        this.ocr = ocr;
        automatic = regions == null || regions.trim().isEmpty();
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
        if (!foreground || (!automatic && titleArea == null) || bitmap == null || bitmap.isRecycled() ||
                bitmap.getConfig() == Bitmap.Config.HARDWARE) return unknown;
        GameViewport view = GameViewport.find(bitmap.getWidth(), bitmap.getHeight(),
                (y, row) -> bitmap.getPixels(row, 0, row.length, 0, y, row.length, 1));
        if (view == null) return unknown;
        Bitmap screen = normalize(bitmap, view);
        try {
            return readNormalized(screen, view.top);
        } finally {
            if (screen != bitmap) screen.recycle();
        }
    }

    EventPolicy.Frame readNormalized(Bitmap screen, int viewportTop) throws Exception {
        EventPolicy.Frame unknown = new EventPolicy.Frame(true, "", new String[0], new int[0]);
        if ((!automatic && titleArea == null) || screen == null || screen.isRecycled() || viewportTop < 0 ||
                screen.getConfig() == Bitmap.Config.HARDWARE ||
                screen.getWidth() != WIDTH || screen.getHeight() != HEIGHT) return unknown;
        if (automatic) return TwEventReader.read(screen, ocr, viewportTop, unknown);
        List<Box> titles = lines(screen, titleArea, 1);
        if (titles.size() != 1) return unknown;
        List<Box> options = lines(screen, optionsArea, 3);
        if (options.size() < 2) return unknown;
        String title = readLine(screen, titles.get(0));
        if (title.isEmpty()) return unknown;
        String[] rows = new String[options.size()];
        int[] y = new int[rows.length];
        for (int i = 0; i < rows.length; i++) {
            Box line = options.get(i);
            rows[i] = readLine(screen, line);
            if (rows[i].isEmpty()) return unknown;
            y[i] = line.centerY();
        }
        return new EventPolicy.Frame(true, title, rows, y, "", viewportTop);
    }

    static Bitmap normalize(Bitmap original, GameViewport view) {
        if (view.top == 0 && view.width == WIDTH) return original;
        Matrix scale = new Matrix();
        scale.setScale(WIDTH / (float) view.width, HEIGHT / (float) view.height);
        return Bitmap.createBitmap(original, 0, view.top, view.width, view.height, scale, true);
    }

    // The recognizer suppresses low-confidence lines. Require agreement under two crops too.
    private String readLine(Bitmap screen, Box line) throws Exception {
        String text = ocr.readEvent(screen, line.left - 4, line.top - 4, line.right + 4, line.bottom + 4);
        if (text.isEmpty()) return "";
        String check = ocr.readEvent(screen, line.left - MARGIN, line.top - MARGIN,
                line.right + MARGIN, line.bottom + MARGIN);
        return text.equals(check) ? text : "";
    }

    private static List<Box> lines(Bitmap screen, Rect area, int maxLines) {
        return EventLines.find(area.left, area.top, area.width(), area.bottom, maxLines,
                (y, pixels) -> screen.getPixels(pixels, 0, pixels.length, area.left, y, pixels.length, 1));
    }
}
