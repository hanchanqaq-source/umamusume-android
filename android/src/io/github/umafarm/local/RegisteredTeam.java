package io.github.umafarm.local;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** A local record of the five groups as seen in game. Never substitutes a suggested runner. */
final class RegisteredTeam {
    private static final int MAX_BYTES = 32768;
    final String date;
    final int total;
    final Slot[] slots;
    private final Map<String, Slot> bySerial = new HashMap<>();

    static final class Slot {
        final int index;
        final String role, name, style, gradeSummary;
        final List<ArenaLineup.Pick> candidates;

        private Slot(int index, String role, String name, int tactic, List<ArenaLineup.Pick> matches) {
            this.index = index;
            this.role = role;
            this.name = name;
            this.style = SkillGroups.NAMES[tactic];
            this.candidates = Collections.unmodifiableList(matches);
            int group = index / 3;
            gradeSummary = (group == 4 ? "沙地" : "草地") + grade(group == 4 ? 1 : 0)
                    + " · " + (group == 4 ? "一哩" : ArenaLineup.GROUPS[group]) + grade(group == 4 ? 3 : 2 + group)
                    + " · " + style + grade(6 + tactic);
        }

        // Report only evidence common to every compatible hall record.
        private String grade(int column) {
            char first = candidates.get(0).stats.charAt(column);
            for (ArenaLineup.Pick pick : candidates)
                if (pick.stats.charAt(column) != first) return "待核对";
            return String.valueOf(first);
        }
    }

    private RegisteredTeam(String date, int total, Slot[] slots) {
        this.date = date;
        this.total = total;
        this.slots = slots;
        for (Slot slot : slots)
            for (ArenaLineup.Pick pick : slot.candidates) bySerial.put(pick.serial, slot);
    }

    /** All plausible candidates must be protected, including ties. */
    Slot find(String serial) {
        return bySerial.get(serial);
    }

    /**
     * UTF-8 TSV header: arena-team-v1, ISO date, observed team total.
     * Then 15 rows in group order: group, position (1..3), role, outfit, actual
     * tactic, and comma-separated id:rating:aptitudes references into hall.tsv.
     * The team total is observed independently of individual ratings.
     */
    static RegisteredTeam load(File dir, HallBook hall) {
        if (dir == null || hall == null || hall.entries.size() < ArenaLineup.SLOTS) return null;
        File file = new File(dir, "arena-team.tsv");
        try {
            if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return null;
            long length = file.length();
            if (length < 1 || length > MAX_BYTES) return null;
            byte[] bytes = new byte[(int) length];
            try (FileInputStream in = new FileInputStream(file)) {
                int offset = 0;
                while (offset < bytes.length) {
                    int n = in.read(bytes, offset, bytes.length - offset);
                    if (n <= 0) return null;
                    offset += n;
                }
                if (in.read() != -1) return null;
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return parse(text, hall);
        } catch (IOException | SecurityException | DateTimeException ignored) {
            return null;
        }
    }

    private static RegisteredTeam parse(String text, HallBook hall) {
        text = text.replace("\r\n", "\n");
        if (text.endsWith("\n")) text = text.substring(0, text.length() - 1);
        if (text.indexOf('\r') >= 0) return null;
        String[] lines = text.split("\n", ArenaLineup.SLOTS + 2);
        if (lines.length != ArenaLineup.SLOTS + 1) return null;
        String[] header = lines[0].split("\t", 4);
        if (header.length != 3 || !"arena-team-v1".equals(header[0])
                || !header[1].matches("20[0-9]{2}-[0-9]{2}-[0-9]{2}")
                || !header[2].matches("[1-9][0-9]{0,6}")) return null;
        String date = LocalDate.parse(header[1]).toString();
        Map<String, ArenaLineup.Pick> available = new HashMap<>();
        for (HallBook.Entry entry : hall.entries)
            if (available.put(entry.id, entry.race) != null) return null;
        Set<String> roles = new HashSet<>();
        Slot[] slots = new Slot[ArenaLineup.SLOTS];
        for (int i = 0; i < slots.length; i++) {
            String[] fields = lines[i+1].split("\t", 7);
            if (fields.length != 6 || !fields[0].equals(ArenaLineup.GROUPS[i/3])
                    || !fields[1].equals(String.valueOf(i%3+1))
                    || !label(fields[2], 40) || !label(fields[3], 48)
                    || !roles.add(ParentPair.key(fields[2]))) return null;
            int tactic = 0;
            while (tactic < 4 && !SkillGroups.NAMES[tactic].equals(fields[4])) tactic++;
            if (tactic == 4) return null;
            String name = RunnerNames.display(fields[2], fields[3], "");
            if (!name.equals(fields[2] + "［" + fields[3] + "］")) return null;
            List<ArenaLineup.Pick> candidates = new ArrayList<>();
            // Removing a reference also rejects duplicates within a single position.
            for (String ref : fields[5].split(",", available.size()+1)) {
                String[] parts = ref.split(":", 4);
                if (parts.length != 3 || !parts[0].matches("[0-9]{3,4}")) return null;
                ArenaLineup.Pick pick = available.remove("殿堂" + parts[0]);
                if (pick == null || !fields[2].equals(pick.role) || !name.equals(pick.name)
                        || !parts[1].equals(Integer.toString(pick.rating))
                        || !parts[2].matches("[SABCDEFG]{10}") || !parts[2].equals(pick.stats)) return null;
                candidates.add(pick);
            }
            if (candidates.isEmpty()) return null;
            slots[i] = new Slot(i, fields[2], name, tactic, candidates);
        }
        return new RegisteredTeam(date, Integer.parseInt(header[2]), slots);
    }

    private static boolean label(String text, int max) {
        return !text.isEmpty() && text.length() <= max && text.equals(text.trim())
                && !text.matches("(?s).*[|\\p{C}\\p{Zl}\\p{Zp}�].*");
    }
}
