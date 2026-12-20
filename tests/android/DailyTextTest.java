package io.github.umafarm.local;

import java.util.Arrays;

public final class DailyTextTest {
    static void check(boolean b) { if (!b) throw new AssertionError("daily OCR parser"); }
    static String stock(String... rows) {return DailyText.find(Arrays.asList(rows),false,false);}
    public static void main(String[] args) {
        check(stock("短距離運動鞋","持有數 1,217").equals("短距離運動鞋\n1217"));
        check(stock("持有數量：0").equals("\n0"));
        check(stock("持有數量：123","持有數量：124").isEmpty());
        check(stock("持有數量：9,999+","持有數量：9,999").isEmpty());
        check(stock("持有數量：9,9","花費252").isEmpty());
        check(stock("沙地運動鞋","長距離運動鞋","持有數5").isEmpty());
        java.util.List<String> tasks=Arrays.asList("完成培育3次","完成培育3次","將培育賽馬娘轉移3次","消耗30個寶石");
        check(DailyText.find(tasks,true,false).equals("完成培育3次"));
        check(DailyText.find(tasks,true,true).split("\n").length==3);
        String merged=ClubRequest.merge("甲 15\n乙 30","甲 9\n丙 -");
        check(ClubRequest.parse(merged).get("乙")==30 && ClubRequest.parse(merged).get("甲")==9);
        check(ClubRequest.parse(merged).get("丙")==-1);
        DailyChecklist off=new DailyChecklist(0,1,0,0,0,0);
        for (String mode : new String[]{"stock_stream","mission_stream","shard_stream"}) check(!off.permits(mode));
        System.out.println("Daily readback OK");
    }
}
