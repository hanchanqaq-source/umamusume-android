package io.github.umafarm.local;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import io.github.umafarm.local.ClockPolicy.Input;
import io.github.umafarm.local.ClockPolicy.Race;
import static io.github.umafarm.local.ClockPolicy.Race.*;

public final class ClockPolicyTest {
    private static int checks;
    private static final Input A = retry("A", DEBUT, false, 3);
    private static final Input B = retry("B", G1, false, 2);
    private static final Input FREE = retry("A", DEBUT, true, 0);
    private static final EnumSet<Race> ALL = EnumSet.complementOf(EnumSet.of(UNKNOWN));

    private static Input retry(String raceId, Race race, boolean free, int inventory) {
        return new Input(raceId, race, true, true, free, inventory, false);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("ClockPolicy check " + checks);
        checks++;
    }

    private static void reject(ClockPolicy p, Input in) {
        int used = p.used(), free = p.freeUsed();
        check(!p.review(in).allowed);
        ClockPolicy.Decision result = p.confirm(in, "not-recorded");
        check(!result.allowed && !result.reason.isEmpty());
        check(p.used() == used && p.freeUsed() == free);
    }

    public static void main(String[] args) {
        ClockPolicy p = new ClockPolicy();
        check(!p.enabled() && !p.oncePerRace() && p.limit() == 1);
        check(p.allowed().equals(EnumSet.of(DEBUT)));
        check(p.used() == 0 && p.freeUsed() == 0 && p.used(null) == 0);
        reject(p,A);
        reject(p,FREE);
        EnumSet<Race> selected = EnumSet.of(DEBUT);
        check(p.configure(true,false,3,selected));
        selected.add(G1);
        p.allowed().add(G1);
        reject(p,B);
        for (Race race : Race.values())
            check(p.review(retry("A",race,false,1)).allowed == (race == DEBUT));
        check(!p.configure(false,true,-1,ALL));
        check(!p.configure(false,true,100,ALL));
        check(!p.configure(false,true,1,null));
        check(!p.configure(false,true,1,EnumSet.of(UNKNOWN)));
        check(!p.configure(false,true,1,new HashSet<>(Arrays.asList(G1,null))));
        check(p.enabled() && !p.oncePerRace() && p.limit() == 3 && p.allowed().equals(EnumSet.of(DEBUT)));
        check(p.configure(true,false,3,ALL));
        for (Race race : ALL) check(p.review(retry("A",race,false,1)).allowed);
        for (Input invalid : new Input[]{
                null, retry(null,G1,false,1), retry("　",G1,false,1), retry("？",G1,false,1),
                retry("x",null,false,1), retry("x",UNKNOWN,false,1),
                retry("A",DEBUT,false,0), retry("A",DEBUT,false,-1), retry("A",DEBUT,true,-1),
                new Input("A",DEBUT,false,true,false,3,false),
                new Input("A",DEBUT,true,false,false,3,false),
                new Input("A",DEBUT,true,true,false,3,true),
                new Input("A",DEBUT,true,true,true,3,true)}) reject(p,invalid);
        for (String id : new String[]{null,"","　","？"}) check(!p.confirm(A,id).allowed);
        check(p.review(A).allowed && p.review(A).allowed && p.used() == 0);
        check(p.confirm(FREE,"not-recorded").free);
        check(p.used() == 0 && p.used("A") == 0 && p.freeUsed() == 1);
        reject(p,FREE);
        check(!p.confirm(FREE,"another-free").allowed);
        check(!p.confirm(A,"not-recorded").allowed);
        check(p.confirm(A,"　１　").allowed);
        check(!p.confirm(B,"1").allowed);
        check(p.used("Ａ") == 1 && p.used() == 1 && p.freeUsed() == 1);
        reject(p,retry("A",G1,false,2));
        check(p.configure(true,true,3,ALL));
        reject(p,A);
        check(p.confirm(B,"2").allowed);
        check(p.used("A") == 1 && p.used("B") == 1 && p.used() == 2);
        check(p.configure(false,false,99,ALL));
        reject(p,A);
        check(p.configure(true,false,1,ALL));
        reject(p,A);
        check(p.configure(true,false,3,ALL));
        check(!p.confirm(A,"2").allowed);
        check(p.confirm(A,"3").allowed);
        check(p.used("A") == 2 && p.used() == 3);
        reject(p,B);
        check(p.configure(true,true,0,EnumSet.of(CLIMAX)));
        reject(p,retry("final",CLIMAX,false,5));
        check(p.confirm(retry("final",CLIMAX,true,0),"4").allowed);
        check(p.freeUsed() == 2 && p.used() == 3 && p.used("final") == 0);
        check(p.configure(true,false,99,EnumSet.noneOf(Race.class)));
        reject(p,A);
        ClockPolicy next = new ClockPolicy();
        check(next.configure(true,true,1,ALL));
        check(next.confirm(A,"1").allowed);
        check(next.used() == 1 && next.freeUsed() == 0 && p.used() == 3);
        System.out.println("ClockPolicy OK: " + checks + " checks");
    }
}
