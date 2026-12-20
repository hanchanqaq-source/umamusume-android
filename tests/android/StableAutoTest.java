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
        check(r.rows.get(3).points==132 && r.rows.get(3).tag==8 && r.rows.get(3).group==2,"reserve");
        check(r.rows.get(4).points==103 && r.rows.get(4).blue==0,"unknown attribute");
        check(r.counts[StableFilter.HOLD]==2 && r.counts[3]==1,"protected");
        boolean race=false;
        for (StableFilter.Row row:r.rows) if (row.raceIcon==3) race=row.reason.contains("中距离");
        check(race,"purpose");
        r=StableFilter.automatic(data,3,"直線一口氣",0);
        check(r.rows.get(0).line==5 && r.rows.get(0).points==193,"plan target");
        r=StableFilter.automatic("1|甲|3耐|9耐|1|先鋒\n1|乙|3耐|9耐|1|先鋒",0,"",-1);
        check(r.counts[StableFilter.HOLD]==2,"duplicate IDs");
        r=StableFilter.automatic("1|甲|3耐|9耐|2|先鋒",0,"",-1);
        check(r.counts[StableFilter.HOLD]==1,"incomplete");
    }
}
