package io.github.umafarm.local;

/** Synthetic 720 x 1280 card strips. No game images or account information. */
public final class ArenaAnchorsTest {
    private static final int PURPLE=0xffa48be5, GREEN=0xff9bd129, WHITE=0xffffffff;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("arena card strips");
    }

    public static void main(String[] args) {
        int[][] frame=new int[1280][720];
        FrameHealth.Pixels pixels=(x,y)->frame[y][x];
        for (int top=249;top<=789;top+=270) {
            frame[top][36]=WHITE;
            for (int y=top+190;y<=top+226;y++)
                java.util.Arrays.fill(frame[y],30,275,PURPLE);
            // A long name covers the old sample in the middle of the strip.
            frame[top+212][243]=0xfffcfbfe;
        }
        check(frame[461][243]!=PURPLE && ArenaAnchors.opponents(pixels));
        frame[471][110]=0xffd37bde;
        frame[471][160]=0xffd584e0;
        frame[471][210]=0xffffffff;
        check(ArenaAnchors.opponents(pixels));
        frame[471][160]=PURPLE;
        check(!ArenaAnchors.opponents(pixels));
        frame[471][110]=frame[471][210]=PURPLE;
        for (int top=249;top<=789;top+=270) {
            int[] strip=frame[top+222];
            for (int x:new int[]{110,160,210}) {
                strip[x]=WHITE;
                check(ArenaAnchors.opponents(pixels));
                strip[x]=PURPLE;
            }
            strip[110]=strip[160]=WHITE;
            check(!ArenaAnchors.opponents(pixels));
            strip[110]=strip[160]=PURPLE;
            frame[top][36]=0;
            check(!ArenaAnchors.opponents(pixels));
            frame[top][36]=WHITE;
        }
        for (int x:new int[]{161,210,259}) frame[541][x]=0xff2893e7;
        for (int x:new int[]{415,464,513}) frame[541][x]=0xfff33c7d;
        frame[547][415]=frame[550][161]=WHITE;
        check(ArenaAnchors.versus(pixels));
        frame[541][415]=WHITE;
        check(ArenaAnchors.versus(pixels));
        frame[541][513]=WHITE;
        check(!ArenaAnchors.versus(pixels));
        check(!ArenaAnchors.scoreboard(pixels));
        for (int y=190;y<=846;y+=164)
            java.util.Arrays.fill(frame[y],200,480,GREEN);
        check(ArenaAnchors.scoreboard(pixels));
        for (int y=190;y<=846;y+=164) {
            frame[y][250]=WHITE;
            check(ArenaAnchors.scoreboard(pixels));
            frame[y][450]=WHITE;
            check(!ArenaAnchors.scoreboard(pixels));
            frame[y][250]=frame[y][450]=GREEN;
        }
        System.out.println("Arena opponent names and five result strips OK");
    }
}
