package io.github.umafarm.local;

/** Read-only hints for comparing captures. Never use sparse samples to authorize a tap. */
public final class FrameHealth {
    @FunctionalInterface
    public interface Pixels {
        int getPixel(int x, int y);
    }

    private static final int EDGE = 1, STOP = 2, BODY = 4;
    private int content;
    private boolean stopInterior;
    private boolean transparent = true, black = true, white = true, opaque = true;

    private FrameHealth() {}

    /** Takes at most 244 samples. No coordinates, colors or exception text leave this method. */
    public static String diagnose(int w, int h, Pixels pixels) {
        if (pixels == null || w <= 0 || h <= 0 || (long) w * h > Integer.MAX_VALUE)
            return "空帧或尺寸无效";
        try {
            return new FrameHealth().inspect(w, h, pixels);
        } catch (RuntimeException unreadable) {
            return "取帧采样失败";
        }
    }

    private void sample(int x, int y, int argb, boolean edge) {
        int alpha = argb >>> 24;
        transparent &= alpha == 0;
        opaque &= alpha == 255;
        black &= argb == 0xff000000;
        white &= argb == 0xffffffff;
        if (alpha == 0 || peak(argb) <= 8) return;
        // Physical pixels on the captured display, never crop-relative or scaled.
        if (x >= 480 && y >= 270 && y <= 390) {
            content |= STOP;
            stopInterior |= !edge;
        } else content |= edge ? EDGE : BODY;
    }

    private static int peak(int argb) {
        return Math.max((argb >>> 16) & 255, Math.max((argb >>> 8) & 255, argb & 255));
    }

    private static int position(int size, int index, int divisions) {
        return index == divisions ? size - 1 : (int) ((long) size * index / divisions);
    }

    private String inspect(int w, int h, Pixels pixels) {
        // Probe the proposed centered game edges as well as the physical display.
        // Only GameViewport.find can verify every pixel of the actual bars and rows.
        boolean geometry = w >= 720 && w % 9 == 0 && h % 2 == 0 && w / 9L * 16 <= h;
        int height = geometry ? w / 9 * 16 : h;
        int pad = (h - height) / 2;
        int upper = 0, lower = 0;
        boolean left = false, right = false, bars = true;
        for (int i = 0; i <= 10; i++) {
            int x = position(w, i, 10);
            for (int j = 0; j <= 14; j++) {
                int y = pad + position(height, j, 14);
                int color = pixels.getPixel(x, y);
                sample(x, y, color, i == 0 || i == 10 || j == 0 || j == 14);
                if ((color >>> 24) != 255 || peak(color) <= 40) continue;
                if (j == 0) upper++;
                if (j == 14) lower++;
                if (j == 0 || j == 7 || j == 14) {
                    left |= i == 0;
                    right |= i == 10;
                }
            }
            // Include status/navigation strips and both ends of any black padding.
            int inset = pad == 0 ? h / 50 : pad - 1;
            for (int y : new int[]{0, inset, h - 1 - inset, h - 1}) {
                int color = pixels.getPixel(x, y);
                sample(x, y, color, true);
                if (pad > 0 && color != 0xff000000) bars = false;
            }
        }
        // The regular grid can miss the entire stop button on a dark frame.
        if (w > 480) {
            for (int i = 0; i <= 4; i++) {
                int x = 480 + position(w - 480, i, 4);
                for (int y = 270; y <= 390 && y < h; y += 20)
                    sample(x, y, pixels.getPixel(x, y), x == w - 1 || y == h - 1);
            }
        }
        if (transparent) return "采样为空或透明";
        if (black) return "采样纯黑";
        if (white) return "采样纯白";
        if (content == 0) return opaque ? "采样近黑" : "采样暗且含透明";
        if (content == STOP) return "仅右上停止浮窗区域可见";
        if ((content & BODY) == 0) return stopInterior ? "仅边缘和停止浮窗区域可见" : "仅边缘可见";
        if (!geometry) return "有画面，尺寸不符";
        if (!bars) return "有画面，黑边未确认";
        if (!opaque || upper < 6 || lower < 6 || !left || !right)
            return "有画面，边缘未确认";
        return "有画面，四边采样可见";
    }
}
