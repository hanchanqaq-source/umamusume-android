package io.github.umafarm.local;

/** Shared display labels. Only a person's explicit choice supplies a costume. */
public final class RunnerNames {
    private RunnerNames() {}

    public static String[] presets() {
        return new String[]{
                display("小栗帽", "星光躍動", "原皮"),
                display("小栗帽", "奇蹟白星", "圣诞帽")
        };
    }

    public static String display(String name, String costume, String alias) {
        String full = clean(name);
        if (full.isEmpty()) return "";
        String outfit = unwrap(clean(costume), "［］", "[]");
        String shortName = unwrap(clean(alias), "（）", "()");
        if ("小栗帽".equals(full)) {
            if (outfit.matches("星光[躍跃][動动]")) outfit = "星光躍動";
            if (outfit.matches("奇[蹟跡迹]白星")) outfit = "奇蹟白星";
            if (shortName.matches("[聖圣][誕诞]帽")) shortName = "圣诞帽";
        }
        return full + (outfit.isEmpty() ? "" : "［" + outfit + "］")
                + (shortName.isEmpty() ? "" : "（" + shortName + "）");
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace('　', ' ').trim();
    }

    private static String unwrap(String value, String wide, String narrow) {
        if (value.length() < 2) return value;
        String ends = "" + value.charAt(0) + value.charAt(value.length() - 1);
        return wide.equals(ends) || narrow.equals(ends)
                ? clean(value.substring(1, value.length() - 1)) : value;
    }
}
