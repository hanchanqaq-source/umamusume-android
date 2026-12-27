package io.github.umafarm.local;

final class UraProgressTest {
    static void check(boolean ok) {if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(UraProgress.running(0).equals("点此停止\n准备中"));
        check(UraProgress.running(1500).equals("点此停止\n第 1500 步"));
        String key=UraProgress.scope(UraProfile.SPECIAL,UraScenario.NORMAL,true,23L);
        check(!key.isEmpty() && !key.equals(UraProgress.scope(UraProfile.SPECIAL,UraScenario.NORMAL,true,24L)));
        check(!key.equals(UraProgress.scope(UraProfile.SPECIAL,UraScenario.MECHA,true,23L)));
        check(!key.equals(UraProgress.scope(UraProfile.OGURI,UraScenario.NORMAL,true,23L)));
        check(!key.equals(UraProgress.scope(UraProfile.SPECIAL,UraScenario.NORMAL,false,23L)));
        check(UraProgress.scope(UraProfile.SPECIAL,UraScenario.NORMAL,true,0L).isEmpty());
        check(UraProgress.scope(null,UraScenario.NORMAL,false,0L).isEmpty());
        check(UraProgress.stopped("本局暂停 · 核对赛程\n临时记录",13).equals("上次暂停  ·  已操作 13 步\n核对赛程"));
        check(UraProgress.stopped(null,1).isEmpty());
        check(UraProgress.label(128,5200,UraProgress.transition("因子继承",5200)).equals("点此停止\n继承 5秒"));
        check(UraProgress.phase("因子继承演出 · 灵感等级提升").equals("继承"));
        String scanning="扫描技能 · 已收录 12",looking="回查技能 · 尚余 3";
        check(UraProgress.skill(243,scanning).equals("点此停止\n候选 12"));
        check(UraProgress.skill(251,looking).equals("点此停止\n待查 3"));
        check(UraProgress.skill(252,"勾选 个人内容 · 141 Pt").equals("点此停止\n核对点数"));
        check(UraProgress.label(251,400,"等待技能列表稳定",looking).equals("点此停止\n待查 3"));
        check(UraProgress.label(251,6400,"等待技能列表稳定",looking).equals("点此停止\n技能 6秒"));
        check(UraProgress.label(256,1050,"游戏连接中",scanning).equals("点此停止\n第 256 步"));
        for(String text:new String[]{"扫描技能 · 已收录 4 名字","回查技能 · 尚余 -1",
                "回查技能 · 尚余 1234","扫描技能 · 已收录 2\n其他","勾选已核对 · 余 81 Pt","",null})
            check(UraProgress.skill(11,text).equals("点此停止\n第 11 步"));
        check(UraProgress.phase("等待机械调整").equals("调校"));
        check(UraProgress.phase("双亲 · 核对本体蓝因子和目标白因子").equals("双亲"));
        check(UraProgress.label(2,1200,"游戏启动 33.3%").equals("点此停止\n启动 33%"));
        check(UraProgress.label(2,6100,"游戏启动 100.0%").equals("点此停止\n启动 100%"));
        check(!UraProgress.label(2,6100,"游戏启动 101.0%").contains("101"));
        check(UraProgress.phase("复核日期变更提示和唯一按钮").equals("换日"));
        check(UraProgress.phase("资料更新 · 返回标题").equals("重登"));
        check(UraProgress.phase("核对本局存档").equals("接续"));
        check(UraProgress.phase(UraProgress.transition("机械 · UGE 上场 確切的成果",8500)).equals("考核"));
        check(UraProgress.phase("已确认驱动加速，等待效果").equals("加速"));
        check(UraProgress.transition("因子继承",25000).isEmpty());
        check(UraProgress.transition("因子继承",-1).isEmpty());
        check(UraProgress.transition("未知",7300).isEmpty());
        check(UraProgress.label(97,6300,"目标清单等待核对 NEXT 和高亮行").equals("点此停止\n目标 6秒"));
        for(int n:new int[]{0,1,99,1499,1500}) {
            check(UraProgress.label(n,4999,"识别本局画面").equals(n==0?"点此停止\n准备中":"点此停止\n第 "+n+" 步"));
            for(String p:new String[]{null,"","游戏连接中","等待回执 · 隐私","已确认参赛，等待比赛画面",
                    "核对事件选项","登录","技能","因子","牌组","双亲","奖励","结算","识别本局画面"})
                for(int ms:new int[]{5000,9000,33000,999999}) {
                    String[] lines=UraProgress.label(n,ms,p).split("\n");
                    check(lines.length==2 && lines[0].equals("点此停止"));
                    check(!lines[1].contains("隐私") && lines[1].matches(".. [0-9]{1,3}秒"));
                }
        }
        check(UraProgress.label(78,9100,"游戏连接中").equals("点此停止\n联网 9秒"));
        check(UraProgress.label(78,2000,"游戏连接中").equals("点此停止\n联网 2秒"));
        check(UraProgress.label(78,1200,"游戏加载中").equals("点此停止\n第 78 步"));
        check(UraProgress.label(78,3400,"游戏加载中").equals("点此停止\n加载 3秒"));
        check(UraProgress.label(78,110000,"游戏连接中").equals("点此停止\n联网 110秒"));
        check(UraProgress.timeout("游戏连接中",112500,"休息",true).contains("等待 112 秒"));
        check(UraProgress.timeout("游戏加载中",66000,"提交开局",true).contains("继续本局"));
        check(UraProgress.timeout("双亲页信息不完整",52660,"选择",false).contains("还未提交开局"));
        check(UraProgress.label(78,52000,"等待回执").equals("点此停止\n回执 52秒"));
        check(UraProgress.label(20,8300,"资料下载 1.20%").equals("点此停止\n下载 1%"));
        check(UraProgress.label(20,1000,"资料下载 100.00%").equals("点此停止\n下载 100%"));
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
