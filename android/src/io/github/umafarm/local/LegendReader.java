package io.github.umafarm.local;

import android.graphics.Bitmap;
import java.security.MessageDigest;

/** Read only the EX/HARD Legend Race detail layout at the measured resolution. */
final class LegendReader {
    private LegendReader() {}

    // An opened daily opponent has one ticket, one EX card and two distinct reward labels.
    // This may open the detail only. It cannot identify the costume by itself.
    static String card(Bitmap b,Ocr o) throws Exception {
        if (b.getWidth()!=720 || b.getHeight()!=1280 || (b.getPixel(572,24)&0xffffff)!=0xffffff ||
                !o.readEvent(b,250,661,354,690).matches("主要[報报]酬") ||
                !o.readEvent(b,467,660,603,691).matches("首次第1[報报]酬") ||
                !"返回".equals(o.readEvent(b,31,1056,118,1105)) ||
                !"1/1".equals(o.readEvent(b,607,6,696,46)) || !"1/1".equals(o.readEvent(b,615,11,682,42))) return "";
        String course=o.readEvent(b,316,631,665,666);
        if (!course.equals(o.readEvent(b,321,635,655,665)) ||
                !course.matches("[一-鿿]{2,10}(草地|泥地|沙地)[1-4][0-9]{3}m[(][一-鿿]{2,5}[)][一-鿿·・]{1,8}")) return "";
        return course;
    }

    static String viewResult(Bitmap b,Ocr o) throws Exception {
        if (b.getWidth()!=720 || b.getHeight()!=1280 || !green(b,383,1156,391,1194) ||
                !"觀看結果".equals(o.readEvent(b,186,1153,319,1194)) ||
                !"觀看結果".equals(o.readEvent(b,188,1154,313,1193)) ||
                !o.readEvent(b,399,1154,531,1197).matches("前往[競竞][賽赛]")) return "";
        String title=o.readEvent(b,226,19,494,66);
        return title.matches(".{2,24}HARD") && title.equals(o.readEvent(b,258,24,481,63)) ? title : "";
    }

    static String button(Bitmap b) throws Exception {
        if (!green(b,416,1158,462,1199) || !green(b,575,1159,617,1198)) return "";
        // Match the label seen during explicit first-time confirmation. Do not
        // store a screen or reuse a per-account approval for another costume.
        MessageDigest shape=MessageDigest.getInstance("SHA-256");
        int ink=0;
        for(int y=1161;y<=1203;y++) for(int x=465;x<=570;x++) {
            int c=b.getPixel(x,y);
            boolean white=(c&255)>195 && ((c>>8)&255)>218 && ((c>>16)&255)>205;
            if (white) ink++;
            shape.update((byte)(white ? 1 : 0));
        }
        return ink>=320 && ink<=2200 ? finish(shape) : "";
    }

    static LegendTarget.Frame read(Bitmap s, Ocr ocr) throws Exception {
        if (s == null || ocr == null || s.isRecycled() || s.getWidth() != 720 || s.getHeight() != 1280 ||
                !green(s, 438,42,643,83) || !green(s, 180,500,601,517) ||
                !green(s, 133,663,615,681) || !green(s, 175,824,644,840) ||
                !green(s, 416,1158,462,1199)) return null;
        // Keep the decorative ribbon ends outside the text crop. Retry only exact labels.
        if (!(ocr.readCaption(s,272,42,449,89).equals("競賽詳情") ||
                ocr.readEvent(s,272,42,449,89).matches("[競竞][賽赛][詳详]情")) ||
                !("LEGENDRACE".equals(ocr.readCaption(s,277,158,445,189)) ||
                        "LEGENDRACE".equals(ocr.readEvent(s,277,158,445,189))) ||
                !"HARD".equals(ocr.readEvent(s, 268,269,420,316)) ||
                !ocr.readEvent(s, 27,656,121,688).matches("主要[報报]酬") ||
                !ocr.readEvent(s, 27,818,150,847).matches("首次第1[報报]酬") ||
                !"取消".equals(ocr.readEvent(s, 139,1160,277,1201))) return null;
        String name = ocr.readEvent(s, 145,575,651,617);
        String course = ocr.readEvent(s, 30,390,465,437);

        // The face alone can be shared by costumes. Include headwear and the collar,
        // omit the rank badge, then check the reward fragment independently.
        MessageDigest pixels = MessageDigest.getInstance("SHA-256");
        if (!sample(s, pixels, 47,545,91,567) || !sample(s, pixels, 46,568,110,626)) return null;
        String portrait = finish(pixels);
        if (!sample(s, pixels, 39,712,121,791)) return null;
        LegendTarget.Frame result = new LegendTarget.Frame(name, course, portrait, finish(pixels));
        return result.valid() ? result : null;
    }

    private static boolean green(Bitmap s, int left, int top, int right, int bottom) {
        int[] data = new int[(right-left)*(bottom-top)];
        s.getPixels(data, 0, right-left, left,top,right-left,bottom-top);
        int count = 0;
        for (int pixel : data) {
            if (pixel >>> 24 != 255) return false;
            int r = pixel >> 16 & 255, g = pixel >> 8 & 255, b = pixel & 255;
            if (g > 175 && g-r > 25 && g-b > 120) count++;
        }
        return count * 100 >= data.length * 97;
    }

    // Only the fingerprints leave this method. Exact matching deliberately refuses
    // changed scaling, animation or a different costume under the same name.
    private static boolean sample(Bitmap s, MessageDigest digest, int l, int t, int r, int b) {
        int[] data = new int[(r-l)*(b-t)];
        s.getPixels(data, 0, r-l, l,t,r-l,b-t);
        int dark = 0, light = 0, colour = 0;
        for (int pixel : data) {
            if (pixel >>> 24 != 255) return false;
            int red = pixel >> 16 & 255, green = pixel >> 8 & 255, blue = pixel & 255;
            if (green < 120) dark++;
            if (green > 205) light++;
            if (Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue)) > 42) colour++;
            digest.update((byte) red);
            digest.update((byte) green);
            digest.update((byte) blue);
        }
        return dark * 100 >= data.length * 2 && light * 100 >= data.length * 5 &&
                colour * 100 >= data.length * 3;
    }

    private static String finish(MessageDigest digest) {
        String alphabet = "0123456789abcdef";
        StringBuilder result = new StringBuilder(64);
        for (byte b : digest.digest()) {
            result.append(alphabet.charAt((b >>> 4) & 15)).append(alphabet.charAt(b & 15));
        }
        return result.toString();
    }
}
