package io.github.umafarm.local;

import java.io.IOException;
import java.util.Arrays;

public final class OcrLineCacheTest {
    private static int checks, calls;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("OCR line cache check " + (checks + 1));
        checks++;
    }

    private static String probe(OcrLineCache c, int[] pixels) {
        return c.read(3, 5, 12, 13, 720, 1280, .92f, pixels, pixels.length,
                () -> Integer.toString(++calls));
    }

    private static void exactInput() {
        OcrLineCache c = new OcrLineCache();
        int[] scratch = {0, 31, 42};
        int[] collision = {1, 0, 42};
        check(Arrays.hashCode(scratch) == Arrays.hashCode(collision));
        String first = probe(c, scratch);
        check(first.equals(probe(c, scratch.clone())));
        check(!first.equals(probe(c, collision)));
        for (int i = 0; i < scratch.length; i++) {
            for (int bit = 0; bit < 32; bit++) {
                scratch[i] ^= 1 << bit;
                check(!first.equals(probe(c, scratch)));
                scratch[i] ^= 1 << bit;
                check(first.equals(probe(c, scratch)));
            }
        }
        check(!first.equals(probe(c, new int[]{0, 31})));
        int[] tail = {0, 31, 42, 99};
        check(first.equals(c.read(3,5,12,13,720,1280,.92f,tail,3,() -> "miss")));
        int[] pos = {3, 5, 12, 13, 720, 1280};
        for (int i = 0; i < pos.length; i++) {
            pos[i]++;
            check("miss".equals(c.read(pos[0],pos[1],pos[2],pos[3],pos[4],pos[5],
                    .92f,scratch,3,() -> "miss")));
            pos[i]--;
        }
        for (float threshold : new float[]{.80f,.88f,Math.nextUp(.92f)}) {
            check("miss".equals(c.read(3,5,12,13,720,1280,threshold,scratch,3,() -> "miss")));
        }
        check(first.equals(probe(c, scratch)));
        check(!first.equals(probe(new OcrLineCache(), scratch)));
        c.clear();
        c.clear();
        check(Arrays.equals(new int[]{0,31,42}, scratch));
        check(!first.equals(probe(c, scratch)));
    }

    private static void bounds() {
        OcrLineCache c = new OcrLineCache();
        check(OcrLineCache.MAX_ENTRIES >= 16 && OcrLineCache.MAX_ENTRIES <= 32);
        check(OcrLineCache.MAX_PIXELS <= 262144 && OcrLineCache.MAX_TEXT <= 512);
        int[] pixel = {0};
        String first = probe(c, pixel);
        String second = probe(c, new int[]{1});
        for (int i = 2; i < OcrLineCache.MAX_ENTRIES; i++) probe(c, new int[]{i});
        check(first.equals(probe(c, pixel)));
        probe(c, new int[]{OcrLineCache.MAX_ENTRIES});
        check(first.equals(probe(c, pixel)));
        check(!second.equals(probe(c, new int[]{1})));
        c.clear();
        int[] large = new int[1280 * 48];
        first = probe(c, large);
        for (int i = 1; i <= OcrLineCache.MAX_PIXELS/large.length; i++) {
            large[large.length-1] = i;
            probe(c, large);
        }
        large[large.length-1] = 0;
        check(!first.equals(probe(c, large)));
        int[] oversize = new int[OcrLineCache.MAX_PIXELS+1];
        check(!probe(c, oversize).equals(probe(c, oversize)));
        String longText = new String(new char[OcrLineCache.MAX_TEXT+1]);
        check(longText.equals(c.read(3,5,12,13,720,1280,.92f,pixel,1,() -> longText)));
        check(!longText.equals(probe(c, pixel)));
    }

    private static void failures() throws Exception {
        OcrLineCache c = new OcrLineCache();
        int[] pixels = {42};
        for (int i = 0; i < 2; i++) {
            try {
                c.read(3,5,12,13,720,1280,.92f,pixels,1,() -> { throw new IOException("failed"); });
                throw new AssertionError("inference failure hidden");
            } catch (IOException expected) {
                check("failed".equals(expected.getMessage()));
            }
        }
        check(c.read(3,5,12,13,720,1280,.92f,pixels,1,() -> null) == null);
        // A normal empty decode remains empty, even on a hit. Lower thresholds stay independent.
        check("".equals(c.read(3,5,12,13,720,1280,.92f,pixels,1,() -> "")));
        check("".equals(probe(c, pixels)));
        check("ok".equals(c.read(3,5,12,13,720,1280,.8f,pixels,1,() -> "ok")));
    }

    public static void main(String[] args) throws Exception {
        exactInput();
        bounds();
        failures();
        System.out.println("OcrLineCache OK: " + checks + " checks");
    }
}
