package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;

/** A local checklist. Text classification never implies permission to perform a mission. */
final class MissionBook {
    static final String[] TYPES={"活动点数","培育次数","竞技场","指定赛事","粉丝目标","剧本与技能","签到与剧情","全国巡演","特殊提醒","自定义"};
    static final String[] EXAMPLES={"累计活动 Pt 达到目标","完成培育 1 次","参加队伍竞技场 1 次","在指定赛事中获胜","培育时累计指定粉丝数",
            "使用指定剧本完成培育","阅读指定活动剧情","完成全国巡演 1 次","特别移籍 · 只提醒",""};
    static final int MAX=40;
    static String key(String text) {
        return DailyFlow.normalize(text).toUpperCase(Locale.ROOT).replace('动','動').replace('点','點')
                .replace('队','隊').replace('场','場').replace('胜','勝').replace('获','獲')
                .replace('丝','絲').replace('国','國').replace('计','計')
                .replace('达','達').replace('签','簽').replace('读','讀').replace('剧','劇');
    }
    static boolean progress(String fraction,int filled,int total) {
        if(total<=0 || filled<0 || filled>total || !fraction.matches("[0-9]{1,9}/[1-9][0-9]{0,8}")) return false;
        int at=fraction.indexOf('/');
        int now=Integer.parseInt(fraction.substring(0,at)),goal=Integer.parseInt(fraction.substring(at+1));
        return now<=goal && Math.abs((double)now/goal-(double)filled/total)<0.035;
    }
    static String caption(String upper,String lower,boolean overview) {
        if (upper.isEmpty()) return "";
        String label=(upper+lower).replace("隧伍競技場","隊伍競技場").replace("秋季G丨","秋季GI").replace("秋季G|","秋季GI");
        if (label.contains("聲援任務") || label.startsWith("【朝日")) {
            label=label.replaceAll("朝日[盂歪杯]?FS","朝日盃FS");
        }
        if (label.contains("知名訓員之路")) label=label.replace("知名訓員之路","知名訓練員之路");
        if (overview && lower.isEmpty() && label.contains("聲援任務")) return "";
        return label;
    }
    static int type(String text) {
        String s=key(text);
        if (DailyText.sensitive(text)) return 8;
        if (s.matches(".*(活動|事件)(PT|點數|積分).*")) return 0;
        if (s.matches(".*(指定劇本|劇本|技能|支援卡|因子).*")) return 5;
        if (s.matches(".*(完成培育|完成育成)[0-9]+次.*")) return 1;
        if (s.matches(".*(聲援任務|声援任務|朝日盃FS|希望S|東京大賞典|有馬紀念).*")) return 3;
        if (s.matches(".*(競技場|競技塲|隊伍競技|RP比賽).*")) return 2;
        if (s.matches(".*(全國巡演|巡演|全國興行).*")) return 7;
        if (s.matches(".*(粉絲|FANS).*")) return 4;
        if (s.matches(".*(指定劇本|技能|羈絆|友情訓練|訓練等級|支援卡|因子|基礎能力|脚本|劇本).*")) return 5;
        if (s.matches(".*(競賽|比賽|賽事|贏得|獲勝|出賽|G[ⅠⅡⅢI123]|優勝|第1名|勝利).*")) return 3;
        if (s.matches(".*(登入|登錄|簽到|劇情|故事|閱讀|觀看).*")) return 6;
        if (s.matches(".*(培育|育成).*")) return 1;
        return 9;
    }
    private static int remaining(String row) {
        int at=row.lastIndexOf(' ');
        if (at<0) return -1;
        String fraction=row.substring(at+1);
        if (!fraction.matches("[0-9]{1,9}/[1-9][0-9]{0,8}")) return -1;
        int slash=fraction.indexOf('/');
        return Math.max(-1,Integer.parseInt(fraction.substring(slash+1))-Integer.parseInt(fraction.substring(0,slash)));
    }
    static boolean met(String row) {return remaining(row)==0;}
    static String advice(String text) {
        String s=key(text);
        if (DailyText.sensitive(text)) return "特殊任务只提醒，需自行决定";
        int left=remaining(text);
        if (left==0) return "已达标，可在游戏中核对奖励";
        String times=left>0 && s.contains("次") ? "还差 "+left+" 次 · " : "";
        if (s.contains("每日競賽")) return times+"在日常勾选每日竞赛，使用现有券";
        if (s.contains("每日傳奇")) return times+"在日常选择每日传奇的对手";
        if (s.contains("完成所有") && s.contains("任務")) return "先完成这一组里的其他任务";
        if (type(text)==5) return "先核对剧本和技能条件，不能只看培育次数";
        if (type(text)==2 && s.matches(".*(勝|贏|第1名|第一名).*"))
            return "先核对胜利条件，参赛一次不一定增加进度";
        if (s.contains("完成培育") || s.contains("完成育成"))
            return times+"按要求完成培育，结算后核对进度";
        if (s.matches(".*(紀念任務|纪念任務|特別任務|聲援任務|特别任務).*") && left>0)
            return "本组还差 "+left+" 项 · 逐条核对活动条件";
        switch(type(text)) {
            case 0:return (left>0?"还差 "+left+" Pt · ":"")+"按活动规则累计 Pt，核对加成卡";
            case 1:return times+"按指定条件完成培育，结算后核对进度";
            case 2:return s.contains("分") ? "用原队打竞技场，按累计分数核对进度" : times+"在日常勾选竞技场，按要求参赛";
            case 3:return times+"在培育赛程中核对指定比赛和名次要求";
            case 4:return (left>0?"还差 "+left+" 人 · ":"")+"参加高人气比赛，累计粉丝";
            case 5:return "在培育计划中核对指定剧本和技能条件";
            case 6:return "在游戏中完成签到或阅读对应剧情";
            case 7:return times+"在全国巡演安排队伍，结束后回收奖励";
            default:return "打开对应活动查看具体条件";
        }
    }
    static String title(String text) {return TYPES[type(text)]+" · "+text;}
    final LinkedHashMap<String,String> items=new LinkedHashMap<>();
    int merge(String text,boolean special) {
        int before=items.size();
        for (String row:text.split("\n")) {
            row=row.trim();
            if (row.isEmpty() || row.length()>100 || items.size()>=MAX || !special && DailyText.sensitive(row)) continue;
            items.putIfAbsent(key(row),row);
        }
        return items.size()-before;
    }
    String text() {return String.join("\n",items.values());}
    List<String> rows() {return new ArrayList<>(items.values());}

    static final class Pages {
        static final int AGAIN=0, SCROLL=1, END=2;
        final MissionBook list=new MissionBook();
        int swipes,misses,pages;
        private int tab=-1;
        private String prior="";
        private boolean ended;
        void interrupted() {prior="";}
        int read(int page,String text,boolean special) {
            if (ended || (page!=1 && page!=3) || (tab>=0 && page!=tab)) return end();
            tab=page;
            if (text.isEmpty()) {
                prior="";
                return ++misses>2 ? end() : AGAIN;
            }
            if (!text.equals(prior)) {
                prior=text;
                return ++misses>4 ? end() : AGAIN;
            }
            prior="";misses=0;
            pages++;
            if (list.merge(text,special)==0 || swipes>=4 || list.items.size()>=MAX) return end();
            swipes++;
            return SCROLL;
        }
        private int end() {ended=true;return END;}
    }
}
