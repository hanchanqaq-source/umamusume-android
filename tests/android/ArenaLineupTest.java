package io.github.umafarm.local;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.HashSet;
import io.github.umafarm.local.ArenaLineup.Pick;

public final class ArenaLineupTest {
    static void check(boolean b) {if (!b) throw new AssertionError("lineup");}
    private static void squad() throws Exception {
        ArenaLineup.Pick[] empty=ArenaLineup.arrange(new ArrayList<>());
        check(empty.length==15 && Arrays.stream(empty).allMatch(p->p==null));
        ArenaLineup.Pick low=new ArenaLineup.Pick("甲","甲","AGBGGGBAAG",0,19000,"001",SkillPlan.CORE[0]);
        check(low.style()==1 && low.score(0)>0 && low.score(1)==0 && low.matches(0)==0);
        ArenaLineup.Pick high=new ArenaLineup.Pick("飛馬","冬装","AGSGGGBAAG",0,18100,"002",
                "居中彎道○、居中弯道○、集中力、短距離直線○、一哩直線○、沙地直線○");
        check(high.style()==2 && high.matchedSkills(0).equals(Arrays.asList("居中彎道○","集中力","短距離直線○")));
        check(high.matches(0)==3 && high.matches(1)==3 && high.matches(4)==4);
        ArenaLineup.Pick duplicate=new ArenaLineup.Pick(" 飞马 ","夏装","AGGAGGGAEG",0,17100,"003","");
        ArenaLineup.Pick[] plan=ArenaLineup.arrange(Arrays.asList(low,duplicate,high));
        check(high.score(0)>low.score(0) && high.rating<low.rating);
        check(plan[0]==high && plan[1]==low && plan[2]==null);
        check(Arrays.stream(plan).filter(p->p!=null).count()==2);
        String row="004\t角色乙\t春装\t13200\tAGGAGGGAEG\t前列直線○\t3速\t9速\t一哩彎道○、集中力\t无标记";
        ArenaLineup.Pick runner=HallBook.read(new java.io.StringReader(row)).pool().get(0);
        check(runner.matchedSkills(1).equals(Arrays.asList("前列直線○")));
    }
    private static Pick pick(String id,String stats,int points,int icon,int group) {
        return new Pick(id,id,stats,0,points,id,"",icon,group);
    }
    private static void suitability() {
        Pick dirt=pick("甲","GAGAGGAGGG",100,-1,-1);
        Pick trackB=pick("乙","GBGAGGAGGG",Integer.MAX_VALUE,3,-1);
        Pick mileB=pick("丙","GAGBGGAGGG",999999,-1,-1);
        Pick unsuitable=pick("丁","GCGAGGAGGG",999999,3,4);
        Pick noTactic=pick("戊","GAGAGGCGGG",999999,3,4);
        check(!dirt.fallback(4) && trackB.fallback(4) && mileB.fallback(4));
        check(!unsuitable.fallback(4) && unsuitable.score(4)==0 && noTactic.score(4)==0);
        Pick[] plan=ArenaLineup.arrange(Arrays.asList(trackB,mileB,unsuitable,dirt,noTactic));
        check(plan[12]==dirt && plan[13]==trackB && plan[14]==mileB);
        // Even the same character's high-scoring B version cannot replace an A version.
        Pick same=pick("乙","GSGAGGAGGG",200,-1,4);
        Pick third=pick("己","GAGAGGAGGG",120,-1,4);
        plan=ArenaLineup.arrange(Arrays.asList(trackB,mileB,dirt,same,third));
        check(plan[12]==same && plan[13]==third && plan[14]==dirt);
    }
    private static void roles() {
        Pick starter=pick("甲","AAAAAAAGGG",500,3,1);
        Pick bench=pick("乙","AAAAAAAGGG",999999,4,1);
        Pick ordinary=pick("丙","AAAAAAAGGG",20000,0,1);
        check(ordinary.raceIcon==-1 && starter.score(1)>0 && starter.score(4)==0);
        Pick[] plan=ArenaLineup.arrange(Arrays.asList(bench,ordinary,starter));
        check(plan[3]==starter && plan[4]==ordinary && plan[5]==bench);
        Pick extra=pick("丁","AAAAAAAGGG",101,-1,1);
        plan=ArenaLineup.arrange(Arrays.asList(bench,ordinary,starter,extra));
        check(plan[3]==starter && plan[4]==ordinary && plan[5]==extra);
        check(Arrays.stream(plan).filter(p->p!=null).count()==3);
    }
    private static void allGroups() {
        // Among the turf runners only one can also fill a dirt vacancy.
        Pick versatile=pick("双修","ABAAGGAGGG",100,3,-1);
        Pick a=pick("一","AGAGGGAGGG",500,-1,0);
        Pick b=pick("二","AGAGGGAGGG",600,-1,0);
        Pick c=pick("三","AGAGGGAGGG",700,-1,0);
        Pick[] plan=ArenaLineup.arrange(Arrays.asList(a,b,c,versatile));
        check(plan[0]==c && plan[1]==b && plan[2]==a && plan[3]==versatile);
        Pick[] base={a,b,c,pick("四","AGGAGGAGGG",500,-1,1),pick("五","AGGAGGAGGG",600,-1,1),
                pick("六","AGGAGGAGGG",700,-1,1),versatile};
        plan=ArenaLineup.arrange(Arrays.asList(base));
        check(plan[12]==versatile && plan[12].fallback(4));
        // Taking another version of the same character frees a slot for an A on dirt.
        ArrayList<Pick> all=new ArrayList<>(Arrays.asList(base));
        Pick dirt=pick("一","GAGAGGAGGG",100,-1,4);
        all.add(dirt);
        plan=ArenaLineup.arrange(all);
        check(plan[0]==versatile && plan[12]==dirt && !Arrays.asList(plan).contains(a));
    }
    public static void main(String[] args) throws Exception {
        squad();
        suitability();
        roles();
        allGroups();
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
        check(PlanTargets.template(3,3).contains("直線一口氣") && PlanTargets.template(3,3).contains("長距離彎道○"));
        ParentPair.Candidate a=new ParentPair.Candidate("a","角色甲",false,"智力",2,"","技能甲,技能乙","无","","");
        ParentPair.Candidate b=new ParentPair.Candidate("b","角色乙",false,"耐力",3,"","技能甲","甲盃","","");
        ParentPair.Candidate c=new ParentPair.Candidate("c","角色丙",true,"耐力",3,"","无","甲盃","","");
        ParentPair.Report r=ParentPair.rank(Arrays.asList(a,b,c),"主马","耐力","不限","技能甲、技能乙",true);
        check(r.pairs.size()==3 && r.pairs.get(0).hits==3 && r.pairs.get(0).blueStars==3);
        System.out.println("Arena lineup and skill matching OK");
    }
}
