package io.github.umafarm.local;

import java.util.Arrays;

/** Read-only recommendations from two consecutive observations. All text matches are exact. */
public final class EventPolicy {
    private EventPolicy() {}

    public static final class Entry {
        private final String title, target, effect, context;
        private final String[] sortedOptions;

        public Entry(String title, String[] options, String target, String effect) {
            this(title, options, target, effect, "");
        }

        /** An empty context means the rule applies to every context. */
        public Entry(String title, String[] options, String target, String effect, String context) {
            this.title = title;
            this.sortedOptions = sortedLabels(options);
            this.target = target;
            this.effect = effect == null ? "" : effect;
            this.context = context;
        }

        private boolean validContext() {
            return "".equals(context) || !blank(context);
        }

        boolean valid() {
            return !blank(title) && sortedOptions != null && validContext() && targetRow(sortedOptions) > 0;
        }

        private int targetRow(String[] labels) {
            int row = 0;
            for (int i = 0; i < labels.length; i++) {
                if (labels[i].equals(target)) {
                    if (row != 0) return -1;
                    row = i + 1;
                }
            }
            return row;
        }
    }

    public static final class Frame {
        private final boolean foreground;
        private final String title, context;
        private final String[] rows;
        private final int[] y;
        private final int viewportTop;

        public Frame(boolean foreground, String title, String[] rows, int[] y) {
            this(foreground, title, rows, y, "");
        }

        /** Pass false if the foreground app cannot be verified. Rows must be in screen order. */
        public Frame(boolean foreground, String title, String[] rows, int[] y, String context) {
            this(foreground, title, rows, y, context, 0);
        }

        // Row coordinates use the 720 x 1280 reference image. Keep the raw crop offset separate.
        Frame(boolean foreground, String title, String[] rows, int[] y, String context, int viewportTop) {
            this.foreground = foreground;
            this.title = title;
            this.rows = rows == null ? null : rows.clone();
            this.y = y == null ? null : y.clone();
            this.context = blank(context) ? "" : context;
            this.viewportTop = viewportTop;
        }

        String title() { return title; }
        String[] rows() { return rows == null ? new String[0] : rows.clone(); }
        boolean sameObservation(Frame other) {
            return other != null && this != other && usable() && other.usable() &&
                    viewportTop == other.viewportTop && title.equals(other.title) &&
                    context.equals(other.context) && Arrays.equals(rows, other.rows) && Arrays.equals(y, other.y);
        }
        boolean usable() {
            if (!foreground || viewportTop < 0 || blank(title) || rows == null || rows.length < 2 || rows.length > 3 ||
                    y == null || y.length != rows.length) return false;
            for (int i = 0; i < rows.length; i++) {
                if (blank(rows[i]) || y[i] < 0 || y[i] >= 1280 || (i > 0 && y[i] <= y[i - 1]))
                    return false;
            }
            return true;
        }
    }

    public static final class Decision {
        public final boolean matched;
        public final int row; // One-based, or zero on hold.
        public final String text, effect, reason;

        private Decision(int row, String text, String effect, String reason) {
            this.matched = row > 0;
            this.row = row;
            this.text = text;
            this.effect = effect;
            this.reason = reason;
        }
    }

    static final String MISSING = "未匹配标题、完整选项和上下文";

    static Decision hold(String reason) {
        return new Decision(0, "", "", reason);
    }

    private static boolean blank(String text) {
        if (text == null) return true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)) return false;
        }
        return true;
    }

    // Sorting copies preserves multiplicity while keeping the screen order for row lookup.
    private static String[] sortedLabels(String[] labels) {
        if (labels == null || labels.length == 0) return null;
        String[] sorted = labels.clone();
        for (String label : sorted) if (blank(label)) return null;
        Arrays.sort(sorted);
        return sorted;
    }

    public static Decision evaluate(Entry[] catalog, Frame before, Frame current) {
        if (before == null || current == null) return hold("需要连续两帧");
        if (!before.foreground || !current.foreground) return hold("两帧都需确认游戏在前台");
        if (current.viewportTop < 0 || before.viewportTop != current.viewportTop) return hold("画面裁剪区域变化");
        if (blank(current.title) || !current.title.equals(before.title)) return hold("标题缺失或变化");
        if (!current.context.equals(before.context)) return hold("事件上下文变化");
        if (!Arrays.equals(before.rows, current.rows)) return hold("选项文字或顺序变化");
        String[] labels = sortedLabels(current.rows);
        if (labels == null) return hold("选项文字不完整");
        if (current.y == null || current.y.length != labels.length ||
                !Arrays.equals(before.y, current.y)) return hold("选项位置缺失或变化");
        for (int i = 0; i < current.y.length; i++) {
            if (current.y[i] < 0 || (i > 0 && current.y[i] <= current.y[i - 1])) {
                return hold("选项位置无效或顺序不明");
            }
        }

        if (catalog == null || catalog.length == 0) return hold("尚未配置事件");
        Entry match = null;
        for (Entry entry : catalog) {
            if (entry == null || !current.title.equals(entry.title) ||
                    !Arrays.equals(labels, entry.sortedOptions)) continue;
            if (!entry.validContext()) return hold("事件规则的上下文无效");
            if (!entry.context.isEmpty()) {
                // Unknown context must never silently select an overlapping generic rule.
                if (current.context.isEmpty()) return hold("缺少事件上下文");
                if (!entry.context.equals(current.context)) continue;
            }
            if (match != null) return hold("多条事件规则同时匹配");
            match = entry;
        }
        if (match == null) return hold(MISSING);

        int row = match.targetRow(current.rows);
        if (row < 0) return hold("目标文字重复");
        if (row == 0) return hold("选项中找不到目标文字");
        // The capture layer must additionally verify the session and capture times.
        if (before == current) return hold("不能重复使用同一次观测");
        return new Decision(row, match.target, match.effect, "");
    }
}
