package io.github.umafarm.local;

import static io.github.umafarm.local.ScenarioGuide.*;
import static io.github.umafarm.local.PlanTargets.*;

public final class PlanTargetsTest {
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("PlanTargets " + checks);
        checks++;
    }

    public static void main(String[] args) {
        check(task(false,2).equals("run") && task(false,-1).equals("run"));
        check(task(true,0).equals("club") && task(true,1).equals("legend") && task(true,2).equals("stadium"));
        check(task(true,-1).isEmpty() && task(true,3).isEmpty());
        check(secondary(0,0)==-1 && secondary(0,5)==-1);
        check(focus(0,1,6)==1 && focus(0,1,5)==0 && focus(0,1,4)==0 && focus(0,1,3)==1);
        check(focus(4,-1,6)==4 && focus(-1,3,6)==-1 && focus(0,2,100)==-1);
        check(initialDistance("ABEAABCCAA")==1 && initialDistance("AAAAASAAAA")==3 && initialDistance(null)==1);
        PlanTargets t = new PlanTargets();
        check(t.alternate(RACE,0)==2 && t.alternate(RACE,3)==1);
        check(t.alternate(BLUE,1)==-1 && t.recommended(BLUE,1).size()==2);
        t.extra=0;
        check(t.alternate(BLUE,1)==0 && t.headline(BLUE,1).contains("耐力＋速度"));
        check(t.recommended(BLUE,1).size()==1 && t.ordered(BLUE,1).get(0).id.equals("island"));
        check(t.ordered(BLUE,1).size()==11 && t.ordered(RACE,2).size()==11);
        check(ScenarioBuilds.forBook("ura",0).targets(BLUE,1,4).contains("智力 1100"));
        check(t.fitsRace("SCAABBCCCA",1) && !t.fitsRace(null,0));
        t.style=0;
        check(!t.fitsRace("SCAABBCCCA",1));
        t.style=3;
        check(t.fitsRace("SCAABBCCCA",1));
        t.surface=1;
        check(!t.fitsRace("SCAABBCCCA",1) && t.fitsRace("CBAABBCCCA",1));
        t.skills="直線一口氣、後追彎道○";
        check(t.prioritySkill().equals("直線一口氣"));
        System.out.println("PlanTargets OK " + checks);
    }
}
