package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Comparisons of user-entered facts only. No hidden compatibility weights or game actions. */
final class ParentPair {
    static final String[] BLUE = {"不限", "速度", "耐力", "力量", "毅力", "智力"};
    static final String[] RED = {"不限", "草地", "沙地", "短距离", "一哩", "中距离", "长距离", "领头", "前列", "居中", "后追"};
    static final int LIMIT = 60;

    private static String clean(String text) {
        return text == null ? "" : text.replace('　', ' ').trim();
    }

    // Exact matching with limited script and punctuation folding. Don't guess at abbreviations.
    static String key(String text) {
        String s = Normalizer.normalize(clean(text), Normalizer.Form.NFKC)
                .replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
        String from = "馬麥黃飛櫻賽紀賞盃長離國東優數衝勝貴聖彎場線後領頭◯龍門寶塚";
        String to =   "马麦黄飞樱赛纪赏杯长离国东优数冲胜贵圣弯场线后领头○龙门宝冢";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            int p = from.indexOf(s.charAt(i));
            b.append(p < 0 ? s.charAt(i) : to.charAt(p));
        }
        return b.toString();
    }

    private static String required(String text, String field) {
        String value = clean(text);
        if (value.length() > 40 || value.matches("(?s).*[\\p{C}�].*")
                || key(value).matches("|.*\\?.*|未知|未核对|待核对|不明|未确认|无|無|-"))
            throw new IllegalArgumentException("请核对" + field + "，限 1 至 40 字");
        return value;
    }

    private static String character(String text) {
        String name = required(text, "角色名");
        if (name.matches(".*[\\[\\]［］()（）【】].*"))
            throw new IllegalArgumentException("请单填游戏角色名，版本写在备注里");
        return name;
    }

    // null is unverified, an empty set explicitly means no wins or no factors.
    private static Set<String> names(String text, String field) {
        String value = clean(text);
        if (value.isEmpty()) return null;
        if ("无".equals(value) || "無".equals(value)) return Collections.emptySet();
        if (value.length() > 800) throw new IllegalArgumentException(field + "过长，请核对");
        Set<String> result = new LinkedHashSet<>();
        for (String token : value.split("[，,、;；\\r\\n]+", -1))
            result.add(key(required(token, field)));
        return Collections.unmodifiableSet(result);
    }

    static final class Candidate {
        final String id, role, blue, red, whites, wins, first, second;
        final int stars;
        final boolean borrowed;
        final Set<String> races, white;
        final Set<String> skillKeys = new HashSet<>();
        final String roleKey, idKey, ancestry;

        Candidate(String id, String role, boolean borrowed, String blue, int stars, String red,
                  String whites, String wins, String first, String second) {
            this.id = required(id, "唯一备注");
            this.role = character(role);
            this.idKey = key(id);
            this.roleKey = key(role);
            if (Arrays.asList(BLUE).indexOf(blue) < 1 || stars < 1 || stars > 3)
                throw new IllegalArgumentException("请选择蓝因子和本体 1 至 3 星");
            if (!clean(red).isEmpty() && Arrays.asList(RED).indexOf(red) < 1)
                throw new IllegalArgumentException("请核对红因子");
            this.blue = blue;
            this.stars = stars;
            this.borrowed = borrowed;
            this.red = clean(red);
            this.whites = clean(whites);
            this.wins = clean(wins);
            this.first = clean(first);
            this.second = clean(second);
            white = names(whites, "白因子");
            if (white!=null) for (String item:white) skillKeys.add(SkillGroups.key(item));
            races = names(wins, "本体 GⅠ 胜场");
            ancestry = shared(names(first, "上代一胜场")) + "、" + shared(names(second, "上代二胜场"));
        }

        private String shared(Set<String> ancestor) {
            return ancestor == null || races == null ? "待核对" : common(races, ancestor).size() + " 场";
        }

        String label() {
            return role + "（" + id + "）" + (borrowed ? " · 借用" : "");
        }
    }

    private static Set<String> common(Set<String> a, Set<String> b) {
        Set<String> result = new LinkedHashSet<>(a);
        result.retainAll(b);
        return result;
    }

    static final class Pair {
        final Candidate left, right;
        final Set<String> shared;
        final int blueStars, hits, coverage, redHits;
        final String details;

        Pair(Candidate a, Candidate b, String blue, String red, Set<String> wanted,int style) {
            Set<String> union=new HashSet<>();
            left = a;
            right = b;
            shared = common(a.races, b.races);
            int stars = 0, matched = 0, reds = 0;
            StringBuilder out = new StringBuilder();
            for (Candidate c : new Candidate[]{a, b}) {
                if (blue.equals(BLUE[0]) || c.blue.equals(blue)) stars += c.stars;
                out.append("\n").append(c.id).append(" · ").append(c.blue).append(c.stars).append(" 星");
                if (!red.equals(RED[0])) {
                    if (red.equals(c.red)) {matched++;reds++;}
                    out.append(" · 红").append(c.red.isEmpty() ? "待核对" : red.equals(c.red) ? "命中" : "未中");
                }
                if (!wanted.isEmpty()) {
                    int found=0;
                    for (String item:c.skillKeys) if (wanted.contains(item)) {
                        union.add(item);
                        found++;
                    }
                    matched+=found;
                    out.append(" · 白").append(c.white == null ? "待核对" : found>0 ? "命中 "+found+" 项" : "未中");
                }
                out.append("\n与上代各同胜 ").append(c.ancestry);
            }
            blueStars = stars;
            hits = matched;
            coverage=SkillGroups.coverage(union,style);
            redHits=reds;
            details = out.toString();
        }
    }

    static final class Report {
        final List<Pair> pairs = new ArrayList<>();
        final List<String> skipped = new ArrayList<>();
        int same, borrowed;
    }

    static Report compare(List<Candidate> candidates, String runner, String blue, String red, String white) {
        return rank(candidates,runner,blue,red,white,false);
    }

    static Report rank(List<Candidate> candidates,String runner,String blue,String red,String white,boolean template) {
        return rank(candidates,runner,blue,red,white,template,4);
    }

    static Report rank(List<Candidate> candidates,String runner,String blue,String red,String white,boolean template,int style) {
        if (clean(runner).isEmpty()) throw new IllegalArgumentException("请先填本局培育角色，排除同角色亲本");
        String main = key(character(runner));
        if (candidates == null || candidates.size() > LIMIT) throw new IllegalArgumentException("请核对候选数量");
        if (!Arrays.asList(BLUE).contains(blue) || !Arrays.asList(RED).contains(red))
            throw new IllegalArgumentException("请核对目标因子");
        Set<String> wanted = names(white, "目标白因子");
        if (!template && wanted != null && wanted.size() != 1) throw new IllegalArgumentException("只填一个目标白因子，或留空");
        Set<String> target=new HashSet<>();
        if (wanted!=null) for (String item:wanted) target.add(SkillGroups.key(item));
        Set<String> ids = new HashSet<>();
        List<Candidate> eligible = new ArrayList<>();
        Report report = new Report();
        for (Candidate c : candidates) {
            if (c == null || !ids.add(c.idKey)) throw new IllegalArgumentException("请核对重复或缺失的候选备注");
            if (main.equals(c.roleKey)) report.skipped.add(c.id + " 与培育角色同名");
            else if (c.races == null) report.skipped.add(c.id + " 缺本体 GⅠ 胜场");
            else eligible.add(c);
        }
        for (int i = 0; i < eligible.size(); i++) {
            Candidate a = eligible.get(i);
            for (int j = i + 1; j < eligible.size(); j++) {
                Candidate b = eligible.get(j);
                if (a.roleKey.equals(b.roleKey)) report.same++;
                else if (a.borrowed && b.borrowed) report.borrowed++;
                else report.pairs.add(new Pair(a, b, blue, red, target,style));
            }
        }
        report.pairs.sort((a,b) -> {
            if (template) {
                int n=Integer.compare(b.coverage,a.coverage);
                if (n==0) n=Integer.compare(b.redHits,a.redHits);
                if (n==0) n=Integer.compare(b.blueStars,a.blueStars);
                return n==0 ? Integer.compare(b.shared.size(),a.shared.size()) : n;
            }
            int n=Integer.compare(b.shared.size(),a.shared.size());
            if (n==0) n=Integer.compare(b.hits,a.hits);
            return n==0 ? Integer.compare(b.blueStars,a.blueStars) : n;
        });
        return report;
    }

    private ParentPair() {}
}
