package io.github.umafarm.local;

import java.util.regex.Pattern;
import java.util.regex.Matcher;

/** Keep the total distinct from the increase. Only a recognised debut can
 * request a pre-emptive junior race. The race list must confirm the total. */
final class UraFans {
    private static final String COUNT="([1-9][0-9]{0,2}(?:,?[0-9]{3})?)";
    private static final Pattern AFTER=Pattern.compile(COUNT+"\\(\\+"+COUNT+"\\)");
    private static final Pattern LIST=Pattern.compile(COUNT+"人");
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
    static boolean sameTotal(int expected,String label,String count) {
        if(expected<1000||expected>=1750 || !"粉絲數".equals(label))return false;
        Matcher m=LIST.matcher(count==null?"":count);
        return m.matches() && number(m.group(1))==expected;
    }
}
