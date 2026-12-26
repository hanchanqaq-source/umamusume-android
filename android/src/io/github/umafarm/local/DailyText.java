package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Suggestions only. A partial count, two different totals or a capped number are ambiguous. */
final class DailyText {
    private static final Pattern AMOUNT=Pattern.compile("(?:持有數(?:量)?|持有量|擁有數(?:量)?|所持數|持有|持有数量|持有数|持有個數)[：:×x]?(0|[1-9][0-9]{0,5}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,2})");
    static boolean sensitive(String line) {
        if (line.matches(".*(转籍|轉讓|交換|交换|消費|消费|招攬|转蛋|轉蛋|抽獎|抽奖|解雇|解僱).*")) return true;
        return line.matches(".*(轉移|转移|移籍|轉會|转会|出售|賣出|卖出|轉籍|解約|解约|繼承轉讓|移除|贈送|赠送|转出|轉讓|轉出|转让|解鎖|解锁|刪除|删除|購買|购买|消耗|寶石|宝石|花費|花费|付費|付费|兌換|兑换|招募|抽卡).*");
    }
    static String find(List<String> lines,boolean tasks,boolean special) {
        List<String> matches=new ArrayList<>();
        java.util.Set<String> seen=new java.util.HashSet<>();
        String name="",number="";
        for (String raw : lines) {
            String line=raw.replaceAll("[\\s　]+","").trim();
            if (line.isEmpty() || line.contains("?") || line.contains("？")) continue;
            if (tasks) {
                if (line.length()<4 || line.length()>100 || sensitive(line) && !special) continue;
                String key=MissionBook.key(line);
                if (MissionBook.type(line)==9 && !key.matches(".*(活動任務|限定任務|紀念任務|纪念任務|PPC).*")) continue;
                boolean cropped=false;
                for (String other:lines) {
                    String full=MissionBook.key(other);
                    if (full.length()>key.length() && full.endsWith(key) &&
                            (sensitive(other) || MissionBook.type(other)==MissionBook.type(line))) {
                        cropped=true;break;
                    }
                }
                if (!cropped && seen.add(key) && matches.size()<12) matches.add(line);
                continue;
            }
            Matcher m=AMOUNT.matcher(line);
            if (line.matches(".*(?:持有數|持有数|持有量|擁有數|所持數).*[+＋].*")) return "";
            if (m.matches()) {
                String amount=m.group(1).replace(",","");
                if (amount.length()>6 || !number.isEmpty() && !number.equals(amount)) return "";
                number=amount;
            }
            if (line.matches("[A-Za-z0-9一-鿿（）·・]{1,28}(運動鞋|優勝錦旗|碎片)|鬧鐘|目覺鐘|鬧鐘道具")) {
                if (name.endsWith(line)) continue;
                if (!name.isEmpty() && !line.endsWith(name)) return "";
                name=line;
            }
        }
        if (tasks) return String.join("\n",matches);
        return number.isEmpty() ? "" : name+"\n"+number;
    }
}
