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
                for (int main=0;main<5;main++) for (int alt=-1;alt<5;alt++) {
                    int[] adjusted = build.adjusted(main,alt);
                    check(adjusted != build.types && adjusted.length == 6);
                    boolean a = false, b = alt < 0;
                    for (int j=0;j<6;j++) {
                        if (build.types[j] >= 5) check(adjusted[j] == build.types[j]);
                        if (adjusted[j]==main) a=true;
                        if (adjusted[j]==alt) b=true;
                    }
                    check(a && b);
                }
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
