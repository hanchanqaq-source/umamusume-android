package io.github.umafarm.local;

import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.Map;
import static io.github.umafarm.local.DailyChecklist.EVENT;
import static io.github.umafarm.local.DailyFlow.*;

/** Navigation only. A recognized objective can never authorize a challenge or a claim. */
final class MissionRoute {
    static final class Page {
        final int tab; // 0 daily, 1 limited overview, 3 details
        final Map<String,Integer> rows=new LinkedHashMap<>();
        Page(int tab) {this.tab=tab;}
        void add(String text,int y) {rows.put(text,y);}
        String text() {return String.join("\n",rows.keySet());}
        Step step(int type,int x,int y) {
            return new Step(type,EVENT,x,y,tab,tab+"|"+rows.toString());
        }
    }

    final MissionBook book=new MissionBook();
    private final HashSet<String> opened=new HashSet<>(), seen=new HashSet<>();
    private int expect=-1,scrolls,detailScrolls;
    private boolean fromDetail;
    boolean finished,partial;
    boolean active() {return !finished && expect>=0;}

    Step next(Page p) {
        if (finished || p==null || expect>=0 && expect!=p.tab) return null;
        if (p.tab==0) return p.step(EVENT_LIMITED,615,484);
        if (p.tab!=1 && p.tab!=3) return null;
        boolean fresh=false;
        for (Map.Entry<String,Integer> e:p.rows.entrySet()) {
            String row=e.getKey(),k=MissionBook.key(row);
            if (!seen.contains(k)) fresh=true;
            // Only an identified, unfinished list entry with its own disclosure arrow.
            int y=e.getValue();
            if (p.tab==1 && !fromDetail && y>=565 && y<=978 && opened.size()<5 &&
                    !opened.contains(k) && !MissionBook.met(row) && !DailyText.sensitive(row))
                return p.step(EVENT_OPEN,365,y);
        }
        if (!fromDetail && fresh && scrolls<4 && (p.tab==1 || detailScrolls<2))
            return p.step(EVENT_SCROLL,305,842);
        return p.step(p.tab==3 ? EVENT_BACK : EVENT_EXIT,79,1081);
    }

    void accept(Step s,Page p) {
        if (!valid(s) || !s.same(next(p))) throw new IllegalStateException("Mission page changed");
        book.merge(p.text(),true);
        if (book.items.size()>=MissionBook.MAX || p.tab==3 && p.rows.isEmpty()) partial=true;
        if (s.type==EVENT_BACK || s.type==EVENT_EXIT) {
            for (Map.Entry<String,Integer> e:p.rows.entrySet()) {
                String k=MissionBook.key(e.getKey());
                if (!seen.contains(k) && (scrolls>=4 || p.tab==3 && detailScrolls>=2)) partial=true;
                if (p.tab==1 && !opened.contains(k) && !MissionBook.met(e.getKey()) &&
                        !DailyText.sensitive(e.getKey()) && (fromDetail || opened.size()>=5 || e.getValue()==0))
                    partial=true;
            }
        }
        if (s.type==EVENT_OPEN) {
            for (Map.Entry<String,Integer> e:p.rows.entrySet())
                if (e.getValue()==s.y) opened.add(MissionBook.key(e.getKey()));
            expect=3;
            detailScrolls=0;
        } else if (s.type==EVENT_SCROLL) {
            for (String row:p.rows.keySet()) seen.add(MissionBook.key(row));
            expect=p.tab;
            if (p.tab==3) detailScrolls++;
            scrolls++;
        } else if (s.type==EVENT_EXIT) finished=true;
        else {
            fromDetail=s.type==EVENT_BACK && opened.isEmpty();
            expect=1;
        }
    }

    static boolean valid(Step s) {
        if (s.job!=EVENT || !s.key.startsWith(s.value+"|")) return false;
        switch(s.type) {
            case EVENT_LIMITED:return s.value==0 && s.x==615 && s.y==484;
            case EVENT_OPEN:return s.value==1 && s.x==365 && s.y>=565 && s.y<=978;
            case EVENT_SCROLL:return (s.value==1 || s.value==3) && s.x==305 && s.y==842;
            case EVENT_BACK:return s.value==3 && s.x==79 && s.y==1081;
            case EVENT_EXIT:return s.value==1 && s.x==79 && s.y==1081;
            default:return false;
        }
    }
}
