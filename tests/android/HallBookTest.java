package io.github.umafarm.local;

import java.io.StringReader;
import java.util.HashSet;

public final class HallBookTest {
    private static final String A="001\t角色甲\t版本壹\t19000\tAGGAGGGAEG\t前列直線○\t3速\t9速\t先鋒、打好基礎\t已有标记";
    private static final String B="002\t角色乙\t版本贰\t22000\tAGGAGGGAEG\t前列直線○\t3速\t6速3耐\t領頭彎道○\t无标记";
    private static final String C="003\t角色甲\t版本叁\t23000\tAGGAGGGAEG\t前列直線○、一哩彎道○\t1速\t3速\t居中直線○\t无标记";
    public static void main(String[] args) throws Exception {
        HallBook h=HallBook.read(new StringReader(A+"\n"+B+"\n"+C));
        String manual="殿堂001|角色甲［版本壹］|||||大赛主力|草地 · 一哩 · 前列";
        java.util.List<ArenaLineup.Pick> lineup=h.competition(manual);
        java.util.Map<String,String> overrides=new java.util.HashMap<>();
        String key=HallBook.raceKey(lineup.get(0));
        overrides.put(key,"4:1");
        java.util.List<ArenaLineup.Pick> edited=h.competition(manual,overrides);
        if (edited.get(0).raceIcon!=4 || edited.get(0).group!=1 || edited.get(2).raceIcon!=-1 ||
                h.competition(manual).get(0).raceIcon!=3)
            throw new AssertionError("local override must not rewrite prior roles");
        overrides.clear();
        String other=HallBook.raceKey(lineup.get(2));
        overrides.put(other,"4:1");
        edited=h.competition("",overrides);
        if (h.rank("",0,"先鋒",0,new ArenaLineup.Pick[0],null,edited).rows.stream().noneMatch(
                row->row.line==3 && row.protectedMark && row.reason.contains("大赛替补")))
            throw new AssertionError("reserves outside the suggested team need protection");
        for (String bad:new String[]{"3:4","3:8","0:1","3:1:4","3:"}) {
            overrides.put(other,bad);
            if (h.competition("",overrides).get(2).raceIcon!=-1)
                throw new AssertionError("malformed or impossible tag");
        }
        overrides.clear();
        overrides.put(other.replace("23000","24000"),"3:1");
        if (h.competition("",overrides).get(2).raceIcon!=-1)
            throw new AssertionError("a new trained runner must not inherit an old tag");
        if(lineup.get(0).raceIcon!=3 || lineup.get(0).group!=1 || lineup.get(1).raceIcon!=-1 ||
            h.competition(manual+"\n"+manual).get(0).raceIcon!=-1 ||
            h.competition(manual.replace("版本壹","版本叁")).get(0).raceIcon!=-1 ||
            h.competition(manual.replace("］","］ · 19001")).get(0).raceIcon!=-1)
            throw new AssertionError("only unambiguous race roles in this snapshot");
        StableFilter.Report protectedTeam=h.rank("",0,"先鋒",0,ArenaLineup.arrange(h.pool()));
        if(protectedTeam.rows.stream().noneMatch(row->row.line==3 && row.group!=3 &&
                row.protectedMark && row.reason.contains("竞技场王牌")))
            throw new AssertionError("suggested team must survive a breeding cleanup");
        StableFilter.Report r=h.rank("",0,"先鋒、前列直線○、領頭彎道○、打好基礎",0);
        if (r.rows.size()!=3 || r.rows.get(0).hits!=2 || r.rows.get(0).blue!=9 || r.rows.get(0).tag!=6)
            throw new AssertionError("white factors, family blue or existing marker");
        if (!r.rows.get(0).reason.contains("已有标记") || r.rows.get(1).hits!=1 || r.rows.get(2).hits!=0)
            throw new AssertionError("mark lost or learned skill counted as inherited");
        if(r.protectedCount()!=1 || h.rank("04|主力|2|5|0|无|已标记",0,"先鋒",0).protectedCount()!=2)
            throw new AssertionError("count existing and manual protection without hiding skill hits");
        r.rows.get(0).group=StableFilter.HOLD;
        if(r.protectedCount()!=1) throw new AssertionError("double counted protection");
        HallBook recovery=HallBook.read(new StringReader(A.replace("打好基礎","777")));
        HallBook marks=HallBook.read(new StringReader(C.replace("无标记","已有标记")+"\n"
                +C.replace("003","004").replace("无标记","待核对")+"\n"+C.replace("003","005")));
        StableFilter.Report safe=marks.rank("",1,"前列直線○、一哩彎道○",0);
        if(safe.counts[3]!=1 || safe.protectedCount()!=2 || safe.counts[StableFilter.HOLD]!=2)
            throw new AssertionError("snapshot marker protection");
        for (StableFilter.Row row:safe.rows)
            if(row.hits!=0 || row.protectedMark && (row.tag!=-1 || row.group==3))
                throw new AssertionError("learned skills counted or marker lost");
        if (recovery.rank("",0,"先鋒",0).rows.get(0).hits!=1)
            throw new AssertionError("numeric recovery skill invalidated a verified record");
        ArenaLineup.Pick[] team=ArenaLineup.arrange(h.pool());
        HashSet<String> roles=new HashSet<>();
        for (int i=0;i<team.length;i++) if (team[i]!=null) {
            if (i/3!=1 || !roles.add(team[i].role) || team[i].rating==19000)
                throw new AssertionError("unsuitable or duplicate version");
        }
        if (roles.size()!=2) throw new AssertionError("missing graded records");
        String pair=h.parents("主马","先鋒、領頭彎道○",0,0);
        if (!pair.contains("001") || !pair.contains("002") || !h.parents("角色甲","先鋒",0,0).isEmpty())
            throw new AssertionError("wrong version or same role");
        HallBook newer=HallBook.read(new StringReader(A+"\n"+B+"\n"+C.replace("23000","17000")));
        if (java.util.Arrays.stream(ArenaLineup.arrange(newer.pool())).noneMatch(x->x!=null && x.rating==19000))
            throw new AssertionError("assignment failed to update");
        for (String bad : new String[]{A+"\n"+A,A.replace("9速","9智"),A.replace("AGG","?GG"),A.replace("19000","-1")})
            try { HallBook.read(new StringReader(bad)); throw new AssertionError("unverified roster"); }
            catch (IllegalArgumentException expected) {}
        System.out.println("Hall import, protected tags, pairs and assignment OK");
    }
}
