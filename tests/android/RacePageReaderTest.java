package io.github.umafarm.local;

import java.util.Arrays;

import static io.github.umafarm.local.RacePageReader.Page.*;

/** Synthetic blocks only. They stand for controls and labels, not a runner. */
public final class RacePageReaderTest {
    private static final int[] pixels = new int[720 * 1280];
    private static final int BG = 0xff232534, WHITE = 0xfff9f9f9, BROWN = 0xff80441a,
            GREEN = 0xff95d519, GOLD = 0xffffe12f, AMBER = 0xffa46302, PINK = 0xffff609b,
            GRAY = 0xff9b98a0, LIGHT = 0xffc1bfc3;
    private static int count;

    private static void check(boolean passed) {
        if (!passed) throw new AssertionError("RacePageReader case " + count);
        count++;
    }

    private static void rect(int l, int t, int r, int b, int color) {
        for (int y = (8*t+2)/5; y < (8*b+2)/5; y++) {
            Arrays.fill(pixels, y*720 + (8*l+2)/5, y*720 + (8*r+2)/5, color);
        }
    }

    private static void expect(RacePageReader.Page expected) {
        RacePageReader.Page actual = RacePageReader.read(720,1280,pixels);
        if (actual != expected) throw new AssertionError("Case " + count + " expected " + expected + " got " + actual);
        check(RacePageReader.read(720,1280,(x,y) -> pixels[y*720+x]) == expected);
    }

    private static void watch() {
        rect(104,714,212,753,WHITE);
        rect(122,726,157,742,BROWN);
        rect(237,715,347,753,GREEN);
        rect(257,726,276,742,WHITE);
        rect(380,715,423,752,WHITE);
        rect(382,721,392,751,BROWN);
        rect(325,455,392,476,GREEN);
        rect(334,459,350,472,WHITE);
        rect(223,85,309,103,GREEN);
        rect(330,84,399,104,WHITE);
        rect(107,21,156,36,WHITE);
    }

    private static void first() {
        rect(266,482,284,535,GOLD);
        rect(258,490,263,536,AMBER);
        rect(287,484,293,536,AMBER);
        rect(260,541,286,545,AMBER);
        rect(245,466,253,479,GOLD);
        rect(165,471,206,538,GOLD);
        rect(165,471,195,538,0xffff9810);
        rect(203,409,228,434,GOLD);
        rect(100,20,145,36,0xff7f7f7f);
        rect(227,88,315,99,0xff506c22);
    }

    private static void rival() {
        rect(207,544,210,574,AMBER);
        rect(211,542,221,574,GOLD);
        rect(222,544,226,574,AMBER);
        rect(227,34,437,77,PINK);
        rect(222,15,246,31,WHITE);
        rect(12,606,218,650,0xff289adf);
        rect(12,549,62,580,0xffef3e33);
        rect(67,538,100,578,GOLD);
    }

    private static void score() {
        rect(5,276,445,565,WHITE);
        rect(5,238,445,276,GREEN);
        rect(85,221,134,258,WHITE);
        rect(179,452,217,468,BROWN);
        rect(204,513,222,531,BROWN);
        rect(288,502,307,541,BG);
        rect(151,175,169,215,GOLD);
        rect(95,159,123,213,GOLD);
        rect(44,718,192,750,LIGHT);
        rect(236,725,381,748,GREEN);
    }

    private static void winnerHeader() {
        rect(150,182,153,220,AMBER);
        rect(154,221,171,226,AMBER);
        rect(170,182,176,218,AMBER);
        rect(155,178,169,221,GOLD);
        rect(141,163,151,169,GOLD);
        rect(77,169,111,221,GOLD);
        rect(241,16,419,32,WHITE);
        rect(90,19,102,35,BROWN);
        rect(91,35,137,56,BROWN);
    }

    private static void table() {
        rect(46,717,174,756,GRAY);
        rect(236,716,404,755,GREEN);
        rect(301,728,313,744,WHITE);
        rect(23,400,303,467,0xfffff0bf);
        rect(199,487,350,548,WHITE);
        rect(199,588,350,647,WHITE);
    }

    private static void reward() {
        rect(62,765,192,779,PINK);
        rect(251,765,388,779,GREEN);
        rect(90,761,132,778,WHITE);
        rect(301,758,318,775,WHITE);
        rect(24,663,420,697,WHITE);
        rect(127,677,191,692,BROWN);
    }

    private static void winEvent() {
        rect(72,152,342,174,PINK);
        rect(72,155,96,170,WHITE);
        rect(137,157,139,167,WHITE);
        rect(72,133,100,144,WHITE);
        rect(16,425,435,472,WHITE);
        rect(16,495,435,542,WHITE);
        rect(19,437,29,460,GREEN);
        rect(19,507,29,530,GOLD);
        rect(53,441,93,457,BROWN);
        rect(153,442,156,451,BROWN);
        rect(55,511,123,528,BROWN);
        rect(254,510,262,527,BROWN);
        rect(365,569,387,582,BROWN);
    }

    private static void optionalOverflow() throws Exception {
        Arrays.fill(pixels,WHITE);
        rect(149,558,394,573,GREEN);
        rect(249,757,389,772,GREEN);
        rect(62,754,201,771,PINK);
        rect(83,754,114,771,WHITE);
        RacePageReader.Pixels picture=(x,y)->pixels[y*720+x];
        RacePageReader.Labels valid=(l,t,r,b,s)->s.equals("名次表") || s.equals("獲得道具") ||
                s.equals("粉絲數") || s.equals("繼續") || s.equals("前往演唱會");
        check(RacePageReader.rewardPanel(720,1280,picture,valid)==RacePageReader.RewardLayout.CONCERT_AND_NEXT);
        for(String missing:new String[]{"名次表","粉絲數","獲得道具","前往演唱會","繼續"})
            check(RacePageReader.rewardPanel(720,1280,picture,(l,t,r,b,s)->!s.equals(missing))
                    ==RacePageReader.RewardLayout.NONE);
        check(RacePageReader.rewardPanel(720,1279,picture,valid)==RacePageReader.RewardLayout.NONE);
        check(RacePageReader.rewardPanel(720,1280,(x,y)->picture.get(x,y)&0xffffff,valid)
                ==RacePageReader.RewardLayout.NONE);
        rect(169,766,276,777,GREEN);
        check(RacePageReader.rewardPanel(720,1280,picture,valid)==RacePageReader.RewardLayout.NONE);
        rect(249,757,389,772,WHITE);
        check(RacePageReader.rewardPanel(720,1280,picture,valid)==RacePageReader.RewardLayout.NEXT_ONLY);
        rect(149,558,394,573,GRAY);
        check(RacePageReader.rewardPanel(720,1280,picture,valid)==RacePageReader.RewardLayout.NONE);
        for(int y=430;y<=575;y+=5) {
            rect(149,y,394,y+15,GREEN);
            int mid=(int)Math.round(1.6*y)+12;
            RacePageReader.Labels aligned=(l,t,r,b,s)->"獲得道具".equals(s)?Math.abs(t-(mid-15))<=2:
                    "粉絲數".equals(s)?Math.abs(t-(mid-74))<=2:valid.matches(l,t,r,b,s);
            check(RacePageReader.rewardPanel(720,1280,picture,aligned)==RacePageReader.RewardLayout.NEXT_ONLY);
            rect(149,y,394,y+15,GRAY);
        }
        rect(149,437,394,452,GREEN);
        rect(149,558,394,573,GREEN);
        check(RacePageReader.rewardPanel(720,1280,picture,valid)==RacePageReader.RewardLayout.NONE);
        check(RacePageReader.rewardPanel(720,1280,picture,(l,t,r,b,s)->!s.equals("獲得道具") || t<750)
                ==RacePageReader.RewardLayout.NEXT_ONLY);
    }

    private static void goalRows() {
        RacePageReader.Pixels image=(x,y)->pixels[y*720+x];
        check(!RacePageReader.nextGoalRow(1080,1920,image));
        check(!RacePageReader.nextGoalRow(720,1280,null));
        for(int top:new int[]{165,323,515}) {
            Arrays.fill(pixels,WHITE);
            rect(191,top,249,top+14,PINK);
            check(!RacePageReader.nextGoalRow(720,1280,image));
            rect(24,top+15,417,top+57,0xfffff5c7);
            check(RacePageReader.nextGoalRow(720,1280,image));
            rect(190,top,250,top+14,WHITE);
            check(!RacePageReader.nextGoalRow(720,1280,image));
        }
        rect(191,515,249,529,PINK);
        rect(191,323,249,337,PINK);
        rect(24,338,417,380,0xfffff5c7);
        check(!RacePageReader.nextGoalRow(720,1280,image));
        rect(191,323,249,337,0);
        check(!RacePageReader.nextGoalRow(720,1280,image));
    }

    public static void main(String[] args) throws Exception {
        Arrays.fill(pixels,WHITE);
        rect(140,716,309,755,GREEN);
        RacePageReader.Pixels current=(x,y)->pixels[y*720+x];
        check(RacePageReader.centeredRanking(720,1280,current));
        check(!RacePageReader.centeredRanking(720,1279,current));
        rect(340,716,378,755,GREEN);
        check(!RacePageReader.centeredRanking(720,1280,current));
        check(RacePageReader.rankingLabels("發動技能","繼續","支持度第1","支持度第12","支持度第9"));
        check(!RacePageReader.rankingLabels("發動技能","繼續挑戰","支持度第1","支持度第2","支持度第3"));
        check(!RacePageReader.rankingLabels("發動技能","繼續","支持度第2","支持度第2","支持度第3"));
        check(!RacePageReader.rankingLabels("發動技能","繼續","支持度第2","","支持度第3"));
        check(!RacePageReader.rankingLabels("名次表","繼續","支持度第2","支持度第1","支持度第3"));
        goalRows();
        check(RacePageReader.read(720,1280,(int[])null) == UNKNOWN);
        check(RacePageReader.read(720,1280,new int[180]) == UNKNOWN);
        check(RacePageReader.read(720,1280,(RacePageReader.Pixels)null) == UNKNOWN);
        check(RacePageReader.read(1080,1920,(x,y) -> { throw new AssertionError(); }) == UNKNOWN);
        Arrays.fill(pixels, BG);
        expect(UNKNOWN);
        watch();
        expect(WATCH);
        rect(0,100,208,477,0xff754aa4);  // A different runner.
        expect(WATCH);
        rect(325,455,392,476,BG);
        expect(UNKNOWN);
        rect(325,455,392,476,0xff628715);
        expect(UNKNOWN);
        rect(334,459,350,472,WHITE);
        expect(UNKNOWN);
        rect(334,459,350,472,0xff989898);
        expect(WATCH);
        rect(237,715,347,753,0xff628715);
        expect(UNKNOWN);
        watch();
        rect(334,459,350,472,0xff989898);
        expect(UNKNOWN);
        rect(325,455,392,476,0xff628715);
        rect(334,459,350,472,0xff989898);
        rect(104,714,212,753,BG);
        expect(UNKNOWN);
        watch();
        rect(122,726,157,742,0x0080441a);
        expect(UNKNOWN);

        Arrays.fill(pixels,BG);
        first();
        expect(FIRST);
        rect(266,482,284,535,LIGHT);  // Silver is not a verified win.
        expect(UNKNOWN);
        first();
        rect(260,541,286,545,BG);
        expect(UNKNOWN);
        Arrays.fill(pixels,BG);
        rival();
        expect(RIVAL);
        rect(227,34,437,77,0xff588ffd);
        expect(UNKNOWN);
        rect(222,15,280,31,0xff68a0fe);
        expect(UNKNOWN);
        rect(227,79,264,87,WHITE);
        expect(RIVAL);
        rect(12,606,218,650,BG);
        expect(UNKNOWN);
        rect(12,606,218,650,0xff289adf);
        rect(211,542,221,574,AMBER);
        expect(UNKNOWN);
        Arrays.fill(pixels,BG);
        score();
        expect(SCORE);
        rect(151,175,169,215,WHITE);
        expect(UNKNOWN);

        Arrays.fill(pixels,BG);
        table();
        expect(UNKNOWN);  // A row for first place says nothing about the player.
        winnerHeader();
        expect(NEXT);
        rect(46,717,210,756,WHITE);  // Enabled retry.
        expect(UNKNOWN);
        Arrays.fill(pixels,BG);
        winnerHeader();
        reward();
        expect(REWARD);
        rect(251,765,388,779,BG);
        expect(UNKNOWN);
        Arrays.fill(pixels,BG);
        winEvent();
        expect(WIN_EVENT);
        rival();  // Conflicting pages.
        expect(UNKNOWN);
        Arrays.fill(pixels,BG);
        winEvent();
        rect(55,367,382,392,WHITE);  // A third choice appeared.
        expect(UNKNOWN);

        RacePageReader.Page[] path = {UNKNOWN, WATCH, FIRST, RIVAL, SCORE, NEXT, REWARD, WIN_EVENT};
        for (int i = 1; i < path.length; i++) {
            check(RacePageReader.confirm(path[i-1], path[i], path[i]) == path[i]);
            check(RacePageReader.confirm(path[i-1], path[i], UNKNOWN) == UNKNOWN);
            check(RacePageReader.confirm(path[i], path[i], path[i]) == UNKNOWN);
        }
        check(RacePageReader.confirm(FIRST,SCORE,SCORE) == SCORE);
        check(RacePageReader.confirm(WATCH,NEXT,NEXT) == UNKNOWN);
        check(RacePageReader.confirm(UNKNOWN,FIRST,FIRST) == UNKNOWN);
        check(RacePageReader.confirm(REWARD,WIN_EVENT,REWARD) == UNKNOWN);
        check(RacePageReader.confirm(WATCH,null,null) == UNKNOWN);
        check(RacePageReader.confirm(null,WATCH,WATCH) == UNKNOWN);
        check(RacePageReader.dimResultEdges(720,1280,(x,y)->0xff161217));
        check(!RacePageReader.dimResultEdges(720,1280,(x,y)->x==0 ? 0xff000000 : 0xff181818));
        check(!RacePageReader.dimResultEdges(720,1280,(x,y)->y==1279 ? 0xff000000 : 0xff181818));
        check(!RacePageReader.dimResultEdges(720,1280,(x,y)->0x80181818));
        check(!RacePageReader.dimResultEdges(720,1281,(x,y)->0xff181818));
        optionalOverflow();
        System.out.println("RacePageReader OK " + count);
    }
}
