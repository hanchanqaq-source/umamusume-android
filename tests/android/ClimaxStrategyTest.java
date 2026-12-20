package io.github.umafarm.local;

import static io.github.umafarm.local.ClimaxStrategy.*;
import static io.github.umafarm.local.ClimaxStrategy.Kind.*;
import static io.github.umafarm.local.ClimaxStrategy.Goal.*;

/** Hand-authored comparisons only. All inputs are synthetic. */
public final class ClimaxStrategyTest {
    private static final int[] ZERO = new int[5], NONE = new int[2];
    private static final String RUNNER = RunnerNames.presets()[0];
    private static final Option CUP = new Option(G1, "目标杯", new int[]{4,4,4,4,4}, -15,18,0,NONE);
    private static final Option OTHER = new Option(OTHER_RACE, "选修赛", new int[]{2,0,2,2,2}, -12,14,0,NONE);
    private static final Option SPEED = new Option(TRAIN, "速度", new int[]{22,0,4,0,0}, -18,3,2,new int[]{7,7});
    private static final Option WISDOM = new Option(TRAIN, "智力", new int[]{4,0,0,0,20}, 5,10,0,new int[]{7,7});
    private static final Option RECOVER = new Option(REST, "休息", ZERO,40,0,0,NONE);
    private static final Option[] TURN = {CUP,OTHER,SPEED,WISDOM,RECOVER};
    private static int checks;

    private static Config config(Goal goal) {
        return new Config(goal, new int[]{600,600,650,400,650}, "目标杯");
    }

    private static State state(int energy, int streak) {
        return new State(RUNNER, energy, streak, 160, new int[]{575,610,520,350,500}, new int[]{76,85});
    }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("Climax comparison " + checks);
        checks++;
    }

    private static void best(Report report, Option expected, int score) {
        check(report.best != null && report.best.name.equals(expected.name));
        check(report.best.score == score && !report.reason.isEmpty());
    }

    private static void hold(Report report) {
        check(report.best == null && !report.reason.isEmpty());
    }

    public static void main(String[] args) {
        State healthy = state(72,0);
        Config white = config(RACE_WHITE);
        int i = 0;
        for (Goal goal : Goal.values()) {
            Report r = rank(config(goal),healthy,5,TURN);
            best(r, new Option[]{CUP,SPEED,WISDOM}[i], new int[]{137,119,105}[i]);
            check(r.ranked.size() == TURN.length);
            System.out.print(goal);
            for (Candidate candidate : r.ranked)
                System.out.print("  " + candidate.name + "=" + candidate.score);
            System.out.println();
            i++;
        }
        best(rank(white, state(72,1),5,TURN), CUP,117);
        Report streak = rank(white,state(72,2),5,TURN);
        best(streak,WISDOM,47);
        check(streak.ranked.get(3).score == null && streak.ranked.get(4).score == null);
        best(rank(white,state(25,0),5,TURN),RECOVER,80);
        hold(rank(white,state(20,0),2,CUP,OTHER));
        hold(rank(white,state(36,2),1,CUP));
        hold(rank(white,state(5,0),1,SPEED));
        Config custom = config(RACE_WHITE);
        custom.targetRace = 0;
        best(rank(custom,healthy,5,TURN),WISDOM,47);
        custom.optionalRace = 80;
        best(rank(custom,healthy,5,TURN),OTHER,94);
        custom.maxFailure = 1;
        hold(rank(custom,healthy,1,SPEED));
        custom.maxFailure = 2;
        best(rank(custom,healthy,1,SPEED),SPEED,35);
        custom.statWeights[0] = -1;
        hold(rank(custom,healthy,1,SPEED));
        Config blue = config(STAT_BLUE);
        blue.targets[0] = 575;
        best(rank(blue,healthy,2,SPEED,WISDOM),WISDOM,39);
        State full = new State(RUNNER,95,0,250,new int[]{600,600,650,400,650},new int[]{80,100});
        best(rank(white,full,1,RECOVER),RECOVER,5);
        best(rank(white,full,1,WISDOM),WISDOM,5);
        hold(rank(white,full,2,RECOVER,WISDOM));

        Option recover = new Option(EVENT,"补给",ZERO,15,0,0,NONE);
        Option learn = new Option(EVENT,"学习",ZERO,0,22,0,new int[]{5,0});
        Option risky = new Option(EVENT,"冒险",ZERO,0,90,40,NONE);
        best(rank(white,healthy,2,recover,learn),learn,26);
        best(rank(white,state(20,0),3,risky,learn,recover),recover,30);
        best(rank(white,healthy,2,learn,recover),learn,26);
        hold(rank(white,healthy,2,learn,CUP));
        hold(rank(white,healthy,1,learn));
        hold(rank(white,healthy,3,learn,recover));
        hold(rank(white,healthy,2,learn,null));
        hold(rank(white,healthy,2,learn,learn));
        hold(rank(white,healthy,2,learn,new Option(EVENT,"未知",null,0,0,0,NONE)));
        hold(rank(white,healthy,2,CUP,new Option(TRAIN,"缺羁绊",ZERO,0,0,0,null)));
        hold(rank(white,healthy,2,CUP,new Option(TRAIN,"未知失败率",ZERO,0,0,-1,NONE)));
        hold(rank(white,healthy,1,new Option(OTHER_RACE,"目标杯",ZERO,0,0,0,NONE)));
        hold(rank(white,healthy,1,new Option(G1,"？",ZERO,0,0,0,NONE)));
        hold(rank(white,healthy,1,new Option(TRAIN,"缺项",new int[4],0,0,0,NONE)));
        hold(rank(white,healthy,1,new Option(TRAIN,"缺卡",ZERO,0,0,0,new int[1])));
        hold(rank(white,null,1,CUP));
        hold(rank(null,healthy,1,CUP));
        hold(rank(config(null),healthy,1,CUP));
        hold(rank(new Config(RACE_WHITE,null),healthy,1,CUP));
        hold(rank(new Config(RACE_WHITE,white.targets,"甲","甲"),healthy,1,CUP));
        hold(rank(white,new State(RunnerNames.presets()[1],80,0,10,ZERO,NONE),1,CUP));
        hold(rank(white,new State("小栗帽",80,0,10,ZERO,NONE),1,CUP));
        hold(rank(white,new State(RUNNER,80,0,10,ZERO,null),1,CUP));
        hold(rank(white,new State(RUNNER,80,0,10,null,NONE),1,CUP));
        hold(rank(white,state(-1,0),1,CUP));
        hold(rank(white,state(80,-1),1,CUP));
        hold(rank(white,healthy,0));
        hold(rank(white,healthy,1,(Option[])null));
        Config ss = Config.allSS(RACE_WHITE, "目标杯");
        check(recoveryOrGuts(ss,ZERO,30,108,true).best.name.equals("体力 +15"));
        check(recoveryOrGuts(ss,ZERO,30,108,false).best.name.equals("毅力 +15"));
        check(recoveryOrGuts(ss,ZERO,108,108,true).ranked.get(1).score == 0);
        check(recoveryOrGuts(ss,ZERO,102,108,true).ranked.get(1).score == 6);
        hold(recoveryOrGuts(ss,ZERO,109,108,true));
        check(ss.energyWeight == 1);
        for (int target : ss.targets) check(target == 1100);
        Option power = new Option(TRAIN,"力量",new int[]{0,0,10,0,0},0,0,0,NONE);
        Option sprint = new Option(TRAIN,"速度",new int[]{10,0,0,0,0},0,0,0,NONE);
        State lowPower = new State(RUNNER,70,0,200,new int[]{1000,1100,400,1100,1100},NONE);
        State lowSpeed = new State(RUNNER,70,0,200,new int[]{400,1100,1000,1100,1100},NONE);
        best(rank(ss, lowPower,2,sprint,power),power,50);
        best(rank(ss, lowSpeed,2,sprint,power),sprint,50);
        ss.catchUpWeight = 0;
        hold(rank(ss, lowPower,2,sprint,power));
        ss.catchUpWeight = -1;
        hold(rank(ss, lowSpeed,2,sprint,power));
        System.out.println("ClimaxStrategy OK: " + checks + " checks");
    }
}
