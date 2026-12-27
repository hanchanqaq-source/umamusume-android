package io.github.umafarm.local;

import java.util.Arrays;

/** Ordinary URA pilot. Keep preview order for ties and isolate measurements from committed choices. */
final class UraWeights {
    static final String[] LABEL={"速","耐","力","毅","智"};
    static final int[] X={105,232,359,487,614};
    static final int MIN_ENERGY=40, MAX_RISK=5;
    private final UraPolicy policy;
    final int energy, progress;
    final int[] stats;
    final boolean watchStamina, bonus;
    private final double[] weights={1.2,1.07,.76,.48,1.07,.55};
    private final int[] targets=new int[5];
    private final double[] catchUp=new double[5];
    private final int priority;
    private final int[] order;
    private final int[][] gains=new int[5][];
    private final int[] risks=new int[5];
    private final double[] scores=new double[5];
    private int count, best=-1;
    private boolean enough, extra, checkPower, compareStamina;
    private int gearMask;
    private boolean scoutingGear;
    private int researchLeft=-1, daysToExam=-1,trainingTurns;
    private int scoutedResearch=-1;
    private final int[] projected={-1,-1,-1,-1,-1};
    void exam(int remaining) {if(count==0 && remaining>0){researchLeft=remaining;daysToExam=0;}}
    void beforeExam(int days,int remaining,boolean race) {
        // The countdown excludes today. Reserve a turn only for a mandatory
        // race visible in this cycle. Never assume a research reward for it.
        int available=days+(race?0:1);
        if(count==0 && days>=1 && days<=12 && remaining>30*available && remaining<=5000) {
            researchLeft=remaining;
            daysToExam=days;
            trainingTurns=available;
        }
    }
    private boolean behindExamPace() {
        return daysToExam>0 && energy>=55 && best>=0 && projected[best]>0 &&
                (researchLeft-projected[best])*trainingTurns<researchLeft;
    }
    boolean trackingExam(){return daysToExam>=0;}
    void research(int i,int left) {
        if(researchLeft>0 && !seen(i) && left>=0 && left<=researchLeft)projected[i]=left;
    }
    boolean sameResearch(int i,int value) {return projected[i]<0 || projected[i]==value;}
    void mechanicalGears(int mask) {
        if(count==0 && mask>=0 && mask<32)gearMask=mask;
    }
    private boolean geared(int i){return (gearMask & (1<<i))!=0;}

    UraWeights(int energy,int[] stats) {
        this(energy,stats,UraPolicy.DEFAULT);
    }

    UraWeights(int energy,int[] stats,UraPolicy policy) {
        this(energy,stats,policy,0);
    }

    UraWeights(int energy,int[] stats,UraPolicy policy,int decisions) {
        this.policy=policy;
        this.energy=energy;
        this.stats=stats.clone();
        progress=UraPolicy.progress(decisions);
        int speed=stats[0],stamina=stats[1],wisdom=stats[4];
        watchStamina=energy>=62 && speed>stamina+105 && stamina<policy.goal(1);
        bonus=watchStamina && stamina<=wisdom+100;
        int behind=-1;
        double largest=.08;
        for (int i=0;i<5;i++) {
            int goal=policy.goal(i);
            targets[i]=policy.target(i,progress);
            weights[i]*=Math.max(.3,Math.min(1.2,1.2-.6*stats[i]/goal));
            double gap=Math.max(0,targets[i]-stats[i])/(double)goal;
            catchUp[i]=Math.min(.20,.7*gap);
            if (gap>largest) {behind=i;largest=gap;}
        }
        priority=behind;
        if (speed<Math.min(990,stamina*1.18)) weights[0]*=1.28;
        if (Math.abs(stamina-wisdom)>=220) weights[stamina<wisdom?1:4]*=1.5;
        if (speed>stamina+105) weights[1]*=1.34;
        if (speed>770 && stamina<620) weights[1]*=1.38;
        boolean speedNearlyDone=speed>=policy.goal(0)-90;
        if (speedNearlyDone) weights[0]*=.59;
        if (speed>=910 && stamina<755) weights[1]*=1.35;
        for (int i=0;i<5;i++) if (stats[i]>=policy.goal(i)) weights[i]=.08;
        order=speedNearlyDone ? new int[]{1,4,2,3} : energy<=54 ? new int[]{4,1,0} : new int[]{1,0,4,2};
    }

    private double baseScore(int i,int risk,int[] gain) {
        if (energy<policy.rest || risk<0 || risk>policy.risk || gain[i]<=0) return -999;
        double v=0;
        for (int j=0;j<6;j++) v+=weights[j]*gain[j];
        if (i==4 && stats[4]<policy.goal(4)) v+=energy<62?14:energy<86?4:0;
        return Math.rint((v-risk*2)*10)/10;
    }

    boolean same(int i,int risk,int[] gain) {
        return risks[i]==risk && Arrays.equals(gains[i],gain);
    }
    String difference(int i,int risk,int[] gain,int left) {
        if(risk<0)return "未读到失败率";
        if(risk!=risks[i])return "失败率 "+risks[i]+"%→"+risk+"%";
        if(!sameResearch(i,left))return "研究差额 "+projected[i]+"→"+(left<0?"未读到":left);
        if(gains[i]!=null && gain!=null && gain.length==6) {
            for(int k=0;k<6;k++)if(gains[i][k]!=gain[k])
                return (k==5?"技能Pt":LABEL[k])+"收益 "+gains[i][k]+"→"+gain[k];
        }
        return "收益待复核";
    }
    private long changedAt=-1;
    private int[] changed;
    private int changedTab=-1;
    private boolean rescanned;
    // A transient first read can otherwise poison every later comparison.
    // Two fresh consistent readings can only invalidate the old preview
    // set. They never authorize a training tap or relax a risk check.
    boolean recheck(int i,int risk,int[] gain,int left,long now) {
        if(rescanned || i<0 || i>=5 || !seen(i) || risk<0 || risk>policy.risk ||
                risk!=risks[i] || gain==null || gain.length!=6 || gain[i]<=0 ||
                same(i,risk,gain) || !sameResearch(i,left)) {
            changed=null;return false;
        }
        if(i!=changedTab || !Arrays.equals(gain,changed) || now<=changedAt || now-changedAt>2200) {
            changed=gain.clone();changedTab=i;changedAt=now;
            return false;
        }
        if(now-changedAt<220)return false;
        Arrays.fill(gains,null);Arrays.fill(scores,0);Arrays.fill(risks,0);Arrays.fill(projected,-1);
        count=0;best=scoutedResearch=-1;
        enough=extra=checkPower=compareStamina=scoutingGear=false;
        rescanned=true;changed=null;
        return true;
    }
    boolean seen(int i) {return gains[i]!=null;}
    boolean started() {return count>0;}
    void observe(int i,int risk,int[] gain) {
        if (seen(i)) return;
        gains[i]=gain.clone(); risks[i]=risk;
        // Only the optional extra power preview must show a stamina gain.
        // A normal power preview remains eligible on its own merits.
        double base=checkPower && i==2 && gain[1]<=0 ? -999 : baseScore(i,risk,gain);
        double s=base;
        if (base>0) {
            // Include secondary gains. An attribute already above its curve gets no catch-up boost.
            for (int j=0;j<5;j++) s+=catchUp[j]*weights[j]*gain[j];
            int focus=policy.focus==1 ? 1 : 4;
            if (policy.focus!=0 && stats[focus]<policy.goal(focus))
                s+=.08*weights[focus]*gain[focus];
            if(geared(i))s+=MechaGear.reward(base,risk,progress);
            s=Math.rint(s*10)/10;
        }
        if (bonus && i==1 && base>0) s=Math.rint((s+.2*gain[1])*10)/10;
        scores[i]=s;
        ++count;
        // An extra stamina preview measures missed opportunities without modifying this trial.
        if (extra || i==scoutedResearch) return;
        // A new preview must never lower the original stamina gain, cost
        // skill points or raise the risk just to train a second attribute.
        if (compareStamina && i==2 && (risk>risks[1] || gain[1]<gains[1][1] ||
                gain[5]<gains[1][5])) return;
        if (s>0 && (best<0 || s>scores[best])) best=i;
        // A preference can win the comparison but cannot trigger the 59-point cutoff.
        enough|=base>=59 || i==4 && energy<=49 && s>=32 || (count>=3 && best>=0 && scores[best]>=36);
    }
    private boolean behindBoth() {
        return policy.pairGains && progress>=25 && progress<=75 && energy>=62 &&
                (targets[1]-stats[1])*100>8*policy.goal(1) && stats[2]<targets[2];
    }
    int next() {
        if(daysToExam==0) {
            for(int i:new int[]{4,1,0,2,3})if(!seen(i))return i;
            return -1;
        }
        // Cover the largest material deficit once, even when the original order omits this stat.
        if (priority>=0 && !seen(priority)) return priority;
        if (!enough) for (int i:order) if (!seen(i)) return i;
        // Compare secondary stamina after a weak stamina preview in automatic
        // mode, or when the existing favourite offers no stamina at all.
        if (policy.focus==1 && energy>=62 && (targets[1]-stats[1])*100>8*policy.goal(1)) {
            if (!seen(1)) return 1;
            if (best==1 && !seen(2) && behindBoth() && gains[1][1]<=18) {
                compareStamina=true;
                return 2;
            }
            if (!seen(2) && best>=0 && gains[best][1]==0 && stats[2]<policy.goal(2)) {
                checkPower=true;
                return 2;
            }
        }
        // At most one extra comparison. Leave high-value and low-energy choices alone.
        if(!scoutingGear && gearMask!=0 && best>=0 && !geared(best) && !compareStamina &&
                !checkPower && energy>=55 && scores[best]<48 && progress<100) {
            for(int i:new int[]{1,0,4,2,3})if(geared(i) && !seen(i) && stats[i]<policy.goal(i)) {
                scoutingGear=true;return i;
            }
        }
        // One additional geared preview at most, without changing reserve,
        // risk limits, low-energy wisdom or measurement-only comparisons.
        if(behindExamPace() && scoutedResearch<0 && !scoutingGear && !checkPower && !compareStamina && !extra) {
            for(int i:new int[]{1,0,4,2,3})if(!seen(i) && geared(i) && stats[i]<policy.goal(i)) {
                scoutedResearch=i;
                return i;
            }
        }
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
        if(daysToExam==0 && best>=0) {
            int pick=best;
            // The panel's remaining level already includes the preview.
            // Only prefer a documented improvement over another legible one.
            for(int i=0;i<5;i++)if(scores[i]>0 && projected[i]>=0 && risks[i]<=risks[best] &&
                    (projected[i]==0 && projected[pick]!=0 ||
                     projected[pick]>0 && projected[i]<projected[pick] && scores[i]>=scores[best]*.7 ||
                     projected[i]==projected[pick] && scores[i]>scores[pick]))pick=i;
            return pick;
        }
        if(best>=0 && best!=4 && seen(4) && stats[4]<policy.goal(4) && stats[4]<stats[1] &&
                preferWisdom(energy,risks[best],scores[best],risks[4],scores[4])) return 4;
        // Only spend speed already ahead of this stage's curve. Preserve
        // power and risk, and leave strong speed opportunities alone.
        if (best==0 && behindBoth() && seen(2) && scores[2]>0 &&
                risks[2]<=risks[0] && gains[2][1]-gains[0][1]>=10 &&
                stats[0]-targets[0]>=Math.max(1,gains[0][0]-gains[2][0]) &&
                gains[2][2]>=gains[0][2] && gains[0][5]-gains[2][5]<=5 &&
                scores[2]*5>=scores[0]*4) return 2;
        if(behindExamPace()) {
            int pick=best;
            for(int i=0;i<5;i++) {
                if(i==best || extra && i==1 || compareStamina && i==2 ||
                        projected[i]<0 || projected[best]-projected[i]<5 ||
                        scores[i]<=0 || risks[i]>risks[best] || scores[i]<scores[best]*.9 ||
                        gains[i][1]<gains[best][1] || gains[i][5]+3<gains[best][5])continue;
                if(projected[i]<projected[pick] || projected[i]==projected[pick] && scores[i]>scores[pick])
                    pick=i;
            }
            return pick;
        }
        return best;
    }
    String state() {
        return energy+"% "+Arrays.toString(stats)+" 进度"+progress+"% 阶段目标"+Arrays.toString(targets);
    }
    String summary() {
        StringBuilder s=new StringBuilder(state());
        int pick=best();
        if(researchLeft>0 && pick>=0)s.append(daysToExam==0?" UGE差额":" UGE前"+daysToExam+"回合差额").append(researchLeft).append("→")
                .append(projected[pick]<0?"待核对":Integer.toString(projected[pick]));
        if(daysToExam>0 && pick>=0)s.append(" 可练≤").append(trainingTurns);
        if(gearMask!=0) {
            s.append(" 齿轮");
            for(int j=0;j<5;j++)if(geared(j))s.append(LABEL[j]);
            if(pick>=0 && geared(pick))s.append("命中");
        }
        if (pick==4 && best!=4) s.append(" 低体力择智");
        if (compareStamina) s.append(" 耐力收益偏低，补看力量");
        if (pick==2 && (best==0 || compareStamina)) s.append(" 力量兼补耐力");
        if (checkPower) s.append(" 耐力落后，比较力量训练");
        if (watchStamina) s.append(bonus?" 耐+0.2":" 耐+0");
        for (int i=0;i<5;i++) if (seen(i)) {
            s.append(" ").append(LABEL[i]);
            if (i==1 && extra) s.append("(补看)");
            s.append(scores[i]).append('/').append(risks[i]).append('%').append(Arrays.toString(gains[i]));
        }
        // Reuse only the previews actually read this turn. The UI reports
        // the gap after each choice, with zero meaning the goal is met.
        if(trackingExam() && pick>=0) {
            StringBuilder gaps=new StringBuilder();
            for(int i=0;i<5;i++)if(seen(i)) {
                if(gaps.length()!=0)gaps.append('、');
                gaps.append(LABEL[i]).append(projected[i]<0?"?":Integer.toString(projected[i]));
            }
            s.append(" 预览后还差[").append(gaps).append(']');
        }
        return s.toString();
    }
}
