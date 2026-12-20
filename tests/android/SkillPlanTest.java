package io.github.umafarm.local;
public final class SkillPlanTest {
    static void check(boolean ok){if (!ok) throw new AssertionError("skill plan");}
    public static void main(String[] args) {
        for (int i=0;i<5;i++) for(int d=0;d<16;d++) {
            String s=SkillPlan.recommended(i,d);
            check(s.equals(SkillPlan.join(s,s)) && !s.contains("聖夜") && !s.contains("計謀"));
            for (int j=0;j<4;j++) check(s.contains(SkillPlan.DIST[j]+"直線○")==((d&1<<j)!=0));
        }
        check(SkillPlan.recommended(3,6).startsWith("直線一口氣"));
        check(SkillPlan.parse("後追彎道○、后追弯道◯").size()==1);
        System.out.println("Skill templates for 5 styles and 16 combinations OK");
    }
}
