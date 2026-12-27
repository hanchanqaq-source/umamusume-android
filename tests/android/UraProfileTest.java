package io.github.umafarm.local;

import java.util.HashSet;
import java.util.Set;

/** Synthetic only. No catalogue, device, screenshots or account information needed. */
public final class UraProfileTest {
    private static int checks;
    private static void expect(boolean ok,String task) {
        if (!ok)throw new AssertionError(task);
        checks++;
    }
    private static String prompt(int cost) {return "將消耗"+cost+"TP開始培育·確定要繼續嗎?";}
    public static void main(String[] args) {
        Set<String> ids=new HashSet<>(),keys=new HashSet<>();
        expect(UraProfile.legacy(null)==UraProfile.OGURI,"old history");
        expect(UraProfile.legacy("")==null && UraProfile.legacy("unknown")==null,"unknown saved runner");
        for(UraProfile a:UraProfile.values()) {
            expect(ids.add(a.id) && keys.add(a.historyKey()) && UraProfile.find(a.id)==a,"edition and recent history");
            expect(UraEntry.matches(a,UraEntry.TITLE,"一般培育",true,a.name,"["+a.outfit+"]"),"runner");
            expect(!UraEntry.matches(a,UraEntry.TITLE,"一般培育",false,a.name,"["+a.outfit+"]"),"inactive tab");
            expect(!UraEntry.matches(a,UraEntry.TITLE,"自主訓練培育",true,a.name,"["+a.outfit+"]"),"other mode");
            expect(!UraEntry.matches(a,"URA決勝系列賽","一般培育",true,a.name,"["+a.outfit+"]"),"partial title");
            expect(!UraEntry.matches(a,UraEntry.TITLE,"一般培育",true,a.name,"["+a.outfit+"新]"),"other outfit");
            expect(a.automatic(null).goal(1)>=1100 && a.automatic(null).risk==5,"stamina and risk");
            String[] targets=a.skills.split("、");
            expect(targets.length==9 && UraDeckPlan.coverage(a.skills,targets)==511,"target shape");
            expect(UraDeckPlan.hints(48,targets).equals(SkillPlan.distance(a.mask)),"distance hints");
            for(UraProfile b:UraProfile.values()) {
                expect((a==b)==UraEntry.matches(a,UraEntry.TITLE,"一般培育",true,b.name,"["+b.outfit+"]"),"cross edition");
                expect(UraDeckPlan.coverage(SkillPlan.distance(b.mask),targets)==(a.mask==b.mask?48:0),"hint leak");
                String white=SkillPlan.distance(b.mask).split("、")[0];
                String stats="评分 13500 · 速耐力毅智 1200/1140/900/510/650 · 10战10胜";
                String log=stats+" · 因子 蓝持久力3★、白"+white+"1★\n已确认习得 · "+white;
                UraRecap result=new UraRecap(log,a);
                expect(result.staminaThree && result.goalWhite==(a.mask==b.mask),"factor leak");
                expect(result.learned.contains(white)==(a.mask==b.mask),"skill leak");
                UraRecap noFactor=new UraRecap(stats+" · 因子 蓝持久力3★\n已确认习得 · "+white,a);
                expect(!noFactor.goalWhite,"cannot count learned skill as factor");
            }
        }
        expect(UraProfile.SCARLET.sameRole("大和赤骥") && UraProfile.TOP_GUN.sameRole("重炮")
                && UraProfile.SPECIAL.sameRole("特别周") && UraProfile.TACHYON.sameRole("爱丽速子"),"role aliases");
        expect(!UraEntry.matches(null,UraEntry.TITLE,"一般培育",true,"小栗帽","[星光躍動]"),"unrecognised role");
        for(int before=0;before<=110;before++)for(int cost:new int[]{1,10,15,20,30,45}) {
            String a=String.valueOf(before),b=String.valueOf(before-cost);
            int expected=(cost==15 || cost==30) && before>=cost?cost:0;
            expect(UraEntry.fee(a,b,prompt(cost))==expected,"checked balance");
            expect(UraEntry.fee(a,b,prompt(cost)+"使用寶石")==0,"extra charge");
            expect(UraEntry.fee(a,b,prompt(cost).replace("TP","寶石"))==0,"alternate currency");
            expect(UraEntry.fee(a,b,prompt(cost+1))==0,"wrong delta");
        }
        for(String bad:new String[]{"","0","00","015","１5","?","-1","1O0","1000",null}) {
            expect(UraEntry.fee(bad,"0",prompt(15))==0,"unknown value");
        }
        expect(!UraStep.tap(510,1181,"开局",1).submit,"text is not an opening");
        expect(!UraStep.waitFor("核对开局",2).opening().submit,"wait cannot reserve");
        expect(UraStep.tap(510,1181,"开局",3).opening().submit,"opening must reserve");
        System.out.println("URA edition, fee, target and receipt checks "+checks);
    }
}
