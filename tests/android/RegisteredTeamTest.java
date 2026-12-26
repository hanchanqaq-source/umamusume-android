package io.github.umafarm.local;

import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class RegisteredTeamTest {
    private static final String STATS = "ASABAASBAD";
    private static final String FIRST = "001:18500:" + STATS;
    private static final String OTHER = "016:19200:BSABAASBAD";

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static String id(int n) {
        return String.format(Locale.ROOT, "%03d", n);
    }

    private static HallBook snapshot() throws Exception {
        StringBuilder text = new StringBuilder();
        for (int n = 1; n <= 15; n++)
            text.append(id(n)).append("\t角色").append(n).append("\t蓝色衣装\t18500\t")
                    .append(STATS).append("\t前列直線○\t1速\t3速\t\t无标记\n");
        text.append("016\t角色1\t蓝色衣装\t19200\tBSABAASBAD\t\t\t\t\t无标记\n");
        text.append("017\t角色1\t另一衣装\t22000\t").append(STATS).append("\t\t\t\t\t无标记\n");
        return HallBook.read(new StringReader(text.toString()));
    }

    private static String formation() {
        StringBuilder text = new StringBuilder("arena-team-v1\t2024-02-29\t282400\n");
        for (int i = 0; i < 15; i++) {
            text.append(ArenaLineup.GROUPS[i / 3]).append('\t').append(i % 3 + 1)
                    .append("\t角色").append(i + 1).append("\t蓝色衣装\t前列\t")
                    .append(id(i + 1)).append(":18500:").append(STATS);
            if (i == 0) text.append(',').append(OTHER);
            text.append('\n');
        }
        return text.toString();
    }

    private static RegisteredTeam load(Path file, HallBook hall, String text) throws Exception {
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        return RegisteredTeam.load(file.getParent().toFile(), hall);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("arena-local-");
        Path file = dir.resolve("arena-team.tsv");
        HallBook hall = snapshot();
        String text = formation();
        try {
            check(RegisteredTeam.load(dir.toFile(), hall) == null, "missing file");
            RegisteredTeam team = load(file, hall, text);
            check(team != null && team.slots.length == 15 && team.total == 282400 &&
                    team.date.equals("2024-02-29"), "reported total and date");
            RegisteredTeam.Slot first = team.slots[0];
            check(first.name.equals("角色1［蓝色衣装］") && first.role.equals("角色1") &&
                    first.style.equals("前列") && first.index == 0, "exact outfit and observed style");
            check(first.candidates.size() == 2 && team.find("殿堂001") == first &&
                    team.find("殿堂016") == first && team.find("殿堂017") == null &&
                    team.find(null) == null, "protect every candidate of the observed outfit");
            check(first.candidates.get(0).style() != 1 &&
                    first.gradeSummary.equals("草地待核对 · 短距离A · 前列B") &&
                    team.slots[14].gradeSummary.equals("沙地S · 一哩B · 前列B"),
                    "do not infer the registered tactic from training preferences");
            try {
                first.candidates.clear();
                throw new AssertionError("mutable candidate list");
            } catch (UnsupportedOperationException expected) { }
            check(load(file, hall, text.replace("\n", "\r\n")) != null &&
                    load(file, hall, text.trim()) != null, "line endings");
            check(RegisteredTeam.load(null, hall) == null && RegisteredTeam.load(dir.toFile(), null) == null &&
                    RegisteredTeam.load(dir.toFile(), new HallBook()) == null, "missing hall");
            for (String bad : new String[] {
                    "", text + "\n", text + text, text.substring(0, text.lastIndexOf("沙地")),
                    text.replace("v1", "v2"), text.replace("2024", "2023"),
                    text.replace("282400", "99999999"), text.replace("282400", "-1"),
                    text.replace("282400", "0"), text.replace("短距离", "长距离"),
                    text.replace("短距离\t1", "短距离\t2"), text.replace("前列", "通用"),
                    text.replace("前列", ""), text.replace("蓝色衣装", ""), text.replace("蓝色衣装", "蓝色"),
                    text.replace("角色1\t", "角色10\t"), text.replace("蓝色衣装", "蓝色衣装\u200b"),
                    text.replace(FIRST, "001:18501:" + STATS), text.replace(FIRST, "999:18500:" + STATS),
                    text.replace(OTHER, FIRST), text.replace(OTHER, "017:22000:" + STATS),
                    text.replace(OTHER, "016:19200:XSABAASBAD"), text.replace(OTHER, "016:19200:" + STATS),
                    text.replace(OTHER, ""), text.replace(FIRST + "," + OTHER, ""),
                    text.replace(OTHER, OTHER + "\textra"),
                    text.replace("角色2\t蓝色衣装\t前列\t002:18500:" + STATS,
                            "角色1\t另一衣装\t前列\t017:22000:" + STATS)
            }) check(load(file, hall, bad) == null, "malformed registration accepted");
            Files.write(file, new byte[32769]);
            check(RegisteredTeam.load(dir.toFile(), hall) == null, "oversize");
            Files.write(file, new byte[]{(byte)0xc3, (byte)0x28});
            check(RegisteredTeam.load(dir.toFile(), hall) == null, "malformed UTF-8");
            check(hall.entries.size() == 17 && hall.entries.get(0).race.rating == 18500, "hall changed");
            System.out.println("Registered team snapshot, ambiguity and validation OK");
        } finally {
            Files.deleteIfExists(file);
            Files.deleteIfExists(dir);
        }
    }
}
