package io.github.umafarm.local;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

import static java.nio.charset.StandardCharsets.UTF_8;

/** Private, unverified text notes only. No screenshots, target option or executable rule. */
final class EventNotebook {
    static final int CAPACITY = 500;
    static final int MAX_BYTES = 1024 * 1024;
    private static final int MAGIC = 0x45564e31; // EVN1, then CRC32 of the UTF-8 rows.
    private final File file, temp;

    EventNotebook(File filesDir) {
        if (filesDir == null) throw new IllegalArgumentException("缺少本机目录");
        file = new File(filesDir, "event-notebook");
        temp = new File(filesDir, "event-notebook.tmp");
    }

    static final class Entry {
        final String scope, title;
        final String[] options;
        final boolean verified = false;
        // Keep an immutable key even if a caller edits its copy of the displayed options.
        private final String key;

        private Entry(String scope, String title, String[] options) {
            this.scope = scope(scope);
            this.title = field(title, 256);
            if (options == null || options.length < 2 || options.length > 3)
                throw new IllegalArgumentException("需要两个或三个选项");
            this.options = options.clone();
            for (int i = 0; i < this.options.length; i++) this.options[i] = field(this.options[i], 256);
            key = this.scope + "\t" + this.title + "\t" + String.join("\t", this.options);
        }
    }

    private static String scope(String raw) {
        String value = field(raw, 84);
        if ("未分类".equals(value)) return value;
        for (String prefix : new String[]{"支援卡·", "角色·", "剧本·"})
            if (value.startsWith(prefix)) return prefix + field(value.substring(prefix.length()), 80);
        throw new IllegalArgumentException("请选择支援卡、角色、剧本或未分类");
    }

    private static String field(String raw, int max) {
        if (raw == null) throw new IllegalArgumentException("缺少事件文字");
        int start = -1, end = 0;
        for (int i = 0; i < raw.length();) {
            int c = raw.codePointAt(i);
            int type = Character.getType(c);
            if (Character.isISOControl(c) || type == Character.FORMAT || type == Character.SURROGATE
                    || c == '\u2028' || c == '\u2029')
                throw new IllegalArgumentException("请使用单行文字，不含控制符");
            if (!Character.isWhitespace(c) && !Character.isSpaceChar(c)) {
                if (start == -1) start = i;
                end = i + Character.charCount(c);
            }
            i += Character.charCount(c);
        }
        if (start < 0 || end - start > max)
            throw new IllegalArgumentException("请填写 1 至 " + max + " 个有效字符");
        return raw.substring(start, end);
    }

    // The service and activity create separate instances in the same application process.
    // Reload under the same lock for every read-modify-write to preserve concurrent edits.
    List<Entry> list() throws IOException {
        synchronized (EventNotebook.class) {
            List<Entry> notes = new ArrayList<>(load().values());
            Collections.reverse(notes);
            return notes;
        }
    }

    /** The caller must first verify independent, matching foreground observations. */
    boolean record(String scope, String title, String[] options) throws IOException {
        Entry entry = new Entry(scope, title, options);
        synchronized (EventNotebook.class) {
            Map<String, Entry> notes = load();
            if (notes.containsKey(entry.key)) return false;
            notes.put(entry.key, entry);
            save(notes);
            return true;
        }
    }

    /** Reclassification merges only an exact ordered match in the destination scope. */
    boolean classify(Entry entry, String newScope) throws IOException {
        String destination = scope(newScope);
        if (entry == null || entry.scope.equals(destination)) return false;
        synchronized (EventNotebook.class) {
            Map<String, Entry> notes = load();
            Entry old = notes.remove(entry.key);
            if (old == null) return false;
            Entry moved = new Entry(destination, old.title, old.options);
            notes.put(moved.key, moved);
            save(notes);
            return true;
        }
    }

    boolean remove(Entry entry) throws IOException {
        synchronized (EventNotebook.class) {
            Map<String, Entry> notes = load();
            if (entry == null || notes.remove(entry.key) == null) return false;
            save(notes);
            return true;
        }
    }

    private Map<String, Entry> load() throws IOException {
        Map<String, Entry> notes = new LinkedHashMap<>();
        if (!file.exists()) return notes;
        if (!file.isFile() || file.length() < 8 || file.length() > MAX_BYTES)
            throw new IOException("事件留档大小异常");
        byte[] bytes = Files.readAllBytes(file.toPath());
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        if (bytes.length < 8 || bytes.length > MAX_BYTES || buffer.getInt() != MAGIC)
            throw new IOException("无法识别事件留档版本");
        CRC32 checksum = new CRC32();
        checksum.update(bytes, 8, bytes.length - 8);
        if (buffer.getInt() != (int) checksum.getValue()) throw new IOException("事件留档校验失败");
        if (!buffer.hasRemaining()) return notes;
        String text = UTF_8.newDecoder().decode(buffer).toString();
        String[] lines = text.split("\n", CAPACITY + 1);
        if (lines.length > CAPACITY) throw new IOException("事件留档条数异常");
        for (String line : lines) {
            String[] columns = line.split("\t", 6);
            if (columns.length < 4 || columns.length > 5) throw new IOException("事件留档字段异常");
            try {
                Entry entry = new Entry(columns[0], columns[1], Arrays.copyOfRange(columns, 2, columns.length));
                if (!entry.key.equals(line) || notes.put(entry.key, entry) != null)
                    throw new IOException("事件留档内容异常");
            } catch (IllegalArgumentException invalid) {
                throw new IOException("事件留档内容异常", invalid);
            }
        }
        return notes;
    }

    private void save(Map<String, Entry> notes) throws IOException {
        if (notes.size() > CAPACITY) throw new IOException("事件留档已达 500 条，请清理后重试");
        byte[] body = String.join("\n", notes.keySet()).getBytes(UTF_8);
        if (body.length + 8 > MAX_BYTES) throw new IOException("事件留档超过 1 MiB，请清理后重试");
        CRC32 checksum = new CRC32();
        checksum.update(body);
        try {
            try (FileOutputStream stream = new FileOutputStream(temp);
                 DataOutputStream out = new DataOutputStream(stream)) {
                out.writeInt(MAGIC);
                out.writeInt((int) checksum.getValue());
                out.write(body);
                out.flush();
                stream.getFD().sync();
            }
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally {
            temp.delete();
        }
    }
}
