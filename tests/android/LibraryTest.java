package io.github.umafarm.local;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import static java.nio.charset.StandardCharsets.UTF_8;
import static io.github.umafarm.local.ScreenClassifier.Page.EVENT;

/** Synthetic fixtures only. Never packaged into Android. */
public final class LibraryTest {
    private static final String DATA = "event\te\t合成题\t指定乙\t-\t乙\t甲\t乙\n"
            + "skill\ts\t同名\t合成说明\ncharacter\tc\t同名\t合成说明\n"
            + "race\tr\t合成赛\t合成说明\nskill\ts2\t同名\t另一条\n";

    private static byte[] pack(int version, String rows) throws Exception {
        String body = "UMA1\tSYNTHETIC\t" + version + "\t合成测试\n" + rows;
        StringBuilder hash = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(body.getBytes(UTF_8)))
            hash.append(String.format("%02x", b));
        return (hash + "\n" + body).getBytes(UTF_8);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    private static void reject(Library db, byte[] data) throws Exception {
        try { db.install(new ByteArrayInputStream(data)); }
        catch (IOException expected) { return; }
        throw new AssertionError("unsafe import");
    }

    private static String review(Library.Snapshot lib, String manual) {
        ScreenReview review = new ScreenReview(7, lib.rules(manual));
        String result = null;
        for (int i = 1; i <= 2; i++) {
            result = review.accept(i, i, i, true, EVENT, "same", 720, 1280, 0,
                    new EventPolicy.Frame(true, "合成题", new String[]{"乙","甲"}, new int[]{100,200}));
            if (i == 1) check(result == null);
        }
        return result;
    }

    public static void main(String[] args) throws Exception {
        File dir = Files.createTempDirectory("synthetic").toFile();
        try {
            byte[] one = pack(1, DATA);
            reject(new Library(dir), one);
            Library db = new Library(dir, "SYNTHETIC");
            String info = "character\tguide.one\t練習Ａ\t只读参考\n";
            String duplicate = "character\tguide.two\t練習A\t有歧义\n";
            Library sample = new Library(new File(dir,"guides"),"SYNTHETIC");
            File temp = new File(dir,"guides");
            check(temp.mkdir());
            try {
                sample.install(new ByteArrayInputStream(pack(1, DATA + info)));
                check(sample.load().guide("練習A").equals("只读参考"));
                check(sample.load().guide("練習").isEmpty());
                ScreenReview preview = new ScreenReview(10,null);
                preview.prepare(sample,"");
                String message = "";
                for (int i = 1; i <= 2; i++)
                    message = preview.accept(i,i,i,true,EVENT,"panel",720,1280,0,
                            new EventPolicy.Frame(true,"練習A",new String[]{"甲","乙"},new int[]{100,200}));
                check(message.contains("只读参考") && message.contains("暂停"));
                check(preview.suggestion()==null && preview.verifiedPage()==ScreenClassifier.Page.UNKNOWN);
                sample.install(new ByteArrayInputStream(pack(2, DATA + info + duplicate)));
                check(sample.load().guide("練習Ａ").isEmpty());
            } finally {
                for (File file : temp.listFiles()) Files.delete(file.toPath());
                Files.delete(temp.toPath());
            }
            String key = "TW2." + String.join("", java.util.Collections.nCopies(64, "a"));
            String tagged = DATA.replace("\t-\t", "\t" + key + "\t");
            reject(db, pack(1, tagged.replace(key, "TW2.missing")));
            reject(db, pack(1, tagged + tagged.substring(0,tagged.indexOf('\n')+1).replace("\te\t","\te2\t")));
            reject(db, pack(1, tagged.replace("甲\t乙\n","甲\t乙\t丙\n")));
            check(review(db.load(), "合成题\n*甲\n乙").contains("对应第 2 项"));
            reject(db, pack(1, DATA.replace("指定乙", "")));
            reject(db, pack(1, DATA.replace("指定乙", "\uDB40\uDC61")));
            reject(db, pack(1, DATA.replace("race\tr", "race\ts")));
            reject(db, pack(1, DATA.replace("\t甲\t乙", "\t甲\t甲")));
            reject(db, pack(1, DATA.replace("乙\t甲", "丙\t甲")));
            reject(db, pack(1, DATA.replace("race\tr\t合成赛\t合成说明\n", "")));
            db.install(new ByteArrayInputStream(one));
            Library.Snapshot first = db.load();
            check(first.count("角色")==1 && first.count("技能")==2 && first.count("比赛")==1 && first.count("事件")==1);
            check(first.search("同名").size() == 3 && first.search("").size() == 5);
            check(review(first, "").contains("对应第 1 项"));
            check(review(first, "合成题\n*甲\n乙").contains("暂停"));
            check(!first.hasMasks() && first.lookup(key,0)==null);
            reject(db, one);
            byte[] broken = pack(2, DATA);
            broken[broken.length-2] ^= 1;
            reject(db, broken);
            check(db.load().version == 1);
            reject(db, pack(2, DATA.replace("乙\t甲\t乙", "乙\tＡ\tA")));
            reject(db, pack(2, DATA.replace("合成说明", "　")));
            reject(db, pack(2, DATA.replace("合成说明", "坏\r行")));
            reject(db, pack(0, DATA));
            reject(db, new byte[2 * 1024 * 1024 + 1]);
            check(db.load().version == 1 && !db.load().damaged);
            byte[] two = pack(2, DATA + "event\te2\t合成题\t指定甲\t-\t甲\t甲\t乙\n");
            ScreenReview pinned = new ScreenReview(8, null);
            pinned.prepare(db, "");
            ScreenReview beforeCapture = new ScreenReview(9, null);
            beforeCapture.prepare(db, "");
            int[] y = {100, 200};
            String[] rows = {"甲", "乙"};
            check(pinned.accept(1, 1, 1, true, EVENT, "same", 720, 1280, 0,
                    new EventPolicy.Frame(true, "合成题", rows, y)) == null);
            db.install(new ByteArrayInputStream(two));
            beforeCapture.prepare(db, "");
            check(beforeCapture.accept(1, 1, 1, true, EVENT, "same", 720, 1280, 0,
                    new EventPolicy.Frame(true, "合成题", rows, y)) == null);
            check(beforeCapture.accept(2, 2, 2, true, EVENT, "same", 720, 1280, 0,
                    new EventPolicy.Frame(true, "合成题", rows, y)).contains("资料库 v1"));
            pinned.prepare(db, "");
            check(pinned.accept(2, 2, 2, true, EVENT, "same", 720, 1280, 0,
                    new EventPolicy.Frame(true, "合成题", rows, y)).contains("资料库 v1"));
            check(review(db.load(), "").contains("暂停"));
            reject(db, one);
            reject(db, two);
            Files.write(db.load().file.toPath(), broken);
            check(db.load().version == 1 && db.load().damaged);
            db.install(new ByteArrayInputStream(pack(3, DATA.replace("\t-\t", "\tc\t"))));
            check(review(db.load(), "").contains("暂停"));
            for (File file : dir.listFiles()) Files.write(file.toPath(), broken);
            check(db.load().damaged && db.load().version == 0);
            check(review(db.load(), "").contains("暂停"));
            db.install(new ByteArrayInputStream(pack(4, DATA.replace("\t甲\t乙", "\tＡ Ｂ\t乙"))));
            Library.Snapshot original = db.load();
            check(original.search("Ａ Ｂ").size() == 1);
            EventPolicy.Frame a = new EventPolicy.Frame(true, "合成题", new String[]{"AB","乙"}, y);
            EventPolicy.Frame b = new EventPolicy.Frame(true, "合成题", new String[]{"AB","乙"}, y);
            check(EventPolicy.evaluate(original.rules(""), a, b).row == 2);
            db.install(new ByteArrayInputStream(pack(5, tagged)));
            Library.Snapshot indexed = db.load();
            check(indexed.hasMasks() && indexed.lookup(key, -1)==null);
            check(indexed.lookup(key.substring(1),0)==null);
            check(review(indexed, "").contains("暂停"));
            EventPolicy.Frame x = indexed.lookup(key, 0);
            EventPolicy.Frame z = indexed.lookup(key, 0);
            check(x != z && x.sameObservation(z));
            check(EventPolicy.evaluate(indexed.rules(""), x, z).row == 2);
            check(!EventPolicy.evaluate(indexed.rules("合成题\n*甲\n乙"), x, z).matched);
            System.out.println("PASS LibraryTest (synthetic only)");
        } finally {
            for (File file : dir.listFiles()) Files.delete(file.toPath());
            Files.delete(dir.toPath());
        }
    }
}
