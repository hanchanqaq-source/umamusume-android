package io.github.umafarm.local;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static io.github.umafarm.local.ParentPair.*;

/** Synthetic candidates only. No access to Android or real pedigrees. */
public final class ParentPairTest {
    private static int checks;

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("ParentPair test " + checks);
        checks++;
    }

    private static void invalid(Runnable action) {
        try {
            action.run();
            throw new AssertionError("invalid input accepted");
        } catch (IllegalArgumentException expected) { checks++; }
    }

    private static Candidate horse(String id, String role, boolean loan, String wins) {
        return new Candidate(id, role, loan, "速度", 2, "", "", wins, "", "");
    }

    private static Report trial(Candidate... c) {
        return compare(Arrays.asList(c), "主馬", "不限", "不限", "");
    }

    public static void main(String[] args) {
        Candidate a = new Candidate("A", "角色甲", false, "速度", 3, "草地", "彎道○、白甲",
                "甲盃、乙杯，甲杯", "甲杯", "乙杯、甲杯");
        Candidate b = new Candidate("B", "角色乙", true, "耐力", 1, "草地", "弯道◎",
                "甲杯、乙杯", "无", "");
        Candidate c = new Candidate("C", "角色丙", false, "速度", 2, "沙地", "弯道○",
                "甲杯", "", "無");
        check(a.races.size() == 2 && a.ancestry.equals("1 场、2 场"));
        check(b.ancestry.equals("0 场、待核对"));
        check(c.ancestry.equals("待核对、0 场"));
        List<Candidate> all = Arrays.asList(c, b, a);
        Report r = compare(all, "主马", "速度", "草地", "弯道○");
        check(r.pairs.size() == 3);
        Pair first = r.pairs.get(0);
        check(first.left == b && first.right == a && first.shared.size() == 2);
        check(first.blueStars == 3 && first.hits == 3);
        check(first.details.contains("白未中") && first.details.contains("待核对"));
        check(r.pairs.get(1).hits == 3 && r.pairs.get(1).blueStars == 5);
        check(r.pairs.get(2).hits == 2 && r.pairs.get(2).blueStars == 2);
        check(a.races.size() == 2 && a.white.size() == 2);
        check(trial(c, a, b).pairs.get(1).blueStars == 5);
        check(compare(all, "主马", "耐力", "不限", "").pairs.get(1).left == c);
        check(compare(all, "主马", "耐力", "不限", "").pairs.get(1).right == b);
        Candidate d = horse("D", "角色甲", true, "无");
        Candidate e = horse("E", "主马", false, "甲盃");
        Candidate f = horse("F", "角色丁", false, "");
        Report excluded = trial(a, b, d, e, f);
        check(excluded.pairs.size() == 1 && excluded.same == 1 && excluded.borrowed == 1);
        check(excluded.skipped.size() == 2 && excluded.skipped.get(1).contains("缺本体"));
        check(trial().pairs.isEmpty() && trial(a).pairs.isEmpty() && trial(a, d).pairs.isEmpty());
        check(trial(a, f).pairs.isEmpty() && trial(b, d).pairs.isEmpty());
        Pair unknown = compare(Arrays.asList(c, d), "主马", "力量", "草地", "白甲").pairs.get(0);
        check(unknown.shared.isEmpty() && unknown.blueStars == 0 && unknown.hits == 0);
        check(unknown.details.contains("红待核对") && unknown.details.contains("白待核对"));
        check(trial(a, horse("G", "角色戊", false, "甲杯,甲杯,甲盃")).pairs.get(0).shared.size() == 1);
        invalid(() -> trial(a, horse("ａ", "角色二", false, "无")));
        invalid(() -> trial(a, null));
        invalid(() -> horse("", "角色", false, "甲杯"));
        invalid(() -> horse("H", "角色［另一版］", false, "甲杯"));
        invalid(() -> horse("H", "角色", false, "甲杯、无"));
        invalid(() -> horse("H", "角色", false, "?"));
        invalid(() -> new Candidate("H", "角色", false, "速度", 4, "", "", "无", "", ""));
        invalid(() -> new Candidate("H", "角色", false, "不限", 2, "", "", "无", "", ""));
        invalid(() -> compare(all, "", "速度", "草地", ""));
        invalid(() -> compare(all, "主马", "速度", "无效", ""));
        invalid(() -> compare(all, "主马", "速度", "草地", "白甲、白乙"));
        invalid(() -> compare(Collections.nCopies(LIMIT + 1, a), "主马", "速度", "草地", ""));
        System.out.println("ParentPair OK " + checks);
    }
}
