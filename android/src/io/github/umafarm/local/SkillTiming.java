package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Offline review of verified incremental prices. A plan never executes a purchase. */
public final class SkillTiming {
    public enum Stage { EARLY, BEFORE_RACE, FINAL }
    public enum Style { ANY, FRONT, PACE, LATE, END }
    public enum Distance { ANY, SHORT, MILE, MIDDLE, LONG }
    public enum Surface { ANY, TURF, DIRT }
    public enum Effect { NONE, RECOVERY, SPEED, ACCELERATION, OTHER }
    public enum Status { HOLD, SAVE, PLAN }

    public static final class State {
        final Stage stage;
        final Style style;
        final Distance distance;
        final Surface surface;
        final Effect need;
        final int stamina, staminaGoal, points, reserve;
        final String[] learned;

        public State(Stage stage, Style style, Distance distance, Surface surface, Effect need,
                     int stamina, int staminaGoal, int points, int reserve, String... learned) {
            this.stage = stage;
            this.style = style;
            this.distance = distance;
            this.surface = surface;
            this.need = need;
            this.stamina = stamina;
            this.staminaGoal = staminaGoal;
            this.points = points;
            this.reserve = reserve;
            this.learned = learned == null ? null : learned.clone();
        }
    }

    public static final class Skill {
        final String name, requires;
        final int price, fit;
        final Effect effect;
        final Style style;
        final Distance distance;
        final Surface surface;
        final boolean effective, wantedWhite;

        /** requires="" means verified standalone. fit is the user's priority from 1 to 5. */
        public Skill(String name, int price, String requires, Effect effect, Style style,
                     Distance distance, Surface surface, boolean effective, int fit, boolean wantedWhite) {
            this.name = name;
            this.price = price;
            this.requires = requires;
            this.effect = effect;
            this.style = style;
            this.distance = distance;
            this.surface = surface;
            this.effective = effective;
            this.fit = fit;
            this.wantedWhite = wantedWhite;
        }

        private boolean matches(State s) {
            return effective && (style == Style.ANY || style == s.style) &&
                    (distance == Distance.ANY || distance == s.distance) &&
                    (surface == Surface.ANY || surface == s.surface);
        }
    }

    public static final class Pick {
        public final List<String> steps;
        public final int cost;
        public final String reason;
        private final int priority;

        private Pick(Skill end, List<String> order, int cost, boolean last) {
            this.steps = Collections.unmodifiableList(order);
            this.cost = cost;
            this.priority = end.fit + (last && end.wantedWhite ? 3 : 0);
            this.reason = end.name + " · 含未学前置共 " + cost + " 点，适配 " + end.fit +
                    (last && end.wantedWhite ? "，目标白因子 +3" : "");
        }

        private boolean betterThan(Pick other, boolean last) {
            if (other == null) return true;
            if (last && priority * other.cost != other.priority * cost)
                return priority * other.cost > other.priority * cost;
            if (cost != other.cost) return cost < other.cost;
            if (priority != other.priority) return priority > other.priority;
            return steps.get(steps.size()-1).compareTo(other.steps.get(other.steps.size()-1)) < 0;
        }
    }

    public static final class Report {
        public final Status status;
        public final List<Pick> picks;
        public final int spent;
        public final String reason;

        private Report(Status status, List<Pick> picks, int spent, String reason) {
            this.status = status;
            this.picks = Collections.unmodifiableList(picks);
            this.spent = spent;
            this.reason = reason;
        }
    }

    private SkillTiming() {}

    private static Report stop(Status status, String reason) {
        return new Report(status, Collections.emptyList(), 0, reason);
    }

    private static boolean named(String name) {
        return name != null && !name.trim().isEmpty() && name.equals(name.trim()) &&
                !name.contains("？") && !name.contains("?") && !name.contains("　");
    }

    private static boolean valid(State s) {
        return s != null && s.stage != null && s.need != null && s.learned != null &&
                s.style != null && s.style != Style.ANY && s.distance != null && s.distance != Distance.ANY &&
                s.surface != null && s.surface != Surface.ANY &&
                s.points >= 0 && s.points <= 99999 && s.reserve >= 0 && s.reserve <= s.points &&
                s.stamina >= 0 && s.stamina <= 9999 && s.staminaGoal > 0 && s.staminaGoal <= 9999;
    }

    /**
     * Optional early exception for the verified wisdom card. A qualifying entry is
     * a new speed skill, never another level of a skill already counted by the card.
     * Use only the reviewed, discounted candidates with at least one training left.
     */
    public static Report trainingBonus(State s, boolean verified, int alreadyCounted,
                                       int costLimit, int expectedCount, Skill... skills) {
        Report baseline = plan(s, verified, expectedCount, skills);
        if (baseline.status == Status.HOLD || s.stage != Stage.EARLY) return baseline;
        if (alreadyCounted < 0 || alreadyCounted > 9999 || costLimit < 0 || costLimit > 99999)
            return stop(Status.HOLD,"需核对速度技能数量和愿意提前花费的点数");
        if (alreadyCounted >= 5) return stop(Status.SAVE,"已达五项训练加成上限，等待折扣");
        int budget = Math.min(costLimit, s.points - s.reserve);
        Pick best = null;
        for (Skill k : skills) {
            if (k.effect != Effect.SPEED || !k.matches(s) || k.fit < 4 ||
                    !k.requires.isEmpty() || k.price > budget) continue;
            Pick pick = new Pick(k, Collections.singletonList(k.name), k.price, false);
            if (pick.betterThan(best, false)) best = pick;
        }
        if (best == null) return baseline;
        return new Report(Status.PLAN, Collections.singletonList(best), best.cost,
                "智力卡燦爛 · 预计卡片训练效果由 " + (alreadyCounted*4) + "% 到 " +
                        ((alreadyCounted+1)*4) + "%，核对后再评估下一项");
    }

    public static Report plan(State s, boolean verified, int expectedCount, Skill... skills) {
        if (!verified || !valid(s) || skills == null || expectedCount != skills.length || expectedCount < 1)
            return stop(Status.HOLD, "需核对赛道、脚质、耐力、预算和完整技能清单");
        Set<String> owned = new HashSet<>();
        for (String name : s.learned)
            if (!named(name) || !owned.add(name)) return stop(Status.HOLD, "已学技能信息不完整");
        Map<String,Skill> available = new LinkedHashMap<>();
        for (Skill k : skills) {
            if (k == null || !named(k.name) || k.price <= 0 || k.price > 99999 ||
                    k.fit < 1 || k.fit > 5 || k.effect == null || k.effect == Effect.NONE ||
                    k.style == null || k.distance == null || k.surface == null || k.requires == null ||
                    (!k.requires.isEmpty() && !named(k.requires)) || owned.contains(k.name) ||
                    available.put(k.name, k) != null) return stop(Status.HOLD, "费用、条件或技能名称有误");
        }
        for (Skill k : skills) {
            Set<String> path = new HashSet<>();
            for (String id = k.name; !id.isEmpty() && !owned.contains(id); id = available.get(id).requires)
                if (!path.add(id) || !available.containsKey(id))
                    return stop(Status.HOLD, "前置技能缺失或循环，请核对 " + k.name);
        }

        if (s.stage == Stage.EARLY) {
            if (s.need != Effect.NONE || s.stamina < s.staminaGoal)
                return stop(Status.HOLD, "已标记风险，请临赛时核对实际需求");
            return stop(Status.SAVE, "当前属性够用，保留技能点等待提示折扣");
        }
        boolean last = s.stage == Stage.FINAL;
        boolean shortfall = s.distance == Distance.LONG && s.stamina < s.staminaGoal;
        Effect need = shortfall ? Effect.RECOVERY : s.need;
        if (!last && need == Effect.NONE) return stop(Status.SAVE, "临赛未确认风险，继续留点");

        int budget = s.points - s.reserve;
        List<Pick> picks = new ArrayList<>();
        while (budget > 0) {
            Pick best = null;
            for (Skill k : skills) {
                if (owned.contains(k.name) || (!last && k.effect != need)) continue;
                List<String> steps = new ArrayList<>();
                int cost = 0;
                for (Skill part = k; part != null && !owned.contains(part.name); part = available.get(part.requires)) {
                    if (!part.matches(s) || part.price > budget-cost) {
                        steps.clear();
                        break;
                    }
                    cost += part.price;
                    steps.add(part.name);
                }
                if (steps.isEmpty()) continue;
                Collections.reverse(steps);
                Pick candidate = new Pick(k, steps, cost, last);
                if (candidate.betterThan(best, last)) best = candidate;
            }
            if (best == null) break;
            picks.add(best);
            owned.addAll(best.steps);
            budget -= best.cost;
            if (!last) break;
        }
        if (picks.isEmpty()) return stop(last ? Status.SAVE : Status.HOLD,
                "无适配且预算足够的技能组合，保留点数");
        String reason = last ? "按目标适配和白因子优先级比较每点收益" :
                shortfall ? "长距离耐力不足，仅补最低费用的有效回复" : "只补指定风险，优先总费用最低的一项";
        return new Report(Status.PLAN, picks, s.points-s.reserve-budget, reason);
    }
}
