package io.github.umafarm.local;

/** Optional end-of-run spending and a separate review of actual white
 * factors. A skill learned in a run is never itself proof of a factor. */
final class UraSeedSkills {
    private UraSeedSkills() {}

    // Only fill the remaining budget, after the existing race and goal lists.
    static int extra(String name) {
        String value=SkillGroups.key(name).replaceFirst("[○〇]$","");
        switch(value) {
            case "尾段加速": return 55;
            case "顺时针": case "逆时针": case "主要距离": return 50;
            case "青春点火.速度": case "青春点火.力量": case "青春点火.智慧":
            case "青春点火.体能": case "青春点火.意志": return 45;
            case "伏兵": case "非主要距离": return 40;
            default: return 0;
        }
    }

    // 2 = appropriate to this style/distance, 1 = general, 0 = no evidence.
    // Exclude race and scenario rows, awakened names and unrelated styles.
    static int fit(String name,int style,int mask) {
        String token=SkillGroups.key(name).replaceFirst("[○〇]$","");
        if(token.equals("探求心"))return style==1 && mask==4 ? 2 : 0;
        if(token.equals("补充营养"))return style==1 ? 2 : 0;
        int g=SkillGroups.group(token);
        if(g<0)g=SkillGroups.group(token+"○");
        if(g==4 || token.equals("滑流") || token.equals("尾段加速"))return 1;
        if(g>=0)return g==style ? 2 : 0;
        for(int i=0;i<SkillPlan.DIST.length;i++) {
            String prefix=SkillGroups.key(SkillPlan.DIST[i]);
            if(token.equals(prefix+"弯道") || token.equals(prefix+"直线"))
                return mask==(1<<i) ? 2 : 0;
        }
        return 0;
    }
}
