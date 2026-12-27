package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Rank a local snapshot for one runner's target distance. No game actions. */
final class UraLineup {
    private final UraProfile profile;
    private final Map<String,String> goals;
    private final int special;
    private UraLineup(UraProfile profile) {
        this.profile=profile;
        goals=SkillPlan.parse(profile.skills);
        special=mask(SkillPlan.parse(SkillPlan.join(SkillPlan.CORE[1],SkillPlan.distance(profile.mask))).keySet());
    }

    private int mask(java.util.Set<String> white) {
        int bits=0,bit=1;
        for(String goal:goals.keySet()) {
            if(white.contains(goal) || goal.endsWith("○") && white.contains(goal.substring(0,goal.length()-1)))bits|=bit;
            bit<<=1;
        }
        return bits;
    }

    final class Option {
        final HallBook.Entry entry;
        final String role,red;
        final BlueFactors body;
        final int hits,redFit;
        Option(HallBook.Entry e,BlueFactors blue,String verifiedRed) {
            entry=e;
            role=UraProfile.roleKey(e.role);
            body=blue;
            hits=mask(e.white);
            String value=ParentPair.key(verifiedRed);
            red=!value.equals("不限") && java.util.Arrays.asList(ParentPair.RED).contains(value)?value:"";
            redFit=red.equals(profile.distance) || red.equals("前列")?2:red.equals("草地")?1:0;
        }

        String label() {
            return entry.role+" "+entry.race.rating+"（"+body.label()+(red.isEmpty()?"":"、红"+red)+"）";
        }

        boolean matchesIdentity(String name,int rating) {
            return role.equals(UraProfile.roleKey(name)) && entry.race.rating==rating;
        }

        // Rating and name alone do not disambiguate two costumes. The game
        // occasionally clips a square bracket or uses a different middle dot.
        boolean matchesOutfit(String title) {
            int start=entry.name.indexOf('［');
            if(title==null || start<1 || !entry.name.endsWith("］"))return false;
            String expected=outfit(entry.name.substring(start+1,entry.name.length()-1));
            String value=outfit(title);
            if(value.startsWith("["))value=value.substring(1);
            if(value.endsWith("]"))value=value.substring(0,value.length()-1);
            return !expected.isEmpty() && expected.equals(value);
        }

        private String outfit(String text) {
            return java.text.Normalizer.normalize(text,java.text.Normalizer.Form.NFKC)
                    .replaceAll("\\s+","").replace('・','·');
        }

        boolean matchesBlue(String attribute,int stars) {
            if (stars!=body.total)return false;
            BlueFactors read=BlueFactors.parse(stars+attribute);
            return read!=null && read.values!=null && java.util.Arrays.equals(read.values,body.values);
        }

        boolean specialized() {return (hits&special)!=0;}

        // A transcript often omits the trailing circle. The skill's full base
        // name must still match one of this individual's actual white factors.
        boolean matchesWhite(String name) {
            int wanted=specialized()?hits&special:hits;
            int bit=1;
            String key=SkillGroups.key(name);
            for(String goal:goals.keySet()) {
                if ((wanted&bit)!=0 && (goal.equals(key) || goal.equals(key+"○")))return true;
                bit<<=1;
            }
            return false;
        }
    }

    static final class Plan {
        final Option first,second;
        Plan(Option a,Option b) {
            // Check the specialist first.
            boolean swap=!a.specialized() && b.specialized();
            first=swap?b:a;
            second=swap?a:b;
        }
    }

    static Plan automatic(HallBook hall) {
        return automatic(hall,UraProfile.OGURI);
    }
    static Plan automatic(HallBook hall,UraProfile profile) {
        Plan plan=new UraLineup(profile).best(hall,Collections.emptyMap());
        if(plan==null || !plan.first.specialized()
                || (plan.first.body.values[1]!=3 && plan.second.body.values[1]!=3))return null;
        // A rating is only a search key. Ambiguity anywhere in this snapshot
        // disqualifies it even when the duplicated runner was not a candidate.
        int a=0,b=0;
        for (HallBook.Entry e:hall.entries) {
            if (e.race.rating==plan.first.entry.race.rating)a++;
            if (e.race.rating==plan.second.entry.race.rating)b++;
        }
        return a==1 && b==1?plan:null;
    }

    static String suggest(HallBook hall) {
        return suggest(hall,Collections.emptyMap());
    }

    // HallBook has no red column. Any optional verified values must be tied to
    // these exact snapshot entries, never a recycled row number or an aptitude.
    private Plan best(HallBook hall,Map<HallBook.Entry,String> verifiedRed) {
        List<Option> pool=new ArrayList<>();
        if(hall!=null)for(HallBook.Entry entry:hall.entries) {
            BlueFactors body=BlueFactors.parse(entry.body);
            if(body==null || body.values==null || !BlueFactors.valid(body,BlueFactors.parse(entry.family)))continue;
            Option opt=new Option(entry,body,verifiedRed==null?null:verifiedRed.get(entry));
            if(!opt.role.isEmpty() && !profile.sameRole(opt.role))pool.add(opt);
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
            boolean stamina=a.body.values[1]==3 || b.body.values[1]==3;
            rank[0]=(hits&special)==0?0:stamina?2:1;
            rank[1]=a.body.values[1]+b.body.values[1];
            rank[2]=(a.body.total==3?1:0)+(b.body.total==3?1:0);
            rank[3]=Integer.bitCount(hits&special);
            rank[4]=a.redFit+b.redFit;
            rank[5]=a.body.values[4]+b.body.values[4];
            rank[6]=Integer.bitCount(hits&~special);
            rank[7]=a.body.total+b.body.total;
            if(best==null || better(rank,best)) {
                best=rank.clone();
                first=a;
                second=b;
            }
        }
        return first==null?null:new Plan(first,second);
    }

    static String suggest(HallBook hall,Map<HallBook.Entry,String> verifiedRed) {
        return new UraLineup(UraProfile.OGURI).describe(hall,verifiedRed);
    }
    static String suggest(HallBook hall,UraProfile profile) {
        return new UraLineup(profile).describe(hall,Collections.emptyMap());
    }
    private String describe(HallBook hall,Map<HallBook.Entry,String> verifiedRed) {
        Plan plan=best(hall,verifiedRed);
        if(plan==null)return "双亲待核对 · 需要两名不同角色的本体蓝因子记录，排除"+profile.name;
        Option first=plan.first,second=plan.second;
        int hits=first.hits|second.hits;
        List<String> names=new ArrayList<>();
        int bit=1;
        for(String name:goals.values()) {
            if((hits&bit)!=0)names.add(name);
            bit<<=1;
        }
        String evidence=(hits&special)==0?"未见前列或"+profile.distance+"专项白因子":"";
        if(!names.isEmpty())evidence+=(evidence.isEmpty()?"白因子 ":" · 通用 ")+String.join("、",names);
        String pending=first.red.isEmpty() || second.red.isEmpty()?"红因子和相性待核对":"相性待核对";
        return "建议 "+first.label()+" ＋ "+second.label()+"\n"+evidence+" · "+pending;
    }

    private static boolean better(int[] rank,int[] best) {
        for(int i=0;i<rank.length;i++)if(rank[i]!=best[i])return rank[i]>best[i];
        return false;
    }
}
