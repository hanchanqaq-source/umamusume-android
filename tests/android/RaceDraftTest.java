package io.github.umafarm.local;
import java.util.*;
import static io.github.umafarm.local.ClimaxCalendar.*;

public final class RaceDraftTest {
    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    public static void main(String[] args) {
        RaceDraft draft = new RaceDraft(null);
        for (int route : new int[]{SHORT,MILE,LONG}) {
            check(!draft.edited(route) && draft.total(route)==count(route));
            check(!draft.crowded(route));
            for (int year=1;year<=3;year++) {
                List<Race> list = draft.year(route,year);
                check(list.size() == races(route,year).size());
                for (Race original : races(route,year))
                    check(list.stream().anyMatch(r -> RaceDraft.key(r).equals(RaceDraft.key(original))));
                check(draft.save(route,year,list));
                check(draft.changes.isEmpty());
            }
        }
        List<Race> first = draft.year(MILE,1);
        first.remove(0);
        check(draft.save(MILE,1,first) && draft.edited(MILE) && draft.total(MILE)==count(MILE)-1);
        RaceDraft copy = new RaceDraft(draft.changes);
        check(!copy.save(MILE,1,RaceDraft.options(1)));
        check(copy.total(MILE)==draft.total(MILE));
        check(!copy.save(MILE,1,draft.year(MILE,2)));
        check(copy.save(MILE,1,new ArrayList<>()) && copy.year(MILE,1).isEmpty());
        check(!draft.year(MILE,1).isEmpty() && !draft.edited(LONG));
        check(draft.save(MILE,1,races(MILE,1)) && draft.changes.isEmpty());
        List<Race> expanded = draft.year(MILE,2);
        expanded.add(races(SHORT,2).get(0));
        check(draft.save(MILE,2,expanded) && draft.total(MILE)==count(MILE)+1);
        System.out.println("RaceDraft OK");
    }
}
