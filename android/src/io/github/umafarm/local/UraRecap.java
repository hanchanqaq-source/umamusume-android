package io.github.umafarm.local;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Readable projection of the device-local URA history. Never changes the original log. */
final class UraRecap {
    private static final Pattern SCORE=Pattern.compile("评分\\s*(\\d{1,6})(?!\\d)");
    private static final Pattern RACES=Pattern.compile("\\d+战\\d+胜");
    private static final Pattern FACTOR=Pattern.compile("白([^★、·\\n]+)[123]★");
    private static final Pattern BLUE=Pattern.compile("蓝([^★、·\\n]+)([123])★");
    private static final String ACTION="(?:训练 ([速耐力毅智])|休息) \\d+%";
    private static final Pattern TRAIN=Pattern.compile("^\\d{2}:\\d{2}:\\d{2}\\s+"+ACTION);
    private static final Pattern DECISION=Pattern.compile("^"+ACTION);
    final String first;
    final String title;
    final String blue;
    final String targets;
    final String learned;
    final String choices;
    final String strategy;
    final String scans;
    final boolean partial;
    static boolean isDecision(String action) {return DECISION.matcher(action).find();}
    static int decisions(String trace) {
        int count=0;
        for (String line:trace.split("\n")) if (TRAIN.matcher(line).find()) count++;
        return count;
    }
    private static String key(String s) {
        return SkillGroups.key(s).replaceAll("[〇○◎]$","");
    }
    private static String names(Set<String> results) {
        Set<String> hits=new LinkedHashSet<>();
        for(String name:SkillPlan.parse(SkillPlan.recommended(1,2)).values())
            if(results.contains(key(name))) hits.add(name);
        return String.join("、",hits);
    }
    UraRecap(String record) {
        String[] lines=UraReview.forDisplay(record).split("\n");
        first=lines.length==0?"":lines[0];
        String[] parts=first.split(" · 因子 ",2);
        String factors=parts.length==2?parts[1]:"";
        Matcher m=SCORE.matcher(parts[0]);
        String points=m.find()?m.group(1)+" 分 "+UraRank.total(Integer.parseInt(m.group(1))):"评分待核对";
        m=RACES.matcher(parts[0]);
        title=(m.find()?m.group():"战绩待核对")+"  ·  "+points;
        m=BLUE.matcher(factors);
        blue=m.find()?m.group(1)+" "+m.group(2)+" 星":"蓝因子待核对";
        partial=factors.isEmpty() || factors.contains("待核对") || factors.contains("识别未齐") || factors.contains("保留复核");
        Set<String> actual=new LinkedHashSet<>(), white=new LinkedHashSet<>();
        m=FACTOR.matcher(factors);
        while(m.find()) white.add(key(m.group(1)));
        int[] n=new int[6];
        boolean hasRecord=false;
        String mode="",goals="";
        StringBuilder notes=new StringBuilder();
        for(String line:lines) {
            if(line.startsWith("练法 · ")) mode=line.substring(5);
            if(line.startsWith("目标 · ")) goals=line;
            if(line.startsWith("赛前目标") || line.startsWith("终局目标")) notes.append(line).append('\n');
            int start=line.indexOf("已确认习得 · ");
            if(start>=0) {
                hasRecord=true;
                for(String name:line.substring(start+"已确认习得 · ".length()).split("、")) actual.add(key(name));
            }
            m=TRAIN.matcher(line);
            if(m.find()) n[m.group(1)==null?5:"速耐力毅智".indexOf(m.group(1))]++;
        }
        String hit=names(white),skill=names(actual);
        targets=hit.isEmpty()?(partial?"还有因子待核对":"未见本次目标白因子"):hit+(partial?"（部分待核对）":"");
        learned=!hasRecord?"没有完整的学习回执":skill.isEmpty()?"未见本次目标技能":skill;
        choices=(n[0]+n[1]+n[2]+n[3]+n[4]+n[5])==0?"训练次数待核对":
                (record.contains("\n早期记录已精简\n")?"仅统计剩余记录。":"")+
                "速度 "+n[0]+" 次，耐力 "+n[1]+" 次，力量 "+n[2]+" 次，毅力 "+n[3]+" 次，智力 "+n[4]+" 次，休息 "+n[5]+" 次。";
        strategy=mode+(goals.isEmpty()?"":(mode.isEmpty()?"":"\n")+goals);
        scans=notes.toString().trim();
    }
}
