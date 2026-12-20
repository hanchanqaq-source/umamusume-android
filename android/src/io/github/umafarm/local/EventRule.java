package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/** Optional, user-entered reference for one read-only event. Never infer a default choice. */
final class EventRule {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private EventRule() {}

    static EventPolicy.Entry[] parse(String input) {
        if (input == null || input.trim().isEmpty()) return new EventPolicy.Entry[0];
        if (input.length() > 512) throw new IllegalArgumentException("单条规则最多 512 个字符");
        String[] lines = input.trim().split("\\r?\\n", -1);
        if (lines.length < 3 || lines.length > 4)
            throw new IllegalArgumentException("请输入标题和两到三个选项，每项一行");
        String title = canonical(lines[0]);
        String target = null;
        String[] options = new String[lines.length - 1];
        Set<String> unique = new HashSet<>();
        for (int i = 1; i < lines.length; i++) {
            String text = canonical(lines[i]);
            if (text.startsWith("*")) {
                if (target != null) throw new IllegalArgumentException("只能标记一个目标选项");
                target = text = text.substring(1);
            }
            if (text.isEmpty() || text.startsWith("*") || !unique.add(text))
                throw new IllegalArgumentException("选项不能为空、重复或包含多余标记");
            options[i-1] = text;
        }
        EventPolicy.Entry rule = new EventPolicy.Entry(title, options, target, "自选规则");
        if (!rule.valid()) throw new IllegalArgumentException("请核对标题，在目标选项前加一个 *");
        return new EventPolicy.Entry[]{rule};
    }

    static String canonical(String text) {
        return WHITESPACE.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC)).replaceAll("");
    }
}
