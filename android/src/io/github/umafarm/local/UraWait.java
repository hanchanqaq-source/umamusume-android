package io.github.umafarm.local;

/** Count confirmed game loading only toward bounded receipt waits.
 * Frame age, consecutive reads, confirmation expiry and the UI use wall time.
 * A new action starts a fresh budget but never jumps the receipt clock. */
final class UraWait {
    private final DailyWait held=new DailyWait();
    private long credited,last;
    long receiptTime(long now) {
        last=now;
        return held.elapsed(0,now)-credited;
    }
    void observe(int phase,long now) {
        last=now;
        if(phase==DailyWait.NET || phase==DailyWait.LOAD)held.seen(phase,now);
        else held.resume(now);
    }
    long elapsed(long begin,long now) {return held.elapsed(begin,now);}
    void reset() {
        credited+=last-held.elapsed(0,last);
        held.reset();
    }
}
