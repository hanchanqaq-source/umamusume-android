package io.github.umafarm.local;

/** Only the final confirmation can identify a run. Input is NFKC-normalized by UraFrame. */
final class UraEntry {
    static final String TITLE=UraScenario.NORMAL.title;

    static boolean matches(String title,String mode,boolean selected,String runner,String outfit) {
        return matches(UraProfile.OGURI,title,mode,selected,runner,outfit);
    }
    static boolean matches(UraProfile profile,String title,String mode,boolean selected,String runner,String outfit) {
        return matches(UraScenario.NORMAL,profile,title,mode,selected,runner,outfit);
    }
    static boolean matches(UraScenario scenario,UraProfile profile,String title,String mode,
                           boolean selected,String runner,String outfit) {
        return scenario!=null && scenario.matches(title) && selected && "一般培育".equals(mode) &&
                profile!=null && profile.matches(runner,outfit);
    }

    static boolean naturalOnly(String before,String after,String prompt) {
        return fee(before,after,prompt)==15;
    }
    static int fee(String before,String after,String prompt) {
        if(before==null || after==null || prompt==null || !before.matches("[1-9][0-9]{0,2}") ||
                !after.matches("0|[1-9][0-9]{0,2}"))return 0;
        int delta=Integer.parseInt(before)-Integer.parseInt(after);
        if(delta!=15 && delta!=30)return 0;
        return prompt.matches("將消耗"+delta+"TP開始培育[·。.]?確定要繼續嗎\\?")?delta:0;
    }
}
