package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One URA parent route. A hint is a possible source, not a learned skill or a white factor. */
final class UraDeckPlan {
    private UraDeckPlan() {}
    static final int[] TYPES={0,0,1,1,2,4};
    static final String[] TARGETS=SkillPlan.recommended(1,2).split("、");
    static final int ALL_HINTS=(1<<TARGETS.length)-1;
    private static final int FULL=63, RENTAL=64, MASK_SHIFT=7;

    static int coverage(String text) {
        return coverage(text,TARGETS);
    }
    static int coverage(String text,String[] targets) {
        int result=0;
        for (String name:SkillPlan.parse(text).keySet()) {
            String normalized=name.replaceAll("[〇○◎]$","");
            for (int i=0;i<targets.length;i++) {
                if(normalized.equals(SkillGroups.key(targets[i]).replaceAll("[〇○◎]$",""))) result|=1<<i;
            }
        }
        return result;
    }

    static String hints(int mask) {
        return hints(mask,TARGETS);
    }
    static String hints(int mask,String[] targets) {
        List<String> result=new ArrayList<>();
        for(int i=0;i<targets.length;i++)if((mask&(1<<i))!=0)result.add(targets[i]);
        return result.isEmpty()?"暂无已核实来源":String.join("、",result);
    }

    // The dictionary is optional, private to this installation and contains no ownership claims.
    // Each row holds the edition number, exact title, type, verified hints and a 12x12 RGB grid.
    static final class Entry {
        final int id,type,mask;
        final String title,name;
        private final int[] art;

        Entry(String row) {
            this(row,TARGETS);
        }
        Entry(String row,String[] targets) {
            String[] data=row.split("\t",-1);
            if(data.length!=5 || !data[0].matches("[1-9][0-9]{4}") ||
                    !data[1].matches("【.{1,80}】[^【】\\p{Cc}]{1,40}") ||
                    !data[2].matches("[0-6]") || !data[4].matches("[0-9a-fA-F]{864}"))
                throw new IllegalArgumentException("Invalid card reference");
            id=Integer.parseInt(data[0]);
            title=data[1];
            name=title.substring(title.lastIndexOf('】')+1);
            type=Integer.parseInt(data[2]);
            mask=coverage(data[3],targets);
            art=new int[144];
            for (int i=0;i<art.length;i++)art[i]=Integer.parseInt(data[4].substring(i*6,i*6+6),16);
        }

        boolean matches(int category,int[] pixels) {
            if(type!=category || pixels==null || pixels.length!=art.length)return false;
            int misses=0;
            for(int i=0;i<art.length;i++) {
                int x=art[i],y=pixels[i];
                if((Math.abs((x&255)-(y&255))>55 || Math.abs((x>>8&255)-(y>>8&255))>55 ||
                        Math.abs((x>>16&255)-(y>>16&255))>55) && ++misses>20) return false;
            }
            return true;
        }
    }

    static Entry match(List<Entry> catalogue,int type,int[] pixels) {
        Entry found=null;
        for(Entry entry:catalogue) {
            if(!entry.matches(type,pixels))continue;
            if(found!=null && found.id!=entry.id)return null;
            found=entry;
        }
        return found;
    }

    static final class Card {
        final Entry entry;
        final int level;
        final boolean borrowed;

        Card(Entry entry,int level,boolean borrowed) {
            this.entry=entry;this.level=level;this.borrowed=borrowed;
        }
        String label() {
            return (borrowed?"借":"")+entry.name+" #"+entry.id+(level==0?" 满突":" Lv"+level);
        }
    }

    // Reward each distinct core source once. Extra copies of a hint do not increase coverage.
    static int quality(int mask,int levels) {
        return levels+6*Integer.bitCount(mask&15)+4*Integer.bitCount(mask&48)
                +Integer.bitCount(mask&448);
    }

    static final class Mix {
        final Card[] cards;
        final int mask,levels;
        private Mix() {cards=new Card[6]; mask=levels=0;}
        private Mix(Mix prior,int bit,Card card) {
            cards=prior.cards.clone();
            cards[Integer.numberOfTrailingZeros(bit)]=card;
            mask=prior.mask|card.entry.mask;
            levels=prior.levels+card.level;
        }
        int quality(){return UraDeckPlan.quality(mask,levels);}
        String labels(){
            List<String> labels=new ArrayList<>();
            for(Card c:cards)labels.add(c.label());
            return String.join("、",labels);
        }
    }

    // Extend SupportPool's six-slot matching with one mandatory friend slot and the set
    // of unique hints. Only visibly identified editions can enter a cross-deck proposal.
    static Mix recommend(List<Card> available) {
        return recommend(available,UraProfile.OGURI);
    }
    static Mix recommend(List<Card> available,UraProfile profile) {
        int[] slots=new int[7];
        for(int i=0;i<TYPES.length;i++)slots[TYPES[i]]|=1<<i;
        Map<String,List<Card>> groups=new LinkedHashMap<>();
        for(Card c:available) {
            if(c==null || c.level<10 || c.level>50 || slots[c.entry.type]==0)continue;
            String name=UraProfile.roleKey(c.entry.name);
            if(profile.sameRole(name))continue;
            groups.computeIfAbsent(name,k->new ArrayList<>()).add(c);
        }
        // Keep only reachable masks. Descending slot counts prevent using two
        // editions of the same character within one group. Store five partial
        // levels and the empty state, compare complete mixes immediately.
        List<Map<Integer,Mix>> table=new ArrayList<>();
        for(int i=0;i<6;i++)table.add(new LinkedHashMap<>());
        table.get(0).put(0,new Mix());
        Mix best=null;
        for(List<Card> group:groups.values()) {
            for(int occupied=5;occupied>=0;occupied--) {
                for(Map.Entry<Integer,Mix> row:table.get(occupied).entrySet()) {
                    int state=row.getKey();
                    Mix prior=row.getValue();
                    for(Card c:group) {
                        if(c.borrowed && (state&RENTAL)!=0)continue;
                        int bit=Integer.lowestOneBit(slots[c.entry.type]&~state);
                        if(bit==0)continue;
                        int levels=prior.levels+c.level;
                        if(levels+50*(5-occupied)<280)continue;
                        int next=state|bit|(c.borrowed?RENTAL:0)|(c.entry.mask<<MASK_SHIFT);
                        if(occupied==5) {
                            if((next&(FULL|RENTAL))!=(FULL|RENTAL))continue;
                            int value=quality(prior.mask|c.entry.mask,levels);
                            if(best==null || value>best.quality() ||
                                    value==best.quality() && levels>best.levels)best=new Mix(prior,bit,c);
                        } else {
                            Map<Integer,Mix> target=table.get(occupied+1);
                            Mix previous=target.get(next);
                            if(previous==null || previous.levels<levels)target.put(next,new Mix(prior,bit,c));
                        }
                    }
                }
            }
        }
        return best;
    }
}
