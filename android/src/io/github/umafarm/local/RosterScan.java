package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Read a still frame of the five-column TW roster. No network, device or storage access. */
final class RosterScan {
    static final int WIDTH = 720, HEIGHT = 1280;
    private static final int COLS = 14, ROWS = 12, SIZE = COLS * ROWS * 3;
    private final List<Portrait> portraits = new ArrayList<>();

    static final class Batch {
        final Map<String,Integer> seen = new LinkedHashMap<>();
        final Set<String> conflicts = new HashSet<>();
        int skipped, unreadable, images;

        // Overlap across screenshots is normal. Two copies in one frame are not.
        void add(String id, int stars, boolean repeated) {
            Integer previous = seen.get(id);
            if (repeated || !RunnerCatalog.owned(stars) || (previous != null && previous != stars)) {
                conflicts.add(id);
                seen.remove(id);
            } else if (!conflicts.contains(id)) seen.put(id, stars);
        }

        boolean change(String id, int saved) {
            Integer stars = seen.get(id);
            return stars != null && stars > saved;
        }
    }

    private static final class Portrait {
        final String id;
        final float[][] samples = new float[2][];
        Portrait(String id) { this.id = id; }
    }

    // Average small patches away from the frame, stars, awakening badge and transparent edges.
    // Normalize channels independently so different background brightness has little influence.
    private static float[] patch(int[] pixels, int width, int height, int x, int y, int scale) {
        float[] v = new float[SIZE];
        int index = 0;
        for (int j = 0; j < ROWS; j++) {
            for (int i = 0; i < COLS; i++) {
                int r = 0, g = 0, b = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    int py = y + (2*j+1)*66/(2*ROWS) + dy;
                    if (scale > 0) py = (2*py+1)*height/(2*scale*140/128);
                    for (int dx = -1; dx <= 1; dx++) {
                        int px = x + i*6 + 3 + dx;
                        if (scale > 0) px = (2*px+1)*width/(2*scale);
                        int p = pixels[py*width+px];
                        r += (p >> 16) & 255;
                        g += (p >> 8) & 255;
                        b += p & 255;
                    }
                }
                v[index++] = r;
                v[index++] = g;
                v[index++] = b;
            }
        }
        double norm = 0;
        for (int c = 0; c < 3; c++) {
            float mean = 0;
            for (int i = c; i < SIZE; i += 3) mean += v[i];
            mean /= ROWS * COLS;
            for (int i = c; i < SIZE; i += 3) {
                v[i] -= mean;
                norm += v[i]*v[i];
            }
        }
        if (norm < SIZE*81*16) return null;
        float divisor = (float)Math.sqrt(norm);
        for (int i = 0; i < SIZE; i++) v[i] /= divisor;
        return v;
    }

    void add(String id, int[] pixels, int width, int height) {
        if (pixels == null || width < 84 || height < 110 || width > 1024 || height > 1024 ||
                width*height != pixels.length || Math.abs(height*128-width*140) > width*2) return;
        Portrait portrait = new Portrait(id);
        portrait.samples[0] = patch(pixels, width, height, 21, 43, 128);
        portrait.samples[1] = patch(pixels, width, height, 21, 43, 118);
        if (portrait.samples[0] != null && portrait.samples[1] != null) portraits.add(portrait);
    }

    int size() { return portraits.size(); }

    private static float similarity(float[] a, float[] b) {
        if (a == null || b == null) return -1;
        float dot = 0;
        for (int i = 0; i < SIZE; i++) dot += a[i]*b[i];
        return dot;
    }

    private static boolean clear(float[] a, float[] b) {
        for (int y = 0; y < ROWS; y += ROWS/2) {
            for (int x = 0; x < COLS; x += COLS/2) {
                double aa = 0, bb = 0, ab = 0;
                for (int j = y; j < y+ROWS/2; j++) {
                    for (int i = (j*COLS+x)*3; i < (j*COLS+x+COLS/2)*3; i++) {
                        aa += a[i]*a[i];
                        bb += b[i]*b[i];
                        ab += a[i]*b[i];
                    }
                }
                if (ab <= .52*Math.sqrt(aa*bb)) return false;
            }
        }
        return true;
    }

    private String match(int[] frame, int x, int y) {
        float[][] face = {patch(frame, WIDTH, HEIGHT, x-42, y-96, 0),
                          patch(frame, WIDTH, HEIGHT, x-36, y-87, 0)};
        return closest(face);
    }

    // Only the small costume portrait in the 720p saved-career dialog.
    // Keep the same runner-up margin and four-quadrant checks as the roster.
    String savedPortrait(int[] crop) {
        if (crop==null || crop.length!=102*112 || size()<2) return null;
        return closest(new float[][]{patch(crop,102,112,21,43,128),patch(crop,102,112,21,43,118)});
    }
    private String closest(float[][] face) {
        float best = -1, second = -1;
        Portrait winner = null;
        int variant = 0;
        for (Portrait p : portraits) {
            float a = similarity(face[0],p.samples[0]), b = similarity(face[1],p.samples[1]);
            float score = Math.max(a,b);
            if (score > best) {
                winner = p;
                second = best;
                best = score;
                variant = a >= b ? 0 : 1;
            } else if (score > second) second = score;
        }
        if (winner == null || best < .83f || best-second < .075f ||
                !clear(face[variant],winner.samples[variant])) return null;
        return winner.id;
    }

    private static int star(int pixel) {
        int r = (pixel>>16)&255, g = (pixel>>8)&255, b = pixel&255;
        if (r >= 240 && g >= 185 && g <= 235 && b < 130) return 1;
        if (Math.abs(r-232)<=10 && Math.abs(g-227)<=10 && Math.abs(b-224)<=10) return 0;
        return -1;
    }

    private static int stars(int[] frame, int x, int y) {
        int n = 0;
        for (int i = 0; i < 5; i++) {
            int gold = 0, grey = 0;
            for (int row = y-4; row <= y+4; row++) {
                int color = star(frame[row*WIDTH+x-36+i*18]);
                if (color == 1) gold++;
                if (color == 0) grey++;
            }
            if (gold >= 8 && i == n) n++;
            else if (grey < 8) return 0;
        }
        return n;
    }

    boolean read(int[] frame, Batch batch) {
        return read(frame,batch,null);
    }

    /** On the training screen the list starts below the selected runner's stats. */
    static final class Grid {
        final Batch batch=new Batch();
        final Map<String,Integer> centers=new LinkedHashMap<>();
        int location(String id) {return batch.seen.containsKey(id)?centers.get(id):-1;}
    }

    Grid training(int[] frame) {
        Grid grid=new Grid();
        read(frame,grid.batch,grid);
        return grid;
    }

    private boolean read(int[] frame,Batch batch,Grid grid) {
        if (frame == null || frame.length != WIDTH*HEIGHT || portraits.size() < 2) return false;
        Set<String> found = new HashSet<>();
        // Detect each column separately. The last row can have fewer than five portraits.
        for (int col=0;col<5;col++) {
            int x=87+col*(grid==null?134:135);
            int start = -1, end = -1, lines = 0;
            for (int y = grid==null?215:734; y <= 968; y++) {
                boolean band = true;
                for (int dx = -36; dx <= 36; dx += 18) {
                    if (star(frame[y*WIDTH+x+dx]) < 0) { band = false; break; }
                }
                if (band) {
                    if (start < 0) start = y;
                    end = y;
                    lines++;
                } else if (start >= 0 && y-end >= 2) {
                    int center = (start+end+1)/2;
                    if (lines >= 11 && lines <= 21 && center >= 231 && center < 950) {
                        int rating = stars(frame,x,center);
                        String id = rating > 0 ? match(frame,x,center) : null;
                        if (id == null) batch.skipped++;
                        else {
                            batch.add(id, rating, !found.add(id));
                            if(grid!=null)grid.centers.put(id,(center-64)*WIDTH+x);
                        }
                    }
                    start = -1;
                    lines = 0;
                }
            }
        }
        return !found.isEmpty();
    }
}
