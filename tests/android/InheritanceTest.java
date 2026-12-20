package io.github.umafarm.local;

import java.util.Arrays;
import static io.github.umafarm.local.ParentPair.*;

public final class InheritanceTest {
    private static Candidate horse(String id, String skills, String wins) {
        return new Candidate(id, "角色"+id, false, "速度", 3, "", skills, wins, "", "");
    }

    public static void main(String[] args) {
        Candidate a=horse("A","先鋒","甲盃、乙盃");
        Candidate b=horse("B","先锋","甲盃、乙盃");
        Candidate c=horse("C","領頭直線○","甲盃");
        Pair first=rank(Arrays.asList(a,b,c),"主马","速度","不限","先鋒、領頭直線○",true).pairs.get(0);
        if (first.right!=c) throw new AssertionError("overlap beat two different target skills");
        if (SkillGroups.group("十万冲劲")!=2 || SkillGroups.group("後追的訣竅○")!=3)
            throw new AssertionError("styles missing from stable filter");
        Candidate d=horse("D","後追彎道○、後追直線○、直線一口氣","甲盃、乙盃");
        Pair leader=rank(Arrays.asList(a,c,d),"主马","速度","不限",
                "先鋒、領頭直線○、後追彎道○、後追直線○、直線一口氣",true,0).pairs.get(0);
        if (leader.left!=a || leader.right!=c || leader.coverage!=2)
            throw new AssertionError("unrelated style displaced front runner goals");
        Pair mixed=rank(Arrays.asList(a,d),"主马","速度","不限",
                "先锋、後追彎道○、後追直線○、直線一口氣",true,4).pairs.get(0);
        if (mixed.coverage!=3) throw new AssertionError("pooled incompatible styles");
        for (int style=0;style<5;style++) for (int distances=0;distances<16;distances++) {
            String all=SkillPlan.inheritance(style,distances,true,"手填、后追弯道◯");
            if (!all.contains("先鋒") || !all.contains("正面對決") || !all.contains("居中超前姿勢")
                    || !all.contains("直線一口氣") || !all.contains("彎道回復○") || !all.contains("青春點火．速度")
                    || !all.contains("手填") || all.contains("聖夜") || all.contains("釣魚")
                    || all.contains("一哩直線○")!=((distances&2)!=0) || all.contains("后追弯道◯")
                    || SkillPlan.parse(all).size()>40 || !all.equals(SkillPlan.inheritance(style,distances,true,all)))
                throw new AssertionError("incomplete or duplicated inheritance goals");
        }
        String chase=SkillPlan.inheritance(3,8,false,"");
        if (!chase.startsWith("直線一口氣") || chase.contains("青春") || chase.contains("短距離"))
            throw new AssertionError("wrong priority, scenario or distance");
        if (SkillPlan.recommended(1,8).contains("後追直線○")) throw new AssertionError("race goals polluted");
        System.out.println("Independent inheritance coverage OK");
    }
}
