package io.github.umafarm.local;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/** Offline queue owned by the UI thread. Persist snapshot() after each accepted change. */
public final class TaskPlan {
    public enum Stage { DAILY, CAREER, DONE }
    private enum Daily { NONE, PENDING, COMPLETE }

    private final String id;
    private final int totalRuns;
    // Only completed runs occupy space. Their insertion order is the run number.
    private final Set<String> receipts = new LinkedHashSet<>();
    private Daily daily;
    private boolean paused;

    private TaskPlan(String id, Daily daily, int totalRuns) {
        this.id = id;
        this.daily = daily;
        this.totalRuns = totalRuns;
    }

    private static void validate(boolean daily, boolean career, int runs) {
        if (!daily && !career) throw new IllegalArgumentException("请至少选择日常或练马中的一项");
        if (runs < 1) throw new IllegalArgumentException("局数必须为正整数");
    }

    public static TaskPlan create(boolean daily, boolean career, int runs) {
        validate(daily, career, runs);
        return new TaskPlan(UUID.randomUUID().toString(), daily ? Daily.PENDING : Daily.NONE,
                career ? runs : 0);
    }

    public static String preview(boolean daily, boolean career, int runs) {
        validate(daily, career, runs);
        if (!career) return "日常 1 次";
        return (daily ? "日常 1 次 → " : "") + "练马 " + runs + " 局";
    }

    public String preview() {
        return preview(daily != Daily.NONE, totalRuns > 0, Math.max(totalRuns, 1));
    }

    public String id() { return id; }
    public boolean dailyDone() { return daily == Daily.COMPLETE; }
    public int totalRuns() { return totalRuns; }
    public int completedRuns() { return receipts.size(); }
    public boolean paused() { return paused; }
    public boolean done() { return current() == Stage.DONE; }

    public Stage current() {
        if (daily == Daily.PENDING) return Stage.DAILY;
        return completedRuns() < totalRuns ? Stage.CAREER : Stage.DONE;
    }

    public int nextRun() {
        return current() == Stage.CAREER ? completedRuns() + 1 : 0;
    }

    public boolean pause() {
        if (paused || done()) return false;
        paused = true;
        return true;
    }

    public boolean resume() {
        if (!paused) return false;
        paused = false;
        return true;
    }

    public boolean completeDaily(String planId) {
        if (paused || !id.equals(planId) || current() != Stage.DAILY) return false;
        daily = Daily.COMPLETE;
        return true;
    }

    /** Capture planId and run when requesting confirmation. Supply an independent result ID. */
    public boolean settle(String planId, int run, boolean complete, String receiptId) {
        if (paused || !complete || !id.equals(planId) || run < 1 || run != nextRun()
                || receiptId == null) return false;
        int start = 0, end = receiptId.length();
        while (start < end && space(receiptId.charAt(start))) start++;
        while (end > start && space(receiptId.charAt(end - 1))) end--;
        return start < end && receipts.add(digest(receiptId.substring(start, end)));
    }

    private static boolean space(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }

    private static String digest(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** One versioned preference value. The final checksum detects truncated or damaged saves. */
    public String snapshot() {
        StringBuilder data = new StringBuilder("1|").append(id).append('|').append(daily)
                .append('|').append(totalRuns).append('|').append(paused);
        for (String receipt : receipts) data.append('|').append(receipt);
        String checksum = digest(data.toString());
        return data.append('|').append(checksum).toString();
    }

    public static TaskPlan restore(String snapshot) {
        if (snapshot == null) throw new IllegalArgumentException("缺少计划记录");
        String[] parts = snapshot.split("\\|", -1);
        if (parts.length < 6 || !"1".equals(parts[0])) {
            throw new IllegalArgumentException("无法识别计划记录版本");
        }
        String id = UUID.fromString(parts[1]).toString();
        Daily daily = Daily.valueOf(parts[2]);
        int total = Integer.parseInt(parts[3]);
        int completed = parts.length - 6;
        if (total < completed || (daily == Daily.NONE && total == 0)
                || (daily == Daily.PENDING && completed > 0)) {
            throw new IllegalArgumentException("计划进度不一致");
        }
        TaskPlan plan = new TaskPlan(id, daily, total);
        for (int i = 5; i < parts.length - 1; i++) {
            if (Base64.getDecoder().decode(parts[i]).length != 32 || !plan.receipts.add(parts[i])) {
                throw new IllegalArgumentException("结算记录无效或重复");
            }
        }
        if ("true".equals(parts[4])) plan.pause();
        // Comparing the canonical form also rejects unknown flags and paused completed plans.
        if (!snapshot.equals(plan.snapshot())) throw new IllegalArgumentException("计划记录校验失败");
        return plan;
    }
}
