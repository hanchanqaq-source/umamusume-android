package io.github.umafarm.local;

public final class StableAutoTest {
    private static void check(boolean ok,String msg) {
        if (!ok) throw new AssertionError(msg);
    }
    public static void main(String[] args) {
        StableFilter.Report defaults=StableFilter.automatic("a|甲|3耐|9耐|2|打好基礎、豎起尾巴",0,"",1);
        check(defaults.rows.get(0).hits==2,"default core names");
        String data="1|甲|3耐|9耐|1|先鋒\n2|乙|3速|6耐3速|2|直線一口氣、後追彎道○\n"
                +"3|丙|2速|3耐2速|1|直線一口氣\n4|丁|1|3|0|无|大赛主力|中距离·前列\n"
                +"5|戊|3速|9速|2|先鋒、直線一口氣\n6|己|3|9|1|居中彎道○\n"
                +"7|庚|1|4|0|无\n8|辛|1|4|0|无|锁定";
        StableFilter.Report r=StableFilter.automatic(data,4,"",-1);
        check(r.warning.isEmpty(),r.warning);
        check(r.rows.get(0).points==263 && r.rows.get(0).tag==7,"skills first");
        check(r.rows.get(1).points==193 && r.rows.get(1).tag==6,"nine");
        check(r.rows.get(2).points==193 && r.rows.get(2).skill==-2,"no style pooling");
        check(r.rows.get(3).points==103 && r.rows.get(3).blue==0,"unknown attribute");
        check(r.rows.get(4).points==132 && r.rows.get(4).tag==-1 && r.rows.get(4).group==3,"one ordinary skill is insufficient");
        check(r.counts[StableFilter.HOLD]==2 && r.counts[3]==2,"protected");
        boolean race=false;
        for (StableFilter.Row row:r.rows) if (row.raceIcon==3) race=row.reason.contains("中距离");
        check(race,"purpose");
        r=StableFilter.automatic(data,3,"直線一口氣",0);
        check(r.rows.get(0).line==5 && r.rows.get(0).points==193,"plan target");
        r=StableFilter.automatic("1|甲|3耐|9耐|1|先鋒\n1|乙|3耐|9耐|1|先鋒",0,"",-1);
        check(r.counts[StableFilter.HOLD]==2,"duplicate IDs");
        r=StableFilter.automatic("1|甲|3耐|9耐|2|先鋒",0,"",-1);
        check(r.counts[StableFilter.HOLD]==1,"incomplete");
        String goals=SkillPlan.inheritance(1,2,false,"");
        r=StableFilter.automatic("1|甲|1耐|7耐|1|豎起尾巴\n2|乙|1力|7力|1|先鋒",1,goals,-1);
        check(r.counts[3]==2 && r.rows.get(0).hits==1 && r.rows.get(1).hits==0,"one common factor or wrong style");
        for(StableFilter.Row row:r.rows) check(row.tag==-1,"no cleanup marker");
        r=StableFilter.automatic("1|甲|1耐|7耐|3|前列直線○、一哩彎道○、豎起尾巴",1,goals,-1);
        check(r.counts[2]==1 && r.rows.get(0).tag==7 && r.rows.get(0).hits==3,"three compatible skills");
        r=StableFilter.automatic("1|甲|1耐|7耐|3|先鋒、前列直線○、豎起尾巴",4,goals,-1);
        check(r.counts[3]==1 && r.rows.get(0).hits==2,"separate incompatible styles");
        r=StableFilter.automatic("1|甲|1耐|7耐|3|集中力、彎道回復○、豎起尾巴",1,goals,-1);
        check(r.counts[3]==1 && r.rows.get(0).hits==3,"no style or distance");
        r=StableFilter.automatic("1|甲|1耐|7耐|1|前列直線○|稀缺技能白|前列直線○\n"
                +"2|乙|1力|7力|0|无|目标红绿双三星",1,goals,-1);
        check(r.counts[2]==2,"verified exceptions");
        System.out.println("Automatic stable filter OK");
    }
}
