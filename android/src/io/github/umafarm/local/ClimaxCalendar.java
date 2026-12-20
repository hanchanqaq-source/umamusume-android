package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;

/** Offline TW turf examples for Make a new track. See docs/SCENARIOS.md for the source tables.
 * Each entry is one regular season slot. Debut and the three finals are separate. */
final class ClimaxCalendar {
    static final int SHORT = 1, MILE = 2, LONG = 4;
    private static final int ALL = SHORT | MILE | LONG;
    static final String[] YEARS = {"新手级", "经典级", "资深级"};

    static int route(int value) {
        return value == SHORT || value == LONG ? value : MILE;
    }

    static String title(int route) {
        if (route == SHORT) return "短距＋一哩";
        if (route == LONG) return "一哩＋中长距";
        return "一哩＋中距";
    }

    static String focus(int route) {
        if (route == SHORT) return "练速度和力量，主攻短跑与一哩 GⅠ。";
        if (route == LONG) return "争取经典三冠和资深春秋三冠。先确认长距离适性、耐力和回复。";
        return "练速度、力量，兼顾 2400 米的耐力。经典级争取三后冠，避开长距离。";
    }

    static final class Race {
        final int routes, year, month, meters, fans;
        final boolean late;
        final String name, grade, track;

        Race(int routes, int year, int month, boolean late, String name, String grade,
                String track, int meters, int fans) {
            this.routes = routes;
            this.year = year;
            this.month = month;
            this.late = late;
            this.name = name;
            this.grade = grade;
            this.track = track;
            this.meters = meters;
            this.fans = fans;
        }

        String date() {
            return month + " 月" + (late ? "后半" : "前半");
        }

        boolean priority() {
            return grade.equals("GⅠ");
        }
    }

    private static final Race[] RACES = {
        new Race(SHORT, 1, 7, true, "函館新手級錦標賽", "GⅢ", "函館", 1200, 350),
        new Race(ALL, 1, 8, true, "新潟新手級錦標賽", "GⅢ", "新潟", 1600, 350),
        new Race(MILE | LONG, 1, 9, false, "札幌新手級錦標賽", "GⅢ", "札幌", 1800, 350),
        new Race(SHORT, 1, 9, false, "小倉新手級錦標賽", "GⅢ", "小倉", 1200, 350),
        new Race(ALL, 1, 10, false, "沙烏地阿拉伯皇家盃", "GⅢ", "東京", 1600, 350),
        new Race(SHORT, 1, 11, false, "京王盃新手級錦標賽", "GⅡ", "東京", 1400, 375),
        new Race(MILE | LONG, 1, 11, false, "每日盃新手級錦標賽", "GⅡ", "京都", 1600, 375),
        new Race(SHORT, 1, 12, false, "朝日盃未來錦標賽", "GⅠ", "阪神", 1600, 1000),
        new Race(MILE, 1, 12, false, "阪神新手級賽馬娘賽", "GⅠ", "阪神", 1600, 1000),
        new Race(LONG, 1, 12, false, "朝日盃未來錦標賽", "GⅠ", "阪神", 1600, 1000),
        new Race(MILE | LONG, 1, 12, true, "希望錦標賽", "GⅠ", "中山", 2000, 1000),
        new Race(SHORT, 2, 1, false, "新山紀念", "GⅢ", "京都", 1600, 1000),
        new Race(ALL, 2, 2, false, "如月賞", "GⅢ", "京都", 1800, 1000),
        new Race(SHORT, 2, 3, false, "鬱金香賞", "GⅡ", "阪神", 1600, 1750),
        new Race(MILE | LONG, 2, 3, false, "彌生賞", "GⅡ", "中山", 2000, 1750),
        new Race(SHORT | MILE, 2, 4, false, "櫻花賞", "GⅠ", "阪神", 1600, 4500),
        new Race(LONG, 2, 4, false, "皋月賞", "GⅠ", "中山", 2000, 4500),
        new Race(ALL, 2, 5, false, "NHK一哩賽", "GⅠ", "東京", 1600, 5000),
        new Race(MILE, 2, 5, true, "奧克斯", "GⅠ", "東京", 2400, 6000),
        new Race(LONG, 2, 5, true, "東京優駿（日本打比）", "GⅠ", "東京", 2400, 6000),
        new Race(SHORT, 2, 6, false, "安田紀念", "GⅠ", "東京", 1600, 15000),
        new Race(MILE | LONG, 2, 6, true, "寶塚紀念", "GⅠ", "阪神", 2200, 20000),
        new Race(SHORT, 2, 9, false, "人馬錦標賽", "GⅡ", "阪神", 1200, 1900),
        new Race(MILE | LONG, 2, 9, false, "新潟紀念", "GⅢ", "新潟", 2000, 1500),
        new Race(SHORT, 2, 9, true, "短途跑者錦標賽", "GⅠ", "中山", 1200, 15000),
        new Race(MILE | LONG, 2, 9, true, "聖烈特紀念", "GⅡ", "中山", 2200, 1750),
        new Race(SHORT, 2, 10, true, "富士錦標賽", "GⅡ", "東京", 1600, 1900),
        new Race(MILE, 2, 10, true, "秋華賞", "GⅠ", "京都", 2000, 7500),
        new Race(LONG, 2, 10, true, "菊花賞", "GⅠ", "京都", 3000, 7500),
        new Race(ALL, 2, 11, true, "一哩冠軍賽", "GⅠ", "京都", 1600, 15000),
        new Race(SHORT, 2, 12, true, "阪神盃", "GⅡ", "阪神", 1400, 2000),
        new Race(LONG, 2, 12, true, "有馬紀念", "GⅠ", "中山", 2500, 25000),
        new Race(SHORT, 3, 1, true, "絲路錦標賽", "GⅢ", "京都", 1200, 1250),
        new Race(MILE | LONG, 3, 1, true, "美國JCC", "GⅡ", "中山", 2200, 1900),
        new Race(MILE | LONG, 3, 2, false, "京都紀念", "GⅡ", "京都", 2200, 1900),
        new Race(SHORT, 3, 2, true, "阪急盃", "GⅢ", "阪神", 1400, 1500),
        new Race(SHORT, 3, 3, true, "高松宮紀念", "GⅠ", "中京", 1200, 15000),
        new Race(MILE | LONG, 3, 3, true, "大阪盃", "GⅠ", "阪神", 2000, 20000),
        new Race(LONG, 3, 4, true, "天皇賞（春）", "GⅠ", "京都", 3200, 20000),
        new Race(ALL, 3, 5, false, "維多利亞一哩賽", "GⅠ", "東京", 1600, 10000),
        new Race(ALL, 3, 6, false, "安田紀念", "GⅠ", "東京", 1600, 15000),
        new Race(MILE | LONG, 3, 6, true, "寶塚紀念", "GⅠ", "阪神", 2200, 20000),
        new Race(SHORT, 3, 9, false, "人馬錦標賽", "GⅡ", "阪神", 1200, 1900),
        new Race(MILE | LONG, 3, 9, false, "新潟紀念", "GⅢ", "新潟", 2000, 1500),
        new Race(SHORT, 3, 9, true, "短途跑者錦標賽", "GⅠ", "中山", 1200, 15000),
        new Race(MILE | LONG, 3, 9, true, "產經賞", "GⅡ", "中山", 2200, 2000),
        new Race(SHORT, 3, 10, true, "天鵝錦標賽", "GⅡ", "京都", 1400, 1900),
        new Race(MILE | LONG, 3, 10, true, "天皇賞（秋）", "GⅠ", "東京", 2000, 20000),
        new Race(SHORT, 3, 11, true, "一哩冠軍賽", "GⅠ", "京都", 1600, 15000),
        new Race(MILE | LONG, 3, 11, true, "日本盃", "GⅠ", "東京", 2400, 25000),
        new Race(SHORT, 3, 12, true, "阪神盃", "GⅡ", "阪神", 1400, 2000),
        new Race(LONG, 3, 12, true, "有馬紀念", "GⅠ", "中山", 2500, 25000)
    };

    static List<Race> races(int route, int year) {
        List<Race> races = new ArrayList<>();
        if (route != route(route)) return races;
        for (Race race : RACES) {
            if (race.year == year && (race.routes & route) != 0) races.add(race);
        }
        return races;
    }

    static int count(int route) {
        int total = 0;
        for (int year = 1; year <= YEARS.length; year++) total += races(route, year).size();
        return total;
    }

    private ClimaxCalendar() {}
}
