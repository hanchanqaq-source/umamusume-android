package io.github.umafarm.local;

import static io.github.umafarm.local.StableFilter.*;

public final class StableFilterTest {
    private static final String TARGET = "前列彎道○、良好場地○";
    private static int checks;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("stable filter " + checks);
        checks++;
    }

    private static void protectedRows(Report report) {
        check(!report.rows.isEmpty());
        check(report.counts[HOLD] == report.rows.size() && report.counts[3] == 0);
        for (Row row : report.rows) check(!row.reason.isEmpty() && row.rank == 0);
    }

    public static void main(String[] args) {
        check(review(null, null, 0, -1).rows.isEmpty());
        check(review(" \n\r\n", TARGET, 2, 0).rows.isEmpty());
        String plain = "01|样本|1|3|0|无";
        String rows = "A|同名|3|7|2|前列弯道◯，良好场地○\nB|同名|3|9|1|前列彎道○\r\n"
                + "C|同名|2|8|2|前列彎道○、良好場地○|稀缺技能白|前列彎道○\n" + plain + "\nD|样本|2|8|1|其他|锁定";
        Report r = review(rows, TARGET, 2, 0);
        for (int g = 0; g < 5; g++) check(r.counts[g] == 1 && r.rows.get(g).group == g);
        check(r.rows.get(0).hits == 2 && r.rows.get(1).hits == 1);
        check(r.rows.get(2).self == 2 && r.rows.get(3).whites == 0);
        check(review("1|甲|2|6|1|前列彎道○、前列弯道◯", TARGET, 2, 0).rows.get(0).hits == 1);
        check(review("1|甲|2|6|1|前列彎道◎", TARGET, 1, 0).rows.get(0).hits == 0);
        check(review(plain + "|已核對", TARGET, 1, 0).counts[3] == 1);
        check(review("1|例|2|8|2|前列彎道○、良好場地○|已核对",TARGET,2,0).counts[3]==1);
        check(review(plain+"|目标红绿双三星",TARGET,1,0).counts[2]==1);
        check(review("1|例|1|7|1|前列弯道○|稀缺技能白|前列彎道○",TARGET,1,0).counts[2]==1);
        check(review("1|例|1|7|1|先鋒|稀缺技能白|先鋒",TARGET,1,0).counts[3]==1);
        protectedRows(review("1|例|1|7|1|先鋒|稀缺技能白|前列彎道○",TARGET,1,0));
        protectedRows(review(plain+"|稀缺技能白",TARGET,1,0));
        String mixed="先鋒、前列彎道○、豎起尾巴";
        check(review("1|例|1|7|3|"+mixed,mixed,1,0).counts[3]==1);
        String pool="一哩彎道○、中距離彎道○、豎起尾巴";
        check(review("1|例|1|7|3|"+pool,pool,1,0).counts[3]==1);
        String fit="一哩彎道○、前列直線○、豎起尾巴";
        check(review("1|例|1|7|3|"+fit,fit,3,0).counts[2]==1);
        check(review("1|例|1|7|3|"+fit,fit+"、一哩直線○",4,0).counts[3]==1);
        protectedRows(review(plain + "\n０１|同名|2|6|1|其他|锁定", TARGET, 1, 0));
        protectedRows(review(plain + "\n" + plain, TARGET, 1, 0));
        protectedRows(review(plain + "\n01|缺列", TARGET, 1, 0));
        for (String flag : new String[]{"锁定","已锁定","已标记","已標記","待核对","未知","", "已核对|锁定"})
            protectedRows(review(plain + "|" + flag, TARGET, 1, 0));
        for (String invalid : new String[]{"", "未知", "前列？", "无", "甲、", "快速、？", "甲;乙", "..."})
            protectedRows(review(plain, invalid, 1, 0));
        protectedRows(review(plain, "前列彎道○、前列弯道◯", 2, 0));
        protectedRows(review(plain, TARGET, 0, 0));
        protectedRows(review(plain, TARGET, 3, 0));
        protectedRows(review(plain, TARGET, 1, -1));
        for (String invalid : new String[]{"1|甲||3|0|无", "1|甲|2||0|无", "1|甲|2|9|0|无",
                "1|甲|2|3|0|无", "1|甲|0|5|0|无", "1|甲|4|8|0|无", "1|甲|1|4|0|",
                "1|甲|1|4|2|快速", "1|甲|1|4|1|无", "1|甲|1|4|2|快速、快速",
                "1|甲|1|4|1|未知", "1|甲|1|4|1|快速、", "|甲|1|3|0|无", "1||1|3|0|无", "甲"})
            protectedRows(review(invalid, TARGET, 1, 0));
        String scores = "a|甲|3|7|2|甲技、丙技\nb|乙|3|9|1|乙技\nc|丙|3|6|2|甲技、乙技";
        Report hits = review(scores, "甲技、乙技", 1, 0);
        check(hits.rows.get(0).line == 3 && !hits.rows.get(0).tied);
        check(hits.rows.get(1).rank == 2 && hits.rows.get(2).rank == 2 && hits.rows.get(1).tied);
        Report white = review(scores, "甲技、乙技", 1, 1);
        check(white.rows.get(0).line == 1 && white.rows.get(1).line == 3);
        check(white.rows.get(0).tied && white.rows.get(1).rank == 1 && white.rows.get(2).rank == 3);
        check(review(scores, "甲技、乙技", 1, 2).rows.get(0).line == 2);
        Report split = review("a|甲|3速|6耐3速|1|直線一口氣\nb|乙|耐3|9耐|1|直线一口气\nc|丙|3|9|1|直线一口气","直线一口气",1,4);
        check(split.counts[0]==3 && split.rows.get(0).line==2 && split.rows.get(1).line==1);
        check(split.rows.get(1).factor.contains("6耐3速") && split.rows.get(1).skill==3);
        check(split.rows.get(2).factor.contains("属性未录") && split.rows.get(2).rank==3);
        check(review("a|甲|3速|6耐+3速|1|先鋒","先锋",1,0).rows.get(0).skill==0);
        check(review("a|甲|3|9|1|先發必勝","先鋒",1,0).rows.get(0).hits==0);
        check(review("a|甲|3|9|2|先鋒、直線一口氣","先锋、直线一口气",1,0).rows.get(0).skill==-2);
        for (String value : new String[]{"3速|9耐","2速|9速","3耐|5耐4速","2速1耐|9","3耐|3耐3耐3速",
                "3耐|6耐3速+","3力|6耐3速","3|4速4耐1智","3|1速1耐1力","3|未知"})
            protectedRows(review("a|甲|" + value + "|0|无","先鋒",1,0));
        for (String state : new String[]{"大赛主力","大赛替补"})
            protectedRows(review("a|甲|||||" + state,"先鋒",1,0));
        System.out.println("StableFilter OK " + checks);
    }
}
