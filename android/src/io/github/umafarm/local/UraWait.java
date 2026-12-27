package io.github.umafarm.local;

/** Count confirmed game loading only toward bounded receipt waits.
 * Frame age, consecutive reads, confirmation expiry and the UI use wall time.
 * A new action starts a fresh budget but never jumps the receipt clock. */
final class UraWait {
    private final DailyWait held=new DailyWait();
    private long credited,last;
    private long baseline,first=-1,longest,within;
    long receiptTime(long now) {
        last=now;
        return held.elapsed(0,now)-credited;
    }
    void observe(int phase,long now) {
        if(first<0)first=now;
        last=now;
        if(phase==DailyWait.NET || phase==DailyWait.LOAD)held.seen(phase,now);
        else held.resume(now);
    }
    long elapsed(long begin,long now) {return held.elapsed(begin,now);}
    void reset() {
        long allowed=last-held.elapsed(0,last);
        if(first>=0 && last-first>longest) {
            longest=last-first;
            within=Math.min(longest,allowed);
        }
        first=-1;
        credited+=allowed;
        held.reset();
    }
    // These measurements are for the final receipt only. Exclude setup and
    // keep the original monotonic clock and submission guards unchanged.
    void beginRun() {
        baseline=credited;
        first=-1;
        longest=within=0;
    }
    private static String span(long seconds) {
        if(seconds<60)return seconds+"秒";
        return (seconds/60)+"分"+(seconds%60<10?"0":"")+seconds%60+"秒";
    }
    String report(int totalSeconds,boolean resumed) {
        String full=totalSeconds>0?"全程 "+span(totalSeconds)+"（含暂停）":"全程用时待核对";
        if(longest<1000)return "用时 · "+full;
        return "用时 · "+full+" · "+(resumed?"接续后":"")+"最长等待 "+span(longest/1000)+
                "，其中联网或加载约 "+span(within/1000)+"。"+(resumed?"接续后":"全局")+
                "可识别的联网和加载合计约 "+span((credited-baseline)/1000)+"（每次最多计 60 秒）。";
    }
}
