package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import static io.github.umafarm.local.ClimaxCalendar.*;

/** Only local deviations from the published route. No registration or live race actions. */
final class RaceDraft {
    final Set<String> changes;
    RaceDraft(Set<String> saved) {
        changes = saved == null ? new HashSet<>() : new HashSet<>(saved);
    }

    static String key(Race race) {
        return race.year + "/" + race.month + "/" + (race.late ? 1 : 0) + "/" + race.name;
    }

    static List<Race> options(int year) {
        List<Race> out = new ArrayList<>();
        Set<String> added = new HashSet<>();
        for (int r : new int[]{SHORT,MILE,LONG})
            for (Race race : races(r,year)) if (added.add(key(race))) out.add(race);
        out.sort((a,b) -> Integer.compare(slot(a),slot(b)));
        return out;
    }

    static int slot(Race race) { return (race.year*12+race.month)*2 + (race.late ? 1 : 0); }

    private static Set<String> original(int route, int year) {
        Set<String> initial = new HashSet<>();
        for (Race r : races(route,year)) initial.add(key(r));
        return initial;
    }

    List<Race> year(int route, int year) {
        List<Race> out = new ArrayList<>();
        Set<String> base = original(route,year);
        Set<Integer> slots = new HashSet<>();
        for (Race r : options(year)) {
            if (base.contains(key(r)) == changes.contains(route + "/" + key(r))) continue;
            if (!slots.add(slot(r))) return races(route,year);
            out.add(r);
        }
        return out;
    }

    boolean save(int route, int year, List<Race> selected) {
        Set<Integer> slots = new HashSet<>();
        Set<String> names = new HashSet<>();
        List<Race> allowed = options(year);
        for (Race r : selected) {
            if (!allowed.contains(r) || !slots.add(slot(r))) return false;
            names.add(key(r));
        }
        Set<String> base = original(route,year);
        for (Race r : allowed) {
            String id = route + "/" + key(r);
            if (base.contains(key(r)) != names.contains(key(r))) changes.add(id);
            else changes.remove(id);
        }
        return true;
    }

    boolean edited(int route) {
        for (String key : changes) if (key.startsWith(route+"/")) return true;
        return false;
    }

    int total(int route) {
        int n = 0;
        for (int i=1; i<=3; i++) n += year(route,i).size();
        return n;
    }

    boolean crowded(int route) {
        int previous = -1, run = 0;
        for (int i=1; i<=3; i++) for (Race race : year(route,i)) {
            int now = slot(race);
            run = now == previous + 1 ? run+1 : 1;
            if (run >= 3) return true;
            previous = now;
        }
        return false;
    }
}
