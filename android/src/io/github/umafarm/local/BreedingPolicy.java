package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;

/** Manual factor review. No taps, resource changes, storage or automatic parent selection. */
public final class BreedingPolicy {
    private BreedingPolicy() {}
    private static final String ANY = "任意";

    public static final class Plan {
        public String blue = ANY, red = ANY, distance = "一哩", style = "前列";
        public int minSelf = 3, minFamily = 9, minRed = 1, minHits, minWhites;
        public String[] wanted = {};
        public boolean reroll;
        public int reserveTp, limit = 1;
    }

    /** family includes self plus both parents. Never infer missing stars from the plan.
     * whites may contain only the hits after checking the entire white list. Null means unknown.
     * Supply priceTp only for a visible TP-only offer. Otherwise leave it at -1. */
    public static final class Sample {
        public String blue, red;
        public int self = -1, family = -1, redStars = -1, whiteCount = -1;
        public String[] whites;
        public int priceTp = -1, currentTp = -1, used = -1;
    }

    public static final class Result {
        public final String mark, purpose, reason, rerollReason;
        public final boolean paused, suggestReroll;
        public final int hits;

        private Result(String mark, String purpose, String reason, int hits,
                       boolean suggestReroll, String rerollReason) {
            this.mark = mark;
            this.purpose = purpose;
            this.reason = reason;
            this.hits = hits;
            this.paused = "暂停".equals(mark);
            this.suggestReroll = suggestReroll;
            this.rerollReason = rerollReason;
        }

        public String summary() {
            return mark + (purpose.isEmpty() ? "" : " · " + purpose) + "\n" + reason + "\n" + rerollReason;
        }
    }

    private static Result hold(String message) {
        return new Result("暂停", "", message, 0, false, "请先核对，暂不标记或重抽。");
    }

    private static boolean within(int n, int low, int high) {
        return low <= n && n <= high;
    }

    private static String name(String raw) {
        if (raw == null || raw.length() > 100 || raw.matches("(?s).*[\\p{C}�].*")) return "";
        String key = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
        if (key.contains("?") || key.contains("...") ||
                key.matches("未知|未核实|未核實|未確認|未确认|未识别|未識別|不明|待核|待确认|待確認|-")) return "";
        return key;
    }

    private static String blue(String raw) {
        switch (name(raw)) {
            case "速": case "速度": return "速度";
            case "耐": case "耐力": case "持久力": return "耐力";
            case "力": case "力量": return "力量";
            case "毅": case "毅力": case "意志力": case "根性": return "毅力";
            case "智": case "智力": return "智力";
            default: return "";
        }
    }

    private static String red(String raw) {
        String value = name(raw).replace('長','长').replace('離','离')
                .replace('領','领').replace('頭','头').replace('後','后');
        switch (value) {
            case "英里": return "一哩";
            case "泥地": return "沙地";
            case "草地": case "沙地": case "短距离": case "一哩": case "中距离": case "长距离":
            case "领头": case "前列": case "居中": case "后追": return value;
            default: return "";
        }
    }

    /** Fold common spellings without fuzzy matching, preserving grade symbols such as ○ vs ◎. */
    private static Set<String> whites(String[] raw) {
        if (raw == null || raw.length > 999) return null;
        Set<String> result = new HashSet<>();
        for (String item : raw) {
            String key = name(item).replace('◯','○').replace('彎','弯').replace('對','对')
                    .replace('決','决').replace('覺','觉').replace('場','场').replace('賞','赏')
                    .replace('靈','灵').replace('馬','马').replace('紀','纪').replace('東','东')
                    .replace('長','长').replace('離','离').replace('線','线').replace('賽','赛');
            if (key.isEmpty() || ANY.equals(key) || !result.add(key)) return null;
        }
        return result;
    }

    /** Empty means the settings are internally consistent. */
    public static String validate(Plan p) {
        if (p == null) return "缺少筛选计划";
        if (!red(p.distance).matches("短距离|一哩|中距离|长距离") ||
                !red(p.style).matches("领头|前列|居中|后追")) return "请核对目标距离和跑法";
        if (!ANY.equals(p.blue) && blue(p.blue).isEmpty()) return "请核对目标蓝因子";
        if (!ANY.equals(p.red) && red(p.red).isEmpty()) return "请核对目标红因子";
        if (!within(p.minSelf,0,3) || !within(p.minRed,0,3) || !within(p.minFamily,0,9))
            return "本体蓝、红星门槛为 0 到 3，含双亲蓝星门槛为 0 到 9";
        Set<String> targets = whites(p.wanted);
        if (targets == null) return "请检查目标白因子是否缺字或重复";
        if (!within(p.minHits,0,targets.size())) return "最低命中数不能为负或超过目标白因子数量";
        if (!within(p.minWhites,0,999)) return "白因子总数门槛为 0 到 999";
        if (!within(p.limit,0,99) || !within(p.reserveTp,0,999))
            return "单局重抽上限为 0 到 99，预留 TP 为 0 到 999";
        return "";
    }

    public static Result review(Plan p, Sample s) {
        String issue = validate(p);
        if (!issue.isEmpty()) return hold(issue);
        if (s == null || blue(s.blue).isEmpty() || red(s.red).isEmpty() ||
                !within(s.self,1,3) || !within(s.redStars,1,3))
            return hold("请核对本体蓝、红因子名称和 1 到 3 星的读数");
        if (!within(s.family,s.self+2,s.self+6)) return hold("家族蓝星应为本体星数加两位亲本的星数");
        Set<String> actual = whites(s.whites);
        if (actual == null || !within(s.whiteCount,actual.size(),999))
            return hold("请核对本体白因子名称、重复项和总数");
        actual.retainAll(whites(p.wanted));
        int hits = actual.size();
        String purpose = name(p.distance) + " · " + name(p.style);
        boolean factorTarget = !ANY.equals(p.blue) || !ANY.equals(p.red) ||
                p.minSelf > 0 || p.minFamily > 0 || p.minRed > 0;
        if (!factorTarget && p.minHits == 0 && p.minWhites == 0)
            return new Result("不标记",purpose,"未设置筛选条件。",hits,false,"未设置目标，不建议重抽。");
        if (p.reroll && (!within(s.priceTp,1,999) || !within(s.currentTp,0,999) || !within(s.used,0,99)))
            return hold("请核对仅用 TP 的重抽价格、当前 TP 和本局已用次数");
        boolean blueOk = (ANY.equals(p.blue) || blue(p.blue).equals(blue(s.blue)))
                && s.self >= p.minSelf && s.family >= p.minFamily;
        boolean redOk = (ANY.equals(p.red) || red(p.red).equals(red(s.red))) && s.redStars >= p.minRed;
        boolean whiteOk = hits >= p.minHits && s.whiteCount >= p.minWhites;
        String mark;
        if (blueOk && redOk && whiteOk) mark = "用途优选";
        else if (factorTarget && blueOk && redOk) mark = "因子候选";
        else if (whiteOk && p.minHits > 0) mark = "技能组候选";
        else mark = "不标记";

        String reason = "蓝" + (blueOk ? "达标" : "未达标") + " · 本体" + blue(s.blue) + " " + s.self
                + " 星，家族 " + s.family + " 蓝\n红" + (redOk ? "达标" : "未达标")
                + " · " + red(s.red) + " " + s.redStars + " 星\n白" + (whiteOk ? "达标" : "未达标")
                + " · " + s.whiteCount + " 个" + (p.wanted.length == 0 ? "" : "，指定命中 " + hits + "/" + p.wanted.length);
        boolean suggest = false;
        String budget;
        if (!p.reroll) budget = "重抽开关已关闭。";
        else if (!"不标记".equals(mark)) budget = "建议保留当前因子，不重抽。";
        else if (s.used >= p.limit) budget = "达到本局重抽上限。";
        else if (s.currentTp - s.priceTp < p.reserveTp) budget = "可用 TP 不足或低于预留量，不重抽。";
        else {
            suggest = true;
            budget = "可考虑手动重抽 " + (s.used+1) + "/" + p.limit + "，预计消耗 " + s.priceTp
                    + " TP，剩余 " + (s.currentTp - s.priceTp) + " TP。";
        }
        return new Result(mark,purpose,reason,hits,suggest,budget);
    }
}
