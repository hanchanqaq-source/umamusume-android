package io.github.umafarm.local;

import java.util.Arrays;

/** Reconcile the three visible chips with all three core totals before each edit.
 * A gesture reserves its expected readback. Stale or contradictory frames cannot
 * dispatch a second edit. The caller creates one grid per tuning session. */
final class MechaGrid {
    static final int TAB=10, WAIT=13, BLOCK=14, SUBMIT=0;
    private final int stage;
    private final boolean staminaBehind;
    private final int[] levels=new int[9];
    private final boolean[] observed=new boolean[3];
    private int[] totals;
    private int expected=-1,remaining=-1;
    private boolean submitted;
    private MechaTuning plan;

    MechaGrid(int stage,boolean staminaBehind) {
        this.stage=stage;this.staminaBehind=staminaBehind;
    }
    static int points(String text,int max) {
        // The game renders the single zero like a capital O in its small pt labels.
        if("Opt".equals(text))return 0;
        if(text==null || !text.matches("(0|[1-9][0-9]?)pt"))return -1;
        int value=Integer.parseInt(text.substring(0,text.length()-2));
        return value<=max?value:-1;
    }
    String summary() {return plan==null?"":plan.toString();}
    boolean submitted() {return submitted;}
    private int choose(int column) {expected=column;return TAB+column;}
    int observe(int tab,int en,int[] cores,int[] shown,boolean[] open,boolean ready) {
        if(submitted)return WAIT;
        if(stage<0 || stage>5 || tab<0 || tab>2 || en<0 || cores==null || cores.length!=3 ||
                shown==null || shown.length!=3 || open==null || open.length!=3)return BLOCK;
        int total=en,sum=0;
        for(int j=0;j<3;j++) {
            if(cores[j]<0 || cores[j]>15 || shown[j]<0 || shown[j]>5 ||
                    open[j]!=MechaTuning.unlocked(stage,3*tab+j) || !open[j] && shown[j]!=0)return BLOCK;
            total+=cores[j];sum+=shown[j];
        }
        if(total<5+2*stage || total>7+6*stage || cores[tab]!=sum)return BLOCK;
        if(expected>=0 && expected!=tab)return WAIT;
        if(totals==null) {
            totals=cores.clone();remaining=en;
        } else if(remaining!=en || !Arrays.equals(cores,totals))return WAIT;
        if(observed[tab]) {
            for(int j=0;j<3;j++)if(levels[3*tab+j]!=shown[j])return WAIT;
        }
        expected=-1;
        System.arraycopy(shown,0,levels,3*tab,3);
        observed[tab]=true;
        for(int col=0;col<3;col++)if(!observed[col])return choose(col);
        if(plan==null) {
            boolean[] available=new boolean[9];
            for(int j=0;j<9;j++)available[j]=MechaTuning.unlocked(stage,j);
            plan=MechaTuning.recommend(stage,total,available,staminaBehind);
            if(plan==null)return BLOCK;
        }
        int step=plan.edit(levels,remaining);
        if(step==-10)return BLOCK;
        if(step==0) {
            if(!ready || !plan.equalsReadback(levels,remaining))return WAIT;
            submitted=true;
            return SUBMIT;
        }
        int slot=Math.abs(step)-1,column=slot/3,delta=step>0?1:-1;
        if(column!=tab)return choose(column);
        if((delta>0 && remaining<1) || !open[slot%3])return BLOCK;
        levels[slot]+=delta;
        totals[column]+=delta;
        remaining-=delta;
        expected=tab;
        return step;
    }
}
