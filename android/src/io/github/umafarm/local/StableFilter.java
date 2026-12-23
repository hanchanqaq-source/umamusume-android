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
    static final String[] GROUPS = {"优先保留", "三蓝待看", "例外复核", "清理候选", "保护与待核对"};
    static final String RARE = "稀缺技能白", PAIR = "目标红绿双三星";
    static final String RULE = "先看本体蓝因子。未满 3 星时，至少命中 3 项能一起用的目标技能白因子，且含跑法或距离专属，才进入例外复核。手动确认的稀缺目标技能白、目标红绿双三星也可复核。";
    static final String[] SORTS = {"目标命中数", "白因子总数", "家族蓝星数","命中后比速度","命中后比耐力","命中后比力量","命中后比毅力","命中后比智力"};
    static final int HOLD = 4;

    static final class Row {
        final int line;
        final String title;
        int group = HOLD, hits, whites, family, self, rank;
        int skill = -1, raceIcon = -1;
        BlueFactors blues;
        Set<String> inherited;
        int points, blue, tag = -1;
        boolean auto, snapshot, protectedMark;
        String factor = "", rare = "";
        boolean pair;
        boolean tied;
        String reason = "";

        Row(int line, String title) {
            this.line = line;
            this.title = title;
        }

        int score(int sort) {
            if (sort >= 3) return hits * 11 + (blues.values == null ? -1 : blues.values[sort-3]);
            return sort == 1 ? whites : sort == 2 ? family : hits;
        }
    }

    static final class Report {
        final List<Row> rows = new ArrayList<>();
        final int[] counts = new int[GROUPS.length];
        String warning = "";
        int protectedCount() {
            int n=0;
            for (Row row:rows) if (row.group==HOLD || row.protectedMark) n++;
            return n;
        }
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
            String key = SkillGroups.key(item);
            if (!valid(key) || key.matches(".*[;；/].*") || !key.equals("777") && !key.matches(".*\\p{L}.*")) return null;
            names.add(key);
        }
        return names;
    }

    private static String key(String[] fields) {
        return fields[0].trim().toUpperCase(Locale.ROOT);
    }

    // A sprint and a long-distance skill, or two exclusive running styles, cannot form one set.
    static int compatible(Set<String> hits) {
        int common=0, bestStyle=0, bestDistance=0;
        int[] styles=new int[4], distances=new int[4];
        for (String name:hits) {
            int style=SkillGroups.group(name);
            if (style>=0 && style<4) bestStyle=Math.max(bestStyle,++styles[style]);
            else if (style==4) common++;
            else for (int i=0;i<4;i++) if (name.startsWith(SkillGroups.key(SkillPlan.DIST[i]))) {
                bestDistance=Math.max(bestDistance,++distances[i]);
                break;
            }
        }
        return bestStyle+bestDistance==0 ? 0 : bestStyle+bestDistance+common;
    }

    private static String decide(Row row, Set<String> hits, int minimum) {
        if (row.self==3) {
            row.group=hits.size()>=minimum ? 0 : 1;
            return row.group==0 ? "本体三星蓝，达到目标" : "本体三星蓝，白因子未达目标";
        }
        row.group=2;
        if (row.pair) return "已手动确认目标红绿双三星";
        if (hits.contains(row.rare)) return "已手动确认稀缺目标技能白 · "+row.rare;
        int together=compatible(hits);
        if (together>=Math.max(minimum,3)) return "可搭配的目标技能白 "+together+" 项";
        if (row.protectedMark) {
            row.group=HOLD;
            return "保留原标记或核对状态";
        }
        row.group=3;
        return "本体蓝未满三星，未达到例外条件";
    }

    private static void classify(Row row, String[] f, Set<String> duplicates, Set<String> targets,
                                 int minimum, String warning) {
        if (duplicates.contains(key(f))) {
            row.reason = "编号重复，请核对同编号的所有行";
        } else if ((f.length != 6 && f.length != 7 && !(f.length == 8 &&
                (f[6].matches("大赛主力|大赛替补") || RARE.equals(f[6])) && valid(f[7]))) || !valid(f[0]) || !valid(f[1])) {
            row.reason = "请检查编号、名称和列数";
        } else if (f.length == 7 && f[6].matches("锁定|鎖定|已锁定|已鎖定|已标记|已標記|标记|標記")) {
            row.reason = f[6] + "保护，不参与筛选";
        } else if (f.length >= 7 && f[6].matches("大赛主力|大赛替补")) {
            row.raceIcon = "大赛主力".equals(f[6]) ? 3 : 4;
            row.reason = f[6] + (f.length == 8 ? " · " + f[7] : "") + " · 不按种马条件淘汰";
        } else if (f.length == 7 && !"已核对".equals(f[6]) && !"已核對".equals(f[6]) && !PAIR.equals(f[6])) {
            row.reason = "尚未确认资料完整";
        } else if (!warning.isEmpty()) {
            row.reason = "请先核对筛选条件";
        } else {
            BlueFactors self = BlueFactors.parse(f[2]);
            row.blues = BlueFactors.parse(f[3]);
            row.whites = number(f[4]);
            Set<String> actual = "无".equals(f[5]) || "無".equals(f[5]) ? new HashSet<>() : skills(f[5]);
            if (!BlueFactors.valid(self,row.blues)) {
                row.reason = "请核对蓝因子。家族须含本体和双亲，每匹 1–3 星且只有一种属性";
            } else if (actual == null || actual.size() != row.whites) {
                row.reason = "请核对全部白因子，去重后应与总数一致";
            } else if (f.length==8 && !actual.contains(SkillGroups.key(f[7]))) {
                row.reason = "请在结算白因子中核对稀缺技能名称";
            } else {
                if (f.length==8) row.rare=SkillGroups.key(f[7]);
                row.pair=f.length==7 && PAIR.equals(f[6]);
                row.self = self.total;
                row.family = row.blues.total;
                row.factor = "家族 " + row.blues.label() + (row.blues.values == null ? "（属性未录）" : " · 共 " + row.family + " 蓝")
                        + "　本体 " + self.label();
                row.inherited = new LinkedHashSet<>(actual);
                actual.retainAll(targets);
                for (String name : actual) {
                    int style = SkillGroups.group(name);
                    if (style < 0) continue;
                    if (style == 4 && row.skill >= 0) continue;
                    if (row.skill >= 0 && row.skill != 4 && row.skill != style) { row.skill = -2; break; }
                    row.skill = style;
                }
                row.hits = actual.size();
                row.reason = decide(row,actual,minimum)+"\n"+(row.skill >= 0 ? SkillGroups.NAMES[row.skill] : row.skill == -2 ? "多跑法" : "技能白")
                        + " · 命中 " + row.hits + " 项" + (row.hits == 0 ? "" : "　" + String.join("、", actual))
                        + "\n白因子 " + row.whites + " 项";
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

    static final String[] AUTO = {"技能种马", "蓝因子备用", "例外复核", "清理候选", "大赛马与保护项"};
    static final String[] TAGS = {"9 星", "6–8 星", "3–5 星"};

    /** Use the best single style. Never pool mutually exclusive styles for extra points. */
    static Report automatic(String raw, int style, String wanted, int attribute) {
        return automatic(raw,style,wanted,attribute,java.util.Collections.emptySet());
    }

    static Report automatic(String raw, int style, String wanted, int attribute, Set<Integer> protectedLines) {
        String custom = wanted == null ? "" : wanted.trim();
        boolean fixed = style >= 0 && style < 4;
        String defaults=SkillPlan.join(SkillPlan.join(SkillPlan.CORE),SkillPlan.COMMON,SkillGroups.EXAMPLES[4]);
        Report r = review(raw,custom.isEmpty() ? defaults : custom,1,0);
        java.util.Arrays.fill(r.counts,0);
        for (Row row : r.rows) {
            row.auto = true;
            row.protectedMark=protectedLines.contains(row.line);
            if (row.inherited != null && row.group != HOLD) {
                Set<String> best = new LinkedHashSet<>();
                int match = -1;
                for (int i=0; i<4; i++) {
                    if (fixed && i != style) continue;
                    Set<String> group = skills(custom.isEmpty() ? defaults : custom);
                    group.retainAll(row.inherited);
                    final int current = i;
                    group.removeIf(name -> {
                        int type = SkillGroups.group(name);
                        return type >= 0 && type < 4 && type != current;
                    });
                    if (group.size() > best.size() || group.size()==best.size() && group.contains(row.rare) && !best.contains(row.rare)) {
                        best = group;
                        match = i;
                    } else if (group.size() == best.size() && !best.isEmpty() && !group.equals(best)) match = -2;
                }
                row.skill = match;
                if (!fixed && match >= 0 && best.stream().noneMatch(s -> SkillGroups.group(s) >= 0 && SkillGroups.group(s) < 4))
                    row.skill = 4;
                row.hits = best.size();
                int stars = 0;
                if (row.blues.values != null) {
                    if (attribute >= 0 && attribute < 5) stars = row.blues.values[attribute];
                    else for (int value : row.blues.values) stars = Math.max(stars,value);
                }
                row.blue = stars;
                row.points = row.hits * 100 + stars * 10 + row.self;
                String decision=decide(row,best,1);
                row.tag = row.group>=3 || row.hits == 0 || stars < 3 ? -1 : stars == 9 ? 6 : stars >= 6 ? 7 : 8;
                String kind = row.skill == -2 ? "多跑法同分" : row.skill < 0 ? "未命中" : SkillGroups.NAMES[row.skill];
                row.reason = decision+"\n"+kind + " · 目标技能白 " + row.hits + " 项" + (best.isEmpty() ? "" : "　" + String.join("、",best))
                        + "\n技能白 " + row.hits*100 + " ＋ 蓝星 " + stars*10 + " ＋ 本体 " + row.self + " ＝ " + row.points + " 分"
                        + (row.blues.values == null ? "\n只有合计星数，未计同属性分。" : "");
            }
            r.counts[row.group]++;
        }
        r.rows.sort((a,b) -> {
            int x = autoOrder(a.group), y = autoOrder(b.group);
            if (x != y) return Integer.compare(x,y);
            return a.points == b.points ? Integer.compare(a.line,b.line) : Integer.compare(b.points,a.points);
        });
        int rank=0;
        Row last=null;
        for (Row row : r.rows) {
            row.tied=false;
            if (row.group==HOLD) {row.rank=0;continue;}
            row.rank=++rank;
            if (last != null && last.group==row.group && last.points == row.points) {
                row.rank=last.rank;
                row.tied=last.tied=true;
            }
            last=row;
        }
        return r;
    }

    private static int autoOrder(int group) {
        return group == 1 ? 2 : group == 2 ? 1 : group;
    }

    private StableFilter() {}
}
