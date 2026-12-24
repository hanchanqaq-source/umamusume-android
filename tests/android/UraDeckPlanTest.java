package io.github.umafarm.local;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;

final class UraDeckPlanTest {
    private static int checks;
    private static void check(boolean ok) {
        if(!ok)throw new AssertionError("URA deck check "+checks);
        checks++;
    }

    private static UraDeckPlan.Entry entry(int id,String name,int type,String hints) {
        StringBuilder row=new StringBuilder();
        row.append(id).append("\t【样例】").append(name).append('\t').append(type).append('\t')
                .append(hints).append('\t');
        for(int i=0;i<144;i++)row.append((i&1)==0?"336699":"a8d43c");
        return new UraDeckPlan.Entry(row.toString());
    }

    static UraDeckPlan.Card card(int i,String name,int type,String hints,int level,boolean loan) {
        return new UraDeckPlan.Card(entry(81000+i,name,type,hints),level,loan);
    }

    public static void main(String[] args) {
        check(UraDeckPlan.TARGETS.length==9 && UraDeckPlan.ALL_HINTS==511);
        check(String.join("、",UraDeckPlan.TARGETS).equals(SkillPlan.recommended(1,2)));
        check(UraDeckPlan.coverage("正面對決、前列弯道、前列彎道○、一哩直線◎")==35);
        check(UraDeckPlan.coverage("中距離直線○、未知、前列直線○追加")==0);
        check(UraDeckPlan.coverage("直線靈巧、豎起尾巴、彎道靈巧○、直线灵巧")==448);
        check(UraDeckPlan.coverage(UraDeckPlan.hints(511))==511);
        check(UraDeckPlan.quality(448,300)>UraDeckPlan.quality(0,300));
        check(UraDeckPlan.quality(448,300)<UraDeckPlan.quality(16,300));
        check(UraDeckPlan.quality(1,300)>UraDeckPlan.quality(16,300));
        check(UraDeckPlan.quality(3,295)>UraDeckPlan.quality(1,300));
        int[] art=new int[144];
        for(int i=0;i<144;i++)art[i]=(i&1)==0?0x336699:0xa8d43c;
        UraDeckPlan.Entry a=entry(81001,"甲",0,"前列彎道○"),b=entry(81002,"乙",0,"");
        check(UraDeckPlan.match(Arrays.asList(a),0,art)==a);
        check(UraDeckPlan.match(Arrays.asList(a),1,art)==null);
        check(UraDeckPlan.match(Arrays.asList(a,b),0,art)==null);
        check(UraDeckPlan.match(Arrays.asList(a),0,null)==null);
        Arrays.fill(art,0,20,0);
        check(UraDeckPlan.match(Arrays.asList(a),0,art)==a);
        art[20]=0;
        check(UraDeckPlan.match(Arrays.asList(a),0,art)==null);
        try {new UraDeckPlan.Entry("bad");throw new AssertionError("bad sample");}
        catch(IllegalArgumentException expected){checks++;}

        List<UraDeckPlan.Card> cards=new ArrayList<>(Arrays.asList(
                card(1,"甲",0,"前列彎道○",50,false),
                card(2,"乙",0,"前列彎道○",50,false),
                card(3,"丙",1,"",50,false),
                card(4,"丁",1,"",50,false),
                card(5,"戊",2,"",50,false)));
        check(UraDeckPlan.recommend(cards)==null);
        cards.add(card(6,"己",4,"",50,false));
        check(UraDeckPlan.recommend(cards)==null); // Six owned cards do not fill the friend slot.
        cards.add(card(7,"甲",4,"",50,true));
        cards.add(card(8,"小栗帽",4,"",50,true));
        check(UraDeckPlan.recommend(cards)==null); // Neither duplicates nor the runner are usable.
        cards.add(card(9,"庚",4,"一哩直線○",50,true));
        UraDeckPlan.Mix mix=UraDeckPlan.recommend(cards);
        check(mix!=null && mix.mask==34 && mix.levels==300 && mix.cards[5].entry.id==81009);
        cards.add(card(10,"辛",0,"正面對決",45,false));
        mix=UraDeckPlan.recommend(cards);
        check(mix!=null && mix.mask==35 && mix.levels==295); // Cover a new source, not a repeated one.
        cards.add(card(11,"壬",1,"前列直線○、前列的訣竅○、一哩彎道○",50,true));
        mix=UraDeckPlan.recommend(cards);
        check(mix!=null && mix.mask==31 && mix.levels==295);
        int loans=0;
        for(int i=0;i<6;i++) {
            if(mix.cards[i].borrowed)loans++;
            check(mix.cards[i].entry.type==UraDeckPlan.TYPES[i]);
        }
        check(loans==1);
        cards.add(card(12,"癸",0,"彎道靈巧○、直線靈巧、豎起尾巴",50,false));
        mix=UraDeckPlan.recommend(cards);
        check(mix!=null && mix.mask==478 && mix.levels==300);
        cards.add(card(13,"甲",0,"正面對決、前列彎道○、一哩直線○",50,false));
        mix=UraDeckPlan.recommend(cards);
        check(mix!=null && mix.mask==511 && mix.levels==300);
        cards.set(4,card(5,"戊",2,"",20,false));
        check(UraDeckPlan.recommend(cards)==null);
        System.out.println("URA deck checks "+checks);
    }
}
