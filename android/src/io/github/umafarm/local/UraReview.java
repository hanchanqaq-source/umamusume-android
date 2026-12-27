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
        for (String prior:rows) if(rowKey(prior).equals(id))return;
        rows.add(next);
    }
    static boolean readable(String name) {
        if (name.isEmpty() || name.matches("^[、)）\\]】,，?？:：].*")) return false;
        return name.codePoints().anyMatch(Character::isLetterOrDigit);
    }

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
                if(unique.size()<factors.length) {
                    lines[i]=pieces[0]+" · 因子 "+String.join("、",unique)+(tail.length>1?" · "+tail[1]:"");
                    changed=true;
                }
            }
        }
        return changed ? String.join("\n",lines) : text;
    }

    static String evaluate(Set<String> factors,boolean incomplete) {
        return evaluate(factors,incomplete,UraProfile.OGURI.skills);
    }
    static String evaluate(Set<String> factors,boolean incomplete,String targets) {
        Set<String> wanted=new HashSet<>(),matched=new HashSet<>();
        for (String s : SkillPlan.parse(targets).values()) wanted.add(key(s));
        int blues=0;String blue="";
        boolean rareRed=false,rareGreen=false;
        for(String s:factors) {
            if (!s.matches("[蓝红绿白].+[123]★")) {incomplete=true;continue;}
            String name=s.substring(1,s.length()-2);
            if (!readable(name)) {incomplete=true;continue;}
            boolean three=s.endsWith("3★");
            switch(s.charAt(0)) {
                case '蓝': blues++;blue=s;break;
                case '红': rareRed|=three;break;
                case '绿': rareGreen|=three;break;
                case '白':
                    if (wanted.contains(key(name))) {
                        int group=SkillGroups.group(name);
                        matched.add(SkillGroups.key(group<0 && SkillGroups.group(name+"○")>=0 ? name+"○" :name));
                    }
            }
        }
        String distance=targets.contains("中距離")?"中距离":targets.contains("長距離")?"长距离":"一哩";
        String hits=" · 前列"+distance+"目标白 "+matched.size()+" 项";
        if(incomplete || blues!=1) return "识别未齐，保留复核"+hits;
        if(blue.endsWith("3★")) return (matched.isEmpty()?"三星蓝备用":"三星蓝与目标技能白，优先复核")+hits;
        if(rareRed && rareGreen) return "红绿双三星，复核用途"+hits;
        if(StableFilter.compatible(matched)>=3) return "技能备用，复核稀缺性"+hits;
        return "清理候选，未做转籍。稀缺目标可另留"+hits;
    }
    private UraReview() {}
}
