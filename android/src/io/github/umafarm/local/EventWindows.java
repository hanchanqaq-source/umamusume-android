package io.github.umafarm.local;

import java.util.List;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Offline TW schedule hints. The in-game task text and conditions take precedence. */
final class EventWindows {
    static final ZoneOffset TW=ZoneOffset.ofHours(8);
    private static final DateTimeFormatter FORMAT=DateTimeFormatter.ofPattern("MM/dd HH:mm",Locale.ROOT);
    static final class Window {
        final String name;
        final long from,to;
        Window(String name,String start,String until) {
            this.name=name;
            from=LocalDateTime.parse(start).toInstant(TW).toEpochMilli();
            to=LocalDateTime.parse(until).toInstant(TW).toEpochMilli();
        }
        String until() {return FORMAT.format(Instant.ofEpochMilli(to-1).atOffset(TW));}
    }
    private static final Window[] LIST={
        new Window("秋季 GⅠ · 朝日盃 FS 声援任务","2026-12-14T05:00","2026-12-21T05:00"),
        new Window("秋季 GⅠ · 希望 S 声援任务","2026-12-20T05:00","2026-12-27T05:00"),
        new Window("秋季 GⅠ · 有馬紀念声援任务","2026-12-21T05:00","2026-12-28T05:00"),
        new Window("秋季 GⅠ · 東京大賞典声援任务","2026-12-23T05:00","2026-12-30T05:00"),
        new Window("4.5 周年纪念任务 · 第 1 弹","2026-12-17T12:00","2027-02-02T05:00"),
        new Window("4.5 周年纪念任务 · 第 2 弹","2026-12-27T12:00","2027-02-02T05:00")
    };
    static List<Window> active(long now) {
        List<Window> list=new ArrayList<>();
        for (Window w:LIST) if (now>=w.from && now<w.to) list.add(w);
        return list;
    }
    static boolean expired(String name,long now) {
        for (Window w:LIST) if (w.name.equals(name)) return now>=w.to;
        return false;
    }
    static Set<String> marks(Set<String> done,Set<String> kept,boolean sameDay) {
        Set<String> result=new HashSet<>(done);
        if (!sameDay) result.retainAll(kept);
        return result;
    }
}
