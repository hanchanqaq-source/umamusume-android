package io.github.umafarm.local;

import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Keep the total distinct from the increase. Only a recognised debut can
 * request a pre-emptive junior race. The race list must confirm the total. */
final class UraFans {
    private static final String COUNT="([1-9][0-9]{0,2}(?:,?[0-9]{3})?)";
    private static final Pattern AFTER=Pattern.compile(COUNT+"\\(\\+"+COUNT+"\\)");
    private static final Pattern LIST=Pattern.compile(COUNT+"人");
    private static final Pattern REWARD=Pattern.compile("\\+"+COUNT+"人");
    private UraFans() {}
    private static int number(String s){return Integer.parseInt(s.replace(",",""));}
    static int debut(String total) {
        Matcher m=AFTER.matcher(total==null?"":total);
        if(!m.matches())return -1;
        int value=number(m.group(1));
        return value==number(m.group(2))+1?value:-1;
    }
    static boolean beforeTulip(UraProfile profile,String date,String goal,int fans) {
        if(profile!=UraProfile.SCARLET || !"新手級12月前半".equals(date)
                || goal==null || fans<1000 || fans>=1750)return false;
        return goal.replace('郁','鬱').replace('赏','賞').contains("鬱金香賞");
    }
    // McQueen shares Oguri's fan target, but not her mile aptitude.
    // Confirm the remaining count with a separate crop and the list total.
    static String juniorTrack(UraProfile p,String day) {
        if(p!=UraProfile.MCQUEEN)return "";
        if("新手級11月後半".equals(day))return "京都草地2000m";
        if("新手級12月後半".equals(day))return "中山草地2000m";
        return "";
    }
    static int juniorGap(String goal,String condition,String count) {
        String prefix="達成條件還剩";
        if(!"累積3000名粉絲".equals(goal) || condition==null || !condition.startsWith(prefix))return -1;
        Matcher a=LIST.matcher(condition.substring(prefix.length())), b=LIST.matcher(count==null?"":count);
        if(!a.matches() || !b.matches())return -1;
        int remaining=number(a.group(1));
        return remaining<3000 && remaining==number(b.group(1))?remaining:-1;
    }
    static boolean juniorTotal(int gap,String label,String count) {
        if(gap<=0 || gap>=3000 || !"粉絲數".equals(label))return false;
        Matcher m=LIST.matcher(count==null?"":count);
        return m.matches() && number(m.group(1))+gap==3000;
    }
    static boolean juniorRace(int gap,String day,String track,String reward) {
        String plan=juniorTrack(UraProfile.MCQUEEN,day);
        if(gap<=0 || plan.isEmpty() || !plan.equals(track))return false;
        Matcher prize=REWARD.matcher(reward==null?"":reward);
        if(!prize.matches())return false;
        boolean early="新手級11月後半".equals(day);
        return 3000-gap>=(early?350:1000) && number(prize.group(1))==(early?3300:7000);
    }

    // Special Week can clear the debut without winning. Before Kisaragi
    // both the maiden win and the fan deficit must be addressed.
    static int maidenTurns(String date) {
        if(date==null)return -1;
        if(date.equals("經典級1月前半"))return 2;
        if(date.equals("經典級1月後半"))return 1;
        if(!date.matches("新手級(?:9|1[0-2])月[前後]半"))return -1;
        int month=Integer.parseInt(date.substring(3,date.indexOf('月')));
        return (14-month)*2-(date.endsWith("後半")?1:0);
    }
    static int maidenGap(UraProfile profile,String day,int turns,String goal,String condition,
                         String remaining,String count) {
        if(profile!=UraProfile.SPECIAL || turns<=0 || turns!=maidenTurns(day) ||
                !"於如月賞跑入前5名以內".equals(goal) || !"參賽條件未獲勝戰第1名·".equals(condition) ||
                count==null || !count.matches("[1-9][0-9]{0,2}人") ||
                !("·還剩"+count).equals(remaining))return -1;
        return Integer.parseInt(count.substring(0,count.length()-1));
    }
    static boolean maidenTotal(int gap,String label,String count) {
        if (gap<1 || gap>999 || !"粉絲數".equals(label))return false;
        return ((1000-gap)+"人").equals(count);
    }
    static boolean maidenRace(String race,String tag,String course,String reward) {
        // Winning the maiden and reaching 1,000 fans are distinct goals.
        // Never assume a bonus from the displayed first-place reward.
        return "未獲勝戰".equals(race) && "未獲勝".equals(tag) &&
                course!=null && course.matches("(?:阪神|東京|中山|京都|中京|新潟|札幌|函館|小倉|福島)草地2[024]00m")
                && "+500人".equals(reward);
    }
    static int maidenReceipt(int start,String label,String result) {
        if(start<=0 || start>=1000 || !"粉絲數".equals(label))return -1;
        Matcher m=AFTER.matcher(result==null?"":result);
        if(!m.matches())return -1;
        int total=number(m.group(1));
        return start+number(m.group(2))==total?total:-1;
    }
    static boolean sameTotal(int expected,String label,String count) {
        if(expected<1000||expected>=1750 || !"粉絲數".equals(label))return false;
        Matcher m=LIST.matcher(count==null?"":count);
        return m.matches() && number(m.group(1))==expected;
    }

    // After a non-winning Kisaragi, reaching the placing goal need not
    // cover the Derby fan requirement. Never read the increment as the total.
    static int derbyShortage(UraProfile profile,String goal,String label,String count) {
        if(profile!=UraProfile.SPECIAL || goal==null || !goal.matches("於日本打比跑[入進]前5名以內")
                || !"參賽條件還剩".equals(label))return -1;
        Matcher m=LIST.matcher(count==null?"":count);
        if(!m.matches())return -1;
        int gap=number(m.group(1));
        return gap>=1 && gap<=4250?gap:-1;
    }
    static String qualifyingTrack(String day) {
        if("經典級4月後半".equals(day))return "東京草地2400m";
        if("經典級5月前半".equals(day))return "京都草地2200m";
        return "";
    }
    static boolean derbyTotal(int gap,String label,String fans) {
        if(gap<=0 || gap>4250 || !"粉絲數".equals(label))return false;
        Matcher m=LIST.matcher(fans==null?"":fans);
        return m.matches() && number(m.group(1))+gap==6000;
    }
    static boolean qualifyingRace(int gap,String date,String track,String firstPrize) {
        if(gap<=0 || gap>4250 || track==null || track.isEmpty() || !qualifyingTrack(date).equals(track))return false;
        Matcher m=REWARD.matcher(firstPrize==null?"":firstPrize);
        return m.matches() && number(m.group(1))>=Math.max(gap,4500);
    }
}
