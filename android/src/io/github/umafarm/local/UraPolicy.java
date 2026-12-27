package io.github.umafarm.local;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Immutable settings for one run. Never reuse a different scenario's plan. */
final class UraPolicy {
    private static final int[] RECOMMENDED={1100,1100,900,400,1100};
    // Fraction of growth above a nominal 100 at each quarter of a normal URA career.
    // Speed and power tend to rise earlier. These are planning targets, not predicted stats.
    private static final int[][] GROWTH={
            {0,26,52,82,100}, {0,18,36,61,100}, {0,25,48,72,100},
            {0,15,33,58,100}, {0,13,32,60,100}
    };
    private static final int[] SHIFT={0,8,12,8,0};
    static final UraPolicy DEFAULT=new UraPolicy(0,40,5,RECOMMENDED,0,false);
    final int focus,rest,risk,pace;
    final boolean pairGains;
    private final int[] goals;

    private UraPolicy(int focus,int rest,int risk,int[] goals,int pace,boolean pairGains) {
        this.focus=focus;
        this.rest=rest;
        this.risk=risk;
        this.goals=goals;
        this.pace=pace;
        this.pairGains=pairGains && focus==1;
    }

    static UraPolicy of(int focus,int rest,int risk) {
        // An unrecognised setting cannot allow more risk or a later rest.
        return new UraPolicy(focus==1 || focus==2 ? focus : 0,rest==40 ? 40 : 50,
                risk==3 || risk==5 ? risk : 0,RECOMMENDED,0,false);
    }

    UraPolicy withGoals(int[] requested,int pace) {
        int[] next=goals.clone();
        if (requested!=null) for (int i=0;i<Math.min(next.length,requested.length);i++) {
            int value=Math.max(300,Math.min(1700,requested[i]));
            next[i]=((value+25)/50)*50;
        }
        return new UraPolicy(focus,rest,risk,next,pace==1 || pace==2 ? pace : 0,pairGains);
    }

    UraPolicy withPairGains(boolean enabled) {
        return new UraPolicy(focus,rest,risk,goals,pace,enabled);
    }

    int goal(int index) {return goals[index];}

    static int progress(int decisions) {
        return (Math.max(0,Math.min(66,decisions))*100+33)/66;
    }

    int target(int index,int progress) {
        int p=Math.max(0,Math.min(100,progress));
        int k=Math.min(3,p/25),offset=p-25*k;
        int direction=pace==1 ? 1 : pace==2 ? -1 : 0;
        int from=GROWTH[index][k]+direction*SHIFT[k];
        int to=GROWTH[index][k+1]+direction*SHIFT[k+1];
        int fraction=(25-offset)*from+offset*to;
        return 100+((goal(index)-100)*fraction+1250)/2500;
    }

    String summary() {
        String style=focus==1 ? "稍偏耐力" : focus==2 ? "稍偏智力" : "均衡训练";
        return "本局"+style+"，体力低于 "+rest+"% 就休息，"+
                (risk==0 ? "只练失败率为零的项目。" : "只练失败率不超过 "+risk+"% 的项目。");
    }

    // The first line can include the local history timestamp. Ignore factor names, rolls and trace.
    private static final Pattern RESULT=Pattern.compile(
            "^(?:[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}\\s+)?(?:培育完成\\s*·\\s*)?"+
            "评分\\s*(?:[0-9]{1,6}|待核对|\\?)\\s*·\\s*速耐力毅智\\s*"+
            "([0-9]{3,4})/([0-9]{3,4})/([0-9]{3,4})/([0-9]{3,4})/([0-9]{3,4})"+
            "\\s*·\\s*([0-9]{1,2})战([0-9]{1,2})胜\\s*(?:·|$)");

    private static int[] read(String result,UraScenario scenario) {
        if (result==null) return null;
        int end=result.indexOf('\n');
        String line=(end<0 ? result : result.substring(0,end)).replace('　',' ').trim();
        Matcher match=RESULT.matcher(line);
        if (!match.find()) return null;
        int[] values=new int[7];
        for (int i=0;i<values.length;i++) {
            values[i]=Integer.parseInt(match.group(i+1));
            if (i<5 && (values[i]<100 || values[i]>UraScenario.statLimit(scenario))) return null;
        }
        if (values[5]==0 || values[6]>values[5]) return null;
        return values;
    }

    private enum Choice {
        SHORT(0,"还没有连续两局完整记录，先按均衡练。"),
        UNKNOWN(0,"最近两局的属性或战绩有缺项，先按均衡练。"),
        RACE(0,"两局都要至少跑 10 场、胜率达到 90% 才微调。这局先均衡练。"),
        STAMINA(1,"连续两局低于 900。中段耐力和力量都落后时，会比较练哪项能一起补。"),
        WISDOM(2,"耐力都到了 900，智力都低于 800，这局多练智力。"),
        BALANCED(0,"最近两局没有同时触发补强条件，保持均衡。");

        final int focus;
        final String reason;
        Choice(int focus,String reason) {this.focus=focus;this.reason=reason;}
    }

    private static Choice choose(String[] results,UraScenario scenario) {
        if (results==null || results.length<2) return Choice.SHORT;
        // Two consecutive results must agree. Never skip over unreadable or weak races.
        int[] a=read(results[0],scenario),b=read(results[1],scenario);
        if (a==null || b==null) return Choice.UNKNOWN;
        if (a[5]<10 || b[5]<10 || a[6]*10<a[5]*9 || b[6]*10<b[5]*9) return Choice.RACE;
        if (a[1]<900 && b[1]<900) return Choice.STAMINA;
        if (a[1]>=900 && b[1]>=900 && a[4]<800 && b[4]<800) return Choice.WISDOM;
        return Choice.BALANCED;
    }

    static UraPolicy automatic(String[] results) {
        return automatic(results,UraScenario.NORMAL);
    }
    static UraPolicy automatic(String[] results,UraScenario scenario) {
        return of(choose(results,scenario).focus,DEFAULT.rest,DEFAULT.risk).withPairGains(true);
    }

    static String reason(String[] results) {
        return reason(results,UraScenario.NORMAL);
    }
    static String reason(String[] results,UraScenario scenario) {
        Choice choice=choose(results,scenario);
        if(choice==Choice.SHORT || choice==Choice.UNKNOWN || choice==Choice.RACE) return choice.reason;
        int[] newest=read(results[0],scenario),older=read(results[1],scenario);
        String stamina="耐力 "+older[1]+" → "+newest[1];
        String wisdom="智力 "+older[4]+" → "+newest[4];
        if(choice==Choice.STAMINA) return stamina+"。"+choice.reason;
        if(choice==Choice.WISDOM) return wisdom+"。"+choice.reason;
        return stamina+"，"+wisdom+"。\n"+choice.reason;
    }
}
