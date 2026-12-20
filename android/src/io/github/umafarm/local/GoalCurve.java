package io.github.umafarm.local;

import java.util.Locale;

/** Offline planning for a single snapshot. No screen reads, actions or probability estimates. */
final class GoalCurve {
    private GoalCurve() {}

    private static final String INVALID = "请核对五维（0 到 9999）与各项目标（1 到 9999）";

    private static int[] gaps(int[] stats, int[] targets) {
        if (stats == null || targets == null || stats.length != 5 || targets.length != 5) return null;
        int[] result = new int[5];
        for (int i = 0; i < result.length; i++) {
            if (stats[i] < 0 || stats[i] > 9999 || targets[i] < 1 || targets[i] > 9999) return null;
            result[i] = Math.max(0, targets[i] - stats[i]);
        }
        return result;
    }

    static String summary(int[] stats, int[] targets, int remaining) {
        int[] gap = gaps(stats, targets);
        if (gap == null) return INVALID;
        if (remaining < 0 || remaining > 100) return "请核对剩余回合（0 到 100）";
        StringBuilder rows = new StringBuilder();
        int met = 0;
        for (int i = 0; i < gap.length; i++) {
            if (gap[i] == 0) {
                met++;
                continue;
            }
            rows.append('\n').append(ScenarioGuide.STATS[i]).append("差 ").append(gap[i]);
            if (remaining == 0) continue;
            rows.append(" · 每回合");
            if (gap[i] % remaining == 0) rows.append(" +").append(gap[i] / remaining);
            else rows.append("约 +").append(String.format(Locale.ROOT, "%.2f", (double) gap[i] / remaining));
        }
        if (met < 5 && remaining > 0) rows.append("\n均值含训练、比赛和事件收益，仅供规划。");
        return "达标 " + met + " / 5 · 剩 " + remaining + " 回合" + rows;
    }

    /** Original Oguri Cap. Each pair follows the in-game order. Only the listed stat changes count. */
    static String eventReview(int[] stats, int[] targets) {
        int[] gap = gaps(stats, targets);
        if (gap == null) return INVALID;
        StringBuilder out = new StringBuilder("小栗帽［星光躍動］ · 仅比较五维\n优先补缺口大的属性，超出目标的部分不计。");
        compare(out, gap, "迷路的賽馬娘", new int[]{0,0,0,10,0}, new int[]{10,0,0,0,0});
        compare(out, gap, "在田裡鍛鍊", new int[]{0,0,0,10,0}, new int[]{0,0,10,0,0});
        compare(out, gap, "被託付的意志", new int[]{0,10,10,0,0}, new int[]{0,0,0,0,20});
        compare(out, gap, "頂尖的競爭對手", new int[]{5,5,0,0,0}, new int[]{0,0,5,0,5});
        return out.toString();
    }

    private static void compare(StringBuilder out, int[] gap, String title, int[] first, int[] second) {
        int a = benefit(gap, first), b = benefit(gap, second);
        out.append("\n\n").append(title).append(" · ")
                .append(a == b ? "持平，手动取舍" : a > b ? "建议①" : "建议②")
                .append("\n①").append(effect(first)).append("　②").append(effect(second));
    }

    private static int benefit(int[] gap, int[] gain) {
        int score = 0;
        for (int i = 0; i < gap.length; i++) score += gap[i] * Math.min(gap[i], gain[i]);
        return score;
    }

    private static String effect(int[] gain) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < gain.length; i++) {
            if (gain[i] == 0) continue;
            if (out.length() > 0) out.append("、");
            out.append(ScenarioGuide.STATS[i]).append(" +").append(gain[i]);
        }
        return out.toString();
    }
}
