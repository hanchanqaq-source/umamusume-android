package io.github.umafarm.local;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

public final class ArenaFormTest {
    private static final String EXTRA = ",016:19700:ASABAAABAD";

    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static ArenaForm read(Path file, RegisteredTeam team, String text) throws Exception {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        return ArenaForm.load(file.getParent().toFile(), team);
    }

    public static void main(String[] args) throws Exception {
        StringBuilder book = new StringBuilder();
        StringBuilder roster = new StringBuilder("arena-team-v1\t2024-03-15\t285000\n");
        StringBuilder report = new StringBuilder("arena-form-v1\t5\t2024-03-15\t285000\n");
        for (int i = 0; i < 15; i++) {
            String id = String.format(Locale.ROOT, "%03d", i + 1);
            String name = "选手" + (i + 1) + "\t蓝色衣装";
            book.append(id).append('\t').append(name).append("\t18000\tASABAASBAD\t\t\t\t\t无标记\n");
            String row = ArenaLineup.GROUPS[i / 3] + "\t" + (i % 3 + 1) + "\t" + name
                    + "\t前列\t" + id + ":18000:ASABAASBAD" + (i == 0 ? EXTRA : "");
            roster.append(row).append('\n');
            report.append(row).append('\t').append(i / 3).append('\t')
                    .append(i % 3 == 0 ? i / 3 : 0).append('\t')
                    .append(i % 3 == 1 ? 3 : 0).append('\t')
                    .append(i % 3 == 2 ? 2 : 0).append('\n');
        }
        book.append("016\t选手1\t蓝色衣装\t19700\tASABAAABAD\t\t\t\t\t无标记\n");
        String text = report.toString();
        HallBook hall = HallBook.read(new StringReader(book.toString()));
        Path dir = Files.createTempDirectory("arena-form-");
        Path teamFile = dir.resolve("arena-team.tsv"), file = dir.resolve("arena-form.tsv");
        try {
            Files.write(teamFile, roster.toString().getBytes(StandardCharsets.UTF_8));
            RegisteredTeam team = RegisteredTeam.load(dir.toFile(), hall);
            check(team != null && team.slots[0].candidates.size() == 2, "registration");
            check(ArenaForm.load(dir.toFile(), team) == null, "missing file");
            ArenaForm form = read(file, team, text);
            check(form != null && form.rounds == 5 && Arrays.equals(form.wins, new int[]{0,1,2,3,4}),
                    "group order and zero wins");
            for (int i = 0; i < 15; i++) {
                check(form.first[i] == (i % 3 == 0 ? i / 3 : 0) && form.second[i] == (i % 3 == 1 ? 3 : 0)
                        && form.third[i] == (i % 3 == 2 ? 2 : 0), "slot order");
            }
            check(Arrays.equals(Files.readAllBytes(file), text.getBytes(StandardCharsets.UTF_8)), "read only");
            check(ArenaForm.load(null, team) == null && ArenaForm.load(dir.toFile(), null) == null, "no team");
            check(read(file, team, text.trim()) != null && read(file, team, text.replace("\n", "\r\n")) != null,
                    "line endings");
            Files.write(teamFile, roster.toString().replace(EXTRA, "").getBytes(StandardCharsets.UTF_8));
            RegisteredTeam changed = RegisteredTeam.load(dir.toFile(), hall);
            check(changed != null && ArenaForm.load(dir.toFile(), changed) == null, "same name and total, new IDs");
            for (String bad : new String[]{
                    "", text + "\n", text + text, text.substring(0, text.lastIndexOf("沙地")),
                    text.replace("v1", "v2"), text.replace("v1\t5", "v1\t0"), text.replace("v1\t5", "v1\t999999"),
                    text.replace("2024", "2025"), text.replace("285000", "285001"),
                    text.replace("短距离", "一哩"), text.replace("短距离\t1", "短距离\t2"),
                    text.replace("选手1\t", "选手10\t"), text.replace("蓝色衣装", "红色衣装"),
                    text.replace("前列", "领头"), text.replace("016:", "017:"), text.replace("19700", "19701"),
                    text.replace("ASABAAABAD", "ASABAASBAD"), text.replace(EXTRA, EXTRA + EXTRA),
                    text.replace(EXTRA, EXTRA + "\t0"), text.replace(EXTRA, EXTRA + "\r"),
                    text.replace("\t4\t4\t0\t0\n", "\t3\t4\t0\t0\n"), // conflicting group wins
                    text.replace("\t4\t4\t0\t0\n", "\t4\t3\t0\t0\n"), // gold sum
                    text.replace("\t4\t4\t0\t0\n", "\t4\t4\t1\t1\n"), // six places in five rounds
                    text.replace("\t0\t0\t0\t0\n", "\t0\t0\t3\t0\n"), // silver sum
                    text.replace("\t0\t0\t0\t0\n", "\t0\t0\t0\t4\n"), // bronze sum
                    text.replace("\t3\t0\n", "\t-1\t0\n"), text.replace("\t3\t0\n", "\t03\t0\n"),
                    text.replace("\t3\t0\n", "\t99999999999999999\t0\n")
            }) check(read(file, team, bad) == null, "bad arena form accepted");
            Files.write(file, new byte[65537]);
            check(ArenaForm.load(dir.toFile(), team) == null, "oversize");
            Files.write(file, new byte[]{(byte) 0xc3, (byte) 0x28});
            check(ArenaForm.load(dir.toFile(), team) == null, "bad UTF-8");
            System.out.println("Arena form registration binding, placement counts and validation OK");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(teamFile);
            Files.deleteIfExists(dir);
        }
    }
}
