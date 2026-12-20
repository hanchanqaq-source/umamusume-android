package io.github.umafarm.local;

import java.io.IOException;
import java.io.Reader;
import java.io.StringReader;
import java.util.Arrays;
import java.util.List;

import io.github.umafarm.local.RunnerCatalog.Entry;

/** Synthetic TSV fixtures only. No device, saved plans, images or player roster. */
public final class RunnerCatalogTest {
    private static int checks;
    private static final String FIRST = "900001\t角色甲\t彩云\t云朵\tBlue Sky 晴空\t4";
    private static final String SECOND = "900002\t角色甲\t晨星\t云朵\t星星\t0";
    private static final String THIRD = "900003\t角色乙\t彩云\t\t\t-1";

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("RunnerCatalog check " + checks);
        checks++;
    }

    private static void reject(RunnerCatalog roster, Reader input) {
        List<Entry> previous = roster.entries;
        try {
            roster.load(input);
            throw new AssertionError("invalid catalog accepted");
        } catch (IOException expected) {
            check(roster.entries == previous);
            check(roster.entries.size() == 3 && roster.find("角色甲［彩云］") == previous.get(0));
        }
    }

    private static String repeat(char c, int count) {
        char[] text = new char[count];
        Arrays.fill(text, c);
        return new String(text);
    }

    public static void main(String[] args) throws IOException {
        RunnerCatalog roster = new RunnerCatalog();
        check(roster.entries.size() == 2);
        for (int i = 0; i < 2; i++) {
            Entry e = roster.entries.get(i);
            check(e.id.equals(i == 0 ? "100601" : "100602"));
            check(e.label.equals(RunnerNames.presets()[i]));
            check(RunnerCatalog.title(e.label).equals(i == 0 ? "小栗帽［星光躍動］" : "小栗帽［奇蹟白星］"));
            check(roster.find(e.fullName) == e);
            check(e.costume.equals(i == 0 ? "星光躍動" : "奇蹟白星"));
            check(e.stars == -1 && !RunnerCatalog.owned(e.stars));
            check(roster.find(e.label) == e);
        }
        check(roster.find("　小栗帽 [星光跃动] (其他昵称)  ") == roster.entries.get(0));
        check(roster.find("小栗帽［奇跡白星］") == roster.entries.get(1));
        check(roster.find("小栗帽［奇迹白星］（聖誕帽）") == roster.entries.get(1));
        check(roster.find("小栗帽（圣诞帽）") == null && roster.find("圣诞帽") == null);
        check(!RunnerCatalog.owned(Integer.MIN_VALUE) && !RunnerCatalog.owned(Integer.MAX_VALUE));
        for (int stars = -2; stars <= 6; stars++)
            check(RunnerCatalog.owned(stars) == (stars >= 1 && stars <= 5));

        roster.load(new StringReader("\uFEFF" + FIRST + "\r\n" + SECOND + "\n" + THIRD + "\r\n"));
        check(roster.entries.size() == 3 && roster.find(RunnerNames.presets()[0]) == null);
        Entry first = roster.entries.get(0);
        check("900001".equals(first.id) && "角色甲".equals(first.name));
        check("彩云".equals(first.costume) && "云朵".equals(first.alias));
        check("角色甲［彩云］（云朵）".equals(first.label));
        check(RunnerCatalog.title(first.label).equals("角色甲［彩云］"));
        check(RunnerCatalog.title(roster.entries.get(1).label).equals("角色甲［晨星］"));
        check(RunnerCatalog.title("角色乙").equals("角色乙"));
        check(first.stars == 4 && RunnerCatalog.owned(first.stars));
        check(roster.entries.get(1).stars == 0 && roster.entries.get(2).stars == -1);
        check(roster.entries.get(2).alias.isEmpty() && "角色乙［彩云］".equals(roster.entries.get(2).label));
        for (String query : new String[]{"", "　", "900001", "角色甲", "彩云", "云朵", "晴空", "blue SKY", "ＢＬＵＥ"})
            check(first.matches(query));
        check(!first.matches(null) && !first.matches("晨星"));
        check(roster.find(first.label) == first && roster.find("角色甲[彩云]") == first);
        check(roster.find("角色甲［彩云］（旧昵称）") == first);
        check(roster.find("角色甲［晨星］") == roster.entries.get(1));
        check(roster.find("角色乙［彩云］") == roster.entries.get(2));
        for (String label : new String[]{null, "", "角色甲", "角色甲（云朵）", "云朵", "900001", "晴空",
                "角色甲［］", "角色甲［彩］", "角色乙［晨星］", "角色甲［彩云］其他", "角色甲［彩云]",
                "角色甲［彩云］［晨星］", "角色甲［彩云］\n", "角色甲［彩云］（坏", repeat('甲', 600)})
            check(roster.find(label) == null);
        try {
            roster.entries.clear();
            throw new AssertionError("catalog is mutable");
        } catch (UnsupportedOperationException expected) {
            check(roster.entries.size() == 3);
        }

        reject(roster, null);
        for (String invalid : new String[]{"", "\n", "\uFEFF", FIRST + "\n\n", "\n" + FIRST,
                FIRST + "\n" + SECOND + "\ninvalid", FIRST + "\n" + SECOND.replace("900002", "900001"),
                FIRST + "\n900002\t角色甲\t[彩云]\t新昵称\t\t0",
                "900011\t小栗帽\t奇蹟白星\t\t\t-1\n900012\t小栗帽\t奇迹白星\t别名\t\t0",
                FIRST.replace("900001", "12345"), FIRST.replace("900001", "1000001"),
                FIRST.replace("900001", "12345a"), FIRST.replace("900001", "９００００１"),
                FIRST.replace("角色甲", "　"), FIRST.replace("彩云", ""), FIRST.replace("彩云", "［］"),
                FIRST.replace("角色甲", "角色甲［乙］"), FIRST.replace("云朵", "别\u0000名"),
                FIRST.replace("晴空", "\uFFFD"), FIRST.replace("晴空", "晴\u202E空"),
                FIRST.replace("角色甲", repeat('甲', 81)), FIRST.replace("彩云", repeat('乙', 81)),
                FIRST.replace("云朵", repeat('丙', 81)), FIRST.replace("晴空", repeat('丁', 513)),
                FIRST + "\t", FIRST + "\textra", "900001\t角色甲\t彩云\t\t4",
                repeat('x', 1024 * 1024 + 1)})
            reject(roster, new StringReader(invalid));
        for (String stars : new String[]{"", "-2", "6", "1.5", "+1", "01", "-0", "３", "3 ", "abc"})
            reject(roster, new StringReader("900001\t角色甲\t彩云\t\t\t" + stars));

        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 2049; i++)
            many.append(900000 + i).append("\t角色甲\t衣装").append(i).append("\t\t\t1\n");
        reject(roster, new StringReader(many.toString()));
        reject(roster, new Reader() {
            private final StringReader prefix = new StringReader(FIRST + "\n");
            @Override public int read(char[] c, int offset, int n) throws IOException {
                int read = prefix.read(c, offset, n);
                if (read == -1) throw new IOException("simulated interruption");
                return read;
            }
            @Override public void close() {}
        });
        for (int stars = 1; stars <= 5; stars++) {
            roster.load(new StringReader("900004\t角色丙\t海风\t\t\t" + stars));
            check(roster.entries.size() == 1 && roster.find(first.label) == null);
            check(roster.find("角色丙［海风］").stars == stars);
        }
        System.out.println("RunnerCatalog OK " + checks);
    }
}
