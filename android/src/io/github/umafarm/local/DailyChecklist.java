package io.github.umafarm.local;

/** Only the user can attest to a completed game action. Never infer it from a click or a read. */
final class DailyChecklist {
    static final int ARENA = 2;
    final int mask, goal, done, rounds;
    final long day;

    DailyChecklist(int selected, int goal, int done, int rounds, long recorded, long now) {
        mask = selected & 7;
        this.goal = goal >= 1 && goal <= 99 ? goal : 1;
        day = day(now);
        this.done = recorded == day ? done & 3 : 0;
        this.rounds = recorded == day ? Math.max(0,Math.min(99,rounds)) : 0;
    }

    static long day(long millis) {
        // Taipei 05:00 corresponds to the previous UTC day at 21:00.
        return Math.floorDiv(millis + 3 * 3600000L,86400000L);
    }

    boolean selected(int i) { return i >= 0 && i <= 2 && (mask & (1 << i)) != 0; }
    boolean complete(int i) { return i == ARENA ? rounds >= goal : (done & (1 << i)) != 0; }

    int next() {
        for (int i : new int[]{ARENA,0,1}) if (selected(i) && !complete(i)) return i;
        return -1;
    }

    String summary() {
        java.util.List<String> tasks = new java.util.ArrayList<>();
        if (selected(ARENA)) tasks.add("竞技场 " + rounds + "/" + goal);
        if (selected(0)) tasks.add(complete(0) ? "社团 ✓" : "社团");
        if (selected(1)) tasks.add(complete(1) ? "传奇 ✓" : "传奇");
        return tasks.isEmpty() ? "先勾选日常" : String.join(" · ",tasks);
    }
}
