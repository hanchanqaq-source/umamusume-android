package io.github.umafarm.local;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

/** The entry set contains only factor rows on the result page, never a learnt-skill list. */
final class UraReview {
    private static String key(String s) {return SkillGroups.key(s).replaceAll("[〇○◎]$","");}
    private static String rowKey(String s) {
        return SkillGroups.key(s).replace('維','维').replace('亞','亚').replace('國','国')
                .replace('紀','纪').replace('獎','奖').replace('會','会').replace('覺','觉')
                .replaceAll("[〇○](?=[123]★$)","");
    }
    // A swiped list has overlapping rows. Keep the original display form.
    static void addDistinct(Set<String> rows,String next) {
        String id=rowKey(next);
        String obscured=null;
        for (String prior:rows) {
            String old=rowKey(prior);
            if(old.equals(id))return;
            // Older runs could include both a clear row and its clipped repeat.
            // Require the actual clear name, colour and star count in this result.
            if(id.startsWith("白惠京") && id.matches("白惠京赛场[123]★") && old.equals("白东"+id.substring(2)))return;
            if(old.startsWith("白惠京") && old.matches("白惠京赛场[123]★") && id.equals("白东"+old.substring(2)))obscured=prior;
        }
        if(obscured!=null)rows.remove(obscured);
        rows.add(next);
    }
    static boolean readable(String name) {
        if (name.isEmpty() || name.matches("^[、)）\\]】,，?？:：].*")) return false;
        return name.codePoints().anyMatch(Character::isLetterOrDigit);
    }

    // An aptitude reminder is not a hit on either of the two seed targets.
    static String red(String row) {
        if(!row.matches("红[^★、]+[123]★"))return "";
        String name=ParentPair.key(row.substring(1,row.length()-2));
        for(int i=1;i<ParentPair.RED.length;i++)if(name.equals(ParentPair.RED[i]))
            return name+" "+row.charAt(row.length()-2)+" 星";
        return "";
    }
    private static final String CHECK_APTITUDE="红因子三星，另看适性用途";

    // Old history is immutable. Suppress a disposition if a factor row clearly contains OCR noise.
    static String forDisplay(String text) {
        if (!text.contains(" · 因子 ")) return text;
        String[] lines=text.split("\\n",-1);
        boolean changed=false;
        for(int i=0;i<lines.length;i++) {
            String[] pieces=lines[i].split(" · 因子 ",2);
            if (pieces.length<2) continue;
            String[] tail=pieces[1].split(" · ",2);
            String[] factors=tail[0].split("、");
            boolean uncertain=false;
            for(int j=0;j<factors.length;j++) {
                String row=factors[j];
                if(row.endsWith("★") && row.length()>=3 && !readable(row.substring(1,row.length()-2))) {
                    factors[j]=row.charAt(0)+"（名称待核对）"+row.substring(row.length()-2);
                    uncertain=true;
                }
            }
            if(uncertain) {
                lines[i]=pieces[0]+" · 因子 "+String.join("、",factors)+" · 名称识别异常，保留复核";
                changed=true;
            } else {
                Set<String> unique=new LinkedHashSet<>();
                for(String factor:factors)addDistinct(unique,factor);
                String advice=tail.length>1?tail[1]:"";
                boolean strong=false;
                for(String row:unique)if(red(row).endsWith("3 星"))strong=true;
                if(strong && advice.startsWith("清理候选"))
                    advice=CHECK_APTITUDE+(advice.contains(" · ")?advice.substring(advice.indexOf(" · ")):"");
                if(unique.size()<factors.length || tail.length>1 && !advice.equals(tail[1])) {
                    lines[i]=pieces[0]+" · 因子 "+String.join("、",unique)+(tail.length>1?" · "+advice:"");
                    changed=true;
                }
            }
        }
        return changed ? String.join("\n",lines) : text;
    }

    static String evaluate(Set<String> factors,boolean incomplete) {
        return evaluate(factors,incomplete,UraProfile.OGURI.skills);
    }

    private static final class Advice {
        final String summary,other;
        Advice(String summary,String other) {this.summary=summary;this.other=other;}
    }
    // Recompute from the immutable result rows for older runs as well.
    static String additional(String rows,UraProfile profile) {
        Set<String> all=new LinkedHashSet<>();
        for(String row:rows.split("、"))addDistinct(all,row);
        return review(all,false,profile.skills).other;
    }
    static String evaluate(Set<String> factors,boolean incomplete,String targets) {
        return review(factors,incomplete,targets).summary;
    }
    private static Advice review(Set<String> factors,boolean incomplete,String targets) {
        Set<String> wanted=new HashSet<>(),matched=new HashSet<>();
        for (String s : SkillPlan.parse(targets).values()) wanted.add(key(s));
        Set<String> useful=new HashSet<>(),other=new LinkedHashSet<>();
        boolean specific=false;
        int mask=targets.contains("中距離")?4:targets.contains("長距離")?8:2;
        int blues=0,reds=0;String blue="";
        boolean rareRed=false,rareGreen=false;
        for(String s:factors) {
            if (!s.matches("[蓝红绿白].+[123]★")) {incomplete=true;continue;}
            String name=s.substring(1,s.length()-2);
            if (!readable(name)) {incomplete=true;continue;}
            boolean three=s.endsWith("3★");
            switch(s.charAt(0)) {
                case '蓝': blues++;blue=s;break;
                case '红':
                    if(++reds>1 || red(s).isEmpty())incomplete=true;
                    rareRed|=three;
                    break;
                case '绿': rareGreen|=three;break;
                case '白':
                    int fit=UraSeedSkills.fit(name,1,mask);
                    if(fit>0 && useful.add(key(name))) {
                        specific|=fit==2;
                        if(!wanted.contains(key(name)))other.add(s.substring(1));
                    }
                    if (wanted.contains(key(name))) {
                        int group=SkillGroups.group(name);
                        matched.add(SkillGroups.key(group<0 && SkillGroups.group(name+"○")>=0 ? name+"○" :name));
                    }
            }
        }
        String distance=targets.contains("中距離")?"中距离":targets.contains("長距離")?"长距离":"一哩";
        String hits=" · 前列"+distance+"目标白 "+matched.size()+" 项";
        if(!other.isEmpty())hits+=" · 另有适配技能白 "+other.size()+" 项";
        if(incomplete || blues!=1) return new Advice("识别未齐，保留复核"+hits,"");
        String detail=String.join("、",other);
        if(blue.endsWith("3★"))return new Advice((matched.isEmpty()?"三星蓝备用":"三星蓝与目标技能白，优先复核")+hits,detail);
        if(rareRed && rareGreen)return new Advice("红绿双三星，复核用途"+hits,detail);
        boolean core=StableFilter.compatible(matched)>=3;
        if(core || specific && useful.size()>=5) {
            String label=core?"技能备用，复核稀缺性":"技能备用，多项适配技能白，复核用途";
            return new Advice(label+hits,detail.isEmpty()?"":detail+"\n按当前规则可作技能备用。");
        }
        if(rareRed)return new Advice(CHECK_APTITUDE+hits,detail);
        return new Advice("清理候选，未做转籍。稀缺目标可另留"+hits,detail);
    }
    private UraReview() {}
}
