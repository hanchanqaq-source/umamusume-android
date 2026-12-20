package io.github.umafarm.local;

import android.graphics.Bitmap;

/** Measured two-option story panel. Never infer a missing glyph from a title dictionary. */
final class TwEventReader {
    private TwEventReader() {}

    // Known local sample. Bind the entire banner, title and BOTH ordered text rows.
    // A changed mask cannot satisfy the context of this entry via the OCR fallback.
    static EventPolicy.Frame lookup(Bitmap s, int top, Library.Snapshot data) throws Exception {
        if (!button(s,718,true) || !button(s,830,false) || whiteBand(s,606) || whiteBand(s,942))
            return null;
        java.security.MessageDigest key = java.security.MessageDigest.getInstance("SHA-256");
        int[][] areas = {{113,209,263,234},{113,239,544,282},{73,686,637,750},{73,798,637,862}};
        for (int i = 0; i < areas.length; i++) {
            int[] a = areas[i];
            int w = a[2]-a[0], h = a[3]-a[1];
            int[] pixels = new int[w*h];
            s.getPixels(pixels,0,w,a[0],a[1],w,h);
            byte[] mask = new byte[pixels.length];
            int ink = 0;
            for (int p = 0; p < pixels.length; p++) {
                int c = pixels[p];
                if (c >>> 24 != 255) return null;
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                if (i < 2 ? r > 215 && g > 215 && b > 215 : g < 125 && r-g > 15 && b < 93) {
                    mask[p] = 1;
                    ink++;
                }
            }
            if (ink < 300 || ink * 2 > mask.length) return null;
            key.update(mask);
        }
        StringBuilder label = new StringBuilder("TW2.");
        for (byte b : key.digest()) {
            label.append(Character.forDigit(b >> 4 & 15,16)).append(Character.forDigit(b & 15,16));
        }
        return data.lookup(label.toString(), top);
    }

    static EventPolicy.Frame read(Bitmap s, Ocr ocr, int top, EventPolicy.Frame unknown) throws Exception {
        if (ocr == null || !button(s, 718, true) || !button(s, 830, false) ||
                whiteBand(s,606) || whiteBand(s,942)) return unknown;
        boolean costume = count(s,118,240,153,243, (r,g,b) -> r > 180 && g > 155) > 65 &&
                count(s,119,244,152,276, (r,g,b) -> r > 210 && g > 210 && b > 210) > 460;
        String title = line(s,ocr, costume ? 159 : 112,237, costume ? 580 : 535,282,true,costume);
        if (title.isEmpty()) return unknown;
        String one = line(s,ocr,75,685,612,751,false,false);
        String two = line(s,ocr,75,797,612,863,false,false);
        if (one.isEmpty() || two.isEmpty() || one.equals(two)) return unknown;
        return new EventPolicy.Frame(true,title,new String[]{one,two},new int[]{718,830},"",top);
    }

    static String banner(Bitmap s, Ocr ocr) throws Exception {
        String a = ocr.readEvent(s,110,206,270,236);
        if (a.isEmpty() || !a.equals(ocr.readEvent(s,111,207,265,237))) return "";
        Tone color;
        if (a.equals("支援卡片事件")) color = (r,g,b) -> r < 95 && g > 185 && b > 235;
        else if (a.matches("培育[賽赛][馬马]娘事件")) color = (r,g,b) -> r > 235 && g < 180 && b > 145;
        else if (a.matches("主要[劇剧]情事件")) color = (r,g,b) -> r > 140 && g > 205 && b < 60;
        else return "";
        return count(s,265,214,310,231,color) >= 740 ? a : "";
    }

    private interface Tone { boolean matches(int r, int g, int b); }
    private static int count(Bitmap s, int l, int t, int r, int b, Tone tone) {
        int[] data = new int[(r-l)*(b-t)];
        s.getPixels(data,0,r-l,l,t,r-l,b-t);
        int n = 0;
        for (int p : data) {
            if (p >>> 24 != 255) return -1;
            if (tone.matches(p >> 16 & 255,p >> 8 & 255,p & 255)) n++;
        }
        return n;
    }

    private static boolean whiteBand(Bitmap s, int y) {
        return count(s,75,y-23,610,y+23,(r,g,b) -> r > 240 && g > 240 && b > 240) > 14500;
    }

    private static boolean button(Bitmap s, int y, boolean first) {
        int mark = count(s,30,y-21,72,y+19, first
                ? (r,g,b) -> r < 190 && g > 170 && b < 105
                : (r,g,b) -> r > 225 && g > 150 && b < 105);
        return mark > 480 && mark < 740 && whiteBand(s,y);
    }

    private static String line(Bitmap s, Ocr ocr, int l, int t, int r, int b,
                               boolean title, boolean costume) throws Exception {
        int[] data = new int[(r-l)*(b-t)];
        s.getPixels(data,0,r-l,l,t,r-l,b-t);
        int left = r, right = l, top = b, bottom = t;
        for (int y=t; y<b; y++) {
            for (int x=l; x<r; x++) {
                int p = data[(y-t)*(r-l)+x-l];
                if (p >>> 24 != 255) return "";
                int red = p >> 16 & 255, green = p >> 8 & 255, blue = p & 255;
                if (title ? red > 215 && green > 215 && blue > 215 :
                        green < 125 && red-green > 15 && blue < 93) {
                    left = Math.min(left,x);
                    right = Math.max(right,x+1);
                    top = Math.min(top,y);
                    bottom = Math.max(bottom,y+1);
                }
            }
        }
        int height = bottom-top;
        if (height < 16 || height > (title ? 27 : 32) || left <= l || right >= r ||
                top <= t || bottom >= b || left-l > 20) return "";
        String first, second;
        if (costume) {
            first = ocr.readEvent(s,left-9,top-3,right+32,bottom+9);
            second = ocr.readEvent(s,left-4,top-3,right+26,bottom+3);
        } else if (title) {
            first = ocr.readEvent(s,left-3,top-12,right+22,bottom+8);
            second = ocr.readEvent(s,left-5,top-11,right+37,bottom+7);
        } else {
            first = ocr.readEvent(s,left-5,top-5,right+5,bottom+5);
            second = ocr.readEvent(s,left-7,top-7,right+7,bottom+7);
        }
        // Fixed-width Chinese labels only. PP-OCR may drop unsupported traditional
        // characters even with high confidence. Refuse mixed-width text and lost cells.
        if (!first.equals(second) || !first.matches("[一-鿿，。!?、,]{2,}")) return "";
        double missing = first.length() * (title ? 24.0 : 29.33) - (right-left);
        return missing >= -3 && missing <= 18 ? first : "";
    }
}
