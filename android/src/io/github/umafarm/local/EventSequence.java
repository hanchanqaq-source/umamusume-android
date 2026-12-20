package io.github.umafarm.local;

import io.github.umafarm.local.EventPolicy.Decision;
import io.github.umafarm.local.EventPolicy.Entry;
import io.github.umafarm.local.EventPolicy.Frame;
import static io.github.umafarm.local.EventPolicy.hold;

/** Create a new instance with a unique positive ID for each read-only capture session. */
public final class EventSequence {
    private final long activeSession, maxAgeMs;
    private final Entry[] catalog;
    private long lastSequence = -1, lastCapture = -1, lastCheck = -1;
    private int lastWidth, lastHeight;
    private Frame previous;

    public EventSequence(long sessionId, long maxAgeMs, Entry[] catalog) {
        if (sessionId <= 0 || maxAgeMs <= 0) throw new IllegalArgumentException("会话号和有效期须为正数");
        this.activeSession = sessionId;
        this.maxAgeMs = maxAgeMs;
        this.catalog = catalog == null ? null : catalog.clone();
    }

    /**
     * Supply the session and sequence assigned at capture, both times on the same monotonic
     * millisecond clock, and the 9:16 game viewport size before scaling. Recheck foreground
     * at delivery. Report every interruption, including unreadable frames, to break the pair.
     */
    public synchronized Decision observe(long sessionId, long sequence, long capturedMs, long nowMs,
                                         int width, int height, boolean foreground, Frame frame) {
        Frame before = previous;
        previous = null;
        if (sessionId != activeSession) return hold("采集会话不一致");
        // A rejected callback still consumes its sequence number and cannot rewind time.
        long priorSequence = lastSequence, priorCheck = lastCheck;
        lastSequence = Math.max(sequence, lastSequence);
        lastCheck = Math.max(nowMs, lastCheck);
        if (sequence <= priorSequence) return hold("帧序号无效、重复或倒退");
        if (nowMs < 0 || nowMs < priorCheck) return hold("核验时间无效或倒退");
        if (capturedMs <= lastCapture || capturedMs > nowMs) return hold("采集时间无效或未递增");
        long priorCapture = lastCapture;
        lastCapture = capturedMs;
        if (nowMs - capturedMs > maxAgeMs) return hold("当前画面已过期");
        if (!foreground) return hold("核验时无法确认游戏在前台");
        if (frame == null || !frame.usable()) return hold("缺少可信的事件观测");
        if (before == frame) return hold("不能复用同一次观测");
        if (width < 720 || width * 16L != height * 9L || (long) width * height > Integer.MAX_VALUE)
            return hold("游戏画面尺寸无效");

        // A fresh frame after a gap, resize or expiry starts a new pair.
        boolean sameSize = width == lastWidth && height == lastHeight;
        previous = frame;
        lastWidth = width;
        lastHeight = height;
        if (before == null) return hold("需要连续两帧");
        if (sequence - priorSequence != 1) return hold("采集帧不连续");
        if (!sameSize) return hold("游戏画面尺寸变化");
        if (nowMs - priorCapture > maxAgeMs) return hold("前一帧已过期");
        return EventPolicy.evaluate(catalog, before, frame);
    }
}
