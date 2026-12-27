package io.github.umafarm.local;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded result headers, independent of the five full traces. One key per edition and scenario. */
final class UraSeries {
    static final int LIMIT=20;
    private static final Pattern STATS=Pattern.compile(
            "速耐力毅智\\s*\\d{3,4}/(\\d{3,4})/\\d{3,4}/\\d{3,4}/\\d{3,4}(?:\\s|$)");
    final UraProfile profile;
    int n,valid,staminaThree,white,both,stats,above,seconds,timed,staminaTotal;

    static String key(UraProfile p) {return UraScenario.NORMAL.samples(p);}
    static int duration(long start,long end) {
        // Invalid wall clock or a run interrupted overnight must not dominate time comparisons.
        long seconds=start>0 && end>start?(end-start)/1000:0;
        return seconds>86400?0:(int)seconds;
    }
    static String add(String old,String result,long start,long end) {
        if(result==null || result.isEmpty())return old;
        int time=duration(start,end);
        String line=result.split("[\\r\\n]",2)[0].replace('\t',' ');
        if(line.length()>1400)line="记录过长，因子待核对";
        StringBuilder value=new StringBuilder().append(time).append('\t').append(line);
        int saved=1;
        for(String previous:old.split("\n")) {
            if(previous.isEmpty() || previous.length()>1410)continue;
            if(saved++>=LIMIT)break;
            value.append('\n').append(previous);
        }
        return value.toString();
    }

    UraSeries(UraProfile profile,String rows) {
        this(profile,rows,UraScenario.NORMAL);
    }
    UraSeries(UraProfile profile,String rows,UraScenario scenario) {
        this.profile=profile;
        for(String line:rows.split("\n")) {
            if(n>=LIMIT)break;
            String[] fields=line.split("\t",2);
            if(fields.length!=2 || !fields[0].matches("[0-9]{1,5}") || fields[1].isEmpty())continue;
            n++;
            int duration=Integer.parseInt(fields[0]);
            if(duration>0 && duration<=86400){seconds+=duration;timed++;}
            String result=fields[1];
            Matcher m=STATS.matcher(result);
            if(m.find()) {
                int stamina=Integer.parseInt(m.group(1));
                if(stamina>=100 && stamina<=UraScenario.statLimit(scenario)) {
                    staminaTotal+=stamina;
                    stats++;
                    if(stamina>=1100)above++;
                }
            }
            UraRecap r=new UraRecap(result,profile);
            if(!r.confirmed)continue;
            valid++;
            if(r.staminaThree)staminaThree++;
            if(r.goalWhite)white++;
            if(r.staminaThree && r.goalWhite)both++;
        }
    }

    String detail() {
        String duration=timed==0?"耗时待核对":"平均 "+Math.round(seconds/60f/timed)+" 分钟（"+timed+" 局）";
        String values=stats==0?"耐力待核对":"平均耐力 "+Math.round((float)staminaTotal/stats)+" · 达 1100 有 "+above+"/"+stats;
        String outcomes=valid==0?"没有完整因子回执":"耐力三星 "+staminaThree+"/"+valid+
                " · 目标白 "+white+"/"+valid+" · 同时命中 "+both+"/"+valid;
        return n+" 局 · "+duration+"\n"+values+"\n"+outcomes+
                (n>valid?"\n另有 "+(n-valid)+" 局因子待核对":"");
    }
}
