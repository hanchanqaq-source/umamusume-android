package io.github.umafarm.local;

/** No measured success rate is inferred from these fictional result rows. */
public final class UraSeriesTest {
    private static final String OK="评分 13500 · 速耐力毅智 1200/1100/900/500/980 · 11战11胜 · 因子 蓝持久力3★、白中距離直線1★";
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args) {
        check(UraSeries.duration(1,2401001)==2401 && UraSeries.duration(0,75)==0);
        check(UraSeries.duration(9000,1)==0 && UraSeries.duration(1,90000000)==0);
        String rows=UraSeries.add("",OK+"\n01:02:03  训练 速 79%",1,1800001);
        check(!rows.contains("训练"));
        rows=UraSeries.add(rows,OK.replace("1100","900").replace("力3★","力2★"),0,500);
        rows=UraSeries.add(rows,OK+"（部分待核对）",1,90000001);
        UraSeries group=new UraSeries(UraProfile.SCARLET,rows);
        check(group.n==3 && group.valid==2 && group.staminaThree==1 && group.white==2 && group.both==1);
        check(group.stats==3 && group.above==2 && group.timed==1 && group.seconds==1800);
        check(group.detail().contains("同时命中 1/2") && group.detail().contains("1 局因子待核对"));
        UraSeries other=new UraSeries(UraProfile.OGURI,rows);
        String high=UraSeries.add("",OK.replace("1100","1790"),0,0);
        UraSeries mecha=new UraSeries(UraProfile.OGURI,high,UraScenario.MECHA);
        check(mecha.stats==1 && mecha.above==1 && mecha.staminaTotal==1790);
        check(new UraSeries(UraProfile.OGURI,high).stats==0);
        check(new UraSeries(UraProfile.OGURI,high.replace("1790","1801"),UraScenario.MECHA).stats==0);
        check(other.valid==2 && other.white==0 && other.both==0);
        check(!UraSeries.key(other.profile).equals(UraSeries.key(group.profile)));
        for(int n=0;n<35;n++)rows=UraSeries.add(rows,OK.replace("1100",""+(1200+n)),1,900001);
        group=new UraSeries(UraProfile.SCARLET,rows);
        check(group.n==20 && group.seconds==18000 && group.both==20 && group.valid==20);
        check(rows.contains("1215") && !rows.contains("1214") && rows.startsWith("900\t评分"));
        check(new UraSeries(UraProfile.TOP_GUN,"no fields\n-1\t"+OK).n==0);
        check(new UraSeries(UraProfile.TOP_GUN,UraSeries.add("","因子待核对",500,1)).valid==0);
        System.out.println("URA bounded per-edition outcomes and timing OK");
    }
}
