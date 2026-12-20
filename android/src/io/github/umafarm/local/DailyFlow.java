package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.github.umafarm.local.DailyChecklist.*;

/** One bounded foreground session. A submitted gesture is not a receipt. */
final class DailyFlow {
    static final int ITEM=1, SEND=2, CLAIM=3, SKIP=4, SHARDS=5, ARENA_RESULT=6,
            SOLD=7, RECEIVED=8, SENT=9, RACED=10, EMPTY_RP=11, RESULT=12, NO_TICKETS=13, PICK=14,
            HOME=15, LEGEND_OPEN=16, LEGEND_SAMPLE=17, LEGEND_ENTER=18, LEGEND_VIEW=19, LEGEND_DONE=20,
            ARENA_JOIN=21, ARENA_REFILL=22, ARENA_NEXT=23,
            TRIALS=24, MATCH=25, OPPONENT=26, LINEUP=27, SUPPLY=28, SHORT=29, ALL_RESULTS=30,
            FAST_FORWARD=31, SCOREBOARD=32, BONUS=33, PRESENT=34, RETURN_TEAM=35, LATER=36, RETURN_HOME=37, PROMOTION=38;
    static final class Step {
        final int type,job,x,y,value;
        final String key;
        Step(int type,int job,int x,int y,int value,String key) {
            this.type=type;this.job=job;this.x=x;this.y=y;this.value=value;this.key=key;
        }
        boolean same(Step other) {
            return other!=null && other!=this && type==other.type && job==other.job &&
                    x==other.x && y==other.y && value==other.value && key.equals(other.key);
        }
    }

    private Step prior;
    private long when;
    int attempted, claimed, emptyPages, picked;
    boolean choosingItem,legendEntered,legendViewed;
    final ArenaRound arena=new ArenaRound();
    int routes;
    String legendCourse="";
    // Only the non-consuming lobby shortcut may retry. Never carry a retry through
    // another submitted action, or reuse frames from before the navigation settled.
    private Step entry;
    private long entryTime;
    void entryDelivered(Step s,long now) {
        if (s.type==HOME && s.value==0 && (routes & 1<<s.job)!=0) {
            entry=s;
            entryTime=now;
        }
    }
    boolean retryReady(int job,long now) {
        return entry!=null && entry.job==job && now-entryTime>=3000 && now-entryTime<=10000;
    }
    private int homeJob=-1;
    int awaitingHome() {return homeJob;}
    boolean canReturn(int job) {
        return homeJob<0 && DailyNavigation.routable(job) && (routes & 1<<job)==0 && attempted==0 &&
                !choosingItem && !legendEntered && legendCourse.isEmpty() && !arena.inProgress();
    }
    private String chosen="";
    boolean eligible(Step s, DailyChecklist d, int rewardMask) {
        if (s==null || !d.pending(s.job)) return false;
        if (homeJob>=0 && (s.type!=HOME || s.job!=homeJob)) return false;
        if (s.type==RETURN_HOME) return canReturn(s.job) && DailyNavigation.valid(s);
        if (choosingItem) return s.type==SEND && s.job==CLUB && !chosen.isEmpty() && chosen.equals(s.key);
        if (s.type==SEND) return false;
        if (s.type==HOME) {
            if (!DailyNavigation.routable(s.job) || attempted!=0 || arena.inProgress() || legendEntered ||
                    !legendCourse.isEmpty()) return false;
            if (s.value==0) return (routes & 1<<s.job)==0;
            return s.value==1 && entry!=null && entry.job==s.job && entry.x==s.x && entry.y==s.y && entry.key.equals(s.key);
        }
        if (s.job==ARENA) return arena.accepts(s,d);
        if (s.type==LEGEND_OPEN) return s.job==LEGEND && !legendEntered && legendCourse.isEmpty() && !s.key.isEmpty();
        if (s.type==LEGEND_SAMPLE) return s.job==LEGEND && !legendEntered;
        if (s.type==LEGEND_ENTER) return s.job==LEGEND && !legendEntered && !legendCourse.isEmpty() && legendCourse.equals(s.key);
        if (s.type==LEGEND_VIEW) return s.job==LEGEND && legendEntered && !legendViewed;
        if (s.type==LEGEND_DONE) return s.job==LEGEND && legendEntered;
        if (s.type==PICK) return s.job==SHOP && s.value>0 && Integer.bitCount(s.value)==1 && (picked & s.value)==0;
        if (s.type==RECEIVED) return (rewardMask & ~emptyPages & s.value)!=0;
        if (s.type==CLAIM) return (rewardMask & ~claimed & s.value)!=0;
        if (s.type==SENT || s.type==RACED) return (attempted & (1<<s.job))!=0;
        return (attempted & (1<<s.job))==0;
    }

    boolean pair(Step s,DailyChecklist d,int mask,long captured,long now) {
        if (!eligible(s,d,mask) || now<captured || now-captured>1800 ||
                s.type==HOME && s.value==1 && (!retryReady(s.job,captured) || !retryReady(s.job,now))) {prior=null;return false;}
        if (!s.same(prior) || captured<=when || now-when>5200) {prior=s;when=captured;return false;}
        prior=null;
        return true;
    }

    void interrupted() {
        prior=null;
    }

    void submitted(Step s) {
        entry=null;
        if (s.type==RETURN_HOME) {homeJob=s.job;return;}
        if (s.type==HOME) {homeJob=-1;routes|=1<<s.job;return;}
        if (s.job==ARENA) {arena.submit(s);return;}
        if (s.type==LEGEND_OPEN) {legendCourse=s.key;return;}
        if (s.type==LEGEND_ENTER) {legendEntered=true;attempted|=1<<LEGEND;return;}
        if (s.type==LEGEND_VIEW) {legendViewed=true;return;}
        if (s.type==PICK) {picked|=s.value;return;}
        if (s.type==ITEM) {choosingItem=true;chosen=s.key;return;}
        if (s.type==SEND) {choosingItem=false;chosen="";}
        if (s.type==CLAIM) claimed|=s.value;
        else attempted|=1<<s.job;
    }

    static int tickets(int desired,int held) {
        return desired<0 || desired>999 || held<1 || held>999 ? 0 : desired==0 ? held : Math.min(desired,held);
    }

    static String normalize(String s) {
        return Normalizer.normalize(s,Normalizer.Form.NFKC).replaceAll("[\\s　]","")
                .replace('竞','競').replace('赛','賽').replace('赏','賞').replace('杯','盃')
                .replace('数','數').replace('领','領').replace('礼','禮').replace('奖','獎')
                .replace('励','勵').replace('务','務').replace('过','過').replace('张','張');
    }
    static int ticketBatch(List<String> rows,boolean support,int desired) {
        String race=support ? "木星盃" : "月光賞";
        boolean matched=false;
        int owned=-1,cost=-1;
        for (String row:rows) {
            String v=normalize(row);
            if (v.matches(".*(寶石|宝石|購買|购买|追加|補充|補足|回復|恢復|兌換|轉移|付費|充值|儲值).*")) return -1;
            if (v.contains("月光") || v.contains("木星")) {
                if (!v.matches(race+"(?:EASY|NORMAL|HARD|VERYHARD|EXTREME)?")) return -1;
                matched=true;
            }
            Matcher m=Pattern.compile("(?:每日競賽券持有數|持有每日競賽券)[:×x]?([0-9]{1,3})張?").matcher(v);
            if (m.matches()) {
                int n=Integer.parseInt(m.group(1));
                if (owned>=0 && owned!=n) return -1;
                owned=n;
            }
            m=Pattern.compile("(?:消耗|使用)每日競賽券[:×x]?([1-9][0-9]{0,2})張?").matcher(v);
            if (m.matches()) {
                int n=Integer.parseInt(m.group(1));
                if (cost>=0 && cost!=n) return -1;
                cost=n;
            }
        }
        if (!matched || owned<0) return -1;
        if (owned==0 && cost<0) return 0;
        return cost>0 && tickets(desired,owned)==cost ? cost : -1;
    }

    static int fragments(String target,List<String> rows) {
        String label=normalize(target);
        int cut=label.indexOf('[');
        if (cut<=0 || cut>=label.length()-2 || !label.endsWith("]")) return -1;
        String reverse=label.substring(cut)+label.substring(0,cut);
        boolean exact=false;
        for (String raw:rows) {
            String v=normalize(raw);
            if (!v.endsWith("碎片")) continue;
            String name=v.substring(0,v.length()-2).replaceFirst("的$","");
            if (name.equals(label) || name.equals(reverse)) exact=true;
            else if (!label.endsWith(name) && !reverse.endsWith(name)) return -1;
        }
        if (!exact) return -1;
        int result=-1;
        for (String raw:rows) {
            String v=normalize(raw);
            if (v.contains("主要報酬") || v.contains("首次第1") || v.contains("報酬一覽")) return -1;
            if (!v.matches("(?:持有數量?|所持數|持有量).*")) continue;
            String amount=DailyText.find(java.util.Collections.singletonList(v),false,false);
            if (!amount.startsWith("\n")) return -1;
            int n=Integer.parseInt(amount.substring(1));
            if (result!=-1 && n!=result) return -1;
            result=n;
        }
        return result;
    }
}
