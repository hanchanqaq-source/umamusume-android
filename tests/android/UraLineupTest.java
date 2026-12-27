package io.github.umafarm.local;

import java.io.StringReader;
import java.util.HashMap;
import java.util.Map;

public final class UraLineupTest {
    private static String row(int id,String role,String body,String family,String white) {
        return id+"\t"+role+"\t版本"+id+"\t"+(10000+id)+"\tAGGAGGGAEG\t正面對決、前列直線○\t"
                +body+"\t"+family+"\t"+white+"\t无标记";
    }
    private static HallBook book(String... rows) throws Exception {
        return HallBook.read(new StringReader(String.join("\n",rows)));
    }
    private static void check(boolean ok,String why) {
        if(!ok)throw new AssertionError(why);
    }
    public static void main(String[] args) throws Exception {
        String main=row(801,"小栗帽","3耐","9耐","正面對決、前列彎道○、一哩彎道○");
        String a=row(802,"角色甲","3力","3力6智","前列弯道◯、前列彎道○");
        String version=row(803,"角色甲","3耐","9耐","一哩直線○、前列的訣竅○");
        String b=row(804,"角色乙","3耐","3耐6智","彎道靈巧○、豎起尾巴");
        String c=row(805,"角色丙","3耐","9耐","直線靈巧");
        String unknown=row(806,"未核","3","9","正面對決、前列的訣竅○");
        String missing=row(807,"未录","","","正面對決、前列的訣竅○");
        check(UraLineup.suggest(null).contains("待核对"),"missing hall");
        check(UraLineup.suggest(book(main,a,version,unknown,missing)).contains("需要两名"),"same role or unknown blue");
        HallBook hall=book(main,c,a,b,unknown,missing);
        String suggestion=UraLineup.suggest(hall);
        check(suggestion.contains("角色甲 10802（3力）") && suggestion.contains("角色乙 10804（3耐）"),"specific beats generic-only");
        check(suggestion.contains("前列彎道○、彎道靈巧○、豎起尾巴") && suggestion.contains("红因子和相性待核对"),"white factors, no inferred red");
        check(!suggestion.contains("正面對決") && !suggestion.contains("前列直線"),"learned skill counted");
        check(suggestion.equals(UraLineup.suggest(book(b,c,a))),"stable after input reorder");
        String weak=row(808,"角色丁","1耐","7耐","一哩直線○、前列的訣竅○");
        String strong=row(809,"角色戊","3耐","3耐6速","一哩直線○");
        check(UraLineup.suggest(book(weak,strong,b)).contains("角色戊"),"body over family");
        check(UraLineup.suggest(book(a,row(810,"角色己","3智","9智",""),c)).contains("角色丙"),"stamina first");
        check(UraLineup.suggest(book(a,row(810,"角色己","3智","9智",""),row(811,"角色庚","3速","9速",""))).contains("角色己"),"wisdom second");
        check(UraLineup.suggest(book(c,b)).contains("未见前列或一哩专项"),"no invented specialty");
        Map<HallBook.Entry,String> red=new HashMap<>();
        red.put(hall.entries.get(1),"草地");
        red.put(hall.entries.get(2),"一哩");
        String known=UraLineup.suggest(hall,red);
        check(known.contains("角色丙") && known.contains("红草地") && known.contains("红一哩"),"verified red choice");
        check(!UraLineup.suggest(book(c,a,b),red).contains("红一哩"),"stale identity");
        UraLineup.Plan plan=UraLineup.automatic(hall);
        check(plan!=null && plan.first.entry.role.equals("角色甲") &&
                plan.second.entry.role.equals("角色乙"),"one stamina triple plus specialty");
        check(plan.first.matchesIdentity("角色甲",10802) && plan.first.matchesBlue("力量",3),"body verified");
        for(String s:new String[]{"［版本802］","[版本802]","版本802]","版本802"})
            check(plan.first.matchesOutfit(s),"costume label");
        for(String s:new String[]{"","版本803","版本80","角色甲[版本802]","版本802!!","[[版本802]]",null})
            check(!plan.first.matchesOutfit(s),"wrong or missing costume");
        UraLineup.Plan dotted=UraLineup.automatic(book(a.replace("版本802","版本・甲"),b));
        check(dotted!=null && dotted.first.matchesOutfit("版本·甲]") &&
                !dotted.first.matchesOutfit("[版本乙]"),"middle dot");
        check(plan.second.matchesIdentity("角色乙",10804) && plan.second.matchesBlue("持久力",3),"stamina name");
        check(!plan.first.matchesIdentity("角色甲",10803) &&
                !plan.first.matchesBlue("持久力",3) && !plan.first.matchesBlue("力量",2) &&
                !plan.first.matchesIdentity("角色乙",10802),"wrong individual or factor");
        check(plan.first.matchesWhite("前列彎道") && !plan.first.matchesWhite("前列直線○") &&
                !plan.first.matchesWhite("前列") && !plan.first.matchesWhite("前列彎道◎"),"exact white factor");
        check(UraLineup.automatic(book(a,b,main.replace("10801","10802")))==null,"duplicate rating");
        check(UraLineup.automatic(book(a,weak))==null &&
                UraLineup.automatic(book(b,c))==null && UraLineup.automatic(null)==null,"no safe target");
        String split1=row(812,"角色辛","2耐","8耐","一哩彎道○");
        String split2=row(813,"角色甲","2耐","8耐","");
        String triple=row(814,"角色辛","3耐","9耐","");
        // Two two-star factors cannot replace the requested three-star parent.
        UraLineup.Plan exact=UraLineup.automatic(book(split1,split2,triple,a));
        check(exact!=null && exact.second.entry.race.rating==10814,"triple over two partials");
        String scarlet=row(815,"大和赤骥","3耐","9耐","中距離直線○");
        String mid=row(816,"角色壬","3耐","9耐","中距離彎道○");
        String far=row(817,"角色癸","3耐","9耐","長距離直線○");
        check(UraLineup.automatic(book(scarlet,c),UraProfile.SCARLET)==null,"same character, other spelling");
        check(UraLineup.automatic(book(mid,c),UraProfile.OGURI)==null,"mile plan excludes medium only");
        check(UraLineup.automatic(book(mid,c),UraProfile.SCARLET)!=null,"medium plan");
        check(UraLineup.automatic(book(far,c),UraProfile.TOP_GUN)!=null,"long plan");
        check(UraLineup.suggest(book(main,c),UraProfile.SPECIAL).contains("小栗帽"),"previous runner available");
        System.out.println("UraLineupTest OK");
    }
}
