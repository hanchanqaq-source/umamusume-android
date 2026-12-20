package io.github.umafarm.local;

/** Side-effect-free policy. A missing cost or a mismatched balance always vetoes a start. */
final class Rules {
    static boolean ura(String name) {
        return name.matches("新[設设]立!URA[決决][勝胜]系列[賽赛]");
    }
    static boolean cost(String sentence) {
        return sentence.matches("[將将]消耗15TP[開开]始培育[。·.,，]?[確确]定要[繼继]?[續续][嗎吗]?\\?");
    }
    static String veto(String tab, String action, String cancel, String sentence,
                         String charge,String before,String after) {
        // Traditional 練 is occasionally omitted by the recognition model in both labels.
        if (!tab.matches("自主[訓训][練练]?培育")) return "自主模式";
        if (!action.matches("[開开]始自主[訓训][練练]?培育!")) return "开始按钮";
        if (!"取消".equals(cancel)) return "取消按钮";
        if (!cost(sentence)) return "开局费用说明";
        if (!"15TP".equals(charge)) return "15 TP 价格";
        if (!before.matches("[1-9][0-9]{1,2}") || !after.matches("0|[1-9][0-9]{0,2}")) return "TP 余额";
        return Integer.parseInt(before) - Integer.parseInt(after) == 15 ? "" : "TP 变化";
    }
    static int risk(String label) {
        if (!label.matches("失[敗败]率(0|[1-9][0-9]?|100)%")) return -1;
        return Integer.parseInt(label.substring(3,label.length()-1));
    }
    static int target(String focus) {
        switch (focus) {
            case "speed": return 0;
            case "stamina": return 1;
            case "power": return 2;
            case "guts": return 3;
            case "wisdom": return 4;
            default: return -1;
        }
    }
    static boolean canCommit(int turns,int energy,int minimum,int risk,int ceiling) {
        return turns > 1 && turns <= 99 && minimum>=10 && minimum<=80 &&
                energy>=minimum && energy<=100 && risk>=0 && risk<=ceiling && ceiling<=30;
    }
}
