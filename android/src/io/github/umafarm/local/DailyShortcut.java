package io.github.umafarm.local;

import java.util.HashMap;
import java.util.Map;

/**
 * 台服队伍竞技场的免费快捷操作建议。每次日常任务创建一个实例，跨采样保留。
 * 调用方核对两次独立截图的时效、前台连续性、画幅和按钮位置，再调用 decide(first, second)。
 * 仅 TURN_ON_SHORT_MODE 和 VIEW_RESULT 对应已核实的「縮短版」和「觀看結果」。
 * 建议发出即记为已用，执行前还需核实前台和目标仍有效。HOLD 和 MANUAL 都须停止点按。
 */
final class DailyShortcut {
    enum Action { TURN_ON_SHORT_MODE, VIEW_RESULT, MANUAL, HOLD }
    enum ShortMode { ON, OFF, MISSING }

    /**
     * stamp 取截图的单调时间戳。pageId 是本场稳定的页面标识，切换缩短版时保持不变。
     * stadiumVerified 仅在本帧明确属于队伍竞技场比赛页面且无未知弹窗时为真。
     * OFF 要求确认开关可免费开启，找不到开关传 MISSING，读数不可信传 null。
     * resultAvailable 要求确认「觀看結果」免费且可用。任何消耗、补充或确认弹窗
     * 都应置 resourcePrompt。无法排除阻断时，调用方应撤销本帧认证。
     */
    static final class Frame {
        private final long stamp;
        private final String pageId;
        private final boolean foreground, stadiumVerified, started, resultAvailable;
        private final ShortMode shortMode;
        private final boolean resourcePrompt, captcha;

        Frame(long stamp, String pageId, boolean foreground, boolean stadiumVerified,
              boolean started, ShortMode shortMode, boolean resultAvailable,
              boolean resourcePrompt, boolean captcha) {
            this.stamp = stamp;
            this.pageId = pageId;
            this.foreground = foreground;
            this.stadiumVerified = stadiumVerified;
            this.started = started;
            this.shortMode = shortMode;
            this.resultAvailable = resultAvailable;
            this.resourcePrompt = resourcePrompt;
            this.captcha = captcha;
        }

        int raceNumber() {
            return pageId!=null && pageId.length()>2 && pageId.charAt(1)=='|' ? pageId.charAt(0)-'0' : 0;
        }

        private boolean safe() {
            return foreground && stadiumVerified && !resourcePrompt && !captcha &&
                    pageId != null && !pageId.trim().isEmpty() && shortMode != null;
        }

        private boolean agrees(Frame other) {
            return safe() && other.safe() && pageId.equals(other.pageId) &&
                    started == other.started && shortMode == other.shortMode &&
                    resultAvailable == other.resultAvailable;
        }
    }

    private long lastStamp = -1;
    private final Map<String, Action> issued = new HashMap<>();

    synchronized Action decide(Frame first, Frame second) {
        long prior = lastStamp;
        if (first != null) lastStamp = Math.max(lastStamp, first.stamp);
        if (second != null) lastStamp = Math.max(lastStamp, second.stamp);
        if (first == null || second == null || first.stamp <= prior ||
                second.stamp <= first.stamp || !first.agrees(second)) return Action.HOLD;

        Action next;
        if (!second.started && second.shortMode == ShortMode.OFF) {
            next = Action.TURN_ON_SHORT_MODE;
        } else if ((second.started || second.shortMode == ShortMode.ON) && second.resultAvailable) {
            next = Action.VIEW_RESULT;
        } else {
            return Action.MANUAL;
        }
        Action previous = issued.get(second.pageId);
        if (previous == next || previous == Action.VIEW_RESULT) return Action.HOLD;
        issued.put(second.pageId, next);
        return next;
    }
}
