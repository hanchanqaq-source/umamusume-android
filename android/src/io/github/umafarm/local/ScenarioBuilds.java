package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;

/** Reference decks and starting milestones, not account data or measured ceilings. */
final class ScenarioBuilds {
    final int min, max;
    final String style, special, examples, focus;
    final int[] types = new int[6];

    private ScenarioBuilds(int min, int max, String style, String slots, String special, String examples, String focus) {
        this.min = min;
        this.max = max;
        this.style = style;
        this.special = special;
        this.examples = examples;
        this.focus = focus;
        for (int i = 0; i < types.length; i++) types[i] = slots.charAt(i) - '0';
    }

    static ScenarioBuilds forBook(String id, int route) {
        switch (id) {
            case "ura": return new ScenarioBuilds(0,0,"短距离入门","000445","桐生院葵",
                    "速 · 北部玄駒、神鷹、真機伶\n智 · 青雲天空、美麗週日",
                    "先把队友羁绊练起来，后期集中练速度和智力。出赛距离会影响决赛分组。");
            case "aoharu": return new ScenarioBuilds(1,1,"一哩 · 队伍训练","004445","樫本理子",
                    "速 · 北部玄駒、待兼福來\n智 · 美妙姿勢、千明代表、小栗帽",
                    "优先多人青春特训，靠智力训练缓解体力压力。队伍赛前检查各距离人选。");
            case "climax":
                if (route == ClimaxCalendar.LONG)
                    return new ScenarioBuilds(1,3,"一哩至长距离 · 历战","001445","樫本理子",
                            "速 · 待兼福來、成田路\n耐 · 超級小溪\n智 · 美妙姿勢、優秀素質",
                            "看比赛加成，长距离前补耐力和回复。留体力给目标 GⅠ，疲劳就减备选赛。");
                return new ScenarioBuilds(route == ClimaxCalendar.SHORT ? 0 : 1,
                        route == ClimaxCalendar.SHORT ? 1 : 2, ClimaxCalendar.title(route)+" · 历战","004445","樫本理子",
                        "速 · 北部玄駒、重砲\n智 · 優秀素質、美妙姿勢、成田大進",
                        "优先比赛加成。用智力训练恢复体力，空档补速度和力量，夏季集训练短板。");
            case "live": return new ScenarioBuilds(1,1,"一哩 · 友情训练","000445","明亮光暈",
                    "速 · 北部玄駒、愛麗速子、大樹快車\n智 · 美妙姿勢、千明代表",
                    "前期铺羁绊，友情训练攒表演点。演唱会前补缺少的点数，优先解锁歌曲。");
            case "masters": return new ScenarioBuilds(1,2,"一哩至中距离","002446","身兼指導者的始祖們",
                    "速 · 北部玄駒、大樹快車\n力 · 米浴\n智 · 美妙姿勢、千明代表",
                    "按下一次需要的睿智收集碎片。力量训练兼顾耐力，多人友情时集中强化。");
            case "arc": return new ScenarioBuilds(2,3,"中长距离 · 远征","000145","佐岳鳴",
                    "速 · 神鷹、丸善斯基、北部玄駒\n耐 · 萬籟爭鳴\n智 · 曼哈頓咖啡",
                    "前期多找远征成员，远征前补耐力。到法国后先处理适应性，集中训练。");
            case "uaf": return new ScenarioBuilds(2,2,"中距离 · 竞技训练","001345","都留岐涼花",
                    "速 · 神鷹、北部玄駒\n耐 · 超級小溪\n毅 · 春烏菈菈\n智 · 目白拉茉奴",
                    "训练优先同色联动，大会前补竞技等级落后的项目。留商量次数给高收益回合。");
            case "food": return new ScenarioBuilds(0,1,"短距离至一哩","002345","秋川理事長",
                    "速 · 北部玄駒、神鷹\n力 · 米浴\n毅 · 春烏菈菈\n智 · 目白拉茉奴",
                    "友情训练收菜。试吃会前攒料理点，夏季集训做菜配合高收益训练。");
            case "mecha": return new ScenarioBuilds(3,3,"长距离 · 补耐力","001124","",
                    "速 · 北部玄駒、神鷹\n耐 · 超級小溪、萬籟爭鳴\n力 · 米浴\n智 · 曼哈頓咖啡",
                    "优先带齿轮的训练，考核前补研究总等级。过载留给多人训练，长距离优先保耐力。");
            case "legends": return new ScenarioBuilds(2,2,"中距离 · 传说路线","001246","體現傳說之人",
                    "速 · 北部玄駒、神鷹\n耐 · 超級小溪\n力 · 米浴\n智 · 目白拉茉奴",
                    "优先积累主路线指引，按缺少的属性选心得，用外出补缺口。");
            case "island": return new ScenarioBuilds(2,2,"中距离 · 均衡训练","001245","塔可拜茵",
                    "速 · 北部玄駒、神鷹\n耐 · 超級小溪\n力 · 米浴\n智 · 目白拉茉奴",
                    "按短板建设施，多人友情时用岛训练。采用双速参考，实际按版本和卡池调整。");
            default: throw new IllegalArgumentException("Unknown scenario");
        }
    }

    static boolean fits(String traits, int min, int max) {
        if (traits == null || traits.length() != 10 || min < 0 || min > max || max > 3) return false;
        if ("SAB".indexOf(traits.charAt(0)) < 0) return false;
        for (int i = min; i <= max; i++)
            if ("SAB".indexOf(traits.charAt(i+2)) < 0) return false;
        return true;
    }

    static String traitsText(String s) {
        if (s == null || s.length() != 10) return "初始适性待核对，请以游戏内显示为准。";
        return "草地 " + s.charAt(0) + "  沙地 " + s.charAt(1) + "　短 " + s.charAt(2) +
                "  一哩 " + s.charAt(3) + "  中 " + s.charAt(4) + "  长 " + s.charAt(5);
    }

    /** Retain the scenario specialist. Fill a missing target from a duplicated stat slot. */
    int[] adjusted(int primary, int extra) {
        int[] result = types.clone();
        int[] counts = new int[SupportPool.TYPES.length];
        for (int t : result) counts[t]++;
        for (int wanted : new int[]{primary,extra}) {
            if (wanted < 0 || wanted > 4 || counts[wanted] > 0) continue;
            int swap = -1;
            for (int i=result.length-1; i>=0; i--) {
                int type = result[i];
                if (type >= 5 || counts[type] <= 1) continue;
                if (swap < 0 || counts[type] > counts[result[swap]]) swap = i;
            }
            if (swap < 0) continue;
            counts[result[swap]]--;
            result[swap] = wanted;
            counts[wanted]++;
        }
        return result;
    }

    String deck() { return deck(types); }

    static String deck(int[] types) {
        List<String> result = new ArrayList<>();
        for (int t = 0; t < SupportPool.TYPES.length; t++) {
            int count = 0;
            for (int n : types) if (n == t) count++;
            if (count > 0) result.add(SupportPool.TYPES[t] + "×" + count);
        }
        return String.join("　",result);
    }

    String targets(int goal, int filter) {
        return targets(goal,filter,-1);
    }

    String targets(int goal, int filter, int extra) {
        int distance = goal == ScenarioGuide.RACE ? filter : max;
        int[] values=milestones(distance,goal,filter,extra);
        List<String> out = new ArrayList<>();
        for (int i=0; i<5; i++) out.add(ScenarioGuide.STATS[i] + " " + values[i]);
        return String.join("　",out);
    }

    static int[] milestones(int distance,int goal,int filter,int extra) {
        // Staged practice goals, deliberately separate from game caps and win predictions.
        int[][] checkpoints = {{1100,450,900,400,700},{1100,600,900,400,700},
                {1100,800,850,450,650},{1100,1000,800,450,600}};
        int[] values = checkpoints[distance].clone();
        if (goal == ScenarioGuide.BLUE) {
            values[filter] = 1100;
            if (PlanTargets.secondary(filter,extra) >= 0) values[extra] = 1100;
        }
        return values;
    }
}
