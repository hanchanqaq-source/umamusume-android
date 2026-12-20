package io.github.umafarm.local;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public final class RgbaFrameTest {
    private static int cases;
    private static final int SENTINEL = 0x76543210;

    private static void reject(ByteBuffer input, int w, int h, int pixel, int row, int[] output) {
        int[] before = output == null ? null : output.clone();
        int position = input == null ? 0 : input.position();
        if (RgbaFrame.read(input, w, h, pixel, row, output))
            throw new AssertionError("invalid layout accepted");
        if (!Arrays.equals(before, output) || input != null && input.position() != position)
            throw new AssertionError("invalid layout changed state");
        cases++;
    }

    private static void layout(int pixel, int padding, int offset, boolean direct, boolean readOnly) {
        int width = 5, height = 3;
        int row = (width - 1) * pixel + 4 + padding;
        int limit = offset + height * row - padding;
        ByteBuffer storage = direct ? ByteBuffer.allocateDirect(limit + 9) : ByteBuffer.allocate(limit + 9);
        for (int i = 0; i < storage.capacity(); i++) storage.put(i, (byte) 0xcd);
        int[] expected = new int[width * height + 1];
        expected[width * height] = SENTINEL;
        for (int i = 0; i < width * height; i++) {
            int p = offset + i / width * row + i % width * pixel;
            int r = 255 - i, g = i + 20, b = 127 + i, a = i % 3 == 0 ? 0 : i % 3 == 1 ? 134 : 255;
            storage.put(p, (byte) r);
            storage.put(p + 1, (byte) g);
            storage.put(p + 2, (byte) b);
            storage.put(p + 3, (byte) a);
            expected[i] = (a << 24) | (r << 16) | (g << 8) | b;
        }
        byte[] before = new byte[storage.capacity()];
        storage.duplicate().get(before);
        ByteBuffer input = readOnly ? storage.asReadOnlyBuffer() : storage.duplicate();
        ByteOrder order = direct ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN;
        input.order(order);
        input.limit(limit);
        input.mark();
        input.position(offset);
        int[] out = new int[expected.length];
        Arrays.fill(out, SENTINEL);
        if (!RgbaFrame.read(input, width, height, pixel, row, out) || !Arrays.equals(out, expected))
            throw new AssertionError("channel order, padding or output bounds");
        if (input.position() != offset || input.limit() != limit || input.order() != order)
            throw new AssertionError("changed input state");
        input.reset();
        if (input.position() != 0 || !storage.equals(ByteBuffer.wrap(before)))
            throw new AssertionError("changed mark or input bytes");
        cases++;

        input.position(offset);
        input.limit(limit - 1);
        Arrays.fill(out, SENTINEL);
        reject(input, width, height, pixel, row, out);
    }

    public static void main(String[] args) {
        for (int pixel : new int[]{4, 5, 8})
            for (int padding : new int[]{0, 1, 16})
                for (int offset : new int[]{0, 3})
                    for (boolean direct : new boolean[]{false, true})
                        for (boolean readOnly : new boolean[]{false, true})
                            layout(pixel, padding, offset, direct, readOnly);

        ByteBuffer input = ByteBuffer.wrap(new byte[]{1, 2, 3, 4, 5, 6, 7, 8});
        int[] out = {SENTINEL, SENTINEL};
        reject(null, 1, 1, 4, 4, out);
        reject(input, 1, 1, 4, 4, null);
        reject(input, 0, 1, 4, 4, out);
        reject(input, 1, -1, 4, 4, out);
        reject(input, 1, 1, 3, 4, out);
        reject(input, 1, 1, 4, 0, out);
        reject(input, 1, 2, 4, 3, out);
        reject(input, 2, 1, 4, 8, new int[1]);
        reject(input, 65536, 65536, 4, 262144, out);
        reject(input, 2, 1, Integer.MAX_VALUE, 8, out);
        reject(input, 1, 2, 4, Integer.MAX_VALUE, out);
        input.position(4);
        if (!RgbaFrame.read(input.slice(), 1, 1, 4, 256, out)
                || out[0] != 0x08050607 || out[1] != SENTINEL)
            throw new AssertionError("one pixel, no trailing padding");
        cases++;
        System.out.println("RgbaFrame OK: " + cases + " synthetic cases");
    }
}
