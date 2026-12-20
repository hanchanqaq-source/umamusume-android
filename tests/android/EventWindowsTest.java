package io.github.umafarm.local;
import java.time.Instant;
import java.util.*;
public final class EventWindowsTest {
    static void check(boolean ok) {if (!ok) throw new AssertionError("event rollover");}
    public static void main(String[] args) {
        long t=Instant.parse("2026-12-20T14:00:00Z").toEpochMilli();
        List<EventWindows.Window> now=EventWindows.active(t);
        check(now.size()==3 && now.get(0).until().equals("12/21 04:59"));
        for (EventWindows.Window w:now) {
            check(!EventWindows.active(w.from-1).contains(w) && EventWindows.active(w.from).contains(w));
            check(EventWindows.active(w.to-1).contains(w) && !EventWindows.active(w.to).contains(w));
            check(EventWindows.expired(w.name,w.to));
        }
        check(EventWindows.active(Instant.parse("2027-02-02T00:00:00Z").toEpochMilli()).isEmpty());
        Set<String> done=new HashSet<>(Arrays.asList("a","b"));
        Set<String> keep=new HashSet<>(Arrays.asList("a","c"));
        check(EventWindows.marks(done,keep,true).size()==2);
        check(EventWindows.marks(done,keep,false).equals(Collections.singleton("a")) && done.size()==2);
        check(MissionBook.type("在希望S中獲勝")==3);
        check(MissionBook.progress("2/5",151,380));
        check(MissionBook.progress("0/5",0,380) && MissionBook.progress("5000000/5000000",372,372));
        for (String bad:new String[]{"2/0","-2/5","2/500","1/1","3/2","2/","2/5x"})
            check(!MissionBook.progress(bad,151,380));
        check(MissionBook.caption("秋季G丨聲援任務","朝日FS",true).equals("秋季GI聲援任務朝日盃FS"));
        check(MissionBook.caption("秋季G丨聲援任務","",true).isEmpty());
        check(MissionBook.caption("","半行文字",false).isEmpty());
        check(MissionBook.type(MissionBook.caption("在隧伍競技場累計","獲得積分",false))==2);
        System.out.println("TW mission windows, expiry and cross-day marks OK");
    }
}
