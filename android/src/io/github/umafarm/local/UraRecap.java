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
    final String timing;
    final String title;
    final String blue;
    final String red;
    final String targets;
    final String other;
    final String learned;
    final String choices;
    final String strategy;
    final String lineup;
    final String scans;
    final boolean partial;
    final boolean staminaThree,goalWhite,confirmed;
    static String goals(Iterable<UraRecap> history) {
        int runs=0,stamina=0,white=0,both=0,missing=0;
        for(UraRecap run:history) {
            if(!run.confirmed) {missing++;continue;}
            runs++;
            if(run.staminaThree)stamina++;
            if(run.goalWhite)white++;
            if(run.staminaThree && run.goalWhite)both++;
        }
        if(runs==0)return missing>0?"自动局的因子还需核对":"暂无自动局的结算记录";
        return "最近 "+runs+" 局自动培育 · 同时命中 "+both+"/"+runs+
                "\n耐力三星 "+stamina+"/"+runs+"　目标白 "+white+"/"+runs+
                (missing>0?"\n另有 "+missing+" 局待核对，未计入":"");
    }
    static boolean isDecision(String action) {return DECISION.matcher(action).find();}
    static int decisions(String trace) {
        int count=0;
        for (String line:trace.split("\n")) if (TRAIN.matcher(line).find()) count++;
        return count;
    }
    // Use the last dated race with its reward receipt as a calendar anchor.
    // A later entry without a receipt or an out-of-season day is not a match.
    private static final Pattern RACE_DAY=Pattern.compile(
            "^确认参赛 · .+? (新手級|經典級|資深級)([1-9]|1[0-2])月(前半|後半) .+");
    private static final String[] YEARS={"新手級","經典級","資深級"};
    static String resumeDate(String trace) {
        int anchor=-1,turn=-1;
        for (String line:trace.split("\n")) {
            if (line.length()<11 || line.charAt(2)!=':' || line.charAt(5)!=':') continue;
            String action=line.substring(8).trim();
            if (action.startsWith("报名 · ") || action.startsWith("确认参赛 · ")) {
                anchor=turn=-1;
                Matcher m=RACE_DAY.matcher(action);
                if (m.matches()) {
                    int year=m.group(1).equals(YEARS[0])?0:m.group(1).equals(YEARS[1])?1:2;
                    anchor=24*year+(Integer.parseInt(m.group(2))-1)*2+(m.group(3).equals("後半")?1:0);
                }
            } else if (action.equals("比赛奖励 · 继续")) {
                turn=anchor<0?-1:anchor+1;
                anchor=-1;
            } else if (turn>=0 && isDecision(action)) turn++;
        }
        return turn<0 || turn>=72?"":YEARS[turn/24]+(turn%24/2+1)+"月"+(turn%2==0?"前半":"後半");
    }
    private static String key(String s) {
        return SkillGroups.key(s).replaceAll("[〇○◎]$","");
    }
    private static String names(Set<String> results,UraProfile profile) {
        Set<String> hits=new LinkedHashSet<>();
        if(profile==null)return "";
        for(String name:SkillPlan.parse(profile.skills).values())
            if(results.contains(key(name))) hits.add(name);
        return String.join("、",hits);
    }
    UraRecap(String record) {
        this(record,UraProfile.OGURI);
    }
    /** Only a committed, dated round can be advertised as finished. */
    String receipt() {
        if(!first.matches("[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}　培育完成 · 评分 .+"))return "";
        Matcher races=RACES.matcher(first);
        String record=races.find()?"  ·  "+races.group():"";
        String outcome=confirmed?blue.replace("持久力","耐力")+"  ·  "+
                (goalWhite?"命中目标白因子":"未见目标白因子"):"因子待核对";
        return first.substring(0,11)+" 已完成"+record+"\n"+outcome+"　查看 ›";
    }
    UraRecap(String record,UraProfile profile) {
        String[] lines=UraReview.forDisplay(record).split("\n");
        first=lines.length==0?"":lines[0];
        timing=lines.length>1 && lines[1].startsWith("用时 · ") && lines[1].length()<200?
                lines[1].substring("用时 · ".length()).replace(" · ","\n"):"";
        String[] parts=first.split(" · 因子 ",2);
        String factors=parts.length==2?parts[1]:"";
        Matcher m=SCORE.matcher(parts[0]);
        String points=m.find()?m.group(1)+" 分 "+UraRank.total(Integer.parseInt(m.group(1))):"评分待核对";
        m=RACES.matcher(parts[0]);
        title=(m.find()?m.group():"战绩待核对")+"  ·  "+points;
        String rows=factors.split(" · ",2)[0];
        String attribute="",stars="";
        int blues=0,reds=0;
        String aptitude="";
        boolean invalid=false;
        for(String row:rows.split("、",-1)) {
            if(!row.matches("[蓝红绿白].+[123]★")) {invalid=true;continue;}
            if(row.startsWith("红")) {
                aptitude=UraReview.red(row);
                if(++reds>1 || aptitude.isEmpty())invalid=true;
            }
            m=BLUE.matcher(row);
            if(m.matches()) {attribute=m.group(1);stars=m.group(2);blues++;}
        }
        boolean known=blues==1 && attribute.matches("速度|耐力|持久力|力量|毅力|意志力|根性|智力|智慧|賢さ");
        blue=known?attribute+" "+stars+" 星":"蓝因子待核对";
        red=reds==0?"":reds==1 && !aptitude.isEmpty()?aptitude:"红因子待核对";
        partial=invalid || !known || factors.contains("待核对") || factors.contains("识别未齐") || factors.contains("保留复核");
        Set<String> actual=new LinkedHashSet<>(), white=new LinkedHashSet<>();
        m=FACTOR.matcher(rows);
        while(m.find()) white.add(key(m.group(1)));
        int[] n=new int[6];
        int previews=0,fromSpeed=0,fromStamina=0;
        boolean hasRecord=false;
        String mode="",goals="";
        StringBuilder notes=new StringBuilder();
        StringBuilder team=new StringBuilder();
        boolean inSetup=false;
        for(String line:lines) {
            if(line.startsWith("练法 · "))inSetup=false;
            if(inSetup && !line.isEmpty() && team.length()<900)team.append(line).append('\n');
            if(line.startsWith("最后确认 · "))inSetup=true;
            if(line.startsWith("练法 · ")) mode=line.substring(5);
            if(line.startsWith("目标 · ")) goals=line;
            if(line.startsWith("赛前目标") || line.startsWith("终局目标") ||
                    line.startsWith("赛前回查") || line.startsWith("终局回查")) notes.append(line).append('\n');
            int start=line.indexOf("已确认习得 · ");
            if(start>=0) {
                hasRecord=true;
                for(String name:line.substring(start+"已确认习得 · ".length()).split("、")) actual.add(key(name));
            }
            m=TRAIN.matcher(line);
            if(m.find()) {
                String chosen=m.group(1);
                n[chosen==null?5:"速耐力毅智".indexOf(chosen)]++;
                boolean extra=chosen!=null && line.contains("耐力收益偏低，补看力量");
                if (extra) previews++;
                if ("力".equals(chosen) && line.contains("力量兼补耐力")) {
                    if (extra) fromStamina++;
                    else fromSpeed++;
                }
            }
        }
        String hit=names(white,profile),skill=names(actual,profile);
        confirmed=!partial;
        staminaThree=confirmed && stars.equals("3") && attribute.matches("持久力|耐力");
        goalWhite=confirmed && !hit.isEmpty();
        other=confirmed && profile!=null ? UraReview.additional(rows,profile) : "";
        targets=hit.isEmpty()?(partial?"还有因子待核对":"未见本次目标白因子"):hit+(partial?"（部分待核对）":"");
        learned=!hasRecord?"没有完整的学习回执":skill.isEmpty()?"未见本次目标技能":skill;
        choices=(n[0]+n[1]+n[2]+n[3]+n[4]+n[5])==0?"训练次数待核对":
                (record.contains("\n早期记录已精简\n")?"仅统计剩余记录。":"")+
                "速度 "+n[0]+" 次，耐力 "+n[1]+" 次，力量 "+n[2]+" 次，毅力 "+n[3]+" 次，智力 "+n[4]+" 次，休息 "+n[5]+" 次。"+
                (goals.contains("中段兼顾耐力和力量") ?
                        "\n中段补耐力时，多看力量 "+previews+" 次，其中改练力量 "+fromStamina+" 次。"+
                        "\n速度有余量时，另有 "+fromSpeed+" 次改练力量。":"");
        strategy=mode+(goals.isEmpty()?"":(mode.isEmpty()?"":"\n")+goals);
        scans=notes.toString().trim();
        lineup=team.toString().trim();
    }
}
