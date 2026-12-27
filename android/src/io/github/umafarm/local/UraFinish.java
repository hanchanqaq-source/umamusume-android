package io.github.umafarm.local;

import android.content.SharedPreferences;
import java.util.LinkedHashSet;
import java.util.Set;

/** Normal URA settlement. The only branch through the factor UI is keep → confirm. */
final class UraFinish {
    private final String targets;
    private final UraProfile runner;
    UraFinish(String targets,UraProfile runner) {
        this.targets=targets==null?"":targets;
        this.runner=runner;
    }
    private static final int END=0, EVOLVE=1, CHOSEN=2, CONFIRM=3, MOVIE=4,
            RANK=5, KEEP=6, DETAILS=7, REWARDS=8, HOME=9;
    private long homeSince;
    private int homeReads,homeAttempts;
    boolean returningHome() {return stage==HOME;}
    boolean readingFactors() {return stage==RANK;}
    private int stage=END, scrolls, blueStars, evolutionChecks;
    private boolean movieDone,infoRequested, titleDone, recordDone, summaryDone, intimacyDone, cardsDone,itemsDone;
    private String score="待核对", stats="待核对", races="待核对", evolution="";
    private final Set<String> factors=new LinkedHashSet<>();
    private final UraExtraReward extras=new UraExtraReward();
    private int factorBottom=-1;
    private boolean incomplete,bestDone;
    private final UraExtraReward personal=new UraExtraReward();
    private final UraExtraReward scenarioRecord=new UraExtraReward();
    private final UraExtraReward defaultTitle=new UraExtraReward();
    private final UraExtraReward milestone=new UraExtraReward();
    private boolean milestoneClosed;

    String waitingFor() {
        switch(stage) {
            case EVOLVE: case CHOSEN: return "进化选项或培育评分";
            case CONFIRM: return "进化名称与确认页";
            case MOVIE: return movieDone?"演出后的培育评分":"进化演出与 TAP";
            case RANK: return "因子获得页和保留按钮";
            case KEEP: return "本轮因子确认框";
            case DETAILS: return "因子确认后的培育详情";
            case REWARDS:
                if(itemsDone)return "道具后的活动进度或退出页";
                if(cardsDone)return "支援卡后的奖励或退出页";
                if(intimacyDone)return "亲密度后的奖励";
                if(summaryDone)return "战绩后的奖励";
                if(titleDone)return "称号决定后的战绩";
                return "战绩、称号或纪录更新";
            case HOME: return "结算后返回主页";
            default: return "培育结束确认框";
        }
    }

    static int red(int color) {return color>>>16&255;}
    static int green(int color) {return color>>>8&255;}
    static int blue(int color) {return color&255;}

    static boolean enabled(UraFrame f,int x,int y) {
        int c=f.pixel(x,y);
        return red(c)>84 && red(c)<188 && green(c)>164 && blue(c)<89;
    }

    static boolean heading(UraFrame f,int y) {
        return enabled(f,172,y) && enabled(f,545,y);
    }

    static String key(String raw) {
        return SkillGroups.key(raw).replace(" ","").replace("！","!").replace('級','级').replace('況','况')
                .replace('結','结').replace('現','现').replace('說','说').replace('説','说')
                .replace('經','经').replace('獲','获').replace('確','确').replace('認','认')
                .replace('評','评').replace('價','价').replace('數','数').replace('擇','择').replace('選','选')
                .replace('繼','继').replace('續','续').replace('關','关').replace('閉','闭')
                .replace('報','报').replace('劇','剧').replace('資','资').replace('訊','讯')
                .replace('詳','详').replace('稱','称').replace('別','别').replace('頁','页')
                .replace('貪','贪').replace('飢','饥').replace('錄','录').replace('會','会')
                .replace('統','统').replace('計','计').replace('績','绩').replace('戰','战')
                .replace('親','亲').replace('畢','毕').replace('覧','览').replace('覽','览');
    }

    static boolean has(UraFrame f,int x,int y,int r,int t,String s) throws Exception {
        return key(f.text(x,y,r,t)).contains(s) || key(f.alt(x,y,r,t)).contains(s);
    }

    static String number(UraFrame f,int x,int y,int r,int t) throws Exception {
        String a=f.text(x,y,r,t).replace(",","").trim();
        String b=f.alt(x,y,r,t).replace(",","").trim();
        return a.equals(b) && a.matches("[0-9]{1,6}") ? a : "?";
    }

    static boolean finalMenu(UraFrame f) throws Exception {
        int c=f.pixel(84,1057),d=f.pixel(644,1060);
        return green(c)>170 && blue(c)>180 && red(c)<155 &&
                red(d)>215 && green(d)<186 && blue(d)>125 &&
                has(f,8,0,182,37,"培育结束") && has(f,418,1052,604,1100,"培育结束");
    }

    String result() {
        return "评分 "+score+" · 速耐力毅智 "+stats+" · "+races+" · 因子 "+
                (factors.isEmpty()?"待核对":String.join("、",factors))+(incomplete?"（部分待核对）":"")+
                " · "+UraReview.evaluate(factors,incomplete,targets);
    }

    static SharedPreferences history(UraFrame f) {
        return f.context.getSharedPreferences(UraSession.HISTORY,0);
    }

    // Journal the NEXT stage before the tap leaves the process. In particular, a
    // restart on either factor dialog must not submit the previous action again.
    private boolean checkpoint(UraFrame f) {
        SharedPreferences prefs=history(f);
        long run=prefs.getLong("sent",0);
        return run>0 && prefs.edit().putLong("endRun",run).putInt("endStage",stage)
                .putString("endScore",score).putString("endStats",stats).putString("endRaces",races)
                .putString("endEvolution",evolution).putBoolean("endMovieDone",movieDone)
                .putBoolean("endBestDone",bestDone).putBoolean("endRecordDone",recordDone)
                .putBoolean("endMilestoneClosed",milestoneClosed)
                .putString("endFactors",String.join("、",factors))
                .putInt("endBlue",blueStars).putBoolean("endPartial",incomplete).commit();
    }

    UraStep recover(UraFrame f) throws Exception {
        SharedPreferences prefs=history(f);
        long run=prefs.getLong("sent",0);
        if (run>0 && prefs.getLong("endRun",0)==run) {
            stage=prefs.getInt("endStage",END);
            score=prefs.getString("endScore","待核对");
            stats=prefs.getString("endStats","待核对");
            races=prefs.getString("endRaces","待核对");
            evolution=prefs.getString("endEvolution","");
            movieDone=prefs.getBoolean("endMovieDone",false);
            bestDone=prefs.getBoolean("endBestDone",false);
            recordDone=prefs.getBoolean("endRecordDone",false);
            milestoneClosed=prefs.getBoolean("endMilestoneClosed",false);
            blueStars=prefs.getInt("endBlue",0);
            incomplete=prefs.getBoolean("endPartial",true);
            for (String item:prefs.getString("endFactors","").split("、"))
                if (!item.isEmpty()) UraReview.addDistinct(factors,item);
            UraStep step=read(f);
            return step!=null?step:UraStep.waitFor("核对上次结算操作的回执",580);
        }
        // Older builds have no checkpoint. Only adopt unambiguous career screens.
        // A library details dialog or a generic reward page alone is insufficient.
        if (heading(f,325)) {
            UraStep end=read(f);
            if (end!=null) return end;
        }
        if (enabled(f,267,1184) && has(f,161,6,557,119,"培育等级") &&
                has(f,187,612,335,666,"评价分数")) {
            stage=EVOLVE;
        } else if (enabled(f,430,1175) && enabled(f,625,1175) &&
                has(f,160,0,574,111,"因子获得") && has(f,431,1155,590,1206,"确定因子")) {
            stage=RANK;
        } else if (heading(f,56) && has(f,200,37,513,88,"确认获得因子") &&
                has(f,223,1036,501,1080,"获得此因子")) {
            return UraStep.stop("没有本局因子提交记录，请核对当前确认框，未重复决定");
        } else if (heading(f,325) && enabled(f,440,917) && has(f,272,296,467,352,"培育结束") &&
                has(f,108,893,305,945,"前往主页面")) {
            stage=REWARDS;
        } else return null;
        UraStep step=read(f);
        if (step==null) stage=END;
        return step;
    }

    UraStep read(UraFrame f) throws Exception {
        int old=stage;
        boolean wasDone=movieDone;
        boolean wasBest=bestDone;
        boolean wasRecord=recordDone;
        boolean wasClosed=milestoneClosed;
        UraStep step=advance(f);
        if (step!=null && (stage!=old || wasDone!=movieDone || wasBest!=bestDone || wasRecord!=recordDone ||
                wasClosed!=milestoneClosed || stage==RANK && step.kind==UraStep.SWIPE) && !checkpoint(f))
            return UraStep.stop("未能保存本局结算进度，未提交下一步");
        return step;
    }

    // Only called after pressing the regular end button or recovering a verified page.
    private UraStep advance(UraFrame f) throws Exception {
        if (stage==END && heading(f,325) && has(f,225,305,496,352,"培育结束") &&
                has(f,209,407,505,453,"结束培育") && has(f,77,759,312,805,"指定因子") &&
                key(f.text(459,758,590,807)).equals("结束")) {
            stage=EVOLVE;
            return UraStep.tap(524,785,"普通结束 · 不指定因子",1900);
        }

        if (stage>=EVOLVE && stage<=MOVIE) {
            if (heading(f,56)) {
                if (stage<=CHOSEN && has(f,194,37,524,88,"觉醒技能进化"))
                    return evolve(f);
                if (stage==CONFIRM && enabled(f,610,1183) &&
                        has(f,194,37,524,88,"确认技能进化") &&
                        has(f,213,1049,521,1088,"照此进化") &&
                        UraEvolution.confirm(runner,evolution,f.text(135,148,341,208),
                                f.text(134,390,465,438))) {
                    stage=MOVIE;
                    return UraStep.tap(519,1180,"确认进化 · "+evolution,4600);
                }
            }
            // Long evolution titles cover the old colour sample on the diagonal ribbon.
            // Require the prompt itself and verify the backdrop outside the text.
            if (stage==MOVIE && !movieDone && pink(f.pixel(72,60)) && pink(f.pixel(666,62)) &&
                    pink(f.pixel(72,717)) && pink(f.pixel(666,716)) &&
                    ("TAP".equals(key(f.text(281,1171,442,1231))) ||
                     "TAP".equals(key(f.alt(300,1171,425,1228))))) {
                movieDone=true;
                return UraStep.tap(359,1203,"进化演出继续",3300);
            }
            if (enabled(f,267,1184) && has(f,161,6,557,119,"培育等级") &&
                    has(f,187,612,335,666,"评价分数") && has(f,303,1155,418,1202,"继续")) {
                score=number(f,320,609,540,670);
                stage=RANK;
                return UraStep.tap(360,1178,"培育评分 "+score,3250);
            }
        }

        if (stage==RANK && enabled(f,430,1175) && enabled(f,625,1175) &&
                has(f,160,0,574,111,"因子获得") && has(f,431,1155,590,1206,"确定因子")) {
            // The grey button border can change the last glyph. Keep the
            // confidence threshold and check the exact text inside it.
            if (!has(f,456,901,633,965,"因子一览") &&
                    !"因子一览".equals(key(f.text(463,918,625,946))) &&
                    !"因子一览".equals(key(f.text(409,910,625,950))) &&
                    !"因子一览".equals(key(f.alt(268,901,657,971))))
                return UraStep.waitFor("核对因子一览，未选择重抽",510);
            // On recovery the first frame may still contain the stop control.
            // Do not add even a partial row, scroll or decide on that frame.
            int mid=UraFactorRow.NORMAL_Y+23;
            if(UraFactorRow.covered(f.pixel(10,mid),f.pixel(45,mid),f.pixel(89,mid)))
                return UraStep.waitFor("移开停止按钮，重新读取因子",480);
            return keepFactors(f);
        }

        if (stage==KEEP && heading(f,56) && enabled(f,619,1183) &&
                has(f,200,37,513,88,"确认获得因子") && has(f,223,1036,501,1080,"获得此因子") &&
                has(f,114,1149,280,1205,"取消") && key(f.text(444,1155,582,1206)).equals("确定")) {
            stage=DETAILS;
            return UraStep.tap(519,1181,"确认保留本轮因子",2500);
        }

        if (stage==DETAILS && heading(f,56) && has(f,200,37,513,88,"赛马娘详情") &&
                has(f,486,532,667,574,"培育资讯") && has(f,300,1152,424,1210,"关闭")) {
            if (stats.equals("待核对")) {
                String[] all=new String[5];
                int i=0;
                for (int x:new int[]{76,210,350,482,609}) {
                    String value=number(f,x,337,x+82,390);
                    if (value.equals("?")) value=number(f,x,338,x+74,386);
                    all[i++]=value;
                }
                stats=String.join("/",all);
            }
            if (enabled(f,486,555) && has(f,51,1006,175,1052,"统计成绩")) {
                races=record(f,193,1006,378,1051);
                stage=REWARDS;
                return UraStep.tap(359,1183,"培育详情 · "+result(),2200);
            }
            if (!infoRequested) {
                infoRequested=true;
                return UraStep.tap(572,552,"核对战绩 · 速耐力毅智 "+stats,1200);
            }
        }
        if (stage==REWARDS) {
            UraStep action=rewards(f);
            if (action!=null) return action;
        }
        if (stage==HOME && homeAttempts<2 && atExit(f)) return returnHome(f);
        if (stage==HOME && blue(f.pixel(271,1246))>207 && blue(f.pixel(422,1251))>210 &&
                enabled(f,618,70) && has(f,138,1229,237,1269,"故事") &&
                has(f,475,1066,606,1134,"培育")) return UraStep.done("培育完成 · "+result());
        return null;
    }

    private static boolean pink(int c) {
        return red(c)>150 && red(c)>green(c)+65 && blue(c)>green(c)+40;
    }

    private static String record(UraFrame f,int x,int y,int r,int t) throws Exception {
        String line=key(f.text(x,y,r,t));
        return line.matches("[0-9]{1,2}战[0-9]{1,2}胜")?line:"战绩待核对";
    }

    private UraStep evolve(UraFrame f) throws Exception {
        // Only evolve a verified matching skill. Do not accept an arbitrary list position.
        UraEvolution choice=UraEvolution.pick(runner,f.text(135,148,341,208),
                f.text(212,390,480,435),f.text(212,565,480,612));
        if (choice==null || stage==CHOSEN && !choice.title.equals(evolution)) {
            if (++evolutionChecks<6) return null;
            return UraStep.stop("进化候选尚未核实，已停在选择页");
        }
        int y=choice.y;
        if (stage==CHOSEN || enabled(f,65,y)) {
            if (enabled(f,65,y) && enabled(f,610,1183) && has(f,464,1153,568,1205,"决定")) {
                evolution=choice.title;
                stage=CONFIRM;
                return UraStep.tap(516,1182,"进化候选核实 · "+evolution,850);
            }
            return null;
        }
        int radio=f.pixel(65,y);
        if(red(radio)<203 || red(radio)>229 || Math.abs(red(radio)-blue(radio))>10 ||
                Math.abs(red(radio)-green(radio))>10)return null;
        evolution=choice.title;
        stage=CHOSEN;
        return UraStep.tap(65,y,"选择进化 · "+evolution,715);
    }

    private static boolean star(UraFrame f,int x,int y) {
        int yellow=0;
        for (int k=-6;k<=6;k+=2) for (int h=-6;h<=6;h+=2) {
            int c=f.pixel(x+k,y+h);
            if (red(c)>214 && green(c)>155 && blue(c)<145) yellow++;
        }
        return yellow>=21;
    }

    private void addFactor(UraFrame f,int y) throws Exception {
        UraFactorRow.Layout layout=UraFactorRow.layout(star(f,493,y),star(f,564,y));
        if(layout==UraFactorRow.Layout.UNKNOWN) {incomplete=true;return;}
        boolean wide=layout==UraFactorRow.Layout.WIDE;
        int stars=UraFactorRow.stars(true,star(f,wide?595:523,y),star(f,wide?625:556,y));
        if(stars==0) {incomplete=true;return;}
        String name;
        if(wide) {
            name=f.text(73,y-20,496,y+20);
            if(!UraReview.readable(name))name=f.text(69,y-20,424,y+20);
            if(!UraReview.readable(name))name=f.text(70,y-20,510,y+20);
            if(!UraReview.readable(name))name=f.alt(70,y-20,496,y+21);
        } else {
            name=f.text(128,y-19,456,y+23);
            if (name.isEmpty()) name=f.text(130,y-21,418,y+20);
            if (!UraReview.readable(name)) name=f.text(128,y-19,456,y+20);
            if (!UraReview.readable(name)) name=f.text(130,y-20,418,y+21);
            if (!UraReview.readable(name)) name=f.alt(128,y-19,456,y+23);
        }
        int col=f.pixel(433,y);
        String tag=blue(col)>220&&red(col)<170?"蓝":red(col)>220&&green(col)<185?"红":
                green(col)>190&&blue(col)<125?"绿":"白";
        if ("蓝".equals(tag)) blueStars=stars;
        if (!UraReview.readable(name)) incomplete=true;
        else UraReview.addDistinct(factors,tag+name+stars+"★");
    }

    private UraStep keepFactors(UraFrame f) throws Exception {
        int bottom=-1;
        for (int y=135;y<885;y++) if (green(f.pixel(704,y))<180) bottom=y;
        if (bottom!=-1 && bottom==factorBottom && bottom<879 && scrolls<5) {scrolls++;return null;}
        int start=-1;
        for (int y=119;y<897;y++) {
            int c=f.pixel(429,y);
            boolean row=Math.min(red(c),Math.min(green(c),blue(c)))<232;
            if (row && start==-1) start=y;
            if (!row && start>=0) {
                if (y-start>=54 && y-start<=69) addFactor(f,(start+y)/2);
                start=-1;
            }
        }
        if (bottom>=0 && bottom<879 && scrolls<5) {
            factorBottom=bottom;
            scrolls++;
            return UraStep.swipe(281,766,281,380,703,"核对剩余因子 · 已读 "+factors.size()+" 项",1150);
        }
        if (bottom>=0 && bottom<879) incomplete=true;
        if (factors.isEmpty()) incomplete=true;
        stage=KEEP;
        return UraStep.tap(518,1177,"保留因子 · "+String.join("、",factors),910);
    }

    private static boolean atExit(UraFrame f) throws Exception {
        return heading(f,325) && enabled(f,440,917) && has(f,272,296,467,352,"培育结束") &&
                has(f,108,893,305,945,"前往主页面") && has(f,436,892,604,945,"再次培育");
    }
    private UraStep returnHome(UraFrame f) {
        // The controls appear before this dialog accepts input. Only the verified
        // non-consuming left button may be tried again. Never retry a settlement.
        if (homeReads++==0 || f.now-homeSince<4200) return UraStep.waitFor("等待返回主页按钮就绪",500);
        stage=HOME;homeSince=f.now;homeAttempts++;homeReads=0;
        return UraStep.tap(196,916,homeAttempts==1 ? "本轮结束 · 返回主页" : "仍在结束页 · 再次返回主页",2500);
    }
    private UraStep rewards(UraFrame f) throws Exception {
        if (atExit(f)) return returnHome(f);
        if(!milestoneClosed && score.matches("[1-9][0-9]{2,5}")) {
            boolean complete=UraExtraReward.completed(f::pixel,f::text);
            if(milestone.confirm(complete?"个人奖励已满":"",f.now)) {
                milestoneClosed=true;
                return UraStep.tap(360,834,"活动个人奖励已全部获得 · 关闭提示",1280);
            }
            if(complete)return UraStep.waitFor("核对个人奖励已满和唯一关闭按钮",360);
        }
        if(!bestDone) {
            boolean career=UraExtraReward.career(f::pixel,f::text,score);
            if(personal.confirm(career?"歷代評價分數":"",f.now)) {
                bestDone=true;
                return UraStep.tap(360,1111,"历代评分更新 · 本局 "+score+" · 继续",1500);
            }
            if(career)return UraStep.waitFor("核对本局评分与历代排名",360);
        }
        if(!recordDone) {
            boolean earned=UraExtraReward.scenario(f::pixel,f::text,score);
            if(scenarioRecord.confirm(earned?"劇本紀錄更新":"",f.now)) {
                recordDone=true;
                return UraStep.tap(360,1111,"剧本纪录奖励 · 本局 "+score+" · 继续",1500);
            }
            if(earned)return UraStep.waitFor("核对本局评分与剧本奖励",360);
        }
        if (!recordDone && enabled(f,265,1115) && has(f,306,1090,419,1130,"继续") &&
                has(f,132,344,596,441,"剧本纪录更新")) {
            recordDone=true;
            return UraStep.tap(360,1111,"更新剧本纪录",1360);
        }
        if (!enabled(f,273,1184)) return null;
        // The title sheet can render before the preceding celebration has
        // stopped consuming touches. Wait for a second independent read.
        if (!titleDone && heading(f,56) && has(f,205,36,521,88,"获得别称") &&
                has(f,283,1149,435,1211,"决定")) {
            if(!defaultTitle.confirm("保留别称",f.now))
                return UraStep.waitFor("等称号动画结束，核对决定按钮",955);
            titleDone=true;
            return UraStep.tap(360,1181,"保留预设称号",1320);
        }
        if (!has(f,292,1154,417,1202,"继续")) return null;
        if (!summaryDone && has(f,330,574,499,619,"统计成绩") && has(f,352,420,528,467,"评价分数")) {
            String rec=record(f,423,618,624,671);
            if (!rec.contains("待核对")) races=rec;
            summaryDone=true;
            return UraStep.tap(360,1178,"战绩 "+races,3100);
        }
        if (has(f,157,9,565,116,"获得报酬")) {
            if (!intimacyDone && has(f,33,126,190,169,"亲密度等级")) {
                intimacyDone=true;
                return UraStep.tap(360,1178,"亲密度结算",3100);
            }
            if (!cardsDone && has(f,34,131,189,173,"支援卡片")) {
                cardsDone=true;
                return UraStep.tap(360,1178,"领取本局奖励",2300);
            }
            if (!itemsDone && heading(f,141) && enabled(f,449,1184) &&
                    "获得道具".equals(key(f.text(37,120,181,160)))) {
                itemsDone=true;
                return UraStep.tap(360,1178,"道具奖励 · 继续",2300);
            }
            if(!heading(f,141) && "获得报酬".equals(key(f.text(157,9,565,116))) &&
                    "继续".equals(key(f.text(292,1154,417,1202)))) {
                String band=UraExtraReward.bands(f::pixel,f::text);
                if(extras.confirm(band,f.now))
                    return UraStep.tap(360,1178,"活动进度 · "+band+" · 继续",2300);
                if(!band.isEmpty())return UraStep.waitFor("核对活动奖励和唯一继续按钮",380);
            }
        }
        return null;
    }
}
