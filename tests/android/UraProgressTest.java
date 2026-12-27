package io.github.umafarm.local;

final class UraProgressTest {
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int n:new int[]{0,1,99,1499,1500}) {
            check(UraProgress.label(n,4999,"识别本局画面").equals("停止 "+n));
            for(String p:new String[]{null,"","游戏连接中","等待回执 · 隐私","已确认参赛，等待比赛画面",
                    "核对事件选项","登录","技能","因子","牌组","双亲","奖励","结算","识别本局画面"})
                for(int ms:new int[]{5000,9000,33000,999999}) {
                    String[] lines=UraProgress.label(n,ms,p).split("\n");
                    check(lines.length==2 && lines[0].equals("停止 "+n));
                    check(!lines[1].contains("隐私") && lines[1].matches(".. [0-9]{1,2}秒"));
                }
        }
        check(UraProgress.label(78,9100,"游戏连接中").equals("停止 78\n联网 9秒"));
        check(UraProgress.label(78,52000,"等待回执").equals("停止 78\n回执 52秒"));
        check(UraProgress.label(20,8300,"资料下载 1.20%").equals("停止 20\n下载 1%"));
        check(UraProgress.label(20,1000,"资料下载 100.00%").equals("停止 20\n下载 100%"));
        check(!UraProgress.label(20,6300,"资料下载 隐私").contains("隐私"));
        check(UraProgress.phase("复核训练收益").equals("训练"));
        check(UraProgress.phase("核对事件选项").equals("事件"));
        check(UraProgress.brief("训练 耐 39% [101,100] 进度45% 阶段目标[800]").equals("训练 耐"));
        check(UraProgress.brief("示例 · 机械 · 使用 15 TP").equals("提交开局"));
        check(UraProgress.pause("核对牌组","",false).contains("未提交开局"));
        check(UraProgress.pause("识别本局","排名表 · 继续",true).contains("继续本局"));
        System.out.println("Short visible wait phases and safe resume message checked");
    }
}
