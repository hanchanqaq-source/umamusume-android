package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.*;

public final class DailyLaunchTest {
    private static void check(boolean pass) {if(!pass) throw new AssertionError("daily launch");}
    public static void main(String[] args) {
        for (int selected=0;selected<256;selected++) for (int done=0;done<256;done++) {
            DailyChecklist day=new DailyChecklist(selected,1,done,0,0,0);
            int available=day.automatic(0);
            check((available & (1<<TOUR | 1<<EVENT))==0);
            check(available==day.automatic(0) && (available & ~selected)==0);
            for (int i:ORDER) {
                String mode=DailyFrames.action(DailyFrames.ONE+i);
                if (i==EVENT || i==TOUR) {check(mode.isEmpty()); continue;}
                check(DailyFrames.supported(mode) && DailyFrames.only(mode)==i && DailyFrames.batch(mode));
                check(day.permits(mode)==day.pending(i));
                int scope=DailyFrames.scope(mode,available);
                check(scope==(day.pending(i)?1<<i:0));
                check((day.automatic(1<<i) & 1<<i)==0);
            }
            check(DailyFrames.scope("daily_flow",available)==available);
            check(DailyFrames.scope("daily_probe",available)==0);
            check(DailyFrames.scope("daily_only_8",available)==0);
        }
        for(String s:new String[]{"daily_only_4","daily_only_5","daily_only_-1","daily_only_07","daily_only_7x","daily_only_"})
            check(!DailyFrames.batch(s) && !DailyFrames.supported(s));
        System.out.println("Single task isolation with 65,536 combinations OK");
    }
}
