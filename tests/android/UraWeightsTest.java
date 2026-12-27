package io.github.umafarm.local;

final class UraWeightsTest {
    public static void main(String[] args) {
        int[] stats={350,310,280,150,200},shown={20,0,4,0,0,8},old={20,0,4,0,0,6};
        UraWeights ordinary=new UraWeights(90,stats);
        ordinary.observe(0,0,old);
        if(ordinary.summary().contains("预览后还差"))throw new AssertionError("ordinary scenario");
        UraWeights sample=new UraWeights(90,stats);
        sample.exam(88);
        sample.research(0,63);sample.observe(0,0,old);
        sample.research(1,120);sample.observe(1,0,new int[]{0,17,0,4,0,8});
        sample.research(4,0);sample.observe(4,0,new int[]{3,0,0,0,17,6});
        int chosen=sample.best();
        if(!sample.summary().contains("预览后还差[速63、耐?、智0]") || chosen!=sample.best())
            throw new AssertionError(sample.summary());
        for(int kind=0;kind<8;kind++) {
            UraWeights r=new UraWeights(100,stats);
            r.beforeExam(4,181,false);
            r.research(0,122);r.observe(0,0,old);
            if(!r.difference(0,0,shown,122).contains("技能Pt收益 6→8") ||
                    !r.difference(0,2,old,122).contains("失败率 0%→2%") ||
                    !r.difference(0,0,old,110).contains("研究差额 122→110"))
                throw new AssertionError("preview diagnosis");
            r.observe(4,0,new int[]{2,0,0,0,11,5});
            if(!r.summary().contains("预览后还差[速122、智?]"))throw new AssertionError(r.summary());
            if(r.recheck(0,0,shown,122,100))throw new AssertionError("one sample");
            if(r.recheck(0,0,shown,122,190))throw new AssertionError("too soon");
            boolean redo=r.recheck(0,kind==1?6:kind==2?-1:kind==3?1:0,kind==4?old:kind==5?new int[6]:shown,
                    kind==6?120:122,kind==7?4000:540);
            if(redo!=(kind==0))throw new AssertionError("retry case "+kind);
            if(redo) {
                if(r.started() || r.best()!=-1 || r.seen(4) || !r.trackingExam())throw new AssertionError("stale data");
                r.observe(0,0,shown);
                if(r.recheck(0,0,old,122,800) || r.recheck(0,0,old,122,1200))
                    throw new AssertionError("rescan loop");
            }
        }
        UraWeights trial=new UraWeights(82,new int[]{1120,617,790,260,562});
        trial.observe(1,0,new int[]{0,21,0,12,0,9});
        if(!trial.bonus || trial.next()!=4)
            throw new AssertionError("A near 59 must keep scanning "+trial.summary());
        trial.observe(4,0,new int[]{2,0,0,0,10,9});
        if(trial.next()!=2) throw new AssertionError("power comparison missing");
        trial.observe(2,0,new int[]{0,39,50,0,0,10});
        if(trial.next()!=-1 || trial.best()!=2) throw new AssertionError("power should win");
        trial=new UraWeights(82,new int[]{1120,617,790,260,517});
        trial.observe(1,0,new int[]{0,26,0,12,0,9});
        if(!trial.bonus || trial.next()!=-1) throw new AssertionError("native 59+ still ends");
        trial=new UraWeights(82,new int[]{1120,617,790,260,516});
        if(trial.bonus) throw new AssertionError("lead over 100");
        trial.observe(1,6,new int[]{0,40,0,12,0,9});
        if(trial.best()>=0) throw new AssertionError("high risk");
        trial.observe(4,-1,new int[]{0,0,0,0,49,15});
        if(trial.best()>=0) throw new AssertionError("unknown risk");
        trial=new UraWeights(99,new int[]{802,520,500,200,500});
        trial.observe(0,0,new int[]{70,0,40,0,0,9});
        if(trial.next()!=1) throw new AssertionError("extra observation");
        trial.observe(1,0,new int[]{0,75,0,12,0,9});
        if(trial.best()!=0 || trial.next()!=-1) throw new AssertionError("extra must not change winner");
        if (!UraWeights.preferWisdom(50,3,51.3,0,48.8) ||
                !UraWeights.preferWisdom(54,2,37,0,34) ||
                UraWeights.preferWisdom(55,2,37,0,34) ||
                UraWeights.preferWisdom(51,3,48.4,0,42.7) ||
                UraWeights.preferWisdom(49,3,37,1,35) ||
                UraWeights.preferWisdom(50,0,35,0,34.8) ||
                UraWeights.preferWisdom(38,3,35,0,34.8))
            throw new AssertionError("low energy preference bounds");
        int[] balanced={550,500,490,400,500};
        for (int focus:new int[]{0,1,2}) {
            UraPolicy policy=UraPolicy.of(focus,40,5);
            trial=new UraWeights(90,balanced,policy);
            trial.observe(1,0,new int[]{0,21,0,0,0,0});
            trial.observe(4,0,new int[]{0,0,0,0,20,0});
            if(trial.best()!=(focus==2?4:1)) throw new AssertionError("wisdom focus "+trial.summary());
            trial=new UraWeights(90,balanced,policy);
            trial.observe(4,0,new int[]{0,0,0,0,21,0});
            trial.observe(1,0,new int[]{0,20,0,0,0,0});
            if(trial.best()!=(focus==1?1:4)) throw new AssertionError("stamina focus "+trial.summary());
        }
        for (int rest:new int[]{40,50}) for (int risk:new int[]{0,3,5}) {
            UraPolicy policy=UraPolicy.of(1,rest,risk);
            trial=new UraWeights(rest-1,balanced,policy);
            trial.observe(1,0,new int[]{0,60,0,0,0,12});
            if(trial.best()!=-1) throw new AssertionError("below rest limit");
            trial=new UraWeights(rest,balanced,policy);
            trial.observe(1,risk+1,new int[]{0,60,0,0,0,12});
            trial.observe(4,-1,new int[]{0,0,0,0,60,12});
            if(trial.best()!=-1) throw new AssertionError("risk guard");
            trial.observe(0,risk,new int[]{30,0,0,0,0,6});
            if(trial.best()!=0) throw new AssertionError("risk limit inclusive");
        }
        trial=new UraWeights(90,balanced,UraPolicy.of(1,40,5));
        trial.observe(1,0,new int[]{0,57,0,0,0,0});
        if(trial.next()!=0) throw new AssertionError("focus alone must not stop previewing");
        UraPolicy standard=UraPolicy.DEFAULT;
        for(int pace=0;pace<3;pace++) {
            UraPolicy plan=standard.withGoals(null,pace);
            trial=new UraWeights(90,balanced,plan,33);
            trial.observe(4,0,new int[]{0,0,0,0,46,0});
            trial.observe(1,0,new int[]{0,45,0,0,0,0});
            if(trial.progress!=50 || trial.best()!=(pace==1?1:4))
                throw new AssertionError("phase affects the actual choice "+trial.summary());
        }
        for(int goal:new int[]{1100,1600}) {
            trial=new UraWeights(90,balanced,standard.withGoals(new int[]{1100,goal},0),33);
            trial.observe(1,0,new int[]{0,21,0,0,0,0});
            trial.observe(4,0,new int[]{0,0,0,0,22,0});
            if(trial.best()!=(goal==1100?4:1)) throw new AssertionError("higher goal "+trial.summary());
        }
        trial=new UraWeights(90,new int[]{900,770,740,180,750},
                UraPolicy.of(0,40,0).withGoals(new int[]{1100,1100,900,1000,1100},0),33);
        trial.observe(0,0,new int[]{100,0,0,0,0,6});
        if(trial.next()!=3) throw new AssertionError("preview an omitted deficit before cutoff");
        trial.observe(3,1,new int[]{0,0,0,90,0,20});
        if(trial.best()!=0) throw new AssertionError("gap cannot override risk");
        trial=new UraWeights(90,new int[]{900,500,490,400,500},
                UraPolicy.of(1,40,5).withGoals(new int[]{1100,500},1),64);
        trial.observe(1,0,new int[]{0,35,0,0,0,0});
        trial.observe(4,0,new int[]{0,0,0,0,15,0});
        if(trial.bonus || trial.best()!=4) throw new AssertionError("reached stamina "+trial.summary());
        trial=new UraWeights(50,new int[]{700,550,490,400,500},
                UraPolicy.of(2,40,5).withGoals(new int[]{1100,1100,900,400,500},1),64);
        trial.observe(1,2,new int[]{0,10,0,0,0,0});
        trial.observe(4,0,new int[]{0,0,0,0,30,0});
        if(trial.best()!=1) throw new AssertionError("reached wisdom "+trial.summary());
        for (int risk:new int[]{0,6}) {
            trial=new UraWeights(80,new int[]{930,510,620,300,720},UraPolicy.of(1,40,5),52);
            trial.observe(4,0,new int[]{16,0,0,0,65,15});
            if(trial.next()!=1) throw new AssertionError("check stamina after high wisdom");
            trial.observe(1,0,new int[]{0,10,0,5,0,0});
            if(trial.next()!=2) throw new AssertionError("also check secondary stamina");
            trial.observe(2,risk,new int[]{0,38,54,0,0,10});
            if(trial.next()!=-1 || trial.best()!=(risk==0?2:4))
                throw new AssertionError("power must win on merit and risk "+trial.summary());
        }
        trial=new UraWeights(80,new int[]{930,510,620,300,720},UraPolicy.of(1,40,5),52);
        trial.observe(4,0,new int[]{16,0,0,0,65,15});
        trial.observe(1,0,new int[]{0,10,0,5,0,0});
        if(trial.next()!=2) throw new AssertionError("extra preview expected");
        trial.observe(2,0,new int[]{0,0,128,0,0,20});
        if(trial.best()!=4) throw new AssertionError("no secondary stamina on extra preview");
        trial=new UraWeights(80,balanced,standard,52);
        trial.observe(2,0,new int[]{0,0,45,0,0,20});
        if(trial.best()!=2) throw new AssertionError("normal power preview still allowed");
        for(int[] row:new int[][]{{61,1,510,620},{80,0,510,620},{80,1,765,710},{80,1,510,900}}) {
            trial=new UraWeights(row[0],new int[]{930,row[2],row[3],300,720},UraPolicy.of(row[1],40,5),52);
            trial.observe(1,0,new int[]{0,10,0,5,0,0});
            trial.observe(4,0,new int[]{16,0,0,0,65,15});
            if(trial.next()!=-1) throw new AssertionError("unnecessary extra preview "+trial.summary());
        }
        System.out.println("Threshold, risk, focus and staged goal choices passed");
    }
}
