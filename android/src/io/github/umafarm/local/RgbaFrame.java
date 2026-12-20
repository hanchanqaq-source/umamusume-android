package io.github.umafarm.local;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;

/** Copies one RGBA_8888 plane to packed ARGB, preserving the stored alpha and RGB values. */
public final class RgbaFrame {
    private RgbaFrame() {}

    /**
     * Both strides are bytes. The first red byte is at input.position().
     * Invalid layouts leave argb untouched. No call changes the input buffer state.
     */
    public static boolean read(ByteBuffer input, int width, int height,
                               int pixelStride, int rowStride, int[] argb) {
        if (input == null || argb == null || width <= 0 || height <= 0 || pixelStride < 4
                || (long) width * height > argb.length) return false;
        // Neither pixel padding nor row padding is required after the last alpha byte.
        long rowBytes = (width - 1L) * pixelStride + 4;
        if (rowBytes > rowStride || (height - 1L) * rowStride + rowBytes > input.remaining())
            return false;

        // Reading RGBA bytes in big-endian order gives 0xRRGGBBAA regardless of device order.
        ByteBuffer bytes = input.duplicate().order(ByteOrder.BIG_ENDIAN);
        if (pixelStride == 4 && (rowStride & 3) == 0) {
            // Bulk reads avoid a direct-buffer call per pixel on the common ImageReader path.
            IntBuffer words = bytes.asIntBuffer();
            int count = width * height;
            if (rowStride == rowBytes) {
                words.get(argb, 0, count);
            } else {
                for (int y = 0; y < height; y++) {
                    words.position(y * (rowStride / 4));
                    words.get(argb, y * width, width);
                }
            }
            for (int i = 0; i < count; i++) argb[i] = Integer.rotateRight(argb[i], 8);
        } else {
            int out = 0;
            for (int y = 0; y < height; y++) {
                int row = bytes.position() + y * rowStride;
                for (int x = 0; x < width; x++)
                    argb[out++] = Integer.rotateRight(bytes.getInt(row + x * pixelStride), 8);
            }
        }
        return true;
    }
}
