package io.github.umafarm.local;

import static io.github.umafarm.local.ScenarioBuilds.*;

public final class ScenarioBuildsTest {
    private static int count;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("ScenarioBuilds: " + count);
        count++;
    }
    public static void main(String[] args) {
        for (ScenarioGuide book : ScenarioGuide.ordered(ScenarioGuide.ALL, 0)) {
            for (int route : new int[]{1,2,4}) {
                ScenarioBuilds build = forBook(book.id, route);
                check(build.types.length == 6 && !build.focus.isEmpty() && !build.examples.isEmpty());
                int dedicated = 0;
                for (int t : build.types) {
                    check(t >= 0 && t < SupportPool.TYPES.length);
                    if (t >= 5) dedicated++;
                }
                check(dedicated == (build.special.isEmpty()?0:1));
                check(!build.deck().isEmpty() && fits("BAABSAAABB", build.min, build.max));
                for (int f=0;f<5;f++)
                    check(build.targets(ScenarioGuide.BLUE,f).contains(ScenarioGuide.STATS[f]+" 1100"));
            }
        }
        check(!fits(null,1,2) && !fits("AAAAAA",0,1));
        check(!fits("GAABBBBAAA",1,2) && !fits("BAACABABAA",1,2));
        check(fits("ABCAAFAAAF",1,2) && !fits("ABCAAFAAAF",1,3));
        check(forBook("climax",4).types[2] == 1 && forBook("climax",2).types[2] == 4);
        System.out.println("ScenarioBuilds OK " + count);
    }
}
