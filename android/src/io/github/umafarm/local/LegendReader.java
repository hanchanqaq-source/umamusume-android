package io.github.umafarm.local;

import android.graphics.Bitmap;
import java.security.MessageDigest;

/** Read only the EX/HARD Legend Race detail layout at the measured resolution. */
final class LegendReader {
    private LegendReader() {}

    static LegendTarget.Frame read(Bitmap s, Ocr ocr) throws Exception {
        if (s == null || ocr == null || s.isRecycled() || s.getWidth() != 720 || s.getHeight() != 1280 ||
                !green(s, 438,42,643,83) || !green(s, 180,500,601,517) ||
                !green(s, 133,663,615,681) || !green(s, 175,824,644,840) ||
                !green(s, 416,1158,462,1199)) return null;
        if (!ocr.readEvent(s, 272,42,449,89).matches("[競竞][賽赛][詳详]情") ||
                !"LEGENDRACE".equals(ocr.readEvent(s, 250,162,479,185)) ||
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
