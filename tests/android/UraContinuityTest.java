package io.github.umafarm.local;

import java.util.Random;

/**
 * Synthetic sequences for the offline JVM runner. No Android inputs or inferred
 * drop rates. Each sequence exercises a role, scenario and mode over 66 choices.
 */
public final class UraContinuityTest {
    private final Random random;
    private long now=100000,offset;
    private int runs,choices,eligible,blocked,expired,recovered,previews;
    private UraContinuityTest(long seed) {random=new Random(seed);}
    private void check(boolean good,String kind) {
        if(!good)throw new AssertionError(kind+" sequence="+runs+" choice="+choices);
    }

    // Integrate the previous observed state up to each new sample. The wait
    // budget may absorb 60 seconds per transition, never 60 per symbol change.
    private void gap(UraWait clock) {
        long start=now,credit=0;
        for(int j=0;j<12;j++) {
            int state=random.nextInt(4);
            int phase=state==1?DailyWait.NET:state==2?DailyWait.LOAD:0;
            clock.observe(phase,now);
            int delta=random.nextInt(6)==0?18000+random.nextInt(41001):100+random.nextInt(2801);
            if(phase!=0)credit=Math.min(60000L,credit+delta);
            now+=delta;
            check(clock.receiptTime(now)==now-offset-credit,"receipt time");
            check(clock.elapsed(start,now)==now-start-credit,"timeout drift");
            if(now-start-credit>52000)break;
        }
        if(now-start-credit>52000)expired++;
        else if(now-start>52000)recovered++;
        offset+=credit;
        clock.reset();
        check(clock.receiptTime(now)==now-offset && clock.elapsed(now,now)==0,"new action budget");
    }

    private void sequence(UraProfile runner,UraScenario scenario,int mode) {
        int charge=random.nextBoolean()?15:30;
        int balance=charge+random.nextInt(100-charge+1);
        String before=String.valueOf(balance),after=String.valueOf(balance-charge);
        String prompt="將消耗"+charge+"TP開始培育·確定要繼續嗎?";
        check(UraEntry.fee(before,after,prompt)==charge,"correct debit");
        check(UraEntry.fee(before,String.valueOf(balance-charge+1),prompt)==0 &&
                UraEntry.fee(before,after,prompt+"寶石")==0,"unverified debit");
        String outfit="["+runner.outfit+"]";
        UraScenario other=scenario==UraScenario.NORMAL?UraScenario.MECHA:UraScenario.NORMAL;
        check(UraEntry.matches(scenario,runner,scenario.title,"一般培育",true,runner.name,outfit) &&
                !UraEntry.matches(scenario,runner,other.title,"一般培育",true,runner.name,outfit) &&
                !UraEntry.matches(scenario,runner,scenario.title,"一般培育",true,runner.name,outfit+"?"),"identity");

        String low="评分 13000 · 速耐力毅智 1080/820/850/450/890 · 11战11胜";
        UraPolicy policy=mode==0?runner.automatic(random.nextBoolean()?new String[]{low,low}:new String[0],scenario):
                UraPolicy.of(random.nextInt(3),random.nextBoolean()?40:50,new int[]{0,3,5}[random.nextInt(3)])
                        .withGoals(new int[]{1150,1200,900,450,1050},random.nextInt(3));
        int[] stats={150,135,155,140,132};
        int energy=100;
        UraWait clock=new UraWait();
        clock.beginRun();
        offset=0;
        for(int decision=0;decision<66;decision++) {
            // An expired gap ends that observation. Further observations
            // exercise a fresh budget, not permission to send a gesture.
            gap(clock);
            UraWeights w=new UraWeights(energy,stats,policy,decision);
            int research=100+random.nextInt(460);
            if(scenario==UraScenario.MECHA) {
                w.mechanicalGears(random.nextInt(32));
                if(decision%11==10)w.exam(research);
                else w.beforeExam(10-decision%11,research,random.nextBoolean());
            }
            int[][] gains=new int[5][6];
            int[] risks=new int[5];
            int seen=0;
            for(int leg=w.next();leg!=-1;leg=w.next()) {
                check(leg>=0 && leg<5 && (seen&(1<<leg))==0,"duplicate preview");
                seen|=1<<leg;
                previews++;
                int[] gain=gains[leg];
                gain[leg]=random.nextInt(46);
                gain[(leg+2)%5]=random.nextInt(16);
                gain[5]=random.nextInt(28);
                risks[leg]=random.nextBoolean()?0:random.nextInt(10)-1;
                if(w.trackingExam())w.research(leg,random.nextInt(research+1));
                w.observe(leg,risks[leg],gain);
            }
            int pick=w.best();
            check(pick==w.best(),"unstable choice");
            if(pick<0) {
                blocked++;
                energy=Math.min(100,energy+45);
            } else {
                check(energy>=policy.rest && pick<5 && w.seen(pick) && gains[pick][pick]>0 &&
                        risks[pick]>=0 && risks[pick]<=policy.risk,"unsafe training");
                for(int i=0;i<5;i++)stats[i]=Math.min(UraScenario.statLimit(scenario),stats[i]+gains[pick][i]+random.nextInt(7));
                energy=Math.max(0,Math.min(100,energy+(pick==4?6:-17)));
                eligible++;
            }
            choices++;
        }
        runs++;
    }

    public static void main(String[] args) {
        long seed=args.length>0?Long.parseLong(args[0]):217;
        int repeats=args.length>1?Integer.parseInt(args[1]):4;
        if(repeats<1 || repeats>10000)throw new IllegalArgumentException("repeats 1 to 10000");
        UraContinuityTest test=new UraContinuityTest(seed);
        for(int i=0;i<repeats;i++)for(UraProfile p:UraProfile.values())
            for(UraScenario s:UraScenario.values())for(int mode=0;mode<2;mode++)test.sequence(p,s,mode);
        test.check(test.eligible+test.blocked==test.choices && test.expired>0 && test.recovered>0,"coverage");
        System.out.println("Synthetic seed="+seed+" sequences="+test.runs+" decisions="+test.choices+
                " previews="+test.previews+" eligible="+test.eligible+" noPick="+test.blocked+
                " waitExpired="+test.expired+" withinExtendedWait="+test.recovered);
    }
}
