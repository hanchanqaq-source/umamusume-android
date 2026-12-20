package io.github.umafarm.local;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.umafarm.local.ScenarioGuide.*;

/** Checks the offline guide's public choices and descriptions without Android or a model. */
public final class ScenarioGuideTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void expect(int goal, int filter, String ids) {
        String label = title(goal, filter);
        Set<String> expected = new HashSet<>(Arrays.asList(ids.split(" ")));
        List<ScenarioGuide> books = choices(goal, filter);
        Set<String> actual = new HashSet<>();
        for (ScenarioGuide book : books) actual.add(book.id);
        check(books.size() == actual.size(), label + " duplicate result");
        check(actual.equals(expected), label + " expected " + expected + ", got " + actual);
        List<ScenarioGuide> menu = ordered(goal, filter);
        check(menu.size() == 11 && new HashSet<>(menu).size() == 11, label + " incomplete menu");
        check(menu.subList(0, books.size()).equals(books), label + " recommendations must come first");
        for (ScenarioGuide option : menu)
            check(selected(option.id, goal, filter) == option, label + " lost saved choice " + option.id);
        for (String id : expected) {
            ScenarioGuide book = find(id, goal, filter);
            check(book != null && id.equals(book.id), label + " missing " + id);
        }
    }

    private static void catalog() {
        expect(ALL, 0, "ura aoharu climax live masters arc uaf food mecha legends island");
        Set<String> names = new HashSet<>();
        List<ScenarioGuide> all = choices(ALL, 0);
        for (ScenarioGuide book : all) {
            check(!book.name.trim().isEmpty() && names.add(book.name), book.id + " missing or duplicate name");
            check(!book.use.trim().isEmpty() && !book.tip.trim().isEmpty(), book.id + " missing details");
        }
        all.clear();
        check(choices(ALL, 0).size() == 11, "caller changed catalog");
        check(GOALS.length == 5 && fromStorage(4) == ALL && fromStorage(5) == DAILY, "legacy goals");
        check(selected("climax", fromStorage(4), 0) != null, "keep legacy plan");
        for (int i = ALL; i <= DAILY; i++)
            check(fromStorage(toStorage(i)) == i && toStorage(i) != 4, "goal storage " + i);
        check(selected("climax", DAILY, 0) != null && find("climax", DAILY, 0) == null, "optional scenario");
        check(selected("ura", DAILY, 1) == null && selected("ura", -1, 0) == null, "invalid goal or filter");
        check(selected("missing", DAILY, 0) == null, "unknown scenario");
        expect(DAILY, 0, "ura arc");
        for (int goal : new int[]{ALL, DAILY})
            check(filters(goal).length == 0 && title(goal, 0).equals(GOALS[goal]), "unexpected filter " + goal);
    }

    private static void filtersFor(int goal, String... labels) {
        String[] values = filters(goal);
        check(Arrays.equals(values, labels), "filter order " + goal);
        values[0] = "changed";
        check(Arrays.equals(filters(goal), labels), "exposed filter array " + goal);
        for (int i = 0; i < labels.length; i++)
            check(title(goal, i).endsWith(labels[i]), "wrong title " + goal + "/" + i);
    }

    private static void raceAndBlue() {
        filtersFor(RACE, "短距离", "一哩", "中距离", "长距离");
        expect(RACE, 0, "food legends island");
        expect(RACE, 1, "uaf food legends island");
        expect(RACE, 2, "uaf mecha legends island");
        expect(RACE, 3, "mecha legends island");
        check(find("food", RACE, 3) == null && find("mecha", RACE, 0) == null, "distance ignored");

        filtersFor(BLUE, "速度", "耐力", "力量", "毅力", "智力");
        expect(BLUE, 0, "uaf food island");
        expect(BLUE, 1, "mecha island");
        expect(BLUE, 2, "uaf food legends island");
        expect(BLUE, 3, "food legends island");
        expect(BLUE, 4, "legends island");
        String blue = explanation(BLUE);
        check(blue.contains("1100") && blue.contains("以上") && blue.contains("随机"),
                "blue guidance must describe the target and uncertainty");
        check(find("mecha", BLUE, 0) == null && find("mecha", WHITE, 0) != null,
                "training direction confused with inheritance");
    }

    private static void white(String id, String effect) {
        ScenarioGuide book = find(id, ALL, 0);
        check(book != null && effect.equals(book.white()), id + " inheritance");
    }

    private static void inheritance() {
        filtersFor(WHITE, "速度", "耐力", "力量", "毅力", "智力");
        expect(WHITE, 0, "ura live masters uaf food mecha");
        expect(WHITE, 1, "ura climax arc food mecha island");
        expect(WHITE, 2, "aoharu masters arc uaf food mecha legends");
        expect(WHITE, 3, "climax live uaf food mecha legends");
        expect(WHITE, 4, "aoharu food mecha island");
        white("ura", "速度＋耐力");
        white("aoharu", "力量＋智力");
        white("climax", "耐力＋毅力");
        white("live", "速度＋毅力");
        white("masters", "速度＋力量");
        white("arc", "耐力＋力量");
        white("legends", "力量＋毅力");
        white("island", "耐力＋智力");
        white("uaf", "速度 / 力量 / 毅力 中一项＋技能点");
        for (String id : new String[]{"food", "mecha"})
            white(id, "速度 / 耐力 / 力量 / 毅力 / 智力 中一项＋技能点");
        check(explanation(WHITE).contains("随机"), "white drop uncertainty missing");
    }

    private static void invalid() {
        for (String id : new String[]{null, "", "unknown", "ura "})
            check(find(id, ALL, 0) == null, "unexpected match " + id);
        for (int goal : new int[]{Integer.MIN_VALUE, -1, DAILY + 1, Integer.MAX_VALUE})
            check(choices(goal, 0).isEmpty() && find("ura", goal, 0) == null, "invalid goal " + goal);
        for (int goal = ALL; goal <= DAILY; goal++) {
            String validId = choices(goal, 0).get(0).id;
            int end = Math.max(1, filters(goal).length);
            for (int index : new int[]{-1, end, 32, Integer.MAX_VALUE})
                check(choices(goal, index).isEmpty() && find(validId, goal, index) == null,
                        "invalid filter " + goal + "/" + index);
        }
    }

    public static void main(String[] args) {
        catalog();
        raceAndBlue();
        inheritance();
        invalid();
        System.out.println("ScenarioGuideTest passed: " + checks + " checks");
    }
}
