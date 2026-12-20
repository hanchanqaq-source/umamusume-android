package io.github.umafarm.local;

import static io.github.umafarm.local.SkillTiming.*;
import static io.github.umafarm.local.SkillTiming.Stage.*;
import static io.github.umafarm.local.SkillTiming.Status.*;
import static io.github.umafarm.local.SkillTiming.Effect.*;

public final class SkillTimingTest {
    private static int checks;
    private static final Skill SMALL = skill("回复甲",70,"",RECOVERY,2,false);
    private static final Skill BIG = skill("回复乙",100,"",RECOVERY,5,true);
    private static final Skill ENTRY = skill("前置",50,"",OTHER,1,false);
    private static final Skill TARGET = skill("目标",60,"前置",SPEED,4,true);
    private static final Skill SECOND = skill("补充",40,"前置",ACCELERATION,2,false);
    private static final Skill SIMPLE = skill("通用",80,"",SPEED,4,false);

    private static Skill skill(String name, int price, String requires, Effect effect, int fit, boolean white) {
        return new Skill(name,price,requires,effect,Style.ANY,Distance.ANY,Surface.ANY,true,fit,white);
    }

    private static State state(Stage stage, Effect need, int stamina, int points, String... learned) {
        return new State(stage,Style.PACE,Distance.LONG,Surface.TURF,need,stamina,800,points,20,learned);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("SkillTiming check " + checks);
        checks++;
    }

    private static void stopped(Report report, Status status) {
        check(report.status == status && report.spent == 0 && report.picks.isEmpty() && !report.reason.isEmpty());
    }

    private static void planIs(Report r, int cost, String sequence) {
        check(r.status == PLAN && r.spent == cost && !r.reason.isEmpty());
        StringBuilder path = new StringBuilder();
        for (Pick pick : r.picks) {
            check(!pick.reason.isEmpty() && pick.cost > 0);
            for (String name : pick.steps) path.append(name).append("/");
        }
        check(path.toString().equals(sequence));
    }

    public static void main(String[] args) {
        State early = state(EARLY,NONE,800,220);
        State danger = state(BEFORE_RACE,SPEED,750,220);
        State ready = state(BEFORE_RACE,NONE,810,220);
        State speed = state(BEFORE_RACE,SPEED,800,220);
        State last = state(FINAL,NONE,810,170);
        stopped(plan(early,true,2,SMALL,BIG),SAVE);
        planIs(trainingBonus(early,true,2,80,2,SMALL,SIMPLE),80,"通用/");
        stopped(trainingBonus(early,true,5,80,1,SIMPLE),SAVE);
        stopped(trainingBonus(early,true,-1,80,1,SIMPLE),HOLD);
        stopped(trainingBonus(early,true,0,79,1,SIMPLE),SAVE);
        stopped(trainingBonus(early,true,0,210,2,ENTRY,TARGET),SAVE);
        stopped(trainingBonus(early,false,2,80,1,SIMPLE),HOLD);
        stopped(trainingBonus(early,true,2,80,1,skill("冲刺",20,"",ACCELERATION,5,false)),SAVE);
        stopped(trainingBonus(state(EARLY,NONE,800,99),true,0,80,1,SIMPLE),SAVE);
        planIs(trainingBonus(danger,true,1,90,2,SMALL,SIMPLE),70,"回复甲/");
        stopped(plan(state(EARLY,NONE,790,220),true,1,SMALL),HOLD);
        stopped(plan(ready,true,1,SMALL),SAVE);
        planIs(plan(danger,true,3,SIMPLE,BIG,SMALL),70,"回复甲/");
        planIs(plan(danger,true,3,SMALL,BIG,SIMPLE),70,"回复甲/");
        stopped(plan(danger,true,1,SIMPLE),HOLD);
        stopped(plan(state(BEFORE_RACE,NONE,775,89),true,1,SMALL),HOLD);
        planIs(plan(state(BEFORE_RACE,NONE,775,90),true,1,SMALL),70,"回复甲/");
        planIs(plan(speed,true,3,ENTRY,TARGET,SIMPLE),80,"通用/");
        planIs(plan(state(BEFORE_RACE,SPEED,810,150,"前置"),true,2,TARGET,SIMPLE),60,"目标/");
        // A shared prerequisite is paid once. The final package uses the displayed price.
        planIs(plan(last,true,4,TARGET,SECOND,ENTRY,SIMPLE),150,"前置/目标/补充/");
        planIs(plan(last,true,4,ENTRY,SIMPLE,SECOND,TARGET),150,"前置/目标/补充/");
        planIs(plan(last,true,2,SMALL,BIG),100,"回复乙/");
        planIs(plan(last,true,2,skill("普通",50,"",SPEED,3,false),
                skill("白因子",50,"",SPEED,2,true)),100,"白因子/普通/");
        planIs(plan(last,true,2,skill("打折",45,"",SPEED,4,false),
                skill("原价",110,"",SPEED,4,false)),45,"打折/");
        for (Skill incompatible : new Skill[]{
                new Skill("脚质",20,"",RECOVERY,Style.FRONT,Distance.LONG,Surface.TURF,true,5,true),
                new Skill("距离",20,"",RECOVERY,Style.PACE,Distance.MILE,Surface.TURF,true,5,true),
                new Skill("场地",20,"",RECOVERY,Style.PACE,Distance.LONG,Surface.DIRT,true,5,true),
                new Skill("无效",20,"",RECOVERY,Style.PACE,Distance.LONG,Surface.TURF,false,5,true)}) {
            stopped(plan(danger,true,1,incompatible),HOLD);
            stopped(plan(last,true,1,incompatible),SAVE);
            planIs(plan(danger,true,2,incompatible,SMALL),70,"回复甲/");
            stopped(plan(last,true,2,incompatible,skill("升级",50,incompatible.name,SPEED,5,true)),SAVE);
        }
        stopped(plan(last,false,1,ENTRY),HOLD);
        stopped(plan(last,true,2,ENTRY),HOLD);
        stopped(plan(last,true,2,ENTRY,null),HOLD);
        stopped(plan(last,true,2,ENTRY,ENTRY),HOLD);
        stopped(plan(last,true,1,TARGET),HOLD);
        stopped(plan(last,true,2,skill("甲",10,"乙",SPEED,1,true),skill("乙",10,"甲",SPEED,1,true)),HOLD);
        stopped(plan(last,true,1,skill("甲",0,"",SPEED,5,true)),HOLD);
        stopped(plan(last,true,1,skill("甲",10,null,SPEED,3,false)),HOLD);
        stopped(plan(last,true,1,skill("甲",10,"",SPEED,0,false)),HOLD);
        stopped(plan(last,true,1,skill("甲",10,"",NONE,3,false)),HOLD);
        stopped(plan(last,true,1,skill("甲",151,"",SPEED,4,true)),SAVE);
        stopped(plan(state(FINAL,NONE,800,19),true,1,ENTRY),HOLD);
        stopped(plan(state(FINAL,NONE,800,220,"前置"),true,1,ENTRY),HOLD);
        stopped(plan(new State(FINAL,Style.ANY,Distance.LONG,Surface.TURF,NONE,800,800,220,0),
                true,1,ENTRY),HOLD);
        stopped(plan(null,true,1,SMALL),HOLD);
        System.out.println("SkillTiming OK: " + checks + " checks");
    }
}
