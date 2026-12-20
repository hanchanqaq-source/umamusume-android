package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;
import static io.github.umafarm.local.ScenarioGuide.*;

/** Draft preferences for a race entrant or a future parent. No actions or account data. */
final class PlanTargets {
    static final String[] SURFACES = {"草地","沙地"};
    static final String[] JOBS = {"社团 · 读取库存", "传奇 · 核对碎片", "竞技场 · 已报名第 5 场快进"};
    static final String[] MODES = {"club","legend","stadium"};
    int extra = -1, surface, style = 4;
    int inheritanceStyle=-1, skillDistances;
    String unique="";
    String skills = "", manualPair = "", parents = "";

    static String template(int style,int distance) {
        String group=SkillGroups.EXAMPLES[style];
        if (distance<0 || distance>=4) return group;
        String type=new String[]{"短距離","一哩","中距離","長距離"}[distance];
        return group+"、"+type+"彎道○、"+type+"直線○";
    }

    int fitRating(boolean recommended,String traits,int goal,int filter,ScenarioBuilds build) {
        if (goal==ALL) return 0;
        boolean fits=goal==RACE ? fitsRace(traits,filter) : ScenarioBuilds.fits(traits,build.min,build.max);
        return (recommended ? 2 : 0)+(fits ? 1 : 0);
    }
    RaceDraft schedule = new RaceDraft(null);

    static int secondary(int primary, int second) {
        return second >= 0 && second < STATS.length && primary != second ? second : -1;
    }

    static String task(boolean daily, int index) {
        return !daily ? "run" : index >= 0 && index < MODES.length ? MODES[index] : "";
    }

    static int focus(int main, int second, int remaining) {
        if (main < 0 || main >= STATS.length || remaining < 1 || remaining > 99) return -1;
        return secondary(main,second) >= 0 && remaining % 3 == 0 ? second : main;
    }

    static int primary(int goal, int filter) {
        return goal == BLUE ? filter : goal == RACE ? 0 : -1;
    }

    int alternate(int goal, int filter) {
        // Starting suggestions for race preparation. Both choices are shown before saving.
        if (goal == RACE) return filter >= 2 ? 1 : 2;
        return goal == BLUE ? secondary(filter,extra) : -1;
    }

    String headline(int goal, int filter) {
        if (goal == BLUE) return "种马 · " + STATS[filter] + (extra < 0 ? "" : "＋" + STATS[extra]);
        if (goal == RACE) return "大赛马 · " + SURFACES[surface] + DISTANCE[filter] + " · " + SkillGroups.NAMES[style];
        return ScenarioGuide.title(goal,filter);
    }

    String recommendation(int goal, int filter) {
        int first = primary(goal,filter), next = alternate(goal,filter);
        return first < 0 ? "" : "主练" + STATS[first] + (next < 0 ? "" : " · 兼练" + STATS[next]);
    }

    static int initialDistance(String traits) {
        if (traits == null || traits.length() != 10) return 1;
        int best = 1;
        for (int d=0; d<4; d++)
            if ("SABCDEFG".indexOf(traits.charAt(d+2)) < "SABCDEFG".indexOf(traits.charAt(best+2))) best = d;
        return best;
    }

    boolean fitsRace(String traits, int distance) {
        return traits != null && traits.length() == 10 && distance >= 0 && distance < 4 &&
                "SAB".indexOf(traits.charAt(surface)) >= 0 && "SAB".indexOf(traits.charAt(2+distance)) >= 0 &&
                (style == 4 || "SAB".indexOf(traits.charAt(6+style)) >= 0);
    }

    List<ScenarioGuide> recommended(int goal, int filter) {
        List<ScenarioGuide> preferred = ScenarioGuide.choices(goal,filter);
        if (goal == BLUE && extra >= 0) preferred.retainAll(ScenarioGuide.choices(goal,extra));
        return preferred;
    }

    List<ScenarioGuide> ordered(int goal, int filter) {
        List<ScenarioGuide> out = new ArrayList<>(recommended(goal,filter));
        for (ScenarioGuide entry : ScenarioGuide.ordered(goal,filter)) if (!out.contains(entry)) out.add(entry);
        return out;
    }

    String prioritySkill() {
        return skills.trim().split("[、,，]",-1)[0].trim();
    }
}
