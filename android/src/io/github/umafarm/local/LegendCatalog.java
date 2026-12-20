package io.github.umafarm.local;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** TW daily legend opponents through the 2026-07-23 release, newest groups first.
 *  Version IDs only. Do not infer access from the player's collection. See docs/V0.6.md. */
final class LegendCatalog {
    private LegendCatalog() {}

    private static final Set<String> OPEN = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "106501", "108501", "103301", "103101", "101502", "103401", "102002", "105701", "106102", "104201", "102602", "106901",
            "102501", "100602", "104801", "102102", "106701", "106801", "101002", "105301",
            "109801", "104601", "104401", "102402", "101902", "107801", "100302", "107201",
            "100901", "106401", "103901", "102201", "102801", "105101",
            "105801", "102101", "107401", "103001", "101302", "101601", "105001", "103201", "104001", "105901", "101201",
            "100601", "101101", "106001", "101901", "103701", "101801", "102301", "102001", "105601", "102601", "100501", "100401",
            "100701", "100201", "102701", "104501", "101501", "101301", "102401", "100301", "100801", "103501", "103801", "104101", "101001", "106101", "101701", "100101", "101401"
    )));

    static boolean available(String id) { return OPEN.contains(id); }
    static int size() { return OPEN.size(); }
}
