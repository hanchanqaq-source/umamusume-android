package io.github.umafarm.local;

final class UraWeightsTest {
    public static void main(String[] args) {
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
        System.out.println("Threshold, 100 lead, risk and observation passed");
    }
}
