package io.github.umafarm.local;

import android.graphics.Bitmap;
import io.github.umafarm.local.DailyShortcut.Frame;
import io.github.umafarm.local.DailyShortcut.ShortMode;

/** The 720x1280 two-row layout. Only the fifth race has a captured device sample. */
final class StadiumReader {
    static final int RESULT_X = 461, RESULT_Y = 1207;
    private static final int WHITE = 0, PINK = 1, GREEN = 2;

    private static boolean strip(Bitmap image, int left, int top, int right, int bottom, int kind) {
        int[] row = new int[right - left];
        int good = 0;
        for (int y = top; y < bottom; y++) {
            image.getPixels(row, 0, row.length, left, y, row.length, 1);
            for (int pixel : row) {
                if ((pixel >>> 24) != 255) return false;
                int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
                if (kind == WHITE ? r >= 230 && g >= 230 && b >= 230 :
                        kind == PINK ? r >= 232 && r-g > 40 && r-b > 45 :
                        g >= 182 && g-r > 25 && g-b > 40) good++;
            }
        }
        return 100 * good >= 97 * row.length * (bottom - top);
    }

    // A single missing anchor invalidates this frame, including a dimmed or obscured UI.
    static Frame read(Bitmap image, Ocr ocr, long stamp) throws Exception {
        return read(image,ocr,stamp,false);
    }

    static Frame read(Bitmap image,Ocr ocr,long stamp,boolean daily) throws Exception {
        if (image.getWidth() != 720 || image.getHeight() != 1280 ||
                GameViewport.daily(720, 1280, (y, row) ->
                        image.getPixels(row, 0, 720, 0, y, 720, 1)) == null ||
                !strip(image, 31,620,300,652, WHITE) ||
                !strip(image, 100,817,305,845, WHITE) ||
                !strip(image, 200,1100,500,1120, WHITE) ||
                !strip(image, 188,1220,315,1232, PINK) ||
                !strip(image, 406,1220,527,1232, GREEN)) return null;
        String upper = ocr.readEvent(image, 31,665,154,709);
        String outcome = ocr.readEvent(image, 43,738,152,779);
        String lower = ocr.readEvent(image, 31,865,154,909);
        String pending = ocr.readEvent(image, 43,938,152,979);
        String toggle = ocr.readEvent(image, 295,1050,440,1082);
        String result = ocr.readEvent(image, 395,1195,527,1220);
        if (!upper.matches("第[1-4][競竞][賽赛]") || !lower.matches("第[2-5][競竞][賽赛]") ||
                lower.charAt(1)!=upper.charAt(1)+1 || !pending.matches("[參参][賽赛]前") ||
                !toggle.matches("[縮缩]短版:(ON|OFF)") || !result.matches("[觀观]看[結结]果") ||
                !"返回".equals(ocr.readEvent(image, 46,1158,142,1197))) return null;
        int number=lower.charAt(1)-'0';
        if (daily && number==2 && outcome.matches("[參参][賽赛]前")) number=1;
        else if (!outcome.matches("WIN|LOSE")) return null;
        if (!daily && number!=5) return null;
        String id = number+"|"+upper+outcome+lower+pending+toggle.charAt(0)+result;
        return new Frame(stamp, id, true, true, true,
                toggle.endsWith("ON") ? ShortMode.ON : ShortMode.OFF, true, false, false);
    }
}
