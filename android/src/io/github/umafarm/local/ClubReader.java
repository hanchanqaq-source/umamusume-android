package io.github.umafarm.local;

import android.graphics.Bitmap;
import android.graphics.Rect;
import java.util.Arrays;

/** Reads only the top of an already open request list. No account or input actions. */
final class ClubReader {
    static final String SHOES = "運動鞋", FLAGS = "優勝錦旗";
    private static final int[] ROWS = {209, 352, 494, 637, 780, 923};
    private static final String RETRY = "清单或库存不清楚，请停在列表顶部重读或手动录入";

    static final class Result {
        final String category, rows, message;
        private final int width, top, signature;

        private Result(String category, String rows, String message, GameViewport view, int signature) {
            this.category = category;
            this.rows = rows;
            this.message = message;
            width = view == null ? 0 : view.width;
            top = view == null ? -1 : view.top;
            this.signature = signature;
        }

        boolean valid() { return !rows.isEmpty(); }

        boolean same(Result other) {
            return valid() && other != null && other != this && other.valid()
                    && category.equals(other.category) && rows.equals(other.rows)
                    && signature == other.signature && width == other.width && top == other.top;
        }
    }

    private static Result hold(String message) {
        return new Result("", "", message, null, 0);
    }

    static Result read(Bitmap screen, Ocr ocr) throws Exception {
        if (screen == null || ocr == null || screen.isRecycled() || screen.getConfig() == Bitmap.Config.HARDWARE)
            return hold(RETRY);
        GameViewport view = GameViewport.find(screen.getWidth(), screen.getHeight(),
                (y, pixels) -> screen.getPixels(pixels, 0, pixels.length, 0, y, pixels.length, 1));
        if (view == null) return hold("未确认游戏画幅，无法读取社团库存");
        Bitmap image = EventReader.normalize(screen, view);
        try {
            if (image.getWidth() != 720 || image.getHeight() != 1280) return hold(RETRY);
            return panel(image, ocr, view);
        } finally {
            if (screen != image) image.recycle();
        }
    }

    private static Result panel(Bitmap image, Ocr ocr, GameViewport view) throws Exception {
        if (!"要求道具".equals(ocr.readEvent(image, 285, 42, 432, 87))
                || !SHOES.equals(ocr.readEvent(image, 138, 123, 264, 149))
                || !FLAGS.equals(ocr.readEvent(image, 470, 120, 590, 152)))
            return hold("请先打开社团「要求道具」清单，停在列表顶部");
        boolean shoes = tab(image, 65, true) && tab(image, 414, false);
        boolean flags = tab(image, 414, true) && tab(image, 65, false);
        if (shoes == flags) return hold("未确认选中类别，请核对运动鞋或优胜锦旗页签");
        if (!"持有數".equals(ocr.readEvent(image, 409, 1014, 493, 1043))
                || !"升序".equals(ocr.readEvent(image, 601, 1014, 648, 1043)))
            return hold("请将当前类别按「持有數」和「升序」排序并返回顶部");
        if (!atTop(image, flags)) return hold("未确认列表顶部，请滚动到第一项后重读");

        int count = shoes ? 5 : 6;
        String category = shoes ? SHOES : FLAGS;
        StringBuilder rows = new StringBuilder();
        int previous = -1, signature = 1;
        for (int i = 0; i < count; i++) {
            int y = ROWS[i];
            if (!"持有數".equals(ocr.readEvent(image, 185, y + 27, 260, y + 52))) return hold(RETRY);
            Line amount = ink(image, 286, y + 24, 125, 32);
            Line name = ink(image, 151, y - 14, 530, 28);
            if (amount == null || name == null || amount.area.left < 294 || amount.area.left > 302
                    || amount.area.width() > 84 || name.area.left > 168 || name.area.width() < 90)
                return hold(RETRY);
            String number = twice(image, ocr, amount.area);
            boolean capped = "9,999+".equals(number);
            if (!capped && !number.matches("0|[1-9][0-9]{0,2}|[1-9],[0-9]{3}")) return hold(RETRY);
            // A lost digit or a lost trailing '+' must not create a false minimum.
            int expectedWidth = capped ? 75 : number.contains(",") ? 62 : 14 * number.length();
            if (Math.abs(expectedWidth - amount.area.width()) > 9) return hold(RETRY);
            int value = capped ? Integer.MAX_VALUE : Integer.parseInt(number.replace(",", ""));
            if (value < previous || (i == 0 && capped)) return hold(RETRY);
            previous = value;
            String label = label(image, ocr, name.area, category);
            if (label.isEmpty()) label = category + "第" + (i + 1) + "行？";
            if (i != 0) rows.append('\n');
            rows.append(label).append(' ').append(capped ? "-" : String.valueOf(value));
            signature = 31 * (31 * signature + name.signature) + amount.signature;
        }
        return new Result(category, rows.toString(), category + " · 已读顶部 " + count
                + " 项，请回助手核对名称和库存", view, signature);
    }

    // The request flow compares the exact label only. Inventory, ordering and ties are irrelevant.
    private static boolean sameLabel(Bitmap b,Ocr reader,Rect area,String item,String category) throws Exception {
        String full=twice(b,reader,area);
        if (item.equals(full.replace('赛','賽'))) return true;
        String prefix=label(b,reader,area,category).replace('赛','賽');
        if (item.equals(prefix)) return true;
        // 盃 is absent in the OCR alphabet. Require the full width and the unique venue on both screens.
        if (!"一哩CS南部盃優勝錦旗".equals(item) || area.width()<235 || area.width()>258) return false;
        for (int pad : new int[]{3,5}) if (!reader.readEvent(b,area.left-pad,area.top-pad,area.right+pad,area.bottom+pad)
                .matches("一哩CS南部[盃盂]?優勝錦旗")) return false;
        return true;
    }

    static int requestRow(Bitmap b,Ocr ocr,String selected) throws Exception {
        if (selected.isEmpty() || !"要求道具".equals(ocr.readEvent(b,285,42,432,87))) return -1;
        boolean shoes=selected.endsWith(SHOES);
        if (!tab(b,65,shoes) || !tab(b,414,!shoes)) return -1;
        String section=shoes ? SHOES : FLAGS;
        if (!section.equals(shoes ? ocr.readEvent(b,138,123,264,149) : ocr.readEvent(b,470,120,590,152))) return -1;
        int found=-1;
        for (int i=0;i<(shoes ? 5 : 6);i++) {
            int y=ROWS[i];
            Line name=ink(b,151,y-14,530,28);
            if (name==null || name.area.left>168 || name.area.width()<90) continue;
            if (!sameLabel(b,ocr,name.area,selected,section)) continue;
            if (found>=0) return -1;
            found=y+33;
        }
        return found;
    }

    static boolean confirmRequest(Bitmap b,Ocr ocr,String selected) throws Exception {
        if (selected.isEmpty() || !tabAt(b,80,415) || !tabAt(b,420,831) || !tabAt(b,590,832)) return false;
        if (!ocr.readEvent(b,290,393,429,434).matches("確[認认]?要求") ||
                !ocr.readEvent(b,213,737,507,772).matches("8小時[內内]無法提出新的要求") ||
                !"取消".equals(ocr.readEvent(b,164,816,238,856)) ||
                !"捐贈上限".equals(ocr.readEvent(b,287,610,387,647))) return false;
        Line name=ink(b,151,487,530,33);
        return name!=null && name.area.left<=168 && name.area.width()>=90 &&
                sameLabel(b,ocr,name.area,selected,selected.endsWith(SHOES) ? SHOES : FLAGS);
    }

    private static boolean tabAt(Bitmap b,int x,int y) {
        int[] pixel=new int[9];
        b.getPixels(pixel,0,3,x,y,3,3);
        for (int c : pixel) if ((c>>8&255)<172 || (c&255)>60 || (c>>8&255)-(c>>16&255)<28) return false;
        return true;
    }

    private static boolean tab(Bitmap image, int x, boolean selected) {
        int[] pixels = new int[9];
        image.getPixels(pixels, 0, 3, x, 132, 3, 3);
        for (int c : pixels) {
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            if (selected ? g < 180 || g < r + 45 || b > 60 : Math.min(r, Math.min(g, b)) < 225)
                return false;
        }
        return true;
    }

    private static boolean atTop(Bitmap image, boolean flags) {
        // The longer list must have its dark scrollbar thumb at the very top.
        int[] pixels = new int[10];
        image.getPixels(pixels, 0, 1, 695, 185, 1, pixels.length);
        for (int c : pixels) {
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            if (flags ? Math.abs(r - 124) > 12 || Math.abs(g - 121) > 12 || Math.abs(b - 141) > 12
                    : Math.min(r, Math.min(g, b)) < 230) return false;
        }
        return true;
    }

    private static final class Line {
        final Rect area;
        final int signature;
        Line(Rect area, int signature) { this.area = area; this.signature = signature; }
    }

    private static Line ink(Bitmap image, int left, int top, int width, int height) {
        int[] pixels = new int[width * height];
        image.getPixels(pixels, 0, width, left, top, width, height);
        int l = width, r = 0, t = height, b = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int c = pixels[y * width + x];
                if ((c >>> 24) != 255) return null;
                if ((c >> 8 & 255) >= 135) continue;
                l = Math.min(l, x);
                r = Math.max(r, x + 1);
                t = Math.min(t, y);
                b = Math.max(b, y + 1);
            }
        }
        if (l < 2 || t < 2 || r > width - 2 || b > height - 2 || b - t < 14 || r - l < 5) return null;
        return new Line(new Rect(l + left, t + top, r + left, b + top), Arrays.hashCode(pixels));
    }

    private static String twice(Bitmap image, Ocr ocr, Rect area) throws Exception {
        String first = ocr.readEvent(image, area.left - 3, area.top - 3, area.right + 3, area.bottom + 3);
        return !first.isEmpty() && first.equals(ocr.readEvent(image, area.left - 5, area.top - 5,
                area.right + 5, area.bottom + 5)) ? first : "";
    }

    private static String label(Bitmap image, Ocr ocr, Rect area, String category) throws Exception {
        // A character outside the recognizer dictionary can disappear even at high confidence.
        // Read the distinguishing prefix separately, checking it against the measured text width.
        int end = area.right - 24 * category.length() + 2;
        if (end - area.left < 15) return "";
        if (FLAGS.equals(category) && !FLAGS.equals(ocr.readEvent(image, end, area.top - 3,
                area.right + 4, area.bottom + 3))) return "";
        String prefix = ocr.readEvent(image, area.left - 4, area.top - 3, end, area.bottom + 3);
        if (!prefix.matches("[A-Za-z0-9\\u3400-\\u9fff]+") || !prefix.equals(ocr.readEvent(image,
                area.left - 6, area.top - 5, end, area.bottom + 5))) return "";
        int expected = 0;
        for (int i = 0; i < prefix.length(); i++) expected += prefix.charAt(i) < 128 ? 17 : 24;
        if (Math.abs(expected - (end - area.left)) > 9) return "";
        return prefix + category;
    }

    private ClubReader() {}
}
