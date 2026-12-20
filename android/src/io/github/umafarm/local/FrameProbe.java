package io.github.umafarm.local;

import java.util.Arrays;

/** Read-only timing summary. Carries no pixels, OCR text, gestures or plan state. */
final class FrameProbe {
    static final int LIMIT = 8;
    private final long[] acquire = new long[LIMIT], read = new long[LIMIT];
    private long stamp = -1;
    private int frames, accepted, labels, pairs;
    private String previous="", last="", issue="";

    String add(long timestamp, long captureMs, long readMs, boolean valid,
               String page, String diagnostic) {
        if (frames == LIMIT || timestamp <= stamp || captureMs < 0 || readMs < 0)
            return "测速停止 · 重复帧或采样时间异常";
        stamp = timestamp;
        acquire[frames] = captureMs;
        read[frames++] = readMs;
        String now = "";
        if (valid) {
            accepted++;
            if (page != null && !page.isEmpty() && !"UNKNOWN".equals(page)) {
                now = page;
                labels++;
                if (previous.equals(now)) pairs++;
                last = now;
            }
        } else issue = diagnostic;
        previous = now;
        if (frames < LIMIT) return null;
        return "只读 8 帧 · 边界通过 " + accepted + " · 识别 " + labels + " · 相邻同页 " + pairs
                + (last.isEmpty() ? "" : " · " + last)
                + "\n取帧中位 " + median(acquire) + " ms · 处理 " + median(read) + " ms"
                + (accepted == LIMIT || issue == null ? "" : "\n最近异常 · " + issue);
    }

    private static long median(long[] values) {
        Arrays.sort(values);
        return values[3] + (values[4] - values[3]) / 2;
    }
}
