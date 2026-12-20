package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;

/** Editorial shortlist for the eleven TW scenarios. No outcome probabilities. */
final class ScenarioGuide {
    static final String[] GOALS = {"全部剧本", "大赛马", "种马 · 蓝因子", "种马 · 剧本白因子", "种马 · 比赛履历", "日常周回"};
    static final String[] DISTANCE = {"短距离", "一哩", "中距离", "长距离"};
    static final String[] STATS = {"速度", "耐力", "力量", "毅力", "智力"};
    static final int ALL = 0, RACE = 1, BLUE = 2, WHITE = 3, HISTORY = 4, DAILY = 5;
    private static final int S = 1, T = 2, P = 4, G = 8, W = 16, FIVE = 31;
    private static final int SHORT = 1, MILE = 2, MID = 4, LONG = 8, ANY = 15;
    final String id, name, use, tip;
    private final int distance, training, inheritance;
    private final boolean variants;

    private ScenarioGuide(String id, String name, String use, String tip,
                          int distance, int training, int inheritance, boolean variants) {
        this.id = id;
        this.name = name;
        this.use = use;
        this.tip = tip;
        this.distance = distance;
        this.training = training;
        this.inheritance = inheritance;
        this.variants = variants;
    }

    // Training tags are shortlist preferences. White tags describe inheritance effects only.
    private static final ScenarioGuide[] BOOKS = {
        new ScenarioGuide("ura", "URA 决胜系列赛", "日常 · 入门", "按角色目标推进。最终赛距离受出赛履历影响。", 0, 0, S|T, false),
        new ScenarioGuide("aoharu", "青春杯", "种马 · 力智补强", "围绕队伍训练和魂爆发，兼顾队伍赛。", 0, 0, P|W, false),
        new ScenarioGuide("climax", "巅峰杯 · Make a new track!!", "种马 · 多场 GⅠ", "可自排赛程。按双亲共同胜场规划，连战前留意体力和状态，单局偏长。", 0, 0, T|G, false),
        new ScenarioGuide("live", "繁星演唱会", "种马 · 速毅补强", "以训练收集表演点数，换歌、叠友情训练收益。", 0, 0, S|G, false),
        new ScenarioGuide("masters", "顶尖大师赛", "种马 · 速力补强", "组合知识碎片，配合女神睿智集中训练。", 0, 0, S|P, false),
        new ScenarioGuide("arc", "L’Arc 计划", "日常 · 较短周回", "以远征和凯旋门为主。需要完整第三年秋季赛程时改选巅峰杯。", 0, 0, T|P, false),
        new ScenarioGuide("uaf", "U.A.F. Ready GO!", "大赛 · 一哩 / 中距离", "用商量协调训练颜色，兼顾各项竞技等级和大会。", MILE|MID, S|P, S|P|G, true),
        new ScenarioGuide("food", "大丰食祭", "大赛 · 短距离 / 一哩", "料理配合友情训练，适合拉力量、毅力。耐力上限偏低，长距离另选。", SHORT|MILE, S|P|G, FIVE, true),
        new ScenarioGuide("mecha", "奔跑吧！机械赛马娘", "大赛 · 中 / 长距离", "用研究和改装强化训练，优先补足长距离耐力。", MID|LONG, T, FIVE, true),
        new ScenarioGuide("legends", "The Twinkle Legends", "大赛 · 通用 / 种马 · 力毅", "围绕传说路线和心得安排训练，按赛道补技能。", ANY, P|G|W, P|G, false),
        new ScenarioGuide("island", "欢迎来到无人岛", "大赛 · 通用 / 种马 · 耐智", "按目标属性规划设施并检查剧本友人，适合定向补短板。", ANY, FIVE, T|W, false)
    };

    String white() {
        StringBuilder out = new StringBuilder();
        for (int i=0; i<STATS.length; i++) {
            if ((inheritance & (1 << i)) == 0) continue;
            if (out.length() > 0) out.append(variants ? " / " : "＋");
            out.append(STATS[i]);
        }
        return variants ? out + " 中一项＋技能点" : out.toString();
    }

    static String[] filters(int goal) {
        if (goal == RACE) return DISTANCE.clone();
        if (goal == BLUE || goal == WHITE) return STATS.clone();
        return new String[0];
    }

    static String explanation(int goal) {
        switch (goal) {
            case RACE: return "按目标距离列出专向和通用剧本。还要核对场地、跑法、支援卡和赛道技能。";
            case BLUE: return "按方便堆目标属性的方向筛选。优先争取 1100 以上，蓝因子类型和星级仍有随机性。";
            case WHITE: return "按继承时可能增加的属性筛选。多种分支只能获得其中对应的效果，掉落有随机性。";
            case HISTORY: return "对照预定双亲的共同 GⅠ 胜场选赛，先看适性，再排比赛。";
            case DAILY: return "优先流程简单或回合较少的路线。自主训练是否开放以游戏为准。";
            default: return "共 11 个剧本。按用途和属性选看建议，再点剧本了解玩法和继承效果。";
        }
    }

    static List<ScenarioGuide> choices(int goal, int filter) {
        List<ScenarioGuide> list = new ArrayList<>();
        if (goal < ALL || goal > DAILY || filter < 0 || filter >= Math.max(1, filters(goal).length)) return list;
        int bit = 1 << filter;
        for (ScenarioGuide book : BOOKS) {
            if (goal == ALL || goal == RACE && (book.distance & bit) != 0
                    || goal == BLUE && (book.training & bit) != 0
                    || goal == WHITE && (book.inheritance & bit) != 0
                    || goal == HISTORY && "climax".equals(book.id)
                    || goal == DAILY && ("ura".equals(book.id) || "arc".equals(book.id))) list.add(book);
        }
        return list;
    }

    static ScenarioGuide find(String id, int goal, int filter) {
        for (ScenarioGuide book : choices(goal, filter)) if (book.id.equals(id)) return book;
        return null;
    }

    static String title(int goal, int filter) {
        String[] values = filters(goal);
        if (goal < ALL || goal > DAILY || filter < 0 || filter >= Math.max(1, values.length))
            return "请重新选择用途";
        return GOALS[goal] + (values.length == 0 ? "" : " · " + values[filter]);
    }
}
