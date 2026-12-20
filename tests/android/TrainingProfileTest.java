package io.github.umafarm.local;

import static io.github.umafarm.local.ScenarioGuide.*;

public final class TrainingProfileTest {
    public static void main(String[] args) {
        int distinct=0;
        TrainingProfile mecha=TrainingProfile.of("mecha",RACE,3,true);
        TrainingProfile food=TrainingProfile.of("food",RACE,1,true);
        for (int n=2;n<50;n++) {
            if (mecha.focus(0,1,n)!=food.focus(0,1,n)) distinct++;
            if (food.focus(0,-1,n)!=0 || TrainingProfile.of("mecha",RACE,3,false).focus(0,1,n)!=PlanTargets.focus(0,1,n))
                throw new AssertionError("manual setting changed");
        }
        if (distinct<5) throw new AssertionError("scenario never changes real choices");
        if (mecha.share(0,1)<=TrainingProfile.of("ura",RACE,3,true).share(0,1)) throw new AssertionError("long stamina");
        if (TrainingProfile.of("aoharu",BLUE,0,true).share(0,4)<=TrainingProfile.of("ura",BLUE,0,true).share(0,4))
            throw new AssertionError("youth secondary wisdom");
        if (mecha.focus(0,1,0)!=-1 || TrainingProfile.of("unknown",RACE,3,true).focus(0,1,6)!=1)
            throw new AssertionError("unsafe fallback");
        for (ScenarioGuide book:ordered(RACE,1)) for(int d=0;d<4;d++) {
            TrainingProfile p=TrainingProfile.of(book.id,RACE,d,true);
            int second=d>=2?1:2;
            if (p.share(0,second)<20 || p.share(0,second)>48) throw new AssertionError("weights outside envelope");
            if (p.review(new int[]{999,500,0,800,500},new int[]{999,900,800,800,500},5).contains("优先速度"))
                throw new AssertionError("met target");
        }
        if (mecha.adapt(0,1,4,1100,420)!=1 || mecha.adapt(0,1,4,500,1000)!=0)
            throw new AssertionError("keep training a completed target");
        if (mecha.adapt(0,1,5,930,280)!=1 || mecha.adapt(0,1,4,250,890)!=0)
            throw new AssertionError("large relative gap ignored");
        if (mecha.adapt(0,1,5,-1,880)!=mecha.focus(0,1,5) || mecha.adapt(0,1,5,1120,1100)!=-1)
            throw new AssertionError("missing stats or both at target");
        if (TrainingProfile.read("1020","1020")!=1020 || TrainingProfile.read("200","201")!=-1
                || TrainingProfile.read("+200","+200")!=-1 || TrainingProfile.read("2500","2500")!=-1)
            throw new AssertionError("unverified training data");
        System.out.println("Training profile guards and per-scenario choices OK");
    }
}
