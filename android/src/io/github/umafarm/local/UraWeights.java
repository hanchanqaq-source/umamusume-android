package io.github.umafarm.local;

import java.util.Arrays;

/** Ordinary URA pilot. Keep preview order for ties and isolate measurements from committed choices. */
final class UraWeights {
    static final String[] LABEL={"速","耐","力","毅","智"};
    static final int[] X={105,232,359,487,614};
    private static final int[] GOAL={1100,1100,900,400,1100};
    static final int MIN_ENERGY=40, MAX_RISK=5;
    final int energy;
    final int[] stats;
    final boolean watchStamina, bonus;
    private final double[] weights={1.2,1.07,.76,.48,1.07,.55};
    private final int[] order;
    private final int[][] gains=new int[5][];
    private final int[] risks=new int[5];
    private final double[] scores=new double[5];
    private int count, best=-1;
    private boolean enough, extra;

    UraWeights(int energy,int[] stats) {
        this.energy=energy;
        this.stats=stats.clone();
        int speed=stats[0],stamina=stats[1],wisdom=stats[4];
        watchStamina=energy>=62 && speed>stamina+105;
        bonus=watchStamina && stamina<=wisdom+100;
        for (int i=0;i<5;i++)
            weights[i]*=Math.max(.3,Math.min(1.2,1.2-.6*stats[i]/GOAL[i]));
        if (speed<Math.min(990,stamina*1.18)) weights[0]*=1.28;
        if (Math.abs(stamina-wisdom)>=220) weights[stamina<wisdom?1:4]*=1.5;
        for (int i=0;i<5;i++) if (stats[i]>=GOAL[i]) weights[i]=.08;
        if (speed>stamina+105) weights[1]*=1.34;
        if (speed>770 && stamina<620) weights[1]*=1.38;
        if (speed>=1010) weights[0]*=.59;
        if (speed>=910 && stamina<755) weights[1]*=1.35;
        order=speed>=1010 ? new int[]{1,4,2,3} : energy<=54 ? new int[]{4,1,0} : new int[]{1,0,4,2};
    }

    private double baseScore(int i,int risk,int[] gain) {
        if (risk<0 || risk>MAX_RISK || gain[i]<=0) return -999;
        double v=0;
        for (int j=0;j<6;j++) v+=weights[j]*gain[j];
        if (i==4) v+=energy<62?14:energy<86?4:0;
        return Math.rint((v-risk*2)*10)/10;
    }

    boolean same(int i,int risk,int[] gain) {
        return risks[i]==risk && Arrays.equals(gains[i],gain);
    }
    boolean seen(int i) {return gains[i]!=null;}
    void observe(int i,int risk,int[] gain) {
        if (seen(i)) return;
        gains[i]=gain.clone(); risks[i]=risk;
        double base=baseScore(i,risk,gain);
        double s=scores[i]=bonus && i==1 && base>0 ? Math.rint((base+.2*gain[1])*10)/10 : base;
        ++count;
        // An extra stamina preview measures missed opportunities without modifying this trial.
        if (extra) return;
        if (s>0 && (best<0 || s>scores[best])) best=i;
        // The stamina adjustment can win a comparison but cannot trigger an early 59-point cutoff.
        enough=base>=59 || i==4 && energy<=49 && s>=32 || (count>=3 && best>=0 && scores[best]>=36);
    }
    int next() {
        if (!enough) for (int i:order) if (!seen(i)) return i;
        if (watchStamina && !seen(1)) { extra=true;return 1; }
        if (best<0) for (int i=0;i<5;i++) if (!seen(i)) return i;
        return -1;
    }
    // When spending energy would force a rest, break close comparisons in
    // favour of a safe wisdom training. Never displace a clearly better gain.
    static boolean preferWisdom(int energy,int chosenRisk,double chosen,int wisdomRisk,double wisdom) {
        return energy>=MIN_ENERGY && energy<=54 && chosenRisk>=2 && chosenRisk<=MAX_RISK &&
                wisdomRisk==0 && wisdom>0 && chosen>=wisdom && chosen-wisdom<=3.0;
    }
    int best() {
        if(best>=0 && best!=4 && seen(4) && stats[4]<stats[1] &&
                preferWisdom(energy,risks[best],scores[best],risks[4],scores[4])) return 4;
        return best;
    }
    String state() {return energy+"% "+Arrays.toString(stats);}
    String summary() {
        StringBuilder s=new StringBuilder(state());
        if (best()!=best) s.append(" 低体力择智");
        if (watchStamina) s.append(bonus?" 耐+0.2":" 耐+0");
        for (int i=0;i<5;i++) if (seen(i)) {
            s.append(" ").append(LABEL[i]);
            if (i==1 && extra) s.append("(补看)");
            s.append(scores[i]).append('/').append(risks[i]).append('%').append(Arrays.toString(gains[i]));
        }
        return s.toString();
    }
}
