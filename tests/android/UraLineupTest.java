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
        System.out.println("UraLineupTest OK");
    }
}
