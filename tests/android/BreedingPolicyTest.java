package io.github.umafarm.local;

import io.github.umafarm.local.BreedingPolicy.Plan;
import io.github.umafarm.local.BreedingPolicy.Result;
import io.github.umafarm.local.BreedingPolicy.Sample;
import static io.github.umafarm.local.BreedingPolicy.review;

public final class BreedingPolicyTest {
    private static int checks;

    private static void check(boolean yes) {
        if (!yes) throw new AssertionError("BreedingPolicy check " + checks);
        checks++;
    }

    private static void hold(Plan p, Sample s) {
        Result r = review(p,s);
        check(r.paused && !r.suggestReroll && "暂停".equals(r.mark));
        check(!r.reason.isEmpty() && !r.summary().isEmpty());
    }

    private static void label(Plan p, Sample s, String mark) {
        Result r = review(p,s);
        check(mark.equals(r.mark) && !r.paused && !r.suggestReroll);
        check(r.summary().contains(mark) && r.summary().contains(r.purpose));
    }

    // Synthetic labels exercise spelling, punctuation and grade normalization.
    private static Sample example() {
        Sample s = new Sample();
        s.blue = "持久力";
        s.self = 1;
        s.family = 1 + 2 + 3;
        s.red = "中距離";
        s.redStars = 3;
        s.whites = new String[]{"測試賞（甲）","測試紀念","測試馬場","良好場地○","測試靈巧○",
                "乙組彎道○","正面對決","丙組加速","丁組覺醒","東區直線"};
        s.whiteCount = s.whites.length;
        return s;
    }

    public static void main(String[] args) {
        Plan p = new Plan();
        Sample s = example();
        check(!p.reroll && p.limit == 1);
        label(p,s,"不标记");
        p.red = "中距离";
        p.minRed = 3;
        p.wanted = new String[]{"乙組弯道◯","正面对决","測試赏(甲)","丁組觉醒","丙組加速","长距离弯道○"};
        p.minWhites = 10;
        p.minHits = 5;
        label(p,s,"技能组候选");
        check(review(p,s).hits == 5 && review(p,s).purpose.contains("一哩"));
        p.minSelf = 1;
        p.minFamily = 6;
        p.blue = "耐力";
        label(p,s,"用途优选");
        s.family = s.self + 6;
        label(p,s,"用途优选");
        s.family = 6;
        p.minHits = 6;
        label(p,s,"因子候选");
        p.minHits = 5;
        p.minWhites = 11;
        label(p,s,"因子候选");
        p.minWhites = 10;
        p.red = "一哩";
        p.distance = "中距离";
        label(p,s,"技能组候选");
        check(review(p,s).purpose.contains("中距离"));
        p.wanted = new String[]{"乙組彎道","乙組彎道◎","丙組"};
        p.minHits = 1;
        label(p,s,"不标记");
        check(review(p,s).hits == 0);
        p.red = "中距离";
        p.minHits = 0;
        label(p,s,"用途优选");
        s.redStars = 2;
        label(p,s,"不标记");
        s.redStars = 3;
        p.blue = "速度";
        label(p,s,"不标记");

        p = new Plan();
        p.minRed = p.minSelf = p.minFamily = 0;
        p.reroll = true;
        label(p,s,"不标记");
        p.reroll = false;
        p.wanted = new String[]{"其他技能"};
        p.minHits = 1;
        label(p,s,"不标记");
        p.wanted = new String[]{"正面对决"};
        label(p,s,"用途优选");
        p.distance = "前列";
        hold(p,s);
        p.distance = "長距離";
        p.style = "后追";
        label(p,s,"用途优选");

        p = new Plan();
        s.self = 3;
        s.family = 9;
        for (String[] pair : new String[][]{{"速","速度"},{"耐","持久力"},{"力","力量"},
                {"毅","意志力"},{"智","智力"},{"毅力","根性"}}) {
            p.blue = pair[0];
            s.blue = pair[1];
            label(p,s,"用途优选");
        }
        for (String[] pair : new String[][]{{"长距离","長距離"},{"短距離","短距离"},
                {"领头","領頭"},{"后追","後追"},{"泥地","沙地"}}) {
            p.red = pair[0];
            s.red = pair[1];
            label(p,s,"用途优选");
        }

        s = example();
        p = new Plan();
        p.reroll = true;
        hold(p,s);
        s.priceTp = 30;
        s.currentTp = 60;
        s.used = 0;
        p.reserveTp = 30;
        Result r = review(p,s);
        check(!r.paused && r.suggestReroll && r.rerollReason.contains("30"));
        p.freeOnly=true;
        check(!review(p,s).suggestReroll);
        s.verifiedFree=true;
        hold(p,s);
        s.priceTp=0;
        check(review(p,s).suggestReroll);
        s.verifiedFree=false;
        hold(p,s);
        p.freeOnly=false;
        s.priceTp=30;
        check(review(p,s).suggestReroll && s.used == 0 && s.currentTp == 60);
        s.currentTp = 59;
        label(p,s,"不标记");
        s.priceTp = 29;
        check(review(p,s).suggestReroll);
        s.used = 1;
        label(p,s,"不标记");
        p.limit = 2;
        check(review(p,s).suggestReroll);
        p.limit = 0;
        label(p,s,"不标记");
        p.limit = 2;
        p.wanted = new String[]{"良好场地○"};
        p.minHits = 1;
        label(p,s,"技能组候选");
        s.family = 9;
        s.self = 3;
        label(p,s,"用途优选");
        p.wanted = new String[]{"其他技能"};
        label(p,s,"因子候选");
        s.priceTp = 0;
        hold(p,s);
        s.priceTp = 30;
        s.used = -1;
        hold(p,s);
        s.used = 0;
        s.currentTp = Integer.MAX_VALUE;
        hold(p,s);
        s.currentTp = 100;
        p.reserveTp = -1;
        hold(p,s);
        p.reserveTp = 1;
        p.limit = 100;
        hold(p,s);

        p = new Plan();
        s = example();
        hold(null,s);
        hold(p,null);
        hold(p,new Sample());
        p.blue = "？";
        hold(p,s);
        p.blue = "任意";
        p.red = "未知";
        hold(p,s);
        p.red = "任意";
        p.style = "";
        hold(p,s);
        p.style = "前列";
        p.minFamily = 10;
        hold(p,s);
        p.minFamily = 0;
        p.minSelf = 4;
        hold(p,s);
        p.minSelf = 1;
        p.minRed = -1;
        hold(p,s);
        p.minRed = 1;
        p.minHits = 1;
        hold(p,s);
        p.wanted = new String[]{"  "};
        hold(p,s);
        p.wanted = new String[]{"正面对决","正面對決"};
        hold(p,s);
        p.wanted = new String[]{"正面對決"};
        s.whites = new String[]{"正面對決"};
        label(p,s,"用途优选");
        s.whites = new String[]{"正面對決","正面對決"};
        hold(p,s);
        s.whites = null;
        hold(p,s);
        s.whites = new String[]{"未确认"};
        hold(p,s);
        s.whites = new String[]{"正面對決"};
        s.whiteCount = 0;
        hold(p,s);
        s = example();
        s.family = 8;
        hold(p,s);
        s.family = 3;
        s.self = 2;
        hold(p,s);
        s.self = 0;
        hold(p,s);
        s = example();
        s.redStars = 4;
        hold(p,s);
        s.redStars = 3;
        s.red = "任意";
        hold(p,s);
        s.red = "？";
        hold(p,s);
        s.red = "一哩";
        s.blue = "任意";
        hold(p,s);
        System.out.println("BreedingPolicy OK " + checks);
    }
}
