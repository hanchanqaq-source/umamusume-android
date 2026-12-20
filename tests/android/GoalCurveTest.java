package io.github.umafarm.local;

import java.util.Arrays;

/** Local, synthetic inputs only. */
public final class GoalCurveTest {
    private static final int[] SS = {1100, 1100, 1100, 1100, 1100};
    private static int checks;

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError("GoalCurve check " + checks);
        checks++;
    }

    private static void invalid(int[] stats, int[] targets) {
        check(GoalCurve.summary(stats, targets, 1).startsWith("请核对"));
        check(GoalCurve.eventReview(stats, targets).startsWith("请核对"));
    }

    public static void main(String[] args) {
        int[] current = {1200, 1099, 1094, 1100, 1090};
        int[] unchanged = current.clone();
        String plan = GoalCurve.summary(current, SS, 3);
        check(plan.contains("达标 2 / 5") && plan.contains("剩 3 回合"));
        check(!plan.contains("速度") && !plan.contains("毅力"));
        check(plan.contains("耐力差 1") && plan.contains("+0.33"));
        check(plan.contains("力量差 6") && plan.contains("+2"));
        check(plan.contains("智力差 10") && plan.contains("+3.33"));
        check(plan.contains("比赛") && plan.contains("事件"));
        String end = GoalCurve.summary(current, SS, 0);
        check(end.contains("剩 0 回合") && end.contains("智力差 10") && !end.contains("每回合"));
        check(GoalCurve.summary(SS, SS, 0).contains("达标 5 / 5"));
        check(!GoalCurve.summary(SS, SS, 5).contains("每回合"));
        check(GoalCurve.summary(current, SS, 100).contains("+0.01"));
        check(GoalCurve.summary(new int[5], new int[]{9999,1,1,1,1}, 1).contains("+9999"));
        check(GoalCurve.summary(current, SS, -1).startsWith("请核对"));
        check(GoalCurve.summary(current, SS, 101).startsWith("请核对"));
        invalid(null, SS);
        invalid(current, null);
        invalid(new int[4], SS);
        invalid(current, new int[]{1,1,1,1,1,1});
        invalid(new int[]{1,2,-1,4,5}, SS);
        invalid(new int[]{10000,2,3,4,5}, SS);
        invalid(current, new int[]{1,2,3,4,0});
        invalid(current, new int[]{1,10000,3,4,5});

        String a = GoalCurve.eventReview(new int[]{950,950,990,900,1099}, SS);
        check(a.contains("迷路的賽馬娘 · 建议①"));
        check(a.contains("在田裡鍛鍊 · 建议①"));
        check(a.contains("被託付的意志 · 建议①"));
        check(a.contains("頂尖的競爭對手 · 建议①"));
        check(a.contains("①毅力 +10") && a.contains("②速度 +10") && a.contains("②力量 +10"));
        check(a.contains("①耐力 +10、力量 +10") && a.contains("②智力 +20"));
        check(a.contains("①速度 +5、耐力 +5") && a.contains("②力量 +5、智力 +5"));
        String b = GoalCurve.eventReview(new int[]{999,1100,990,1000,900}, SS);
        check(b.contains("迷路的賽馬娘 · 建议②"));
        check(b.contains("在田裡鍛鍊 · 建议②"));
        check(b.contains("被託付的意志 · 建议②"));
        check(b.contains("頂尖的競爭對手 · 建议②"));
        // Capping effective gain reverses the uncapped choice (10*20 vs 17*10).
        check(GoalCurve.eventReview(new int[5], new int[]{1,17,1,1,10})
                .contains("被託付的意志 · 建议①"));
        check(!GoalCurve.eventReview(SS, SS).contains("建议"));
        check(!GoalCurve.eventReview(new int[5], SS).contains("建议"));
        GoalCurve.eventReview(current, SS);
        check(Arrays.equals(current, unchanged) && Arrays.equals(SS, new int[]{1100,1100,1100,1100,1100}));
        System.out.println("GoalCurve OK " + checks);
    }
}
