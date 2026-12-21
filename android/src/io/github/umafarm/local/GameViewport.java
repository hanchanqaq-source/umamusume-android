package io.github.umafarm.local;

/** Full-width, centered 9:16 crop for read-only recognition. No tap coordinates. */
final class GameViewport {
    static final int WIDTH = 720, HEIGHT = 1280;
    interface Source { void getRow(int y, int[] argb); }

    /** A resume transition can return opaque black before the first observation. */
    static final class Startup {
        private int remaining = 2;

        boolean waitForFirstFrame(int width, int height, Source source) {
            if (remaining == 0) return false;
            if (source == null || !validSize(width, height)) {
                remaining = 0;
                return false;
            }
            int[] row = new int[width];
            for (int y = 0; y < height; y++) {
                if (!blackRow(source, y, row)) {
                    remaining = 0; // Never skip a black second observation.
                    return false;
                }
            }
            remaining--;
            return true;
        }
    }

    final int width, height, top;

    private GameViewport(int width, int height, int top) {
        this.width = width;
        this.height = height;
        this.top = top;
    }

    // The service checks the window and exact resolution separately. A dark outer
    // row or an animated banner should not prevent looking for a specific control.
    static boolean content(int w,int h,GameViewport.Source source) {
        if (w!=720 || h!=1280 || source==null) return false;
        int[] row=new int[w];
        int visible=0, bands=0, dark=255, bright=0;
        for (int y=40;y<1260;y+=30) {
            source.getRow(y,row);
            int hits=0;
            for (int x=32;x<695;x+=28) {
                if (y>=250 && y<=428 && (x>=415 || x<=305)) continue; // own stop control
                int c=row[x];
                if ((c>>>24)!=255) return false;
                int value=(2*((c>>>16)&255)+5*((c>>>8)&255)+(c&255))/8;
                if (value>40) hits++;
                dark=Math.min(dark,value);
                bright=Math.max(bright,value);
            }
            if (hits>=5) bands|=1<<(y/320);
            visible+=hits;
        }
        return visible>=120 && Integer.bitCount(bands)>=2 && bright-dark>=32;
    }

    // Only for daily readers using independent page, title and control checks.
    static GameViewport daily(int width,int height,Source source) {
        return content(width,height,source) ? new GameViewport(width,height,0) : null;
    }

    private static boolean validSize(int width, int height) {
        // The scaled 9:16 height is even, so any extra rows must also be even.
        return width >= WIDTH && width % 9 == 0 && height >= width / 9L * 16
                && height % 2 == 0 && (long) width * height <= Integer.MAX_VALUE;
    }

    /** Returns null if the frame cannot establish both exact geometry and visible edges. */
    static GameViewport find(int width, int height, Source source) {
        if (source == null || !validSize(width, height)) return null;
        int gameHeight = width / 9 * 16;
        int top = (height - gameHeight) / 2;
        int[] row = new int[width];

        // A single icon or translucent pixel disqualifies either proposed black bar.
        for (int y = 0; y < top; y++) {
            if (!blackRow(source, y, row) || !blackRow(source, height - 1 - y, row)) return null;
        }

        // Reject padding extending into the crop, even on an already 9:16 screenshot.
        boolean left = false, right = false;
        int middle = top + gameHeight / 2;
        for (int y : new int[]{top, middle, top + gameHeight - 1}) {
            source.getRow(y, row);
            if (y != middle && !contentEdge(row)) return null;
            left |= visible(row[0]);
            right |= visible(row[width - 1]);
        }
        return left && right ? new GameViewport(width, gameHeight, top) : null;
    }

    private static boolean blackRow(Source source, int y, int[] row) {
        source.getRow(y, row);
        for (int pixel : row) if (pixel != 0xff000000) return false;
        return true;
    }

    // Sparse status icons against a dark background cannot identify a content edge.
    private static boolean contentEdge(int[] row) {
        int count = 0;
        for (int pixel : row) {
            if ((pixel >>> 24) != 255) return false;
            if (visible(pixel)) count++;
        }
        return count * 2 > row.length;
    }

    private static boolean visible(int pixel) {
        return (pixel >>> 24) == 255 && (((pixel >>> 16) & 255) > 40 ||
                ((pixel >>> 8) & 255) > 40 || (pixel & 255) > 40);
    }
}
