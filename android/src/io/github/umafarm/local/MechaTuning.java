package io.github.umafarm.local;

import java.util.Arrays;

/** Pure planning for one inspected UGE screen. No OCR, gestures, purchase or game state. */
final class MechaTuning {
    enum Plan { STANDARD, STAMINA, EARLY_PAIR }
    // Read the remaining research level from the live screen. Targets vary by game edition.
    // Wisdom research, hints, specialty / stamina, guts, friendship / speed, power, skill points.
    private static final int W=0,H=1,A=2,S=3,G=4,F=5,V=6,P=7,K=8;
    final int stage, budget;
    private final int[] chips;
    private MechaTuning(int stage,int budget,int[] result) {
        this.stage=stage;
        this.budget=budget;
        chips=result.clone();
    }
    int level(int slot) {return chips[slot];}
    int core(int i) {return chips[3*i]+chips[3*i+1]+chips[3*i+2];}
    boolean equalsReadback(int[] read,int remain) {return remain==0 && Arrays.equals(chips,read);}
    static boolean matchesWarning(int stage,String text) {
        if(stage==5)return "在這之後將無法調整".equals(text);
        return stage>=0 && stage<5 && "在結束下次UGE前將無法變更".equals(text);
    }
    static boolean unlocked(int stage,int slot) {
        return slot>=0 && slot<9 && stage>=0 && stage<=5 &&
            (slot!=A || stage>=2) && (slot!=F && slot!=K || stage>=4);
    }
    // The display must supply the budget and unlocks. Neither comes from an assumed exam grade.
    static MechaTuning recommend(int stage,int budget,boolean[] available,Plan plan) {
        if(plan==null || stage<0 || stage>5 || available==null || available.length!=9 ||
                budget<1 || budget>7+stage*6)return null;
        for(int j=0;j<9;j++) if(available[j]!=unlocked(stage,j))return null;
        int chestFirst=plan==Plan.STAMINA?S:G, chestSecond=plan==Plan.STAMINA?G:S;
        int[] priority;
        switch(stage) {
            case 0:
                priority=new int[]{H,H,H,P,P,P,H};
                break;
            case 1:
                // Keep the 9-point head bonus. With 11 EN compare one point
                // for each frequent research type against the usual pair.
                priority=plan==Plan.EARLY_PAIR && budget==11
                        ?new int[]{H,H,H,W,W,W,W,H,W,S,V}
                        :new int[]{H,H,H,W,W,W,W,H,W,chestFirst,chestFirst,chestFirst,H};
                break;
            case 2:
            case 3:
                priority=new int[]{A,A,A,H,H,H,W,W,W,A,A,H,W,H,W,
                    chestFirst,chestFirst,chestFirst,chestSecond,chestSecond,chestSecond,
                    chestFirst,chestFirst,chestSecond,chestSecond};
                break;
            default:
                priority=new int[]{F,F,F,S,S,S,G,G,G,F,F,S,S,G,G,K,K,K,P,P,P,
                    V,V,V,K,K,P,P,V,V,A,A,A,A,A,H,H};
        }
        if(priority.length<budget)return null;
        int[] choice=new int[9];
        for(int j=0;j<budget;j++) {
            int slot=priority[j];
            if(!available[slot] || ++choice[slot]>5)return null;
        }
        return new MechaTuning(stage,budget,choice);
    }
    // One reversible grid edit at a time. Do not submit on incomplete or paradoxical observations.
    // Values 1..9 mean raise slot, -1..-9 mean lower slot. Zero is exact, -10 is unreadable.
    int edit(int[] read,int remain) {
        if(read==null || read.length!=9 || remain<0 || remain>budget)return -10;
        int sum=remain,reduce=0,raise=0;
        for(int j=0;j<9;j++) {
            if(read[j]<0 || read[j]>5 || read[j]!=0 && !unlocked(stage,j))return -10;
            sum+=read[j];
            if(read[j]>chips[j] && reduce==0)reduce=-j-1;
            if(read[j]<chips[j] && raise==0)raise=j+1;
        }
        if(sum!=budget)return -10;
        return reduce!=0?reduce:raise;
    }
    @Override public String toString() {
        return "第 "+(stage+1)+" 次调整　"+budget+" EN　头 "+core(0)+"　胸 "+core(1)+
                "　脚 "+core(2)+"　"+Arrays.toString(chips);
    }
}
