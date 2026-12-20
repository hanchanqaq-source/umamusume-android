package io.github.umafarm.local;

import static io.github.umafarm.local.ScenarioGuide.*;

/** Starting preferences, not measured success rates. Remaining turns refer to the next goal. */
final class TrainingProfile {
    final int[] weights;
    final int goal, filter;
    private TrainingProfile(int goal,int filter,int... weights) {
        this.goal=goal;this.filter=filter;
        this.weights=weights;
    }
    static TrainingProfile of(String id,int goal,int filter,boolean sync) {
        if (sync && (goal==BLUE || goal==RACE) && selected(id,goal,filter)!=null) {
            switch(id) {
                case "ura": return new TrainingProfile(goal,filter,13,9,10,8,10);
                case "aoharu": return new TrainingProfile(goal,filter,11,9,12,8,15);
                case "climax": return new TrainingProfile(goal,filter,12,12,10,8,14);
                case "live": return new TrainingProfile(goal,filter,14,9,10,9,12);
                case "masters": return new TrainingProfile(goal,filter,12,10,13,9,11);
                case "arc": return new TrainingProfile(goal,filter,13,13,11,8,10);
                case "uaf": return new TrainingProfile(goal,filter,12,10,12,11,10);
                case "food": return new TrainingProfile(goal,filter,12,8,14,12,10);
                case "mecha": return new TrainingProfile(goal,filter,11,15,11,8,10);
                case "legends": return new TrainingProfile(goal,filter,11,10,12,11,12);
                case "island": return new TrainingProfile(goal,filter,11,11,11,11,11);
            }
        }
        return new TrainingProfile(ALL,0);
    }
    int share(int main,int second) {
        if (main<0 || main>=5 || PlanTargets.secondary(main,second)<0) return 0;
        if (weights.length==0) return 33;
        int adjustment=goal==RACE && second==1 && filter==3 ? 5 : 0;
        int pct=34+(weights[second]-weights[main])*2+adjustment;
        return Math.min(48,Math.max(20,pct));
    }
    int focus(int main,int second,int turns) {
        int legacy=PlanTargets.focus(main,second,turns);
        if (legacy<0 || turns==1 || weights.length==0 || share(main,second)==0) return legacy;
        int pct=share(main,second);
        // Distribute secondary turns evenly. Re-reading a preview never advances the schedule.
        return ((turns-1)*pct+25)/100 > ((turns-2)*pct+25)/100 ? second : main;
    }
    static int read(String first,String second) {
        if (first==null || !first.equals(second) || !first.matches("[1-9][0-9]{0,3}")) return -1;
        int n=Integer.parseInt(first);
        return n<=2000 ? n : -1;
    }
    int adapt(int main,int second,int turns,int a,int b) {
        int normal=focus(main,second,turns);
        if (normal<0 || turns<=1 || weights.length==0 || share(main,second)==0 ||
                main!=PlanTargets.primary(goal,filter) || a<=0 || b<=0) return normal;
        int[] targets=ScenarioBuilds.milestones(goal==RACE?filter:0,goal,filter,second);
        if (a>=targets[main] && b>=targets[second]) return -1;
        if (a>=targets[main]) return second;
        if (b>=targets[second]) return main;
        double relative=(double)a/targets[main]-(double)b/targets[second];
        if (Math.abs(relative)<0.20) return normal;
        return relative>0 ? second : main;
    }
    String plan(int main,int second) {
        if (share(main,second)==0) return "";
        if (weights.length==0) return "剩余回合为 3 的倍数时兼练"+STATS[second]+"。";
        int pct=share(main,second);
        return "剧本参考配比 · "+STATS[main]+" "+(100-pct)+"%　"+STATS[second]+" "+pct+"%";
    }
    String review(int[] actual,int[] targets,int remaining) {
        if (weights.length==0 || remaining<=0 || actual.length!=5 || targets.length!=5) return "";
        int best=-1;
        double need=0;
        for (int i=0;i<5;i++) {
            if (targets[i]<1 || actual[i]<0) return "";
            double gap=(targets[i]-actual[i])/(double)targets[i]*weights[i];
            if (i==PlanTargets.primary(goal,filter)) gap*=1.25;
            if (gap>need) {best=i;need=gap;}
        }
        return best<0 ? "\n五项均达标" : "\n按本次缺口和剧本权重，优先"+STATS[best]+"。";
    }
}
