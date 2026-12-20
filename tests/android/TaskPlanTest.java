package io.github.umafarm.local;

import static io.github.umafarm.local.TaskPlan.Stage.CAREER;
import static io.github.umafarm.local.TaskPlan.Stage.DAILY;
import static io.github.umafarm.local.TaskPlan.Stage.DONE;

/** Run with a plain JDK. All receipts below are synthetic. */
public final class TaskPlanTest {
    public static void main(String[] args) {
        // The non-boolean switches and non-integer counts in contract_cases.json
        // are rejected at compile time by the Java signature.
        order(true, false, 5, DAILY);
        order(false, true, 1, CAREER);
        order(false, true, 5, CAREER, CAREER, CAREER, CAREER, CAREER);
        order(true, true, 1, DAILY, CAREER);
        order(true, true, 5, DAILY, CAREER, CAREER, CAREER, CAREER, CAREER);
        order(true, true, 2, DAILY, CAREER, CAREER);
        reject(() -> TaskPlan.create(false, false, 1));
        reject(() -> TaskPlan.create(true, true, 0));
        reject(() -> TaskPlan.create(false, true, -1));
        reject(() -> TaskPlan.create(true, false, 0));
        reject(() -> TaskPlan.preview(false, false, 1));

        pauseAndResume();
        receiptReplay();
        largePlan();
        corruptSnapshot();
        System.out.println("TaskPlanTest passed");
    }

    private static void order(boolean daily, boolean career, int runs, TaskPlan.Stage... expected) {
        TaskPlan plan = TaskPlan.create(daily, career, runs);
        String id = plan.id();
        check(TaskPlan.preview(daily, career, runs).equals(plan.preview()), "preview changed");
        check(plan.totalRuns() == (career ? runs : 0), "wrong career total");
        int completed = 0;
        for (TaskPlan.Stage stage : expected) {
            check(plan.current() == stage && !plan.done(), "unexpected stage");
            if (stage == DAILY) {
                check(plan.nextRun() == 0 && !plan.dailyDone(), "daily state");
                check(!plan.completeDaily("old"), "stale daily");
                check(!plan.settle(id, 1, true, "r1"), "skipped daily");
                check(plan.completeDaily(id), "daily completion");
            } else {
                check(plan.nextRun() == completed + 1, "unexpected career number");
                check(plan.settle(id, plan.nextRun(), true, "r" + plan.nextRun()), "settlement");
                completed++;
            }
            plan = TaskPlan.restore(plan.snapshot());
            check(id.equals(plan.id()), "changed plan ID");
            check(plan.completedRuns() == completed, "wrong count");
            check(plan.dailyDone() == daily && !plan.completeDaily(id), "repeated daily");
        }
        check(plan.done() && plan.current() == DONE && plan.nextRun() == 0, "not finished");
        check(!plan.pause() && !plan.resume(), "reopened finished plan");
        check(!plan.settle(id, 0, true, "extra"), "accepted sentinel run");
        check(!plan.settle(id, completed + 1, true, "extra"), "accepted extra settlement");
    }

    private static void pauseAndResume() {
        TaskPlan plan = TaskPlan.create(true, true, 1);
        String id = plan.id();
        check(!plan.resume() && plan.pause() && !plan.pause(), "daily pause");
        plan = TaskPlan.restore(plan.snapshot());
        check(plan.paused() && plan.current() == DAILY, "lost daily pause");
        check(!plan.completeDaily(id), "advanced while paused");
        check(plan.resume() && plan.completeDaily(id), "daily resume");
        check(plan.pause(), "career pause");
        plan = TaskPlan.restore(plan.snapshot());
        check(plan.paused() && plan.current() == CAREER && plan.nextRun() == 1, "lost career pause");
        check(!plan.settle(id, 1, true, "r"), "settled while paused");
        check(plan.resume() && plan.settle(id, 1, true, "r") && plan.done(), "career resume");
    }

    private static void receiptReplay() {
        TaskPlan plan = TaskPlan.create(false, true, 5);
        String id = plan.id();
        String previous = TaskPlan.create(false, true, 5).id();
        check(!id.equals(previous), "reused plan ID");
        check(!plan.settle(id, 1, true, null), "missing receipt");
        check(!plan.settle(id, 1, true, " \t　"), "blank receipt");
        check(!plan.settle(id, 0, true, "one"), "zero-based run");
        check(!plan.settle(id, 2, true, "two"), "skipped run");
        check(plan.settle(id, 1, true, "one"), "first settlement");
        check(!plan.settle(id, 2, true, " one "), "reused receipt");
        check(plan.settle(id, 2, true, "第二局|回执"), "second settlement");

        String snapshot = plan.snapshot();
        check(!snapshot.contains("第二局"), "raw receipt persisted");
        check(!plan.settle(id, 2, true, "unseen"), "duplicate run");
        check(!plan.settle(id, 3, false, "three"), "incomplete settlement");
        check(!plan.settle(previous, 3, true, "three"), "wrong plan");
        check(!plan.settle(previous, 4, true, "four"), "stale settlement");
        check(plan.completedRuns() == 2 && snapshot.equals(plan.snapshot()), "rejected receipt mutated state");

        plan = TaskPlan.restore(snapshot);
        check(!plan.settle(id, 2, true, "第二局|回执"), "replayed run after restart");
        check(!plan.settle(id, 3, true, "one"), "lost first receipt after restart");
        check(!plan.settle(id, 3, true, "第二局|回执"), "lost second receipt after restart");
        check(plan.settle(id, 3, true, "three"), "third settlement");
        check(plan.settle(id, 4, true, "four"), "fourth settlement");
        check(plan.settle(id, 5, true, "five"), "fifth settlement");
        check(!plan.settle(id, 6, true, "six"), "overflow");
        check(plan.completedRuns() == 5 && TaskPlan.restore(plan.snapshot()).done(), "lost completion");
    }

    private static void largePlan() {
        TaskPlan plan = TaskPlan.create(true, true, Integer.MAX_VALUE);
        check(plan.preview().equals("日常 1 次 → 练马 2147483647 局"), "large preview");
        check(plan.completeDaily(plan.id()), "large plan daily");
        check(plan.settle(plan.id(), 1, true, "first"), "large plan first settlement");
        check(plan.snapshot().length() < 512, "snapshot expanded pending runs");
        plan = TaskPlan.restore(plan.snapshot());
        check(plan.totalRuns() == Integer.MAX_VALUE && plan.nextRun() == 2, "large plan overflow");
    }

    private static void corruptSnapshot() {
        TaskPlan plan = TaskPlan.create(false, true, 5);
        check(plan.settle(plan.id(), 1, true, "first"), "snapshot setup");
        String saved = plan.snapshot();
        reject(() -> TaskPlan.restore(null));
        reject(() -> TaskPlan.restore(""));
        reject(() -> TaskPlan.restore("unknown"));
        reject(() -> TaskPlan.restore(saved.substring(0, saved.length() - 1)));
        reject(() -> TaskPlan.restore(saved.replace(plan.id(), "bad-id")));
        reject(() -> TaskPlan.restore(saved + "junk"));
    }

    private static void check(boolean condition, String failure) {
        if (!condition) throw new AssertionError(failure);
    }

    private static void reject(Runnable attempt) {
        try {
            attempt.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("invalid input accepted");
    }
}
