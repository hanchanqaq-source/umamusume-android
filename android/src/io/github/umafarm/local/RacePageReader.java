package io.github.umafarm.local;

/**
 * Read-only observations of the Taiwanese career race UI. No runner, race,
 * account, inventory or strategy is inferred. A page is not permission to act.
 * In particular WIN_EVENT is only a candidate for the ordinary event reader.
 */
final class RacePageReader {
    enum Page { UNKNOWN, WATCH, FIRST, RIVAL, SCORE, NEXT, REWARD, WIN_EVENT }

    interface Pixels { int get(int x, int y); }
    interface Labels { boolean matches(int l,int t,int r,int b,String text) throws Exception; }

    // Without a retry control the ranking table has one centred Continue.
    // Both outer areas must be blank, and the two inner sides of that one button green.
    static boolean centeredRanking(int width,int height,Pixels image) {
        if(width!=720 || height!=1280 || image==null)return false;
        RacePageReader r=new RacePageReader(image);
        return r.area(Ink.GREEN,150,722,192,746,4,78,100) &&
                r.area(Ink.GREEN,262,722,300,746,4,78,100) &&
                r.area(Ink.WHITE,65,722,118,746,4,90,100) &&
                r.area(Ink.WHITE,337,722,388,746,4,90,100) && !r.transparent;
    }
    static boolean rankingLabels(String heading,String button,String... rows) {
        if(!"發動技能".equals(heading) || !"繼續".equals(button) || rows==null || rows.length!=3)return false;
        for(String row:rows)if(row==null || !row.matches("支持度第([1-9]|1[0-8])"))return false;
        return !rows[0].equals(rows[1]) && !rows[0].equals(rows[2]) && !rows[1].equals(rows[2]);
    }

    // A gift-box overflow sentence is conditional. Use the stable parts of the
    // result instead. Two adjacent actions and one centred action are exclusive.
    enum RewardLayout { NONE, CONCERT_AND_NEXT, NEXT_ONLY }
    static RewardLayout rewardPanel(int width,int height,Pixels image,Labels labels) throws Exception {
        if(width!=720 || height!=1280 || image==null || labels==null)return RewardLayout.NONE;
        RacePageReader r=new RacePageReader(image);
        boolean right=r.area(Ink.GREEN,249,757,389,772,3,62,100);
        boolean center=r.area(Ink.GREEN,169,766,276,777,3,62,100);
        if(center==right || r.transparent || !labels.matches(583,452,693,496,"名次表"))
            return RewardLayout.NONE;
        // The contents scroll to the bottom. One more row of bonus rewards
        // moves both the fan count and the main heading up by a full row.
        // Seek the actual heading instead of assuming the last ribbon is it.
        int start=-1,hits=0;
        for(int y=614;y<=1080;y+=2) {
            int fill=0;
            for(int x=240;x<=624;x+=24) {
                int c=image.get(x,y);
                if((c>>>24)!=255)return RewardLayout.NONE;
                if(Ink.GREEN.matches(c))fill++;
            }
            if(fill>=15) {
                if(start<0)start=y;
                continue;
            }
            if(start>=674 && y-start>=20 && y-start<=28) {
                int mid=(start+y)/2;
                if(labels.matches(28,mid-15,138,mid+16,"獲得道具") &&
                        labels.matches(60,mid-74,157,mid-37,"粉絲數"))hits++;
            }
            start=-1;
        }
        if(hits!=1)return RewardLayout.NONE;
        if(right && r.area(Ink.PINK,62,754,201,771,3,48,96) &&
                labels.matches(129,1184,286,1237,"前往演唱會") &&
                labels.matches(453,1190,565,1237,"繼續"))return RewardLayout.CONCERT_AND_NEXT;
        if(center && labels.matches(310,1199,411,1249,"繼續"))return RewardLayout.NEXT_ONLY;
        return RewardLayout.NONE;
    }

    // The guide above the career list changes for consecutive races. Locate
    // the movable NEXT badge over exactly one highlighted row instead. The
    // caller still verifies the goal counter, action label and green button.
    static boolean nextGoalRow(int width,int height,Pixels image) {
        if(width!=720 || height!=1280 || image==null)return false;
        int start=-1,rows=0;
        for(int y=240;y<934;y+=2) {
            int pink=0;
            for(int x=307;x<398;x+=3) {
                int c=image.get(x,y);
                if((c>>>24)!=255)return false;
                if(Ink.PINK.matches(c))pink++;
            }
            if(pink>=10) {
                if(start<0)start=y;
                continue;
            }
            if(start<0)continue;
            int heightPx=y-start;
            start=-1;
            if(heightPx<14 || heightPx>30 || y+48>=963)continue;
            int fill=0;
            for(int x:new int[]{49,65,630,650})for(int dy=10;dy<=46;dy+=6) {
                int c=image.get(x,y+dy);
                if((c>>>24)!=255)return false;
                if(Ink.CREAM.matches(c))fill++;
            }
            if(fill>=24 && ++rows>1)return false;
        }
        return rows==1;
    }

    // FIRST dims the full game surface behind the result. Retain the exact size
    // and require opaque, non-black content on all four borders for this one page.
    static boolean dimResultEdges(int width, int height, Pixels image) {
        if (width != 720 || height != 1280 || image == null) return false;
        for (int edge=0; edge<4; edge++) {
            int visible = 0, length = edge < 2 ? width : height;
            for (int i=0; i<length; i+=8) {
                int pixel = edge < 2 ? image.get(i, edge == 0 ? 0 : height-1)
                        : image.get(edge == 2 ? 0 : width-1, i);
                if ((pixel >>> 24) != 255) return false;
                if ((pixel & 255)>5 || ((pixel>>8)&255)>5 || ((pixel>>16)&255)>5) visible++;
            }
            if (visible * 16 <= length) return false;
        }
        return true;
    }

    private enum Ink {
        WHITE, GREEN, BROWN, GOLD, AMBER, PINK, CYAN, RED, CREAM, GRAY,
        DIM_WHITE, DIM_GREEN, PALE_GOLD, LIGHT_GRAY, LOCKED_GREEN, LOCKED_LABEL, RIVAL_BLUE;

        boolean matches(int pixel) {
            int r = pixel >>> 16 & 255, g = pixel >>> 8 & 255, b = pixel & 255;
            switch (this) {
                case WHITE: return r > 225 && g > 225 && b > 225;
                case GREEN: return g >= 172 && g-r >= 23 && g-b >= 70;
                case BROWN: return r >= 72 && r <= 174 && g >= 33 && g <= 125
                        && r-g >= 31 && g-b >= 18;
                case GOLD: return r >= 222 && r-b >= 82 && g > 134;
                case AMBER: return r >= 135 && r-g > 37 && g-b > 22 && b < 80;
                case PINK: return r >= 222 && r-g >= 67 && b-g >= 17;
                case CYAN: return b >= 195 && b-r >= 85 && g-r >= 53;
                case RIVAL_BLUE: return b>=202 && b-r>=90 && b-g>=63;
                case RED: return r >= 214 && r-g >= 84 && g-b >= -15;
                case CREAM: return r >= 245 && g >= 229 && b >= 155 && b <= 220;
                case GRAY: return r >= 134 && r <= 184
                        && Math.max(Math.max(r, g), b) - Math.min(Math.min(r, g), b) <= 16;
                case DIM_WHITE: return r >= 111 && r <= 139 && Math.abs(r-g) < 7 && Math.abs(g-b) < 7;
                case DIM_GREEN: return g >= 81 && g <= 133 && g-r >= 10 && g-b >= 32;
                case LOCKED_GREEN: return g >= 112 && g <= 167 && g-r >= 16 && g-b >= 49;
                case LOCKED_LABEL: return g > 130 && g < 175 &&
                        Math.max(Math.max(r,g),b)-Math.min(Math.min(r,g),b)<23;
                case PALE_GOLD: return r >= 210 && r-b >= 45 && g >= 164;
                case LIGHT_GRAY: return r > 157 && g > 157 && b > 157
                        && Math.abs(r-g) < 30 && Math.abs(g-b) < 30;
                default: return false;
            }
        }
    }

    private final Pixels image;
    private boolean transparent;
    private String mismatch;

    /** A region and ink percentage only, without storing any frame or recognized text. */
    static String preparationMismatch(int width, int height, Pixels image) {
        if (width != 720 || height != 1280 || image == null) return "";
        RacePageReader reader = new RacePageReader(image);
        return reader.watch() ? "" : reader.transparent ? " 透明" : reader.mismatch;
    }

    private RacePageReader(Pixels image) { this.image = image; }

    static Page read(int width, int height, int[] argb) {
        if (argb == null || argb.length != 720 * 1280) return Page.UNKNOWN;
        return read(width, height, (x, y) -> argb[y * 720 + x]);
    }

    /** Caller supplies an immutable 720 x 1280 game frame. No full-frame copy. */
    static Page read(int width, int height, Pixels image) {
        if (width != 720 || height != 1280 || image == null) return Page.UNKNOWN;
        RacePageReader reader = new RacePageReader(image);
        Page page = reader.classify();
        return reader.transparent ? Page.UNKNOWN : page;
    }

    /** Caller must independently verify freshness, foreground and race ownership.
     * UNKNOWN may start a new review only at WATCH. Any failed check ends it. */
    static Page confirm(Page previous, Page first, Page second) {
        if (previous == null || first == null || first != second) return Page.UNKNOWN;
        switch (previous) {
            case UNKNOWN: if (first == Page.WATCH) return first; break;
            case WATCH: if (first == Page.FIRST) return first; break;
            case FIRST: if (first == Page.RIVAL || first == Page.SCORE) return first; break;
            case RIVAL: if (first == Page.SCORE) return first; break;
            case SCORE: if (first == Page.NEXT) return first; break;
            case NEXT: if (first == Page.REWARD) return first; break;
            case REWARD: if (first == Page.WIN_EVENT) return first; break;
            default: break;
        }
        return Page.UNKNOWN;
    }

    // Sample a grid in 450 x 800 layout coordinates. Bounds are exclusive on
    // the right and bottom. Both too much and too little text ink veto a label.
    private boolean area(Ink ink, int left, int top, int right, int bottom,
                         int step, int minPercent, int maxPercent) {
        int total = 0, count = 0;
        for (int y = top; y < bottom; y += step) {
            int row = (8*y + 2) / 5;
            for (int x = left; x < right; x += step) {
                int pixel = image.get((8*x + 2) / 5, row);
                if ((pixel >>> 24) != 255) {
                    transparent = true;
                    return false;
                }
                if (ink.matches(pixel)) count++;
                total++;
            }
        }
        boolean matches = count * 100 >= minPercent * total && count * 100 <= maxPercent * total;
        if (!matches && mismatch == null) mismatch = " 区域 " + left + "," + top + " " + (100*count/total) + "%";
        return matches;
    }

    private Page classify() {
        Page found = Page.UNKNOWN;
        if (watch()) found = Page.WATCH;
        if (first()) {
            if (found != Page.UNKNOWN) return Page.UNKNOWN;
            found = Page.FIRST;
        }
        if (rival()) {
            if (found != Page.UNKNOWN) return Page.UNKNOWN;
            found = Page.RIVAL;
        }
        if (score()) {
            if (found != Page.UNKNOWN) return Page.UNKNOWN;
            found = Page.SCORE;
        }
        if (winnerHeader()) {
            boolean table = standings(), rewards = rewards();
            if (table && rewards) return Page.UNKNOWN;
            if (table || rewards) {
                if (found != Page.UNKNOWN) return Page.UNKNOWN;
                found = table ? Page.NEXT : Page.REWARD;
            }
        }
        if (winEvent()) return found == Page.UNKNOWN ? Page.WIN_EVENT : Page.UNKNOWN;
        return found;
    }

    private boolean watch() {
        // White 觀看結果, green 前往競賽, menu, 變更作戰 and ability tab.
        return area(Ink.BROWN,122,726,195,742,3,37,57)
                && area(Ink.WHITE,104,714,212,753,6,70,88)
                && area(Ink.GREEN,237,715,347,753,6,78,94)
                && area(Ink.WHITE,257,726,326,742,3,19,37)
                && area(Ink.BROWN,382,721,417,748,3,20,36)
                && area(Ink.WHITE,380,715,423,752,5,65,85)
                && area(Ink.GREEN,223,85,317,103,5,80,99)
                && area(Ink.WHITE,330,84,426,104,5,68,91)
                && area(Ink.WHITE,107,21,156,36,5,95,100)
                && tacticsButton();
    }

    private boolean tacticsButton() {
        // A rival's profile disables only 變更作戰. The two race controls must
        // remain fully lit. Reject missing text and mixed transition frames.
        return (area(Ink.GREEN,325,455,392,476,4,74,94)
                && area(Ink.WHITE,334,459,386,471,3,20,40))
                || (area(Ink.LOCKED_GREEN,325,455,392,476,4,74,94)
                && area(Ink.LOCKED_LABEL,334,459,386,471,3,20,40));
    }

    private boolean first() {
        // Gold numeral 1: vertical fill, both dark rails, the foot and the
        // slanted top. Require the crown and dimmed pre-race panel too.
        return area(Ink.GOLD,266,482,284,535,3,86,100)
                && area(Ink.AMBER,258,490,263,536,2,65,100)
                && area(Ink.AMBER,287,484,294,536,2,62,93)
                && area(Ink.AMBER,260,541,286,545,2,80,100)
                && area(Ink.PALE_GOLD,245,466,255,479,2,64,92)
                && area(Ink.GOLD,165,471,231,538,5,50,74)
                && area(Ink.AMBER,164,472,229,538,5,31,57)
                && area(Ink.GOLD,203,409,248,434,3,42,72)
                && area(Ink.DIM_WHITE,100,20,145,36,5,93,100)
                && area(Ink.DIM_GREEN,227,88,315,99,4,90,100);
    }

    private boolean rival() {
        // The player's cyan strip, WIN and the lower gold 1 are invariant.
        return area(Ink.AMBER,222,544,226,574,2,90,100)
                && area(Ink.AMBER,207,544,210,574,2,65,100)
                && area(Ink.GOLD,211,542,221,574,2,78,100)
                && rivalBanner()
                && area(Ink.CYAN,12,606,218,650,5,75,100)
                && area(Ink.RED,12,549,128,580,3,33,51)
                && area(Ink.GOLD,23,538,110,578,2,31,49);
    }

    private boolean rivalBanner() {
        // The URA final can use a blue opponent banner with a short white underline.
        return (area(Ink.PINK,227,34,437,77,5,82,100)
                && area(Ink.WHITE,222,15,280,31,2,31,53))
                || (area(Ink.RIVAL_BLUE,227,34,437,77,5,84,100)
                && area(Ink.RIVAL_BLUE,222,15,280,31,2,84,100)
                && area(Ink.WHITE,227,79,290,87,2,42,76));
    }

    private boolean score() {
        // 獲得成績Pt, 已獲得成績Pt and a single centered 關閉. Reject unrelated
        // confirmations even when they share the same green dialog chrome.
        return area(Ink.BROWN,204,513,246,531,3,36,55)
                && area(Ink.WHITE,144,502,307,541,6,80,95)
                && area(Ink.BROWN,179,452,271,468,3,32,49)
                && area(Ink.GREEN,8,241,73,272,5,97,100)
                && area(Ink.GREEN,389,241,436,272,5,97,100)
                && area(Ink.WHITE,82,221,369,258,5,12,24)
                && area(Ink.WHITE,14,291,85,488,10,95,100)
                && area(Ink.WHITE,346,294,436,491,10,91,100)
                && area(Ink.PALE_GOLD,151,175,169,215,3,93,100)
                && area(Ink.PALE_GOLD,95,159,132,213,4,67,86)
                && area(Ink.LIGHT_GRAY,44,718,216,750,6,77,96)
                && area(Ink.GREEN,236,725,396,748,5,80,99);
    }

    private boolean winnerHeader() {
        // The player's large top-left 1 is separate from the standings row.
        return area(Ink.AMBER,150,182,153,220,2,80,100)
                && area(Ink.AMBER,154,221,171,226,1,84,100)
                && area(Ink.AMBER,170,182,176,218,2,93,100)
                && area(Ink.GOLD,155,178,169,221,2,93,100)
                && area(Ink.PALE_GOLD,141,163,151,170,2,65,87)
                && area(Ink.GOLD,77,169,132,221,3,52,71)
                && area(Ink.WHITE,241,16,419,32,5,96,100)
                && area(Ink.BROWN,90,19,125,35,2,23,48)
                && area(Ink.BROWN,91,35,271,56,3,19,37);
    }

    private boolean standings() {
        // Highlighted first row and disabled gray retry. An enabled clock
        // or any bright button on the left disqualifies this observation.
        return area(Ink.GRAY,83,720,109,750,4,98,100)
                && area(Ink.GRAY,46,717,210,756,4,70,87)
                && area(Ink.WHITE,45,716,212,755,4,0,0)
                && area(Ink.GREEN,236,716,404,755,4,89,99)
                && area(Ink.WHITE,301,728,334,744,2,22,41)
                && area(Ink.CREAM,23,400,425,467,8,54,81)
                && area(Ink.WHITE,199,487,350,548,5,80,100)
                && area(Ink.WHITE,199,588,350,647,5,80,100);
    }

    private boolean rewards() {
        // Both illustrated buttons and the overflow notice must be visible.
        return area(Ink.PINK,62,765,192,779,3,56,74)
                && area(Ink.GREEN,251,765,388,779,3,72,91)
                && area(Ink.WHITE,90,761,165,778,2,46,68)
                && area(Ink.WHITE,301,758,339,775,2,36,55)
                && area(Ink.BROWN,127,677,325,692,4,20,39)
                && area(Ink.WHITE,24,663,420,697,5,76,94);
    }

    private boolean winEvent() {
        // Only the familiar two-row layout. Text identity and all choices must
        // still be verified by the event reader before consulting a rule.
        return area(Ink.BROWN,153,442,156,453,1,66,87)
                && area(Ink.PINK,72,152,342,174,4,85,96)
                && area(Ink.WHITE,72,155,130,170,2,30,48)
                && area(Ink.WHITE,137,157,141,168,1,15,48)
                && area(Ink.WHITE,148,151,323,171,3,0,0)
                && area(Ink.WHITE,72,133,155,144,3,23,43)
                && area(Ink.GREEN,19,437,43,460,3,35,53)
                && area(Ink.GOLD,19,507,43,530,3,35,53)
                && area(Ink.BROWN,53,441,158,457,3,32,51)
                && area(Ink.BROWN,55,511,273,528,3,27,44)
                && area(Ink.BROWN,254,510,272,527,2,34,53)
                && area(Ink.WHITE,163,435,379,464,5,98,100)
                && area(Ink.WHITE,277,499,383,533,5,98,100)
                && area(Ink.WHITE,55,367,382,392,6,0,4)
                && area(Ink.BROWN,365,569,422,582,2,32,53);
    }
}
