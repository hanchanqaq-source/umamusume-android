package io.github.umafarm.local;

/** Text for a fixed 110 x 46 stop control. Waiting changes the label only.
 * Never use an OCR string, player details or a countdown to a gesture here. */
final class UraProgress {
    private static final String BUTTON="点此停止\n";
    private UraProgress() {}
    static String scope(UraProfile profile,UraScenario scenario,boolean opened,long sent) {
        if(profile==null || scenario==null || opened && sent<=0)return "";
        return scenario.id+"/"+profile.id+"/"+(opened?Long.toString(sent):"setup");
    }

    static String stopped(String reason,int steps) {
        if(reason==null || reason.trim().isEmpty())return "";
        String line=reason.split("[\\r\\n]",2)[0].trim();
        if(line.startsWith("本局暂停 · "))line=line.substring("本局暂停 · ".length());
        if(line.length()>118)line=line.substring(0,117)+"…";
        return "上次暂停  ·  已操作 "+Math.max(0,steps)+" 步\n"+line;
    }
    static String running(int actions) {
        return BUTTON+(actions<=0?"准备中":"第 "+actions+" 步");
    }
    static String skill(int actions,String action) {
        if(action==null)return running(actions);
        if(action.matches("扫描技能 · 已收录 [0-9]{1,3}"))
            return BUTTON+"候选 "+action.substring(action.lastIndexOf(' ')+1);
        if(action.matches("回查技能 · 尚余 [0-9]{1,3}"))
            return BUTTON+"待查 "+action.substring(action.lastIndexOf(' ')+1);
        if(action.startsWith("勾选 "))return BUTTON+"核对点数";
        return running(actions);
    }
    static String label(int actions,long waitingMillis,String reason,String last) {
        if(waitingMillis<5000 && ("等待技能列表稳定".equals(reason) || "等待技能滑动回执".equals(reason)
                || "等待技能滚动条".equals(reason)))return skill(actions,last);
        return label(actions,waitingMillis,reason);
    }
    static String label(int actions,long waitingMillis,String reason) {
        if(reason!=null && reason.contains("结尾"))return BUTTON+(reason.contains("演出")?"演出中":"等竖屏");
        if(reason!=null && reason.matches("资料下载 (?:[0-9]{1,2}[.][0-9]{2}|100[.]00)%"))
            return BUTTON+"下载 "+reason.substring(5,reason.indexOf('.'))+"%";
        if(reason!=null && reason.matches("游戏启动 (?:[0-9]{1,2}[.][0-9]|100[.]0)%"))
            return BUTTON+"启动 "+reason.substring(5,reason.indexOf('.'))+"%";
        boolean loading="游戏连接中".equals(reason) || "游戏加载中".equals(reason);
        if(waitingMillis<(loading?2000:5000))return running(actions);
        return BUTTON+phase(reason)+" "+Math.min(999,waitingMillis/1000)+"秒";
    }
    static String phase(String text) {
        String s=text==null?"":text;
        if(s.contains("双亲"))return "双亲";
        if(s.contains("资料下载"))return "下载";
        if(s.contains("日期变更"))return "换日";
        if(s.contains("资料更新") || s.contains("游戏启动") || s.contains("返回标题"))return "重登";
        if(s.contains("本局存档"))return "接续";
        if(s.contains("转场"))return "转场";
        if(s.contains("继承"))return "继承";
        if(s.contains("UGE") || s.contains("考核"))return "考核";
        if(s.contains("机械调整") || s.contains("晶片") || s.contains("机械 EN"))return "调校";
        if(s.contains("驱动加速"))return "加速";
        if(s.contains("目标清单"))return "目标";
        if(s.contains("目标日"))return "赛程";
        if(s.contains("训练") || s.contains("回合") || s.contains("五维"))return "训练";
        if(s.contains("事件"))return "事件";
        if(s.contains("游戏加载中"))return "加载";
        if(s.contains("连接中") || s.contains("网络"))return "联网";
        if(s.contains("登录"))return "登录";
        if(s.contains("等") && s.contains("回执"))return "回执";
        if(s.contains("奖励"))return "领奖";
        if(s.contains("赛果") || s.contains("已确认参赛"))return "赛果";
        if(s.contains("参赛") || s.contains("赛事"))return "赛程";
        if(s.contains("因子"))return "因子";
        if(s.contains("技能") || s.contains("习得"))return "技能";
        if(s.contains("支援") || s.contains("牌组"))return "卡组";
        if(s.contains("结算"))return "结算";
        if(s.contains("确认") || s.contains("复核") || s.contains("核对"))return "核对";
        return "识别";
    }

    // Describe the expected transition briefly. Never claim the next page was
    // recognized, extend the stall timeout, or use these hints to drive taps.
    static String transition(String action,long elapsed) {
        if(action==null || elapsed<0 || elapsed>24000)return "";
        if(action.equals("因子继承"))return "已点因子继承，等待下一页";
        if(action.startsWith("机械 · UGE 上场 "))return "UGE 已上场，等待考核成绩";
        if(action.startsWith("机械 · UGE 评价 "))return "已读 UGE 评价，等待考核日程";
        if(action.startsWith("机械 · 确认驱动加速 "))return "已确认驱动加速，等待效果";
        return "";
    }

    static String timeout(String latest,long waited,String last,boolean paid) {
        return pause("已等待 "+Math.max(0,waited/1000)+" 秒，"+latest,last,paid);
    }

    static String pause(String latest,String last,boolean paid) {
        String reason=latest==null||latest.isEmpty()?"未认出当前页面":latest;
        String action=(last==null || last.isEmpty())?"":"，上一步为"+last;
        return "本局暂停 · "+reason+action+"。"+(paid?"保留本局进度，请从「继续本局」接续。":"还未提交开局。");
    }

    static String brief(String text) {
        if(text==null)return "";
        if(text.contains(" · 使用 ") && text.contains(" TP"))return "提交开局";
        if(text.startsWith("查看 ") && text.contains("阶段目标"))return "查看训练";
        int cut=text.indexOf('%');
        if(cut>0 && text.contains("阶段目标"))return text.substring(0,cut).replaceAll(" *[0-9]+$","");
        return text.length()>23?text.substring(0,22)+"…":text;
    }
}
