package io.github.umafarm.local;

/** Static parts of the 720 x 1280 arena cards. Page text and RP are checked separately. */
final class ArenaAnchors {
    private ArenaAnchors() {}

    static boolean near(int c,int rgb,int delta) {
        return Math.abs((c>>16&255)-(rgb>>16&255))<=delta &&
                Math.abs((c>>8&255)-(rgb>>8&255))<=delta && Math.abs((c&255)-(rgb&255))<=delta;
    }

    private static boolean strip(FrameHealth.Pixels pixels,int x,int y,int gap,int rgb) {
        int count=0;
        for (int i=0;i<3;i++)
            if (near(pixels.getPixel(x+i*gap,y),rgb,18)) count++;
        return count>=2;
    }

    static boolean opponents(FrameHealth.Pixels pixels) {
        // Keep the white corner of every card. Sample below the variable-length name.
        for (int row=0;row<3;row++) {
            int dy=270*row;
            // Mixed UF and UE opponents have violet and pink strips on the same page.
            if (!near(pixels.getPixel(36,249+dy),0xffffff,18) ||
                    !(strip(pixels,110,471+dy,50,0xa48be5) ||
                      strip(pixels,110,471+dy,50,0xd585e0))) return false;
        }
        return true;
    }

    static boolean versus(FrameHealth.Pixels pixels) {
        // The top edge of each banner is above the player name and clear of the grade badge.
        return strip(pixels,161,541,49,0x2893e7) && strip(pixels,415,541,49,0xf33c7d);
    }

    static boolean scoreboard(FrameHealth.Pixels pixels) {
        // Center of each lower edge, below course text and clear of the side overlay.
        for (int row=0;row<5;row++)
            if (!strip(pixels,250,190+164*row,100,0x9bd129)) return false;
        return true;
    }
}
