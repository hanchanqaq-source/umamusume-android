package io.github.umafarm.local;

import java.io.StringReader;
import java.util.Arrays;

public final class DailyChecklistTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("daily checklist");
    }
    public static void main(String[] args) throws Exception {
        long tick=21L*3600000;
        check(DailyChecklist.day(tick-1)==0 && DailyChecklist.day(tick)==1);
        DailyChecklist d=new DailyChecklist(7,3,1,2,1,tick);
        check(d.next()==2 && d.selected(1) && !d.complete(2));
        check(new DailyChecklist(7,3,1,3,1,tick).next()==1);
        check(new DailyChecklist(7,3,3,3,1,tick).next()==-1);
        check(new DailyChecklist(7,3,3,3,0,tick).next()==2);
        check(new DailyChecklist(0,3,0,0,1,tick).next()==-1);
        check(new DailyChecklist(1,3,0,0,1,tick).next()==0);
        String rows="甲 3\n乙 0\n丙 -";
        check(ClubRequest.choices(rows,true).equals(Arrays.asList("乙","甲","丙")));
        check(ClubRequest.choices(rows,false).equals(Arrays.asList("甲","乙","丙")));
        check(ClubRequest.restock(2,rows,"甲",0,true,"").item.isEmpty());
        check(ClubRequest.restock(3,rows,"甲",0,true,"").item.isEmpty());
        check(ClubRequest.restock(5,rows,"甲",0,true,"").reason.contains("还差 2 件"));
        check(ClubRequest.restock(3,rows,"",0,true,"").item.equals("乙"));
        rows=ClubRequest.change(rows,"乙","4");
        check(ClubRequest.suggest(rows,"",0,true,"").item.equals("甲"));
        check(ClubRequest.suggest(rows,"乙",0,true,"").item.equals("乙"));
        check(ClubRequest.suggest(rows,"丁",0,true,"").item.isEmpty());
        check(ClubRequest.suggest(ClubRequest.change(rows,"乙",""),"乙",0,true,"").item.isEmpty());
        try { ClubRequest.change(rows,"?","1"); throw new AssertionError("unknown item"); }
        catch (IllegalArgumentException expected) {}
        RunnerCatalog c=new RunnerCatalog();
        c.load(new StringReader("900001\t角色甲\t晚风\t\t\t4\n100601\t角色乙\t晴天\t\t\t0\n100602\t角色乙\t星光\t\t\t-1"));
        check(c.browse("", RunnerCatalog.ListMode.ALL,e -> e.stars).size()==3);
        check(c.browse("", RunnerCatalog.ListMode.OWNED,e -> e.stars).size()==1);
        check(c.browse("", RunnerCatalog.ListMode.LEGEND,e -> {throw new AssertionError("legend should ignore ownership");}).size()==2);
        check(c.browse("晴天", RunnerCatalog.ListMode.LEGEND,e -> 0).size()==1);
        check(c.browse("晚风", RunnerCatalog.ListMode.LEGEND,e -> 5).isEmpty());
        check(LegendCatalog.size()==74);
    }
}
