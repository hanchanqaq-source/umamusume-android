package io.github.umafarm.local;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.github.umafarm.local.ClimaxCalendar.*;

/** Offline checks of the three sample turf calendars, without any account or race results. */
public final class ClimaxCalendarTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void calendar(int path, int total, int[] yearly, int[] g1, int... distances) {
        check(route(path) == path && !title(path).isEmpty() && !focus(path).isEmpty(), "route " + path);
        Set<Integer> expected = new HashSet<>(), actual = new HashSet<>();
        for (int meters : distances) expected.add(meters);
        int previous = -2, streak = 0, seen = 0;
        for (int year = 1; year <= 3; year++) {
            String season = title(path) + " " + YEARS[year - 1];
            List<Race> list = races(path, year);
            check(list.size() == yearly[year - 1], season + " count");
            int priorities = 0;
            Set<String> names = new HashSet<>();
            for (Race r : list) {
                String where = season + " " + r.name;
                check(r.year == year && (r.routes & path) != 0, where + " wrong filter");
                check(r.month >= (year == 1 ? 7 : 1) && r.month <= 12, where + " month");
                check(r.date().equals(r.month + " 月" + (r.late ? "后半" : "前半")), where + " date");
                // Keep the prior December when checking January for a third consecutive start.
                int slot = (year - 1) * 24 + (r.month - 1) * 2 + (r.late ? 1 : 0);
                check(slot > previous, where + " conflicting or out of order");
                streak = slot == previous + 1 ? streak + 1 : 1;
                check(streak <= 2, where + " third consecutive start");
                previous = slot;
                check(!r.name.trim().isEmpty() && names.add(r.name), where + " duplicate or missing name");
                check(!r.track.trim().isEmpty() && expected.contains(r.meters), where + " course");
                actual.add(r.meters);
                check(Arrays.asList("GⅠ", "GⅡ", "GⅢ").contains(r.grade), where + " grade");
                check(r.priority() == "GⅠ".equals(r.grade), where + " priority");
                check(r.fans >= 350 && r.fans <= 25000, where + " fan requirement");
                if (r.priority()) priorities++;
                seen++;
            }
            check(priorities == g1[year - 1], season + " GⅠ count");
            List<Race> other = races(path, year);
            list.clear();
            check(other.size() == yearly[year - 1] && races(path, year).size() == other.size(),
                    season + " caller changed the calendar");
        }
        check(actual.equals(expected), title(path) + " missing distances " + actual);
        check(seen == total && count(path) == total, title(path) + " regular-season count");
    }

    private static void expect(int path, int year, int month, boolean late, String name,
                               String grade, String track, int meters, int fans) {
        for (Race r : races(path, year)) {
            if (r.month == month && r.late == late) {
                check(name.equals(r.name) && grade.equals(r.grade), name + " wrong race or grade");
                check(track.equals(r.track) && meters == r.meters && fans == r.fans, name + " course or fans");
                return;
            }
        }
        throw new AssertionError("Missing " + name + " in " + title(path));
    }

    private static void highlights() {
        // Same half-month, different route. Only one of the alternatives can be offered.
        expect(SHORT, 1, 9, false, "小倉新手級錦標賽", "GⅢ", "小倉", 1200, 350);
        expect(MILE, 1, 9, false, "札幌新手級錦標賽", "GⅢ", "札幌", 1800, 350);
        expect(LONG, 1, 11, false, "每日盃新手級錦標賽", "GⅡ", "京都", 1600, 375);
        expect(MILE, 1, 12, false, "阪神新手級賽馬娘賽", "GⅠ", "阪神", 1600, 1000);
        expect(LONG, 1, 12, false, "朝日盃未來錦標賽", "GⅠ", "阪神", 1600, 1000);
        for (int path : new int[]{SHORT, MILE, LONG})
            expect(path, 2, 5, false, "NHK一哩賽", "GⅠ", "東京", 1600, 5000);
        expect(SHORT, 3, 3, true, "高松宮紀念", "GⅠ", "中京", 1200, 15000);
        expect(SHORT, 3, 9, true, "短途跑者錦標賽", "GⅠ", "中山", 1200, 15000);
        expect(MILE, 2, 4, false, "櫻花賞", "GⅠ", "阪神", 1600, 4500);
        expect(MILE, 2, 5, true, "奧克斯", "GⅠ", "東京", 2400, 6000);
        expect(MILE, 2, 10, true, "秋華賞", "GⅠ", "京都", 2000, 7500);
        expect(LONG, 2, 4, false, "皋月賞", "GⅠ", "中山", 2000, 4500);
        expect(LONG, 2, 5, true, "東京優駿（日本打比）", "GⅠ", "東京", 2400, 6000);
        expect(LONG, 2, 10, true, "菊花賞", "GⅠ", "京都", 3000, 7500);
        expect(LONG, 3, 3, true, "大阪盃", "GⅠ", "阪神", 2000, 20000);
        expect(LONG, 3, 4, true, "天皇賞（春）", "GⅠ", "京都", 3200, 20000);
        expect(LONG, 3, 6, true, "寶塚紀念", "GⅠ", "阪神", 2200, 20000);
        expect(LONG, 3, 10, true, "天皇賞（秋）", "GⅠ", "東京", 2000, 20000);
        expect(LONG, 3, 11, true, "日本盃", "GⅠ", "東京", 2400, 25000);
        expect(LONG, 3, 12, true, "有馬紀念", "GⅠ", "中山", 2500, 25000);
    }

    private static void invalid() {
        for (int bad : new int[]{Integer.MIN_VALUE, -1, 0, SHORT | MILE, SHORT | LONG, MILE | LONG,
                SHORT | MILE | LONG, 8, Integer.MAX_VALUE}) {
            check(route(bad) == MILE, "invalid stored route " + bad);
            check(count(bad) == 0, "invalid route count " + bad);
            for (int year = 1; year <= 3; year++)
                check(races(bad, year).isEmpty(), "mixed routes " + bad);
        }
        for (int path : new int[]{SHORT, MILE, LONG})
            for (int year : new int[]{Integer.MIN_VALUE, -1, 0, 4, Integer.MAX_VALUE})
                check(races(path, year).isEmpty(), "invalid year " + year);
    }

    public static void main(String[] args) {
        check(Arrays.equals(YEARS, new String[]{"新手级", "经典级", "资深级"}), "season order");
        calendar(SHORT, 27, new int[]{6, 11, 10}, new int[]{1, 5, 5}, 1200, 1400, 1600, 1800);
        calendar(MILE, 26, new int[]{6, 10, 10}, new int[]{2, 6, 6}, 1600, 1800, 2000, 2200, 2400);
        calendar(LONG, 29, new int[]{6, 11, 12}, new int[]{2, 7, 8},
                1600, 1800, 2000, 2200, 2400, 2500, 3000, 3200);
        highlights();
        invalid();
        System.out.println("ClimaxCalendar OK " + checks);
    }
}
