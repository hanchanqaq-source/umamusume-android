package io.github.umafarm.local;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Two complete snapshots. Only an atomic rename can publish a new one. */
final class Library {
    private static final int LIMIT = 2 * 1024 * 1024;
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_][A-Za-z0-9_.-]{0,63}");
    private static final List<String> TYPES = Arrays.asList("event", "skill", "character", "race");
    private static final String[] LABELS = {"事件", "技能", "角色", "比赛"};
    private final File dir, a, b;
    private final String kind;

    Library(File dir) { this(dir, "LOCAL"); }

    Library(File dir, String kind) {
        this.dir = dir;
        this.kind = kind;
        a = new File(dir, "uma-" + kind + "-a");
        b = new File(dir, "uma-" + kind + "-b");
    }

    static final class Snapshot {
        final File file;
        final int version;
        final String source;
        private final List<String> records = new ArrayList<>();
        private final List<EventPolicy.Entry> events = new ArrayList<>();
        private final Map<String, String[]> masks = new HashMap<>();
        private final Map<String, String> guides = new HashMap<>();

        // A guide is reference text. It cannot create an EventPolicy.Entry.
        String guide(String title) {
            if (title == null || damaged) return "";
            String value = guides.get(EventRule.canonical(title));
            return value == null ? "" : value;
        }
        boolean hasMasks() { return !masks.isEmpty(); }

        EventPolicy.Frame lookup(String signature, int top) {
            String[] row = masks.get(signature);
            if (row == null || top < 0) return null;
            return new EventPolicy.Frame(true, row[0], new String[]{row[1],row[2]},
                    new int[]{718,830}, signature, top);
        }
        boolean damaged;

        Snapshot(File file, int version, String source) {
            this.file = file;
            this.version = version;
            this.source = source;
        }

        String status() {
            if (version == 0) return damaged ? "资料库损坏，已停用库规则" : "尚未导入资料";
            return (damaged ? "一份损坏，使用可用副本 · " : "") + "v" + version + " · "
                    + source + " · " + records.size() + " 条";
        }

        int count(String label) {
            int n = 0;
            for (String record : records) if (record.startsWith(label + " [")) n++;
            return n;
        }

        List<String> search(String query) {
            List<String> hits = new ArrayList<>();
            String key = query.trim();
            for (String row : records) if (row.contains(key)) hits.add(row);
            return hits;
        }

        EventPolicy.Entry[] rules(String manual) {
            List<EventPolicy.Entry> all = new ArrayList<>(events);
            Collections.addAll(all, EventRule.parse(manual));
            return all.toArray(new EventPolicy.Entry[0]);
        }
    }

    Snapshot load() {
        synchronized (Library.class) {
            Snapshot best = new Snapshot(null, 0, "");
            boolean damaged = false;
            for (File f : new File[]{a,b}) {
                if (!f.exists()) continue;
                try (InputStream in = new FileInputStream(f)) {
                    Snapshot value = parse(f, read(in));
                    if (value.version > best.version) best = value;
                } catch (IOException e) { damaged = true; }
            }
            best.damaged = damaged;
            return best;
        }
    }

    void install(InputStream in) throws IOException {
        byte[] bytes = read(in);
        Snapshot next = parse(null, bytes);
        synchronized (Library.class) {
            Snapshot old = load();
            require(next.version > old.version, "版本重复或过旧");
            File target = a.equals(old.file) ? b : a;
            File tmp = new File(dir, "uma-" + kind + ".tmp");
            try {
                try (FileOutputStream out = new FileOutputStream(tmp)) {
                    out.write(bytes);
                    out.getFD().sync();
                }
                try (InputStream staged = new FileInputStream(tmp)) {
                    require(Arrays.equals(bytes, read(staged)), "写入核对失败");
                }
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING);
            } finally { tmp.delete(); }
        }
    }

    static final class Invalid extends IOException {
        Invalid(String message) { super(message); }
    }

    private static void require(boolean ok, String message) throws Invalid {
        if (!ok) throw new Invalid(message);
    }

    private static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        for (int n; (n = in.read(buf)) != -1;) {
            require(n > 0 && out.size() + n <= LIMIT, "文件不可读或超过 2 MiB");
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private Snapshot parse(File file, byte[] bytes) throws IOException {
        require(bytes.length > 65 && bytes[64] == '\n', "缺少摘要");
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(bytes, 65, bytes.length - 65);
            StringBuilder hex = new StringBuilder();
            for (byte v : sha.digest()) hex.append(String.format(Locale.ROOT, "%02x", v));
            require(hex.toString().equals(new String(bytes, 0, 64, UTF_8)), "摘要不符");
        } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }

        String body = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, 65, bytes.length - 65)).toString();
        require(body.endsWith("\n"), "缺少末尾换行");
        String[] lines = body.split("\n", 10002);
        require(lines.length <= 10001, "最多 9999 条");
        String[] head = fields(lines[0], 2);
        require(head.length == 4 && head[0].equals("UMA1") && head[1].equals(kind)
                && head[2].matches("[1-9][0-9]{0,8}") && head[3].length() <= 80, "格式、类别、版本或来源错误");
        Snapshot result = new Snapshot(file, Integer.parseInt(head[2]), head[3]);
        Set<String> ids = new HashSet<>(), types = new HashSet<>();
        for (int i = 1; i < lines.length - 1; i++) {
            String[] f = fields(lines[i], i + 2);
            String error = "第 " + (i + 2) + " 行字段、编号或选项无效";
            int type = TYPES.indexOf(f[0]);
            require(type >= 0 && f.length >= 4 && ID.matcher(f[1]).matches() && ids.add(f[1]), error);
            types.add(f[0]);
            String row = LABELS[type] + " [" + f[1] + "] " + f[2] + " · " + f[3];
            if (type == 0) {
                require(f.length == 8 || f.length == 9, error);
                String[] original = Arrays.copyOfRange(f, 6, f.length);
                String[] options = new String[original.length];
                Set<String> unique = new HashSet<>();
                for (int j = 0; j < options.length; j++) {
                    options[j] = EventRule.canonical(original[j]);
                    require(!options[j].isEmpty() && unique.add(options[j]), error);
                }
                String context = f[4].equals("-") ? "" : f[4];
                if (context.startsWith("TW2.")) {
                    require(context.matches("TW2\\.[0-9a-f]{64}") && options.length == 2 &&
                            !result.masks.containsKey(context), error);
                    result.masks.put(context, new String[]{EventRule.canonical(f[2]),options[0],options[1]});
                }
                EventPolicy.Entry entry = new EventPolicy.Entry(EventRule.canonical(f[2]), options,
                        EventRule.canonical(f[5]), "资料库 v" + result.version + " [" + f[1] + "] " + f[3], context);
                require(entry.valid(), error);
                result.events.add(entry);
                String scope = context.startsWith("TW2.") ? "繁中双选画面" : f[4];
                row += "\n上下文 " + scope + " · 目标 " + f[5] + " · 选项 " + String.join(" / ", original);
            } else {
                require(f.length == 4, error);
                if (type == 2 && f[1].startsWith("guide.")) {
                    String title = EventRule.canonical(f[2]);
                    // Suppress ambiguous references, including equivalent Unicode spellings.
                    result.guides.put(title, result.guides.containsKey(title) ? "" : f[3]);
                }
            }
            result.records.add(row);
        }
        require(types.size() == TYPES.size(), "四类资料均须提供");
        return result;
    }

    private static String[] fields(String line, int number) throws Invalid {
        String error = "第 " + number + " 行缺字段、超长或含非法字符";
        require(line.length() <= 4096, error);
        String[] parts = line.split("\t", -1);
        for (String field : parts) {
            require(field.length() <= 512 && !EventRule.canonical(field).isEmpty(), error);
            for (int i = 0; i < field.length();) {
                int c = field.codePointAt(i);
                require(!Character.isISOControl(c) && Character.getType(c) != Character.FORMAT
                        && c != '\u2028' && c != '\u2029', error);
                i += Character.charCount(c);
            }
        }
        return parts;
    }
}
