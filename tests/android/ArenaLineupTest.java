package io.github.umafarm.local;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashSet;

public final class ArenaLineupTest {
    static void check(boolean b) {if (!b) throw new AssertionError("lineup");}
    public static void main(String[] args) {
        ArrayList<ArenaLineup.Pick> pool=new ArrayList<>();
        pool.add(new ArenaLineup.Pick("A","A-1","AAAAAAAGGG",3));
        pool.add(new ArenaLineup.Pick("A","A-2","AAASAAAGGG",5));
        pool.add(new ArenaLineup.Pick("X","unknown",null,2));
        pool.add(new ArenaLineup.Pick("Y","weak","GGGGGGGGGG",3));
        for (int g=0;g<5;g++) for (int k=0;k<(g==4 ? 2 : 3);k++) {
            char[] stats="GGGGGGGGGA".toCharArray();
            stats[g==4 ? 1 : 0]='A';
            stats[g==4 ? 3 : g+2]='A';
            pool.add(new ArenaLineup.Pick("R"+g+"-"+k,"V",new String(stats),3));
        }
        ArenaLineup.Pick[] plan=ArenaLineup.arrange(pool);
        HashSet<String> selected=new HashSet<>();
        for (int i=0;i<15;i++) check(plan[i]!=null && selected.add(plan[i].role) && plan[i].score(i/3)>0);
        check(Arrays.stream(plan).anyMatch(p->p.name.equals("A-2") && p.grades(4).contains("沙地A")));
        check(ArenaLineup.arrange(new ArrayList<>())[0]==null);
        check(PlanTargets.template(3,3).contains("直線一口氣") && PlanTargets.template(3,3).contains("長距離彎道○"));
        ParentPair.Candidate a=new ParentPair.Candidate("a","角色甲",false,"智力",2,"","技能甲,技能乙","无","","");
        ParentPair.Candidate b=new ParentPair.Candidate("b","角色乙",false,"耐力",3,"","技能甲","甲盃","","");
        ParentPair.Candidate c=new ParentPair.Candidate("c","角色丙",true,"耐力",3,"","无","甲盃","","");
        ParentPair.Report r=ParentPair.rank(Arrays.asList(a,b,c),"主马","耐力","不限","技能甲、技能乙",true);
        check(r.pairs.size()==3 && r.pairs.get(0).hits==3 && r.pairs.get(0).blueStars==3);
        System.out.println("Arena lineup and skill matching OK");
    }
}
