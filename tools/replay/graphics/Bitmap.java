package android.graphics;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Desktop-only adapter for the subset used by EventReader and ScreenReader. */
public final class Bitmap {
    public enum Config { ARGB_8888, HARDWARE }
    private final BufferedImage image;
    private boolean recycled;

    public Bitmap(BufferedImage image) { this.image = image; }
    public int getWidth() { return image.getWidth(); }
    public int getHeight() { return image.getHeight(); }
    public Config getConfig() { return Config.ARGB_8888; }
    public boolean isRecycled() { return recycled; }
    public void recycle() { recycled = true; }

    public void getPixels(int[] pixels, int offset, int stride, int x, int y, int w, int h) {
        if (recycled) throw new IllegalStateException("Recycled image");
        image.getRGB(x, y, w, h, pixels, offset, stride);
    }

    public static Bitmap createBitmap(Bitmap src, int x, int y, int w, int h, Matrix m, boolean filter) {
        int width = Math.round(w * m.sx), height = Math.round(h * m.sy);
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D draw = out.createGraphics();
        try {
            if (filter) draw.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            draw.drawImage(src.image, 0, 0, width, height, x, y, x + w, y + h, null);
        } finally {
            draw.dispose();
        }
        return new Bitmap(out);
    }
}
