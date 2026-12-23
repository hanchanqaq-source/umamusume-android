package io.github.umafarm.local;

/** Only the final confirmation can identify a run. Input is NFKC-normalized by UraFrame. */
final class UraEntry {
    static final String TITLE="新設立!URA決勝系列賽";

    static boolean matches(String title,String mode,boolean selected,String runner,String outfit) {
        return TITLE.equals(title) && selected && "一般培育".equals(mode) &&
                "小栗帽".equals(runner) && "[星光躍動]".equals(outfit);
    }

    static boolean naturalOnly(String before,String after,String prompt) {
        return before.matches("[0-9]{1,3}") && after.matches("[0-9]{1,3}") &&
                Integer.parseInt(before)-Integer.parseInt(after)==15 &&
                prompt.startsWith("將消耗15TP開始培育");
    }
}
