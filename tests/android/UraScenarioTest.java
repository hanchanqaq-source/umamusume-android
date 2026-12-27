package io.github.umafarm.local;

import java.util.HashSet;
import java.util.Set;

public final class UraScenarioTest {
    static int n;
    static void check(boolean ok) {
        if(!ok)throw new AssertionError("Scenario guard "+n);
        n++;
    }
    public static void main(String[] args) {
        Set<String> streams=new HashSet<>();
        check(UraScenario.legacy(null)==UraScenario.NORMAL);
        check(UraScenario.legacy("")==null);
        check(UraScenario.legacy("normal")==null);
        UraScenario normal=UraScenario.NORMAL, mech=UraScenario.MECHA;
        check(normal.confirmedTitle(normal.title,"").equals(normal.title));
        for(String line:new String[]{"一連結夢想的發明一","—連結夢想的發明—"}) {
            check(mech.confirmedTitle(mech.title,line).equals(mech.title));
            check(normal.confirmedTitle(mech.title,line).isEmpty());
            check(normal.confirmedTitle(normal.title,line).isEmpty());
            check(mech.confirmedTitle(normal.title,line).isEmpty());
        }
        for(String invalid:new String[]{null,"","一連結夢想的發明","一連結夢想的發明一!","一其他劇本一"})
            check(mech.confirmedTitle(mech.title,invalid).isEmpty());
        for(UraScenario s:UraScenario.values()) {
            check(UraScenario.legacy(s.id)==s);
            for(String unread:new String[]{null,"","11","/11","0/11","1/0","11/5","01/11",
                    "-1/10","9/011","1/30","1/111","91/11","?.?"})check(s.pageNumber(unread)==0);
            for(int size=1;size<=18;size++)for(int page=1;page<=size;page++)
                check(s.pageNumber(page+"/"+size)==(size<s.page?0:page));
            for(UraProfile p:UraProfile.values()) {
                check(streams.add(s.samples(p)));
                check(UraSeries.key(p).equals(p.historyKey()+"_samples"));
                String outfit="["+p.outfit+"]";
                for(UraScenario actual:UraScenario.values()) {
                    check(UraEntry.matches(s,p,actual.title,"一般培育",true,p.name,outfit)==(actual==s));
                    check(!UraEntry.matches(s,p,actual.title,"自主訓練培育",true,p.name,outfit));
                    check(!UraEntry.matches(s,p,actual.title,"一般培育",false,p.name,outfit));
                    check(!UraEntry.matches(s,p,actual.title+"A","一般培育",true,p.name,outfit));
                    check(!UraEntry.matches(s,p,actual.title,"一般培育",true,p.name,"[其他]"));
                }
            }
        }
        System.out.println("Separate scenario samples, page bounds and final bill identity "+n);
    }
}
