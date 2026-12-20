package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;

/** Editable itinerary hints. Rewards depend on the actual server and tour. */
final class TourPlan {
    static final String[] SHOES={"短距離運動鞋","一哩運動鞋","中距離運動鞋","長距離運動鞋","沙地運動鞋"};
    static final String DREAM="夢想光輝";
    static final String[] SITES={"札幌","函館","新潟","福島","小倉","盛岡","中山","中山","東京","東京","東京",
            "船橋","大井","川崎","中京","京都","京都","阪神","阪神"};
    private static final int[] SHOE={3,1,2,0,4,4,0,3,1,1,2,4,4,4,0,2,3,1,2};
    private static final String[] FLAGS={"","","","","","JBC短途賽/JBC經典賽/一哩CS南部盃",
            "短途跑者S/希望S","皋月賞/有馬紀念","二月S/NHK一哩C/安田紀念","維多利亞一哩賽/奧克斯",
            "日本打比/天皇賞（秋）/日本盃","JBC經典賽/JBC女士經典賽/柏紀念","日本沙地打比/帝王賞/東京大賞典",
            "川崎紀念/全日本新手級優駿","高松宮紀念/日本冠軍盃","秋華賞/一哩CS/伊麗莎白女王盃","天皇賞（春）/菊花賞",
            "櫻花賞/阪神JF/朝日盃FS","大阪盃/寶塚紀念"};

    // Artwork IDs in the optional local pack. Rows align with destinations, not display order.
    private static final int[][] REWARD_IDS={{44},{44},{44},{44},{44},{102,103,179},
            {81,92},{73,91},{69,75,79},{76,77},{78,84,87},{103,104,177},{101,105,106},{175,176},
            {70,88},{82,85,86},{74,83},{72,89,90},{71,80}};
    private static final java.util.Map<String,Integer> ICONS=new java.util.LinkedHashMap<>();
    static {
        for (int i=0;i<SHOES.length;i++) ICONS.put(SHOES[i],1+3*i);
        for (int i=0;i<SITES.length;i++) {
            List<String> rows=rewards(i);
            for (int j=0;j<REWARD_IDS[i].length;j++) ICONS.put(rows.get(j+1),REWARD_IDS[i][j]);
        }
    }

    static boolean valid(int id,String choice) {
        if (id<0 || id>=SITES.length) return false;
        for (String reward:rewards(id)) if ((SITES[id]+" · "+reward).equals(choice)) return true;
        return false;
    }

    static int resolve(int id,String choice) {
        if (valid(id,choice)) return id;
        for (int i=0;i<SITES.length;i++) if (valid(i,choice)) return i;
        return -1;
    }

    // One destination per group. Different reward rows at a single venue share the same slot.
    static int owner(int[] ids,int id,int except) {
        if (id>=0 && id<SITES.length) for (int i=0;i<ids.length;i++)
            if (i!=except && ids[i]>=0 && ids[i]<SITES.length && SITES[ids[i]].equals(SITES[id])) return i;
        return -1;
    }

    static boolean choose(int[] ids,String[] choices,int slot,int id,String choice) {
        if (slot<0 || slot>=ids.length || !valid(id,choice) || owner(ids,id,slot)>=0) return false;
        ids[slot]=id;
        choices[slot]=choice;
        return true;
    }

    static int icon(String name) {return ICONS.getOrDefault(name,0);}

    static List<String> rewards(int index) {
        List<String> result=new ArrayList<>();
        result.add(SHOES[SHOE[index]]);
        if (FLAGS[index].isEmpty()) result.add(DREAM);
        else for (String name : FLAGS[index].split("/")) result.add(name+"優勝錦旗");
        return result;
    }

    static List<String> items() {
        return new ArrayList<>(ICONS.keySet());
    }
}
