package io.github.umafarm.local;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;

/** Confirmed complete rounds for this exact registration. Counts belong to slots, not candidate IDs. */
final class ArenaForm {
    final int rounds;
    final int[] wins = new int[ArenaLineup.GROUPS.length];
    final int[] first = new int[ArenaLineup.SLOTS];
    final int[] second = new int[ArenaLineup.SLOTS];
    final int[] third = new int[ArenaLineup.SLOTS];

    private ArenaForm(int rounds) {
        this.rounds = rounds;
    }

    // Header: arena-form-v1, rounds, team date, team total. Each subsequent row repeats
    // the six registration fields followed by group wins, first, second and third.
    static ArenaForm load(File dir, RegisteredTeam team) {
        if (dir == null || team == null) return null;
        File file = new File(dir, "arena-form.tsv");
        try {
            if (!Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS)) return null;
            long length = file.length();
            if (length < 1 || length > 65536) return null;
            byte[] bytes = new byte[(int) length];
            try (DataInputStream in = new DataInputStream(new FileInputStream(file))) {
                in.readFully(bytes);
                if (in.read() != -1) return null;
            }
            String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            return parse(text, team);
        } catch (IOException | SecurityException | NumberFormatException ignored) {
            return null;
        }
    }

    private static ArenaForm parse(String text, RegisteredTeam team) {
        text = text.replace("\r\n", "\n");
        if (text.endsWith("\n")) text = text.substring(0, text.length() - 1);
        String[] lines = text.split("\n", ArenaLineup.SLOTS + 2);
        if (lines.length != ArenaLineup.SLOTS + 1) return null;
        String[] header = lines[0].split("\t", 5);
        if (header.length != 4 || !"arena-form-v1".equals(header[0])
                || !team.date.equals(header[2]) || !String.valueOf(team.total).equals(header[3])) return null;
        int rounds = count(header[1]);
        if (rounds == 0) return null;
        ArenaForm result = new ArenaForm(rounds);
        int gold = 0, silver = 0, bronze = 0;
        for (int i = 0; i < ArenaLineup.SLOTS; i++) {
            int group = i / 3;
            RegisteredTeam.Slot slot = team.slots[i];
            String[] row = lines[i + 1].split("\t", 11);
            if (row.length != 10 || slot == null || slot.index != i
                    || !ArenaLineup.GROUPS[group].equals(row[0]) || !String.valueOf(i % 3 + 1).equals(row[1])
                    || !slot.role.equals(row[2]) || !slot.name.equals(row[2] + "［" + row[3] + "］")
                    || !slot.style.equals(row[4]) || !matches(row[5], slot)) return null;
            int wins = count(row[6]);
            if (wins > rounds) return null;
            if (i % 3 == 0) {
                result.wins[group] = wins;
                gold = silver = bronze = 0;
            } else if (result.wins[group] != wins) return null;
            result.first[i] = count(row[7]);
            result.second[i] = count(row[8]);
            result.third[i] = count(row[9]);
            if (result.first[i] + result.second[i] + result.third[i] > rounds) return null;
            gold += result.first[i];
            silver += result.second[i];
            bronze += result.third[i];
            if (i % 3 == 2 && (gold != wins || silver > rounds || bronze > rounds)) return null;
        }
        return result;
    }

    private static boolean matches(String refs, RegisteredTeam.Slot slot) {
        StringBuilder expected = new StringBuilder();
        for (ArenaLineup.Pick pick : slot.candidates) {
            if (expected.length() != 0) expected.append(',');
            expected.append(pick.serial.substring("殿堂".length())).append(':')
                    .append(pick.rating).append(':').append(pick.stats);
        }
        return expected.toString().equals(refs);
    }

    private static int count(String value) {
        if (!value.matches("0|[1-9][0-9]{0,4}")) throw new NumberFormatException();
        return Integer.parseInt(value);
    }
}
