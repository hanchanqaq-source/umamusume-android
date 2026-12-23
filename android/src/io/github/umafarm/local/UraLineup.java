package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Read-only suggestion for the fixed Oguri front-position mile run. No game selection. */
final class UraLineup {
    private UraLineup() {}

    private static final Map<String,String> GOALS=SkillPlan.parse(SkillPlan.recommended(1,2));
    private static final int SPECIAL=mask(SkillPlan.parse(
            SkillPlan.join(SkillPlan.CORE[1],SkillPlan.distance(2))).keySet());

    private static int mask(java.util.Set<String> white) {
        int bits=0,bit=1;
        for(String goal:GOALS.keySet()) {
            if(white.contains(goal))bits|=bit;
            bit<<=1;
        }
        return bits;
    }

    private static final class Option {
        final HallBook.Entry entry;
        final String role,red;
        final BlueFactors body;
        final int hits,redFit;
        Option(HallBook.Entry e,BlueFactors blue,String verifiedRed) {
            entry=e;
            role=ParentPair.key(e.role).replace('駒','驹').replace('雲','云');
            body=blue;
            hits=mask(e.white);
            String value=ParentPair.key(verifiedRed);
            red=!value.equals("不限") && java.util.Arrays.asList(ParentPair.RED).contains(value)?value:"";
            redFit=red.equals("一哩") || red.equals("前列")?2:red.equals("草地")?1:0;
        }

        String label() {
            return entry.role+" "+entry.race.rating+"（"+body.label()+(red.isEmpty()?"":"、红"+red)+"）";
        }
    }

    static String suggest(HallBook hall) {
        return suggest(hall,Collections.emptyMap());
    }

    // HallBook has no red column. Any optional verified values must be tied to
    // these exact snapshot entries, never a recycled row number or an aptitude.
    static String suggest(HallBook hall,Map<HallBook.Entry,String> verifiedRed) {
        List<Option> pool=new ArrayList<>();
        if(hall!=null)for(HallBook.Entry entry:hall.entries) {
            BlueFactors body=BlueFactors.parse(entry.body);
            if(body==null || body.values==null || !BlueFactors.valid(body,BlueFactors.parse(entry.family)))continue;
            Option opt=new Option(entry,body,verifiedRed==null?null:verifiedRed.get(entry));
            if(!opt.role.isEmpty() && !opt.role.equals("小栗帽"))pool.add(opt);
        }
        pool.sort(Comparator.comparing(o->o.entry.id));
        Option first=null,second=null;
        int[] best=null,rank=new int[8];
        // Compare distinct white factors across the pair. Family stars include
        // grandparents, so they must never count toward the child's own trio.
        for(int i=0;i<pool.size();i++)for(int j=i+1;j<pool.size();j++) {
            Option a=pool.get(i),b=pool.get(j);
            if(a.role.equals(b.role))continue;
            int hits=a.hits|b.hits;
            rank[0]=(hits&SPECIAL)!=0?1:0;
            rank[1]=a.body.values[1]+b.body.values[1];
            rank[2]=(a.body.total==3?1:0)+(b.body.total==3?1:0);
            rank[3]=Integer.bitCount(hits&SPECIAL);
            rank[4]=a.redFit+b.redFit;
            rank[5]=a.body.values[4]+b.body.values[4];
            rank[6]=Integer.bitCount(hits&~SPECIAL);
            rank[7]=a.body.total+b.body.total;
            if(best==null || better(rank,best)) {
                best=rank.clone();
                first=a;
                second=b;
            }
        }
        if(first==null)return "双亲待核对 · 需要两名不同角色的本体蓝因子记录，排除小栗帽";
        int hits=first.hits|second.hits;
        List<String> names=new ArrayList<>();
        int bit=1;
        for(String name:GOALS.values()) {
            if((hits&bit)!=0)names.add(name);
            bit<<=1;
        }
        String evidence=(hits&SPECIAL)==0?"未见前列或一哩专项白因子":"";
        if(!names.isEmpty())evidence+=(evidence.isEmpty()?"白因子 ":" · 通用 ")+String.join("、",names);
        String pending=first.red.isEmpty() || second.red.isEmpty()?"红因子和相性待核对":"相性待核对";
        return "建议 "+first.label()+" ＋ "+second.label()+"\n"+evidence+" · "+pending;
    }

    private static boolean better(int[] rank,int[] best) {
        for(int i=0;i<rank.length;i++)if(rank[i]!=best[i])return rank[i]>best[i];
        return false;
    }
}
