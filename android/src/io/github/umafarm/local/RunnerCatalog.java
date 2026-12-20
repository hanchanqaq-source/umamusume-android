package io.github.umafarm.local;

import java.io.IOException;
import java.io.Reader;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Local roster. An ID or a nickname can help search but cannot establish ownership. */
final class RunnerCatalog {
    private static final int MAX_ROWS = 2048, MAX_CHARS = 1024 * 1024;
    private static final Pattern INVALID = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}\uFFFD]");
    private static final Pattern LABEL = Pattern.compile(
            "([^\\[\\]［］]+)(?:［([^\\[\\]［］]+)］|\\[([^\\[\\]［］]+)\\])"
            + "(?:[ 　]*(?:（([^（）()]*)）|\\(([^（）()]*)\\)))?");

    List<Entry> entries;

    RunnerCatalog() {
        String[] presets = RunnerNames.presets();
        entries = Collections.unmodifiableList(Arrays.asList(
                new Entry("100601", presets[0], "星光跃动", -1),
                new Entry("100602", presets[1], "奇迹白星 奇跡白星 聖誕帽", -1)));
    }

    static boolean owned(int stars) {
        return stars >= 1 && stars <= 5;
    }

    enum ListMode { ALL, OWNED, LEGEND }

    List<Entry> browse(String query, ListMode mode, java.util.function.ToIntFunction<Entry> stars) {
        List<Entry> visible = new ArrayList<>();
        for (Entry e : entries) {
            if (mode == ListMode.OWNED && !owned(stars.applyAsInt(e))) continue;
            if (mode == ListMode.LEGEND && !LegendCatalog.available(e.id)) continue;
            if (e.matches(query)) visible.add(e);
        }
        visible.sort((a,b) -> a.id.compareTo(b.id));
        return visible;
    }

    private static String searchKey(String value) {
        return Normalizer.normalize(value, Normalizer.Form.NFKC).trim().toLowerCase(Locale.ROOT);
    }

    private static String outfit(Matcher parts) {
        return parts.group(2) == null ? parts.group(3) : parts.group(2);
    }

    /** Existing saved plans may still include a nickname. Show only the in-game names. */
    static String title(String label) {
        Matcher parts = LABEL.matcher(label);
        return parts.matches() ? RunnerNames.display(parts.group(1), outfit(parts), "") : label;
    }

    static final class Entry {
        final String id, name, costume, alias, label;
        final int stars;
        final String fullName;
        private final String search;

        private Entry(String id, String label, String keywords, int stars) {
            Matcher parts = LABEL.matcher(label);
            if (!parts.matches()) throw new IllegalArgumentException("无效的角色或衣装");
            this.id = id;
            this.label = label;
            this.stars = stars;
            name = parts.group(1);
            costume = outfit(parts);
            String nickname = parts.group(4) == null ? parts.group(5) : parts.group(4);
            alias = nickname == null ? "" : nickname;
            fullName = RunnerNames.display(name, costume, "");
            search = searchKey(id + "\n" + label + "\n" + keywords);
        }

        boolean matches(String query) {
            return query != null && query.length() <= 1024 && search.contains(searchKey(query));
        }

    }

    /** Resolve saved labels only. Search normalization must never pick a different outfit. */
    Entry find(String label) {
        if (label == null || label.length() > 512 || INVALID.matcher(label).find()) return null;
        Matcher parts = LABEL.matcher(label.replace('　', ' ').trim());
        if (!parts.matches()) return null;
        String key = RunnerNames.display(parts.group(1), outfit(parts), "");
        for (Entry e : entries) if (e.fullName.equals(key)) return e;
        return null;
    }

    /** The caller owns the UTF-8 reader. Validate the entire TSV before replacing the roster. */
    void load(Reader reader) throws IOException {
        if (reader == null) throw new IOException("缺少角色目录");
        StringBuilder text = new StringBuilder();
        char[] buffer = new char[4096];
        for (int n; (n = reader.read(buffer)) != -1;) {
            if (n == 0 || text.length() + n > MAX_CHARS) throw new IOException("目录过长或不可读");
            text.append(buffer, 0, n);
        }
        if (text.length() > 0 && text.charAt(0) == '\uFEFF') text.deleteCharAt(0);
        String[] lines = text.toString().split("\\r?\\n", MAX_ROWS + 2);
        int count = lines.length;
        if (lines[count - 1].isEmpty()) count--;
        if (count < 1 || count > MAX_ROWS) throw new IOException("角色目录应有 1 到 2048 行");

        List<Entry> next = new ArrayList<>(count);
        Set<String> ids = new HashSet<>(), identities = new HashSet<>();
        for (int i = 0; i < count; i++) {
            String error = "角色目录第 " + (i + 1) + " 行格式无效";
            if (lines[i].length() > 800) throw new IOException(error);
            String[] f = lines[i].split("\t", 7);
            if (f.length != 6 || !f[0].matches("[0-9]{6}") || !f[5].matches("-1|[0-5]"))
                throw new IOException(error);
            for (int k = 1; k <= 4; k++) {
                if (f[k].length() > (k == 4 ? 512 : 80) || INVALID.matcher(f[k]).find())
                    throw new IOException(error);
                f[k] = f[k].replace('　', ' ').trim();
            }
            if (f[1].isEmpty() || f[2].isEmpty() || f[1].matches(".*[\\[\\]［］].*"))
                throw new IOException(error);
            Entry e;
            try {
                e = new Entry(f[0], RunnerNames.display(f[1], f[2], f[3]), f[4], Integer.parseInt(f[5]));
            } catch (IllegalArgumentException badLabel) {
                throw new IOException(error);
            }
            if (!ids.add(e.id) || !identities.add(e.fullName))
                throw new IOException("角色目录第 " + (i + 1) + " 行编号或角色衣装重复");
            next.add(e);
        }
        entries = Collections.unmodifiableList(next);
    }
}
