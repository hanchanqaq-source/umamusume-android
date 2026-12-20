package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Offline review of a manually transcribed stable. Never acts on the result. */
final class StableFilter {
    static final String[] GROUPS = {"优先保留", "三蓝待看", "技能待看", "淘汰候选", "待核对"};
    static final String[] SORTS = {"目标命中数", "白因子总数", "家族蓝星数"};
    static final int HOLD = 4;

    static final class Row {
        final int line;
        final String title;
        int group = HOLD, hits, whites, family, self, rank;
        boolean tied;
        String reason = "";

        Row(int line, String title) {
            this.line = line;
            this.title = title;
        }

        int score(int sort) { return sort == 1 ? whites : sort == 2 ? family : hits; }
    }

    static final class Report {
        final List<Row> rows = new ArrayList<>();
        final int[] counts = new int[GROUPS.length];
        String warning = "";
    }

    private static String clean(String s) {
        return Normalizer.normalize(s == null ? "" : s, Normalizer.Form.NFKC).trim();
    }

    private static boolean valid(String s) {
        return !s.isEmpty() && s.length() <= 100 && !s.contains("...") &&
                !s.matches("(?s).*[\\p{C}?�|].*") &&
                !s.matches("(?i)无|無|任意|未知|不明|待核.*|未核.*|未确认|未確認|未识别|未識別|缺失|无目标|無目標|-+|null|n/a");
    }

    static int number(String s) {
        String value = clean(s);
        return value.matches("[0-9]{1,3}") ? Integer.parseInt(value) : -1;
    }

    // Match names, never substrings. Preserve distinct grades, such as ○ and ◎.
    private static Set<String> skills(String raw) {
        Set<String> names = new LinkedHashSet<>();
        for (String item : clean(raw).split("[,、]", -1)) {
            String key = item.trim().replace('◯','○').replace('彎','弯').replace('對','对')
                    .replace('決','决').replace('覺','觉').replace('場','场').replace('賞','赏')
                    .replace('靈','灵').replace('馬','马').replace('紀','纪').replace('東','东')
                    .replace('長','长').replace('離','离').replace('線','线').replace('賽','赛')
                    .replace('領','领').replace('頭','头').replace('後','后').replace('進','进');
            if (!valid(key) || key.matches(".*[;；/].*") || !key.matches(".*\\p{L}.*")) return null;
            names.add(key);
        }
        return names;
    }

    private static String key(String[] fields) {
        return fields[0].trim().toUpperCase(Locale.ROOT);
    }

    private static void classify(Row row, String[] f, Set<String> duplicates, Set<String> targets,
                                 int minimum, String warning) {
        if (duplicates.contains(key(f))) {
            row.reason = "编号重复，请核对同编号的所有行";
        } else if ((f.length != 6 && f.length != 7) || !valid(f[0]) || !valid(f[1])) {
            row.reason = "请检查编号、名称和列数";
        } else if (f.length == 7 && f[6].matches("锁定|鎖定|已锁定|已鎖定|已标记|已標記|标记|標記")) {
            row.reason = f[6] + "保护，不参与筛选";
        } else if (f.length == 7 && !"已核对".equals(f[6]) && !"已核對".equals(f[6])) {
            row.reason = "尚未确认资料完整";
        } else if (!warning.isEmpty()) {
            row.reason = "请先核对筛选条件";
        } else {
            row.self = number(f[2]);
            row.family = number(f[3]);
            row.whites = number(f[4]);
            Set<String> actual = "无".equals(f[5]) || "無".equals(f[5]) ? new HashSet<>() : skills(f[5]);
            if (row.self < 1 || row.self > 3 || row.family < row.self + 2 || row.family > row.self + 6) {
                row.reason = "本体应为 1–3 星，家族须含本体和双亲";
            } else if (actual == null || actual.size() != row.whites) {
                row.reason = "请核对全部白因子，去重后应与总数一致";
            } else {
                actual.retainAll(targets);
                row.hits = actual.size();
                row.group = (row.self == 3 ? 0 : 2) + (row.hits >= minimum ? 0 : 1);
                row.reason = "本体 " + row.self + " 星 · 家族 " + row.family + " 星 · 白 " + row.whites
                        + "\n命中 " + row.hits + " 项" + (row.hits == 0 ? "" : " · " + String.join("、", actual));
            }
        }
    }

    static Report review(String raw, String wanted, int minimum, int sort) {
        Report report = new Report();
        Set<String> targets = skills(wanted);
        if (targets == null) report.warning = "请填写完整的目标技能名，用逗号或顿号分隔。";
        else if (minimum < 1 || minimum > targets.size())
            report.warning = "去重后有 " + targets.size() + " 个目标，最低命中数应在 1 到目标数之间。";
        else if (sort < 0 || sort >= SORTS.length) report.warning = "请重新选择排序方式。";

        String[] lines = (raw == null ? "" : raw).split("\\r\\n|\\r|\\n");
        Set<String> seen = new HashSet<>(), duplicates = new HashSet<>();
        List<String[]> records = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String text = clean(lines[i]);
            if (text.isEmpty()) continue;
            String[] f = text.split("\\|", -1);
            for (int j = 0; j < f.length; j++) f[j] = f[j].trim();
            if (!seen.add(key(f))) duplicates.add(key(f));
            records.add(f);
            String title = f.length > 1 && valid(f[0]) && valid(f[1]) ? f[0] + " · " + f[1] : "格式待核对";
            report.rows.add(new Row(i + 1, title));
        }
        for (int i = 0; i < records.size(); i++) {
            Row row = report.rows.get(i);
            classify(row, records.get(i), duplicates, targets, minimum, report.warning);
            report.counts[row.group]++;
        }
        // Stable sort: tied entries retain input order, with competition ranks (1, 1, 3).
        report.rows.sort((a, b) -> a.group != b.group ? Integer.compare(a.group, b.group) :
                a.group == HOLD ? 0 : Integer.compare(b.score(sort), a.score(sort)));
        Row last = null;
        int index = 0;
        for (Row current : report.rows) {
            if (current.group == HOLD) break;
            if (last == null || current.group != last.group) index = 0;
            current.rank = ++index;
            if (index > 1 && current.score(sort) == last.score(sort)) {
                current.rank = last.rank;
                current.tied = last.tied = true;
            }
            last = current;
        }
        return report;
    }

    private StableFilter() {}
}
