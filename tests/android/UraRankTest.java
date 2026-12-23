package io.github.umafarm.local;

final class UraRankTest {
    private static void check(String expected,String actual,int value) {
        if (!expected.equals(actual))
            throw new AssertionError(value+" expected "+expected+" got "+actual);
    }

    public static void main(String[] args) {
        String[] names="G G+ F F+ E E+ D D+ C C+ B B+ A A+ S S+ SS SS+".split(" ");
        int[] stats={1,51,100,150,200,250,300,350,400,500,600,700,800,900,1000,1050,1100,1150,1201};
        int[] scores={0,300,600,900,1300,1800,2300,2900,3500,4900,6500,8200,10000,12100,14500,15900,17500,19200,19600};
        for (int i=0;i<names.length;i++) {
            for (int x=stats[i];x<stats[i+1];x++) check(names[i],UraRank.stat(x),x);
            for (int x=scores[i];x<scores[i+1];x++) check(names[i],UraRank.total(x),x);
        }
        String[] groups="UG UF UE UD UC UB UA US".split(" ");
        int[] start={19600,23900,28800,34400,40700,47600,55200,63400};
        for (int i=0;i<groups.length;i++) {
            for (int level=0;level<10;level++) {
                int x=1201+100*i+level*10;
                String badge=groups[i]+(level==0?"":String.valueOf(level));
                check(badge,UraRank.stat(x),x);
                check(badge,UraRank.stat(x+9),x+9);
            }
            if (i+1<groups.length) {
                check(groups[i],UraRank.total(start[i]),start[i]);
                check(groups[i]+"9",UraRank.total(start[i+1]-1),start[i+1]-1);
            }
        }
        check("UG5",UraRank.total(22099),22099);
        check("UG6",UraRank.total(22100),22100);
        check("UE8",UraRank.total(33200),33200);
        check("UD7",UraRank.total(38700),38700);
        check("待核对",UraRank.stat(0),0);
        check("待核对",UraRank.stat(2001),2001);
        check("待核对",UraRank.total(-1),-1);
        check("待核对",UraRank.total(63400),63400);
        check("待核对",UraRank.total(Integer.MAX_VALUE),Integer.MAX_VALUE);
        for (String s:new String[]{"SS+ 1150–1200","SS+ 19200–19599","1–2000","0–63399"})
            if (!UraRank.guide().contains(s)) throw new AssertionError(s);
        System.out.println("URA stat and total rank boundaries OK");
    }
}
