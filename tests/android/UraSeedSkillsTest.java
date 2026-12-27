package io.github.umafarm.local;

final class UraSeedSkillsTest {
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    public static void main(String[] args) {
        for(String name:new String[]{"尾段加速","主要距離○","順時針○","逆時針○","伏兵○",
                "青春點火．意志","青春點火·速度"}) {
            int value=UraSeedSkills.extra(name);
            check(value>0 && value<60);
        }
        for(String bad:new String[]{"","尾段","主要距離×","逆時針◎","順時針的覺醒","伏兵0",
                "伏兵○○","升級","青春點火·未知","釣魚×計謀","中距離直線","日本打比"})
            check(UraSeedSkills.extra(bad)==0);
        check(UraSeedSkills.fit("補充營養",1,4)==2);
        check(UraSeedSkills.fit("補充營養",2,4)==0);
        check(UraSeedSkills.fit("探求心",1,2)==0);
        check(UraSeedSkills.fit("探求心",1,4)==2);
        check(UraSeedSkills.fit("下坡靈巧",1,4)==1);
        check(UraSeedSkills.fit("前列直線",1,4)==2);
        check(UraSeedSkills.fit("居中直線",1,4)==0);
        check(UraSeedSkills.fit("一哩直線",1,4)==0);
        check(UraSeedSkills.fit("中距離直線",1,4)==2);
        check(UraSeedSkills.fit("中距離直線的覺醒",1,4)==0);
        check(UraSeedSkills.fit("神速",1,4)==0);
        System.out.println("Supplementary skill scores and seed factor compatibility checked");
    }
}
