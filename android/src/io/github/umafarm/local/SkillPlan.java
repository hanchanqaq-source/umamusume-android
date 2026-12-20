package io.github.umafarm.local;

import java.util.LinkedHashMap;
import java.util.Map;

/** Editable shortlists. A unique inheritance goal never counts as a white-factor hit. */
final class SkillPlan {
    static final String[] CORE={
        "先鋒、打好基礎、領頭彎道○、領頭直線○、領頭的訣竅○",
        "正面對決、前列彎道○、前列直線○、前列的訣竅○",
        "居中超前姿勢、居中彎道○、居中直線○、十萬衝勁、居中的訣竅○",
        "直線一口氣、後追彎道○、後追直線○、後追的訣竅○",
        "彎道靈巧○、直線靈巧、豎起尾巴"
    };
    static final String[] NOTES={
        "「先發必勝」是上位技能，白因子看「先鋒」。「打好基礎」要求序盘发动多个技能。",
        "「正面對決」看终盘初段的位置。若前方站位不稳，先补前列速度。",
        "「居中超前姿勢」看终盘初段位置。「十萬衝勁」要有上坡。",
        "「直線一口氣」要看最后冲刺时的直线。终盘始于弯道时先核对路线。",
        "通用也要核对触发条件。「豎起尾巴」需要中盘发动多个技能。"
    };
    static final String COMMON="彎道靈巧○、直線靈巧、豎起尾巴、集中力、下坡靈巧、彎道回復○、直線回復";
    static final String YOUTH="青春點火．速度、青春點火．體能、青春點火．力量、青春點火．智慧、青春點火．意志";
    static final String[] UNIQUE={"釣魚×計謀","聖夜的奇蹟跑者！"};
    static final String[] DIST={"短距離","一哩","中距離","長距離"};

    static Map<String,String> parse(String value) {
        Map<String,String> set=new LinkedHashMap<>();
        for (String part:value.split("[、,，\\n]")) {
            String name=part.trim();
            if (!name.isEmpty()) set.putIfAbsent(SkillGroups.key(name),name);
        }
        return set;
    }

    static String join(String... groups) {
        return String.join("、",parse(String.join("、",groups)).values());
    }

    static String distance(int mask) {
        String result="";
        for (int i=0;i<4;i++) if ((mask & 1<<i)!=0)
            result=join(result,DIST[i]+"彎道○",DIST[i]+"直線○");
        return result;
    }

    static String recommended(int style,int mask) {
        return join(CORE[style],distance(mask),"彎道靈巧○、直線靈巧、豎起尾巴");
    }

    // The running strategy of the current race is independent of a future parent's wish list.
    static String inheritance(int style,int mask,boolean youth,String existing) {
        return join(CORE[style],distance(mask),COMMON,youth ? YOUTH : "",join(CORE),existing);
    }

    static String summary(String value) {
        Map<String,String> skills=parse(value);
        if (skills.isEmpty()) return "选择技能模板";
        return skills.values().iterator().next()+(skills.size()>1 ? " 等 "+skills.size()+" 项" : "");
    }
}
