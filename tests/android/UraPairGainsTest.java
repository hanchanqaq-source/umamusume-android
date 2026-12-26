package io.github.umafarm.local;

final class UraPairGainsTest {
    private static final String LOW="评分 15000 · 速耐力毅智 1150/850/800/400/750 · 12战12胜";
    private static final UraPolicy AUTO=UraPolicy.automatic(new String[]{LOW,LOW});

    static void check(boolean value,String why) {
        if(!value) throw new AssertionError(why);
    }
    static UraWeights compare(UraPolicy plan,int energy,int turn,int stamina,int power,int reward) {
        UraWeights t=new UraWeights(energy,new int[]{770,stamina,power,215,435},plan,turn);
        t.observe(1,0,new int[]{0,reward,0,12,0,10});
        t.observe(0,0,new int[]{12,0,4,0,0,4});
        t.observe(4,0,new int[]{3,0,0,0,11,5});
        return t;
    }
    static UraWeights swap(UraPolicy policy,int speed,int risk,int power,int points) {
        UraWeights t=new UraWeights(76,new int[]{speed,336,481,185,354},policy,35);
        t.observe(1,0,new int[]{0,20,0,11,0,6});
        t.observe(4,0,new int[]{10,0,0,0,22,10});
        t.observe(0,0,new int[]{39,0,20,0,0,12});
        t.observe(2,risk,new int[]{0,15,power,0,0,points});
        return t;
    }
    public static void main(String[] args) {
        UraPolicy manual=UraPolicy.of(1,40,5);
        check(AUTO.pairGains && !manual.pairGains,"only automatic");
        check(!UraPolicy.automatic(new String[]{LOW,LOW.replace("12战12胜","12战9胜")}).pairGains,"race gate");
        check(!UraPolicy.DEFAULT.withPairGains(true).pairGains,"balanced");
        check(!UraPolicy.of(2,40,5).withPairGains(true).pairGains,"wisdom");
        check(swap(AUTO,722,0,24,8).best()==2,"banked speed");
        check(swap(AUTO,722,0,24,8).summary().contains("力量兼补耐力"),"reason");
        check(!swap(AUTO,722,0,24,8).summary().contains("低体力择智"),"reason isolation");
        check(swap(manual,722,0,24,8).best()==0,"manual unchanged");
        check(swap(AUTO.withPairGains(false),722,0,24,8).best()==0,"legacy frozen session");
        check(swap(AUTO,684,0,24,8).best()==0,"insufficient speed lead");
        check(swap(AUTO,722,1,24,8).best()==0,"risk increase");
        check(swap(AUTO,722,0,19,8).best()==0,"less power");
        check(swap(AUTO,722,0,24,6).best()==0,"too many skill points");
        for(int[] row:new int[][]{{0,18,10,2},{0,17,10,1},{0,18,9,1},{1,18,10,1},
                {6,22,20,1},{-1,22,20,1},{0,0,28,1}}) {
            UraWeights t=compare(AUTO,76,35,336,481,18);
            check(t.best()==1 && t.next()==2,"candidate "+t.summary());
            t.observe(2,row[0],new int[]{0,row[1],42,0,0,row[2]});
            check(t.best()==row[3] && t.next()==-1,"one safe comparison "+t.summary());
            check(t.summary().contains("耐力收益偏低，补看力量"),"record extra preview");
        }
        for(int[] row:new int[][]{{61,35,336,481,18},{75,55,336,481,18},{75,35,336,481,19},
                {75,35,336,580,18},{75,35,480,481,18},{75,14,160,160,18}}) {
            UraWeights t=compare(AUTO,row[0],row[1],row[2],row[3],row[4]);
            // A large power deficit can independently request the same tab.
            UraWeights prior=compare(manual,row[0],row[1],row[2],row[3],row[4]);
            check(t.next()==prior.next() && t.best()==prior.best() && t.summary().equals(prior.summary()),
                    "unexpected change to prior lookup "+t.summary());
        }
        check(compare(manual,76,35,336,481,18).next()==-1,"no new manual preview");
        System.out.println("URA paired gain limits and explanations OK");
    }
}
