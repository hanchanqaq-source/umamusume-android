package io.github.umafarm.local;

/** Synthetic item names, counts and manual confirmations. No Android runtime required. */
public final class ClubRequestTest {
    private static int checks;

    private static void check(boolean ok, String message) {
        checks++;
        if (!ok) throw new AssertionError(message);
    }

    private static void reject(Runnable action) {
        try { action.run(); }
        catch (IllegalArgumentException e) {
            check(!e.getMessage().isEmpty(), "missing input hint");
            return;
        }
        throw new AssertionError("malformed input accepted");
    }

    private static ClubRequest defaults(String rows, String last) {
        return ClubRequest.suggest(rows, "", ClubRequest.DEFAULT_GAP, ClubRequest.DEFAULT_ROTATE, last);
    }

    public static void main(String[] args) {
        String stock = "甲 0\n乙 3\n丙 -\n丁 0\n戊 0";
        check(defaults(stock, "").item.equals("甲"), "first minimum");
        check(defaults(stock, "甲").item.equals("丁"), "skip higher and disabled");
        check(defaults(stock, "乙").item.equals("丁"), "resume after previous non-minimum");
        check(defaults(stock, "丙").item.equals("丁"), "previous now disabled");
        check(defaults(stock, "丁").item.equals("戊"), "next tied item");
        check(defaults(stock, "戊").item.equals("甲"), "wrap");
        check(defaults(stock, "已删除").item.equals("甲"), "missing previous");
        check(defaults("甲 10\n乙 11", "甲").item.equals("甲"), "strict single minimum");
        check(ClubRequest.suggest(stock, "", 0, false, "甲").item.equals("甲"), "fixed order");
        check(ClubRequest.suggest(stock, " 乙 ", 0, true, "甲").item.equals("乙"), "preferred");
        check(ClubRequest.suggest(stock, "丙", 0, true, "").item.isEmpty(), "disabled preferred");
        check(ClubRequest.suggest(stock, "缺", 0, true, "").item.isEmpty(), "missing preferred");
        check(defaults("", "").item.isEmpty(), "empty");
        check(defaults("甲 -\n乙 -", "").item.isEmpty(), "none available");

        String near = "甲 13\n乙 12\n丙 10";
        check(ClubRequest.suggest(near, "", 2, true, "").item.equals("乙"), "inclusive range");
        check(ClubRequest.suggest(near, "", 2, true, "乙").item.equals("丙"), "rotate near");
        check(ClubRequest.suggest(near, "", 2, false, "乙").item.equals("乙"), "fixed near");
        check(ClubRequest.suggest(near, "", 1, true, "").item.equals("丙"), "outside range");
        check(ClubRequest.suggest("甲 2147483647\n乙 2147483646", "", 2, true, "")
                .item.equals("甲"), "range overflow");
        check(ClubRequest.parseGap("　") == 0 && ClubRequest.parseGap("２") == 2, "gap input");
        check(defaults("甲　３\r\n\r\n乙 乙\t０\n丙,5\n丁，1", "").item.equals("乙 乙"), "two columns");
        for (String bad : new String[]{"甲", "甲 -1", "甲 1.5", "甲 a", "甲 2147483648",
                "甲 1\n甲 2", "甲 -\n 甲　1", "甲\t2\t3", "甲 2 3", "\t0", "甲\t"})
            reject(() -> defaults(bad, ""));
        reject(() -> ClubRequest.parseGap("-1"));
        String partial = "優勝錦旗第1行？ 1\n甲 5";
        ClubRequest unknown = defaults(partial, "");
        check(unknown.item.isEmpty() && unknown.reason.contains("第1行")
                && !unknown.confirm(unknown.id, true), "unconfirmed minimum");
        check(ClubRequest.suggest(partial, "優勝錦旗第1行？", 0, true, "").item.isEmpty(), "unconfirmed pin");
        check(ClubRequest.suggest(partial, "甲", 0, true, "").item.equals("甲"), "known pin with unknown row");
        check(defaults(partial + "\n乙 0", "").item.equals("乙"), "known lower item");
        reject(() -> ClubRequest.parseGap("1.5"));
        reject(() -> ClubRequest.suggest(stock, "", -1, true, ""));

        ClubRequest unavailable = ClubRequest.suggest(stock, "丙", 0, true, "");
        check(!unavailable.confirm(unavailable.id, true), "recorded unavailable");
        ClubRequest first = defaults(stock, "");
        ClubRequest current = defaults(stock, "");
        check(!first.confirm(current.id, true), "stale preview");
        check(!current.confirm(current.id, false), "failed request counted");
        check(current.item.equals(first.item), "preview advanced rotation");
        check(current.confirm(current.id, true), "manual success");
        check(!current.confirm(current.id, true), "repeated manual success");
        check(!first.confirm("", true), "consumed pending id");
        check(defaults(stock, current.item).item.equals("丁"), "rotation after success");
        System.out.println("ClubRequestTest passed: " + checks + " checks");
    }
}
