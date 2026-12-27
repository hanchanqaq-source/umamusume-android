package io.github.umafarm.local;

final class UraPolicyTest {
    private static int checks;
    private static void check(boolean ok,String why) {
        if (!ok) throw new AssertionError(why);
        checks++;
    }
    private static String result(int stamina,int wisdom,String record) {
        return "评分 15000 · 速耐力毅智 1200/"+stamina+"/820/470/"+wisdom+" · "+record+" · 因子 蓝耐力1★";
    }
    private static void expect(int focus,String... rounds) {
        UraPolicy p=UraPolicy.automatic(rounds);
        check(p.focus==focus && p.rest==40 && p.risk==5,UraPolicy.reason(rounds));
        check(!p.summary().isEmpty() && !UraPolicy.reason(rounds).isEmpty(),"explain");
    }
    public static void main(String[] args) {
        String a=result(855,710,"12战12胜"),b=result(875,840,"12战12胜");
        String c=result(900,799,"10战9胜"),d=result(950,730,"12战11胜");
        expect(0,(String[])null);
        expect(0,a);
        expect(1,a,b);
        check(UraPolicy.reason(new String[]{b,a}).contains("855 → 875"),"older record first");
        check(UraPolicy.reason(new String[]{c,d}).contains("730 → 799"),"show wisdom when prioritised");
        check(!UraPolicy.reason(new String[]{c,"?"}).contains("→"),"no invented values");
        expect(1,"12-24 06:00　培育完成 · "+b+"\n记录",a);
        expect(1,a.replace("蓝耐力1★","待核对"),b.replace("15000","14000").replace("1★","3★"));
        expect(0,null,b,a);
        expect(0,b,"战绩待核对\n"+a,a);
        expect(0,b,a.replace("855","?"),a);
        expect(0,b,a.replace("820","9999"));
        String[] high={c.replace("1200","1800"),d.replace("950","1750")};
        check(UraPolicy.automatic(high,UraScenario.MECHA).focus==2,"mechanical high stats");
        check(UraPolicy.reason(high,UraScenario.MECHA).contains("智力 730 → 799"),"report high mechanical result");
        check(UraPolicy.reason(new String[]{high[1],b},UraScenario.MECHA).contains("耐力 875 → 1750"),
                "balanced report includes mechanical stamina");
        check(UraProfile.SPECIAL.automatic(high,UraScenario.MECHA).focus==2,"character uses scenario");
        check(UraPolicy.automatic(high,UraScenario.NORMAL).focus==0,"ordinary bounds unchanged");
        check(UraPolicy.automatic(new String[]{c,d.replace("950","1801")},UraScenario.MECHA).focus==0,"upper bound");
        expect(0,b,a.replace("12战12胜","12战13胜"));
        expect(0,b,a.replace("12战12胜","12战10胜"));
        expect(0,b,a.replace("12战12胜","4战4胜"));
        expect(0,b,c);
        expect(0,c,b,a);
        expect(2,c,d,b);
        expect(0,d,result(910,800,"12战12胜"));
        expect(0,result(970,820,"10战10胜"),result(1000,860,"12战12胜"));
        for (int f:new int[]{0,1,2}) for (int e:new int[]{40,50}) for (int r:new int[]{0,3,5}) {
            UraPolicy p=UraPolicy.of(f,e,r);
            check(p.focus==f && p.rest==e && p.risk==r,"manual round trip");
            check(p.summary().contains(e+"%") && p.summary().contains(new String[]{"均衡","耐力","智力"}[f]),"manual explanation");
        }
        UraPolicy p=UraPolicy.of(-1,0,9);
        check(p.risk==0 && p.rest==50 && p.focus==0,"invalid configuration");
        int[] goals={Integer.MIN_VALUE,324,325,1149,Integer.MAX_VALUE};
        UraPolicy manual=UraPolicy.of(2,50,3);
        UraPolicy changed=manual.withGoals(goals,1);
        goals[2]=1700;
        check(changed.focus==2 && changed.rest==50 && changed.risk==3 && changed.pace==1,"keeps safety");
        int[] expected={300,300,350,1150,1700}, original={1100,1100,900,400,1100};
        for(int i=0;i<5;i++) {
            check(manual.goal(i)==original[i] && UraPolicy.DEFAULT.goal(i)==original[i],"immutable base");
            check(changed.goal(i)==expected[i],"copy, clamp and round");
        }
        check(changed.withGoals(new int[]{600},-1).goal(2)==350 && changed.goal(0)==300,"partial update");
        check(changed.withGoals(null,7).pace==0,"invalid pace");
        check(UraPolicy.progress(-1)==0 && UraPolicy.progress(0)==0 && UraPolicy.progress(33)==50
                && UraPolicy.progress(66)==100 && UraPolicy.progress(Integer.MAX_VALUE)==100,"bounded progress");
        for(UraPolicy source:new UraPolicy[]{manual,changed,UraPolicy.automatic(new String[]{a,b})}) {
            UraPolicy standard=source.withGoals(null,0),early=source.withGoals(null,1),late=source.withGoals(null,2);
            for(int i=0;i<5;i++) {
                for(UraPolicy curve:new UraPolicy[]{standard,early,late}) {
                    check(curve.target(i,-1)==100 && curve.target(i,0)==100,"curve origin");
                    check(curve.target(i,100)==source.goal(i) && curve.target(i,110)==source.goal(i),"curve end");
                    for(int pct=1;pct<=100;pct++)
                        check(curve.target(i,pct)>=curve.target(i,pct-1),"curve never falls");
                }
                for(int pct:new int[]{25,50,75}) check(early.target(i,pct)>standard.target(i,pct) &&
                        standard.target(i,pct)>late.target(i,pct),"phase order");
            }
        }
        System.out.println("URA policy checks "+checks);
    }
}
