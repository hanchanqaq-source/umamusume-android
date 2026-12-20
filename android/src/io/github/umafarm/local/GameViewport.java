package io.github.umafarm.local;

/** Full-width, centered 9:16 crop for read-only recognition. No tap coordinates. */
final class GameViewport {
    static final int WIDTH = 720, HEIGHT = 1280;
    interface Source { void getRow(int y, int[] argb); }

    final int width, height, top;

    private GameViewport(int width, int height, int top) {
        this.width = width;
        this.height = height;
        this.top = top;
    }

    /** Returns null if the frame cannot establish both exact geometry and visible edges. */
    static GameViewport find(int width, int height, Source source) {
        if (source == null || width < WIDTH || height <= width || width % 9 != 0 ||
                (long) width * height > Integer.MAX_VALUE) return null;
        int gameHeight = width / 9 * 16;
        int extra = height - gameHeight;
        if (extra < 0 || extra % 2 != 0) return null;
        int top = extra / 2;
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
