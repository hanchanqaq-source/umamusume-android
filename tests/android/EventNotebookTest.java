package io.github.umafarm.local;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.zip.CRC32;

/** Synthetic text only. Each test uses a private temporary directory. */
public final class EventNotebookTest {
    private static final String UNKNOWN = "未分类", CARD = "支援卡·合成卡/春季版";
    private static final String[] ROWS = {"甲", "乙"};
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private interface Operation { void run() throws IOException; }

    private static void invalid(Operation op) throws IOException {
        try { op.run(); }
        catch (IllegalArgumentException expected) { checks++; return; }
        throw new AssertionError("accepted invalid input");
    }

    private static void failed(Operation op) throws IOException {
        try { op.run(); }
        catch (IOException expected) { checks++; return; }
        throw new AssertionError("missing storage error");
    }

    private static String repeated(int size) {
        char[] text = new char[size];
        Arrays.fill(text, '春');
        return new String(text);
    }

    private static void identity(Path dir) throws Exception {
        EventNotebook a = new EventNotebook(dir.toFile()), b = new EventNotebook(dir.toFile());
        check(a.list().isEmpty(), "new");
        String[] rows = {" 甲", "乙　"};
        check(a.record(UNKNOWN, "　晨光 ", rows), "first observation");
        rows[0] = "丙";
        check(!b.record(UNKNOWN, "晨光", ROWS), "same scope and ordered options");
        EventNotebook.Entry first = b.list().get(0);
        check(!first.verified && first.title.equals("晨光") && Arrays.equals(first.options, ROWS), "snapshot");
        first.options[0] = "丙";
        check(b.classify(first, CARD), "manual classification");
        check(!a.remove(first) && !a.classify(first, "角色·甲/春装"), "stale change");
        EventNotebook.Entry card = a.list().get(0);
        check(card.scope.equals(CARD) && !card.verified && Arrays.equals(card.options, ROWS),
                "classification changed evidence");
        check(!a.classify(card, CARD), "same category");
        check(!a.record(CARD, "晨光", ROWS), "reuse card across runs");
        check(a.record("支援卡·合成卡/夏季版", "晨光", ROWS), "different card version");
        check(a.record("角色·甲/春装", "晨光", ROWS), "character");
        check(a.record("角色·甲/夏装", "晨光", ROWS), "different outfit");
        check(a.record("剧本·海岛", "晨光", ROWS), "scenario");
        check(a.record(CARD, "晨光", new String[]{"乙","甲"}), "order is significant");
        check(a.record(CARD, "晨光", new String[]{"甲","乙","丙"}), "third option");
        check(a.record(CARD, "晨光", new String[]{"甲","丙"}), "different second option");
        check(a.record(CARD, "晨光🌸", ROWS), "different title");
        check(a.record(UNKNOWN, "晨光", ROWS), "no automatic scope inference");
        List<EventNotebook.Entry> before = b.list();
        check(before.size() == 10 && before.get(0).scope.equals(UNKNOWN), "newest first");
        check(b.classify(before.get(0), CARD) && a.list().size() == 9, "merge exact match");
        before.clear();
        check(a.list().size() == 9 && a.remove(card) && !b.remove(card), "delete once");
        check(new EventNotebook(dir.toFile()).list().size() == 8, "restart");
    }

    private static void validation(Path dir) throws Exception {
        EventNotebook book = new EventNotebook(dir.toFile());
        for (String scope : new String[]{null, "", "未分类·甲", "支援卡·　", "角色·", "剧本", "其他·甲",
                "支援卡·" + repeated(81), "角色·a\tb"})
            invalid(() -> book.record(scope, "晨光", ROWS));
        for (String text : new String[]{null, "", "　", "\n", "甲\r乙", "甲\t乙", "\u0000", "甲\u2028乙",
                "\u200b", "\ud800", repeated(257)}) {
            invalid(() -> book.record(UNKNOWN, text, ROWS));
            invalid(() -> book.record(UNKNOWN, "晨光", new String[]{"甲", text}));
        }
        for (String[] rows : new String[][]{null, {}, {"甲"}, {"甲","乙","丙","丁"}})
            invalid(() -> book.record(UNKNOWN, "晨光", rows));
        check(book.list().isEmpty(), "invalid input wrote a file");
        check(book.record("支援卡·" + repeated(80), repeated(256), new String[]{repeated(256), "乙"}),
                "length boundary");
        EventNotebook.Entry item = book.list().get(0);
        invalid(() -> book.classify(item, "角色·"));
        check(book.remove(item) && book.list().isEmpty(), "empty after last removal");
    }

    private static void parallel(Path dir) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> writes = new ArrayList<>();
        try {
            for (int i = 0; i < 16; i++) {
                String title = "并发" + (i % 8);
                writes.add(pool.submit(() -> {
                    start.await();
                    return new EventNotebook(dir.toFile()).record(UNKNOWN, title, ROWS);
                }));
            }
            start.countDown();
            int added = 0;
            for (Future<Boolean> write : writes) if (write.get()) added++;
            check(added == 8 && new EventNotebook(dir.toFile()).list().size() == 8, "lost or duplicate write");
        } finally {
            pool.shutdownNow();
        }
    }

    // Seed an EVN1 fixture in one write. Only the boundary cases exercise actual commits.
    private static void seed(Path file, int size, String prefix, String[] options) throws IOException {
        StringBuilder rows = new StringBuilder();
        for (int i = 0; i < size; i++) {
            if (i > 0) rows.append('\n');
            rows.append(UNKNOWN).append('\t').append(prefix).append(i);
            for (String option : options) rows.append('\t').append(option);
        }
        byte[] body = rows.toString().getBytes(StandardCharsets.UTF_8);
        CRC32 checksum = new CRC32();
        checksum.update(body);
        try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(file))) {
            out.writeInt(0x45564e31);
            out.writeInt((int) checksum.getValue());
            out.write(body);
        }
    }

    private static void storage(Path dir) throws Exception {
        EventNotebook book = new EventNotebook(dir.toFile());
        Path file = dir.resolve("event-notebook");
        seed(file, EventNotebook.CAPACITY - 1, "事件", ROWS);
        check(book.record(UNKNOWN, "最后一条", ROWS), "last slot");
        byte[] good = Files.readAllBytes(file);
        check(!book.record(UNKNOWN, "事件0", ROWS), "duplicate at capacity");
        failed(() -> book.record(UNKNOWN, "超额", ROWS));
        check(Arrays.equals(good, Files.readAllBytes(file)), "overflow replaced existing entries");
        check(book.remove(book.list().get(0)) && book.record(UNKNOWN, "新事件", ROWS), "freed slot");
        String[] wide = {repeated(256), repeated(255) + "乙", repeated(255) + "丙"};
        seed(file, 340, repeated(252), wide);
        check(book.list().size() == 340, "valid UTF-8 records near byte limit");
        failed(() -> book.record(UNKNOWN, repeated(256), wide));
        check(book.list().size() == 340, "byte limit changed existing entries");
        byte[] damaged = good.clone();
        damaged[damaged.length - 1] ^= 1;
        for (byte[] bad : new byte[][]{new byte[0], Arrays.copyOf(good, 7), damaged,
                new byte[EventNotebook.MAX_BYTES + 1]}) {
            Files.write(file, bad);
            failed(book::list);
            failed(() -> book.record(UNKNOWN, "不得覆盖", ROWS));
            check(Arrays.equals(bad, Files.readAllBytes(file)), "corruption was overwritten");
        }
    }

    private interface Test { void run(Path dir) throws Exception; }

    private static void isolated(Test test) throws Exception {
        Path dir = Files.createTempDirectory("event-notebook-test-");
        try { test.run(dir); }
        finally {
            Files.deleteIfExists(dir.resolve("event-notebook.tmp"));
            Files.deleteIfExists(dir.resolve("event-notebook"));
            Files.delete(dir);
        }
    }

    public static void main(String[] args) throws Exception {
        isolated(EventNotebookTest::identity);
        isolated(EventNotebookTest::validation);
        isolated(EventNotebookTest::parallel);
        isolated(EventNotebookTest::storage);
        System.out.println("EventNotebookTest passed: " + checks + " checks");
    }
}
