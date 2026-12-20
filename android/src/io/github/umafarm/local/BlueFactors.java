package io.github.umafarm.local;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** A family contains exactly three blue factors, each 1–3 stars of one attribute. */
final class BlueFactors {
    private static final String STATS = "速耐力毅智";
    private static final Pattern PART = Pattern.compile("([1-9])([速耐力毅智])|([速耐力毅智])([1-9])");
    int total;
    int[] values;

    static BlueFactors parse(String text) {
        BlueFactors out = new BlueFactors();
        if (text.matches("[1-9]")) {
            out.total = Integer.parseInt(text);
            return out;
        }
        String compact = text.replace("速度","速").replace("耐力","耐").replace("力量","力")
                .replace("毅力","毅").replace("智力","智").replace("根性","毅")
                .replace("持久力","耐").replace("意志力","毅").replace(" ","");
        if (compact.isEmpty() || compact.length() > 12) return null;
        Matcher m = PART.matcher(compact);
        out.values = new int[5];
        int pos = 0;
        while (pos < compact.length()) {
            m.region(pos,compact.length());
            if (!m.lookingAt()) return null;
            boolean numberFirst = m.group(1) != null;
            int n = Integer.parseInt(m.group(numberFirst ? 1 : 4));
            int index = STATS.indexOf(m.group(numberFirst ? 2 : 3));
            if (out.values[index] > 0) return null;
            out.values[index] = n;
            out.total += n;
            pos = m.end();
            if (pos < compact.length() && "+、·,".indexOf(compact.charAt(pos)) >= 0)
                if (++pos == compact.length()) return null;
        }
        return out.total > 9 ? null : out;
    }

    static boolean valid(BlueFactors self, BlueFactors family) {
        if (self == null || family == null || self.total > 3 ||
                family.total < self.total+2 || family.total > self.total+6) return false;
        for (int i = 0; i < 5; i++) {
            if (self.values != null && self.values[i] != self.total) continue;
            if (family.values == null) return true;
            int slots = 0;
            for (int j = 0; j < 5; j++) {
                int stars = family.values[j] - (i == j ? self.total : 0);
                if (stars < 0) { slots = 3; break; }
                slots += (stars+2)/3;
            }
            if (slots <= 2) return true;
        }
        return false;
    }

    String label() {
        if (values == null) return total + "蓝";
        StringBuilder s = new StringBuilder();
        for (int n = 9; n > 0; n--) {
            for (int i = 0; i < values.length; i++)
                if (values[i] == n) s.append(n).append(STATS.charAt(i));
        }
        return s.toString();
    }
}
