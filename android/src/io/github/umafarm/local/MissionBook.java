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
