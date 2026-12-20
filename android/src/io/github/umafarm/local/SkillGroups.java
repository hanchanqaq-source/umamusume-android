package io.github.umafarm.local;

/** Proposed uses for unassigned icons. A skill factor must match by name, never by color or distance. */
final class SkillGroups {
    static final String[] NAMES = {"领头", "前列", "居中", "后追", "通用"};
    static final int[] ICONS = {5,12,10,13,11};
    static final String[] EXAMPLES = {
        "先鋒、領頭彎道○、領頭直線○", "正面對決、前列彎道○、前列直線○",
        "居中彎道○、居中直線○", "直線一口氣、後追彎道○、後追直線○",
        "良好場地○、集中力"
    };
    static final String[] NOTES = {
        "起跑时想补加速，先核对「先鋒」。学过金技能「先發必勝」也要另查实际结算出的白因子。",
        "优先检查前列的弯道和直线技能。正面對決还要核对目标距离。",
        "留意居中专用的弯道、直线技能，再按终盘位置补加速。",
        "想传「直線一口氣」时请单独指定它。终盘的直线路段也要适合这项技能。",
        "通用技能也要看触发条件。例如良好場地○需要合适的场地状态。"
    };

    static String key(String item) {
        return java.text.Normalizer.normalize(item.trim(),java.text.Normalizer.Form.NFKC)
                .replace('・','.').replace('·','.').replace('順','顺').replace('時','时').replace('針','针')
                .replace('補','补').replace('營','营').replace('養','养').replace('傾','倾').replace('愛','爱')
                .replace('開','开').replace('節','节').replace('驟','骤').replace('爭','争')
                .replace('萬','万').replace('衝','冲').replace('勁','劲').replace('勢','势')
                .replace('礎','础').replace('訣','诀').replace('竅','窍').replace('復','复')
                .replace('點','点').replace('體','体').replace('豎','竖').replace('◯','○').replace('彎','弯').replace('對','对')
                .replace('決','决').replace('覺','觉').replace('場','场').replace('賞','赏')
                .replace('靈','灵').replace('馬','马').replace('紀','纪').replace('東','东')
                .replace('長','长').replace('離','离').replace('線','线').replace('賽','赛')
                .replace('領','领').replace('頭','头').replace('後','后').replace('進','进')
                .replace('鋒','锋').replace('氣','气').replace('發','发').replace('勝','胜');
    }

    private static final java.util.Map<String,Integer> GROUPS = new java.util.HashMap<>();
    static {
        for (int i=0;i<NAMES.length;i++) {
            for (String s : EXAMPLES[i].split("、")) GROUPS.put(key(s),i);
            for (String s : SkillPlan.CORE[i].split("、")) GROUPS.put(key(s),i);
        }
        for (String s : SkillPlan.COMMON.split("、")) GROUPS.put(key(s),4);
    }

    static int group(String skill) {
        return GROUPS.getOrDefault(key(skill),-1);
    }

    static int coverage(java.util.Set<String> names,int style) {
        int general=0;
        int[] exclusive=new int[4];
        for (String name:names) {
            int g=group(name);
            if (g>=0 && g<4) exclusive[g]++;
            else general++;
        }
        if (style>=0 && style<4) return general+exclusive[style];
        int best=0;
        for (int count:exclusive) best=Math.max(best,count);
        return general+best;
    }

    static int forIcon(int icon) {
        for (int i = 0; i < ICONS.length; i++) if (ICONS[i] == icon) return i;
        return -1;
    }

    private SkillGroups() {}
}
