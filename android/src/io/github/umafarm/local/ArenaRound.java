package io.github.umafarm.local;

import java.util.List;
import static io.github.umafarm.local.DailyChecklist.ARENA;
import static io.github.umafarm.local.DailyFlow.*;

/** Daily team trials use the game's current lineup. No team selection or paid refill. */
final class ArenaRound {
    private boolean joined,refilled,advanced;
    private int lastRace;
    private boolean results;

    private int stage,items,expected,skips;
    int opponent=3;
    boolean autoShort=true;
    static int slot(int choice) {return choice>=1 && choice<=3 ? choice : 3;}
    void configure(int choice,boolean auto) {
        opponent=slot(choice);
        autoShort=auto;
    }
    Step opponent(int rp) {
        return new Step(OPPONENT,ARENA,158,336+270*(opponent-1),rp,"第"+opponent+"位对手");
    }
    private boolean switched,saleDismissed,promotionSeen,recordSeen,storyDismissed;
    static final String[] ITEMS={"幹勁UP甜點","晴天娃娃","雨天娃娃","內側閘位抽籤球","外側閘位抽籤球"};
    static boolean validItems(int mask) {
        return (mask & ~31)==0 && Integer.bitCount(mask)<=2 && (mask&6)!=6 && (mask&24)!=24;
    }

    static int cost(String before,String after,String price,int blueBefore,int blueAfter) {
        if (!before.matches("[1-5]/5") || !after.matches("[0-4]/5") || !clean(price).equals("消耗RP1")) return 0;
        int n=before.charAt(0)-'0';
        return n==blueBefore && n-1==blueAfter && n-1==after.charAt(0)-'0' ? n : 0;
    }

    boolean inProgress() {return stage!=0 || joined || lastRace>0;}
    // After a game exit, only pre-entry navigation may be repeated.
    boolean needsReceipt() {
        return joined || refilled || lastRace>0 || stage==SHORT || stage==FAST_FORWARD ||
                stage==SCOREBOARD || stage==BONUS || stage==PRESENT || stage==RETURN_TEAM;
    }
    boolean returning() {return stage==RETURN_TEAM;}
    boolean picking() {return stage==LINEUP || stage==SUPPLY;}
    int skipAttempt() {return skips;}
    int picked() {return items;}
    String hint() {
        switch(stage) {
            case TRIALS:return "队伍竞赛";
            case MATCH:return "选对手";
            case OPPONENT:return "核对阵容";
            case LINEUP:case SUPPLY:return "核对道具和 RP";
            case ARENA_JOIN:case SHORT:return autoShort ? "缩短版" : "核对竞赛结果";
            case ALL_RESULTS:case FAST_FORWARD:return "五场结果";
            case SCOREBOARD:case BONUS:case PRESENT:return "结算奖励";
            case RETURN_TEAM:return "核对剩余 RP";
            default:return "队伍竞技场";
        }
    }
    boolean accepts(Step s,DailyChecklist d) {
        if (!d.pending(ARENA) || s.job!=ARENA) return false;
        switch (s.type) {
            case STORY_CLOSE:return !storyDismissed && s.same(DailyPanels.closeStory()) &&
                    (stage==PRESENT || stage==BONUS || stage==SCOREBOARD ||
                    stage==0 && !joined && lastRace==0 && !results);
            case HIGH_SCORE:return !recordSeen && (stage==SCOREBOARD || stage==BONUS ||
                    stage==0 && !joined && lastRace==0 && !results) &&
                    s.x==360 && s.y==1092 && s.value==0 && "更新高分".equals(s.key);
            case PROMOTION:return (stage==0 || stage==TRIALS) && !promotionSeen && !joined && lastRace==0 &&
                    s.x==360 && s.y==1080 && s.value==0 && "再次晋级奖励".equals(s.key);
            case TRIALS:return !inProgress();
            case MATCH:return (stage==0 || stage==TRIALS) && !joined && lastRace==0 && s.value>=1 && s.value<=5;
            case OPPONENT:return s.same(opponent(s.value)) && (stage==MATCH || stage==0) && !joined && lastRace==0 && s.value>=1 && s.value<=5;
            case LINEUP:return stage==OPPONENT && expected==s.value;
            case SUPPLY:return picking() && Integer.bitCount(s.value)==1 && (items&s.value)==0 && validItems(items|s.value);
            case ARENA_JOIN:return !joined && lastRace==0 && s.value>=1 && s.value<=5 &&
                    (s.key.startsWith("entry:") ? picking() && expected==s.value && s.key.equals("entry:"+items) : stage==0 && items==0);
            case SHORT:return autoShort && !switched && lastRace==0 && (stage==0 || stage==ARENA_JOIN);
            case ALL_RESULTS:return lastRace==0 && (stage==0 || stage==ARENA_JOIN || stage==SHORT);
            case FAST_FORWARD:return stage==ALL_RESULTS && skips==0 && s.value==0 ||
                    stage==FAST_FORWARD && skips==1 && s.value==1 && s.x==658 && s.y==1166 && "跳过逐场动画".equals(s.key);
            case SCOREBOARD:return stage==0 && !results && lastRace==0 && s.x==360 && s.y==1112 && "五场总表".equals(s.key) || stage==ALL_RESULTS || stage==FAST_FORWARD || lastRace==5 && stage==ARENA_RESULT;
            case LATER:return !saleDismissed && s.x==199 && s.y==833 && s.value==0 &&
                    (stage==SCOREBOARD || stage==BONUS || stage==PRESENT ||
                    stage==0 && !joined && !results && lastRace==0 && "竞技场特卖提醒".equals(s.key));
            case BONUS:return stage==SCOREBOARD || stage==0 && !results && lastRace==0 && "队伍奖励".equals(s.key);
            case PRESENT:return stage==BONUS || stage==SCOREBOARD && recordSeen;
            case RETURN_TEAM:return stage==SCOREBOARD || stage==BONUS || stage==PRESENT ||
                    stage==0 && !results && lastRace==0 && "返回竞技场".equals(s.key);
            case ARENA_RESULT:return s.value>=1 && s.value<=5 && s.value>lastRace;
            case RESULT:return stage==RETURN_TEAM || lastRace==5 && stage==ARENA_RESULT;
            case ARENA_NEXT:return results && !advanced && !joined && lastRace==0;
            case ARENA_REFILL:return !joined && !refilled && lastRace==0 && d.limited && d.refills<d.budget && s.value==1;
            case EMPTY_RP:return !joined && lastRace==0 && (stage==0 || stage==TRIALS);
            default:return false;
        }
    }
    void submit(Step s) {
        if (s.type==STORY_CLOSE) {
            // This is not a round receipt. Wait for the return button and the lobby RP.
            storyDismissed=true;
            stage=PRESENT;
            return;
        }
        if (s.type==HIGH_SCORE) {
            recordSeen=true;
            // A new service session can resume at the record panel. No RP is charged here.
            if (stage==0) stage=SCOREBOARD;
            return;
        }
        if (s.type==EMPTY_RP) {stage=0;return;}
        if (s.type==PROMOTION) {promotionSeen=true;stage=TRIALS;return;}
        if (s.type==LATER) {saleDismissed=true;if(stage==0) stage=SCOREBOARD;return;}
        if (s.type==OPPONENT) expected=s.value;
        if (s.type==SUPPLY) items|=s.value;
        if (s.type==SHORT) switched=true;
        if (s.type==FAST_FORWARD) skips++;
        if (s.type==ALL_RESULTS) joined=true;
        if (s.type>=TRIALS && s.type<=LATER || s.type==ARENA_JOIN || s.type==ARENA_RESULT) stage=s.type;
        if (s.type==ARENA_JOIN) {joined=true;results=false;}
        if (s.type==ARENA_RESULT) lastRace=s.value;
        if (s.type==ARENA_NEXT) advanced=true;
        if (s.type==ARENA_REFILL) refilled=true;
        if (s.type==RESULT) {
            stage=items=expected=skips=0;
            switched=saleDismissed=recordSeen=storyDismissed=false;
            joined=false;
            refilled=false;
            advanced=false;
            results=true;
            lastRace=0;
        }
    }

    static String clean(String raw) {
        return DailyFlow.normalize(raw).replace('场','場').replace('队','隊').replace('战','戰')
                .replace('参','參').replace('复','復').replace('对','對').replace('结','結')
                .replace('确','確').replace('认','認').replace('择','擇').replace('选','選');
    }

    // Action and cost must both be visible. A refill always needs a named
    // single-item confirmation, an explicit opt-in and a durable reservation.
    static Step button(String page,List<String> rows,String action,int x,int y,boolean jelly) {
        if (x<116 || y<938 || x>612 || y>1235) return null;
        String name=clean(page),label=clean(action);
        if (!name.matches("隊伍競技場|參賽確認|隊伍競技場結果|RP回復|回復RP|使用確認")) return null;
        boolean stadium=name.equals("隊伍競技場"),cost=false,one=false,restore=false;
        int rp=-1;
        for (String line:rows) {
            String s=clean(line);
            if (s.matches(".*(寶石|宝石|購買|购买|付費|付费|追加|兌換|兑换|儲值|储值|轉移|移籍|解鎖|鬧鐘|TP|果凍[(]大[)]).*")) return null;
            if (s.equals("隊伍競技場")) stadium=true;
            if (s.matches("(現在|持有|剩餘)?RP[:]?([0-5])/5")) {
                int n=s.charAt(s.length()-3)-'0';
                if (rp!=-1 && rp!=n) return null;
                rp=n;
            } else if (s.matches("(使用|消耗)RP[:×x]?1|RP消耗[:×x]?1")) cost=true;
            else if (s.matches("(使用)?胡蘿蔔果凍[(]小[)][×x]1(個)?")) one=true;
            else if (s.matches("RP回復1|回復1RP|RP0→1")) restore=true;
            else if (s.matches(".*(使用|消耗|回復|果凍|RP[0-9]).*")) return null;
        }
        if (jelly && one && restore && rp==0 && !cost && name.matches("RP回復|回復RP|使用確認") && label.matches("使用|回復"))
            return new Step(ARENA_REFILL,ARENA,x,y,1,"small");
        if (one || restore) return null;
        if (stadium && name.matches("隊伍競技場|參賽確認") && rp>0 && cost && label.matches("參賽[!！]?|開始對戰|開始競賽|挑戰"))
            return new Step(ARENA_JOIN,ARENA,x,y,rp,label);
        if (name.equals("隊伍競技場結果") && !cost && label.matches("下一步|返回競技場|回到競技場"))
            return new Step(ARENA_NEXT,ARENA,x,y,0,label);
        return null;
    }
}
