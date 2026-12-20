package io.github.umafarm.local;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Suggestions only. A partial count, two different totals or a capped number are ambiguous. */
final class DailyText {
    private static final Pattern AMOUNT=Pattern.compile("(?:持有數(?:量)?|持有量|擁有數(?:量)?|所持數|持有|持有数量|持有数|持有個數)[：:×x]?(0|[1-9][0-9]{0,5}|[1-9][0-9]{0,2}(?:,[0-9]{3}){1,2})");
    static boolean sensitive(String line) {
        return line.matches(".*(轉移|转移|移籍|轉讓|轉出|转让|解鎖|解锁|刪除|删除|購買|购买|消耗|寶石|宝石|花費|付費).*");
    }
    static String find(List<String> lines,boolean tasks,boolean special) {
        List<String> matches=new ArrayList<>();
        String name="",number="";
        for (String raw : lines) {
            String line=raw.replaceAll("[\\s　]+","").trim();
            if (line.isEmpty() || line.contains("?") || line.contains("？")) continue;
            if (tasks) {
                boolean sensitive=sensitive(line);
                if (line.length()>=5 && line.length()<=100 && (sensitive ? special :
                        line.matches(".*(培育|競賽|比賽|賽事|競技場|全國巡演|登入|活動點數|育成|贏得|獲勝).*"))) {
                    if (!matches.contains(line) && matches.size()<8) matches.add(line);
                }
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
