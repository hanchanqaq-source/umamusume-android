package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** One offline comparison for the original Oguri Cap. No screen reads, actions or win estimates. */
public final class ClimaxStrategy {
    public enum Goal { RACE_WHITE, STAT_BLUE, COMPETITION }
    public enum Kind { G1, OTHER_RACE, TRAIN, REST, EVENT }

    /** Mutable tuning for replay. Statistic order: speed, stamina, power, guts, wisdom. */
    public static final class Config {
        public final Goal goal;
        public final int[] targets;
        public final String[] wantedG1;
        public int[] statWeights;
        public int targetRace, optionalRace, skillWeight, skillTarget = 200;
        public int bondWeight = 1, bondTarget = 80, energyWeight = 1;
        public int catchUpWeight;
        public int streakPenalty = 20, failurePenalty = 3;
        public int minRaceEnergy = 35, maxStreak = 2, maxFailure = 5;

        /** Aim for all five SS milestones. The bonus follows the current relative shortfall. */
        public static Config allSS(Goal goal, String... wantedG1) {
            Config config = new Config(goal, new int[]{1100,1100,1100,1100,1100}, wantedG1);
            config.catchUpWeight = 4;
            return config;
        }

        public Config(Goal goal, int[] targets, String... wantedG1) {
            this.goal = goal;
            this.targets = targets == null ? null : targets.clone();
            this.wantedG1 = wantedG1 == null ? null : wantedG1.clone();
            if (goal == Goal.RACE_WHITE) {
                statWeights = new int[]{2,1,2,1,1};
                targetRace = 110;
                optionalRace = 24;
                skillWeight = 1;
            } else if (goal == Goal.STAT_BLUE) {
                statWeights = new int[]{6,1,1,1,1};
                targetRace = 15;
                optionalRace = 6;
                skillWeight = 1;
            } else {
                statWeights = new int[]{4,3,3,1,3};
                targetRace = 5;
                optionalRace = 0;
                skillWeight = 2;
            }
        }
    }

    public static final class State {
        final String runner;
        final int energy, streak, skill;
        final int[] stats, bonds;

        public State(String runner, int energy, int streak, int skill, int[] stats, int[] bonds) {
            this.runner = runner;
            this.energy = energy;
            this.streak = streak;
            this.skill = skill;
            this.stats = stats == null ? null : stats.clone();
            this.bonds = bonds == null ? null : bonds.clone();
        }
    }

    /** Signed changes supplied by the caller. Unknown options must remain missing. */
    public static final class Option {
        final Kind kind;
        final String name;
        final int[] stats, bonds;
        final int energy, skill, failure;

        public Option(Kind kind, String name, int[] stats, int energy, int skill,
                      int failurePercent, int[] bonds) {
            this.kind = kind;
            this.name = name;
            this.stats = stats == null ? null : stats.clone();
            this.energy = energy;
            this.skill = skill;
            this.failure = failurePercent;
            this.bonds = bonds == null ? null : bonds.clone();
        }
    }

    public static final class Candidate {
        public final String name, reason;
        public final Kind kind;
        public final Integer score; // null when excluded by a hard limit

        private Candidate(Option o, Integer score, String reason) {
            this.name = o.name;
            this.kind = o.kind;
            this.score = score;
            this.reason = reason;
        }
    }

    public static final class Report {
        public final List<Candidate> ranked;
        public final Candidate best; // null means hold, even when the ranked list is nonempty
        public final String reason;

        private Report(List<Candidate> list, Candidate best, String reason) {
            this.ranked = Collections.unmodifiableList(list);
            this.best = best;
            this.reason = reason;
        }
    }

    private ClimaxStrategy() {}

    /** Equal bond gain cancels. Recovery must not score beyond this run's energy cap. */
    public static Report recoveryOrGuts(Config c, int[] stats, int energy, int cap, boolean raceNext) {
        if (!configValid(c) || energy < 0 || energy > cap || cap < 100 || cap > 120)
            return hold("需核对体力上限与目标");
        int recovery = Math.min(15, cap - energy);
        // Preserve the caller's plan. A point of energy is worth more before a planned race.
        Config copy = new Config(c.goal,c.targets,c.wantedG1);
        copy.statWeights = c.statWeights.clone();
        copy.catchUpWeight = c.catchUpWeight;
        copy.energyWeight = raceNext && energy < c.minRaceEnergy ? 5 : 1;
        State state = new State(RunnerNames.presets()[0], Math.min(energy,100-recovery),
                0,0,stats,new int[]{0});
        return rank(copy,state,2,
                new Option(Kind.EVENT,"体力 +" + recovery,new int[5],recovery,0,0,new int[]{0}),
                new Option(Kind.EVENT,"毅力 +15",new int[]{0,0,0,15,0},0,0,0,new int[]{0}));
    }

    private static Report hold(String reason) {
        return new Report(Collections.emptyList(), null, reason);
    }

    private static boolean range(int[] values, int length, int min, int max) {
        if (values == null || values.length != length) return false;
        for (int n : values) if (n < min || n > max) return false;
        return true;
    }

    private static boolean named(String name) {
        return name != null && !name.trim().isEmpty() && name.trim().equals(name)
                && !name.contains("?") && !name.contains("？") && !name.contains("　");
    }

    private static boolean configValid(Config c) {
        return c != null && c.goal != null && c.wantedG1 != null &&
                c.catchUpWeight >= 0 && c.catchUpWeight <= 100 &&
                range(c.targets, 5, 1, 9999) && range(c.statWeights, 5, 0, 100) &&
                range(new int[]{c.targetRace,c.optionalRace,c.skillWeight,c.bondWeight,
                        c.energyWeight,c.streakPenalty,c.failurePenalty}, 7, 0, 1000) &&
                c.skillTarget >= 0 && c.skillTarget <= 99999 && c.bondTarget >= 0 && c.bondTarget <= 100 &&
                c.maxFailure >= 0 && c.maxFailure <= 100 && c.minRaceEnergy >= 0 && c.minRaceEnergy <= 100 &&
                c.maxStreak >= 0 && c.maxStreak <= 99;
    }

    private static boolean stateValid(State s) {
        return s != null && RunnerNames.presets()[0].equals(s.runner) &&
                s.energy >= 0 && s.energy <= 100 && s.streak >= 0 && s.streak <= 99 &&
                s.skill >= 0 && s.skill <= 99999 && range(s.stats, 5, 0, 9999) &&
                s.bonds != null && s.bonds.length > 0 && s.bonds.length <= 6 &&
                range(s.bonds, s.bonds.length, 0, 100);
    }

    private static boolean valid(Option o, State s) {
        if (o == null || o.kind == null || !named(o.name) ||
                !range(o.stats, 5, -999, 999) || !range(o.bonds, s.bonds.length, -100, 100) ||
                o.energy < -100 || o.energy > 100 || o.skill < -9999 || o.skill > 9999 ||
                s.skill + o.skill < 0 || o.failure < 0 || o.failure > 100 ||
                (o.kind != Kind.TRAIN && o.kind != Kind.EVENT && o.failure != 0)) return false;
        for (int i = 0; i < 5; i++) if (s.stats[i] + o.stats[i] < 0) return false;
        for (int i = 0; i < s.bonds.length; i++) if (s.bonds[i] + o.bonds[i] < 0) return false;
        return true;
    }

    /** expectedCount must come from the full visible choice set before dropping unreadable rows. */
    public static Report rank(Config c, State s, int expectedCount, Option... options) {
        if (!configValid(c)) return hold("目标、权重或限制不完整");
        if (!stateValid(s)) return hold("需确认原皮小栗帽、五维、体力、连赛、技能点和羁绊");
        if (options == null || expectedCount <= 0 || options.length != expectedCount)
            return hold("候选数量与核对清单不符");
        Set<String> wanted = new HashSet<>(), seen = new HashSet<>();
        for (String race : c.wantedG1)
            if (!named(race) || !wanted.add(race)) return hold("目标 G1 名称缺失或重复");
        List<Candidate> ranked = new ArrayList<>();
        int events = 0;
        for (Option o : options) {
            if (!valid(o, s) || !seen.add(o.name)) return hold("候选重复、缺项或数值异常");
            if (o.kind == Kind.EVENT) events++;
            boolean target = wanted.contains(o.name);
            if (target && o.kind != Kind.G1) return hold("目标名称与 G1 类型冲突");
            ranked.add(score(c, s, o, target));
        }
        if (events > 0 && (events != expectedCount || events < 2 || events > 3))
            return hold("请单独核对同一事件的全部二至三项");
        ranked.sort((a,b) -> a.score == null ? (b.score == null ? 0 : 1)
                : b.score == null ? -1 : b.score.compareTo(a.score));
        Candidate top = ranked.get(0);
        if (top.score == null) return new Report(ranked, null, "没有满足限制的候选");
        if (ranked.size() > 1 && top.score.equals(ranked.get(1).score))
            return new Report(ranked, null, "最高分并列，请手动核对");
        return new Report(ranked, top, top.reason);
    }

    private static int useful(int value, int target, int delta) {
        return Math.min(delta, Math.max(0, target - value));
    }

    private static Candidate score(Config c, State s, Option o, boolean target) {
        boolean race = o.kind == Kind.G1 || o.kind == Kind.OTHER_RACE;
        if (race && s.streak >= c.maxStreak)
            return new Candidate(o, null, "已连续参赛 " + s.streak + " 场，达到限制");
        if (race && s.energy < c.minRaceEnergy)
            return new Candidate(o, null, "赛前体力低于 " + c.minRaceEnergy);
        if (s.energy + o.energy < 0) return new Candidate(o, null, "预计体力不足");
        if (o.failure > c.maxFailure)
            return new Candidate(o, null, "失败率 " + o.failure + "% 超过 " + c.maxFailure + "%");

        int stats = 0, catchUp = 0, bonds = 0;
        for (int i = 0; i < 5; i++) {
            int deficit = Math.max(0, c.targets[i] - s.stats[i]);
            int extra = (deficit * c.catchUpWeight + c.targets[i] - 1) / c.targets[i];
            int gain = useful(s.stats[i], c.targets[i], o.stats[i]);
            stats += gain * c.statWeights[i];
            catchUp += gain * extra;
        }
        for (int i = 0; i < s.bonds.length; i++)
            bonds += useful(s.bonds[i], c.bondTarget, o.bonds[i]) * c.bondWeight;
        int skill = useful(s.skill, c.skillTarget, o.skill) * c.skillWeight;
        int energy = useful(s.energy, 100, o.energy) * c.energyWeight * (s.energy < 40 ? 2 : 1);
        int bonus = target ? c.targetRace : race ? c.optionalRace : 0;
        int streak = race ? s.streak * c.streakPenalty : 0;
        int risk = o.failure * c.failurePenalty;
        String reason = (target ? "指定 G1 " : race ? "选修赛 " : "") +
                (race ? "+" + bonus + "，连赛扣 " + streak + "，" : "") +
                "五维 " + stats + "，短板 " + catchUp + "，羁绊 " + bonds + "，技能点 " + skill + "，体力 " + energy +
                "，失败率 " + o.failure + "% 扣 " + risk;
        return new Candidate(o, stats + catchUp + bonds + skill + energy + bonus - streak - risk, reason);
    }
}
