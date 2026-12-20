package io.github.umafarm.local;

/** Synthetic samples only. The same stateless API can compare live and saved frames. */
public final class FrameHealthTest {
    private static final int BLACK = 0xff000000, WHITE = 0xffffffff, PANEL = 0xff6495ed;
    private static int cases;

    private static void check(int w, int h, FrameHealth.Pixels source, String expected) {
        int[] reads = {0};
        String actual = FrameHealth.diagnose(w, h, (x, y) -> {
            if (x < 0 || x >= w || y < 0 || y >= h) throw new AssertionError("outside image");
            if (++reads[0] > 244) throw new AssertionError("sample budget");
            return source.getPixel(x, y);
        });
        if (!expected.equals(actual)) throw new AssertionError(expected + " != " + actual);
        cases++;
    }

    private static void check(FrameHealth.Pixels pixels, String expected) {
        check(720, 1280, pixels, expected);
    }

    public static void main(String[] args) {
        FrameHealth.Pixels unused = (x, y) -> { throw new AssertionError("unexpected read"); };
        check(0, 1280, unused, "空帧或尺寸无效");
        check(720, -1, unused, "空帧或尺寸无效");
        check(720, Integer.MAX_VALUE, unused, "空帧或尺寸无效");
        if (!"空帧或尺寸无效".equals(FrameHealth.diagnose(720, 1280, null)))
            throw new AssertionError("missing source");
        cases++;
        check((x, y) -> { throw new IllegalStateException("private detail"); }, "取帧采样失败");
        check((x, y) -> BLACK, "采样纯黑");
        check((x, y) -> WHITE, "采样纯白");
        check((x, y) -> 0, "采样为空或透明");
        check((x, y) -> 0x00ffffff, "采样为空或透明");
        check((x, y) -> 0xff010203, "采样近黑");
        check((x, y) -> x == 0 ? 0 : BLACK, "采样暗且含透明");
        check(1, 1, (x, y) -> WHITE, "采样纯白");
        check(481, 271, (x, y) -> BLACK, "采样纯黑");

        FrameHealth.Pixels stop = (x, y) -> x >= 610 && y >= 320 && y <= 370 ? 0xed065d56 : BLACK;
        check(stop, "仅右上停止浮窗区域可见");
        check(1080, 1920, stop, "仅右上停止浮窗区域可见");
        check(720, 1600, stop, "仅右上停止浮窗区域可见");
        check((x, y) -> x == 480 && (y == 270 || y == 390) ? WHITE : BLACK, "仅右上停止浮窗区域可见");
        check((x, y) -> x == 0 || x == 719 || y == 0 || y == 1279 ? WHITE : BLACK, "仅边缘可见");
        check((x, y) -> y >= 20 && y < 32 ? WHITE : BLACK, "仅边缘可见");
        check((x, y) -> y == 0 ? PANEL : stop.getPixel(x, y), "仅边缘和停止浮窗区域可见");
        check((x, y) -> y > 500 && y < 800 ? PANEL : stop.getPixel(x, y), "有画面，边缘未确认");
        check((x, y) -> x == 0 ? BLACK : PANEL, "有画面，边缘未确认");
        check((x, y) -> y == 0 && x < 400 ? BLACK : PANEL, "有画面，边缘未确认");
        check((x, y) -> y == 1279 ? 0x80ffffff : PANEL, "有画面，边缘未确认");
        check((x, y) -> x + y % 2 > 200 ? WHITE : PANEL, "有画面，四边采样可见");
        check(1080, 2400, (x, y) -> y < 240 || y >= 2160 ? BLACK : PANEL, "有画面，四边采样可见");
        check(720, 1600, (x, y) -> PANEL, "有画面，黑边未确认");
        check(1280, 720, (x, y) -> PANEL, "有画面，尺寸不符");
        check((x, y) -> BLACK, "采样纯黑");
        System.out.println("FrameHealth OK: " + cases + " synthetic cases");
    }
}
