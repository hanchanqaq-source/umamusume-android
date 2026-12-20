package io.github.umafarm.local;

public final class SaleItemsTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("per-item sale");}
    public static void main(String[] args) {
        check(SaleItems.policy(false,-1)==0 && SaleItems.policy(false,4096)==0);
        for (int i=0;i<=SaleItems.VALID;i++) {
            check(SaleItems.policy(false,i)==i && SaleItems.policy(true,i)==SaleItems.ALL);
            for (int j=0;j<SaleItems.LABELS.length;j++)
                check(!SaleItems.includes(SaleItems.ALL,j) && SaleItems.includes(i,j)==((i & (1<<j))!=0));
        }
        check(SaleItems.item("黃金船的碎片",0,-1,5000)==0);
        check(SaleItems.item("黃金船的碎片",-1,-1,5000)==-1);
        check(SaleItems.item("碎片",1,-1,5000)==-1);
        check(SaleItems.item("鐘",2,2,2000)==2 && SaleItems.item("鐘",2,-1,2000)<0);
        int[][] samples=new int[SaleItems.ICONS.length][];
        samples[3]=new int[96*96];
        check(SaleItems.icon(samples[3],samples)==3);
        samples[4]=samples[3];
        check(SaleItems.icon(samples[3],samples)<0);
        DailyChecklist d=new DailyChecklist(255,1,0,0,0,0);
        DailyFlow f=new DailyFlow();
        DailyFlow.Step s=new DailyFlow.Step(DailyFlow.PICK,DailyChecklist.SHOP,611,555,1,"slot 1");
        check(f.eligible(s,d,15));
        f.submitted(s);
        check(!f.eligible(s,d,15));
        System.out.println("Shop subsets and duplicate control OK");
    }
}
