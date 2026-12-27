package io.github.umafarm.local;

final class UraRecapTest {
    public static void main(String[] args) {
        String completed="01-01 08:10　培育完成 · 评分 14900 · 11战10胜 · 因子 蓝持久力3★、白前列直線2★";
        UraRecap finish=new UraRecap(completed+"\n用时 · 全程 31分11秒（含暂停）\n练法 · 自动");
        if(!finish.receipt().contains("08:10 已完成") || !finish.receipt().contains("11战10胜")
                || !finish.receipt().contains("耐力 3 星") || !finish.receipt().contains("命中目标白")
                || !finish.timing.contains("31分11秒")) throw new AssertionError(finish.receipt());
        if(!new UraRecap(completed).timing.isEmpty() || !new UraRecap(completed.replace("培育完成","已暂停")).receipt().isEmpty()
                || !new UraRecap("").receipt().isEmpty()
                || !new UraRecap(completed+"（部分待核对）").receipt().contains("因子待核对"))
            throw new AssertionError("receipt status");
        String anchor="04:01:02  确认参赛 · 目标赛 資深級4月後半 京都草地3200m\n";
        String reward="04:02:03  比赛奖励 · 继续\n";
        String choice="04:03:01  训练 智 55%\n04:03:02  二选 第1项\n04:04:05  休息 33%\n";
        if (!UraRecap.resumeDate(anchor).isEmpty() || !UraRecap.resumeDate(choice).isEmpty() ||
                !UraRecap.resumeDate(anchor+reward+choice+choice+choice+choice).equals("資深級9月前半") ||
                !UraRecap.resumeDate(anchor+reward+"04:04:04  报名 · 待确认\n").isEmpty() ||
                !UraRecap.resumeDate(anchor+reward+reward).isEmpty() ||
                !UraRecap.resumeDate(anchor.replace("4月","12月")+reward).isEmpty() ||
                !UraRecap.resumeDate(anchor.replace("資深級4","經典級12")+reward).equals("資深級1月前半"))
            throw new AssertionError("resume calendar");
        UraRecap r=new UraRecap("01-01 12:00　培育完成 · 评分 14900 · 速耐力毅智 1100/900/800/600/800 · 11战10胜 · 因子 蓝持久力3★、白彎道回復1★、白前列直線2★\n"+
            "练法 · 自己设置 · 均衡\n12:12:00  已确认习得 · 前列直線、直線靈巧、貪吃鬼\n"+
            "12:12:30  训练 智 50% [1100, 900, 800, 600, 800]\n12:13:00  休息 29% [1100, 900, 800, 600, 810]\n");
        if(!r.title.equals("11战10胜  ·  14900 分 S") || !r.blue.equals("持久力 3 星") ||
            !r.learned.contains("直線靈巧") || r.learned.contains("貪吃鬼") || r.targets.contains("直線靈巧")
            || !r.targets.contains("前列直線") || !r.choices.contains("智力 1 次，休息 1 次")
            || !r.strategy.startsWith("自己设置")) throw new AssertionError(r.title+" "+r.strategy);
        UraRecap missing=new UraRecap("评分 ? · 因子 蓝速度1★、白)文字2★ · 清理候选");
        if(!missing.partial || !missing.targets.contains("待核对")) throw new AssertionError();
        if(!new UraRecap("").blue.contains("待核对")) throw new AssertionError();
        String stack="评分 12345 · 因子 蓝智力1★、白直線回復2★、白補充營養1★、白滑流2★、白探求心3★、白下坡靈巧2★、白東京賽場1★ · 清理候选";
        UraRecap group=new UraRecap(stack+"\n终局回查 · 未核实，未勾选 伏兵 · 余 68 Pt",UraProfile.SPECIAL);
        if(group.goalWhite || !group.other.contains("探求心3★") || !group.other.contains("技能备用")
                || group.other.contains("東京賽場") || !group.scans.contains("未勾选 伏兵"))
            throw new AssertionError(group.other+" "+group.scans);
        if(!new UraRecap(stack,null).other.isEmpty() ||
                !new UraRecap(stack+" · 部分待核对",UraProfile.SPECIAL).other.isEmpty())
            throw new AssertionError("unverified extras");
        UraRecap both=new UraRecap(stack.replace("白東京賽場","白前列直線"),UraProfile.SPECIAL);
        if(!both.goalWhite || both.other.contains("前列直線") || !both.targets.contains("前列直線"))
            throw new AssertionError("overlapping groups");
        String header="练法 · 自己设置 · 稍偏耐力\n目标 · 1150/950/900/400/1100 · 前期多练\n";
        String trace=header+"12:00:02  训练 速 71% [600, 600, 400, 200, 400] 进度50% 阶段目标[620, 460, 484, 199, 420]\n"
                +"12:00:03  预览 耐\n12:00:04  查看 73% [700, 600, 400, 220, 400]\n"
                +"12:00:05  休息 31% [650, 600, 430, 230, 420]\n12:00:06  确认合宿休息和外出\n";
        if(UraRecap.decisions(trace)!=2 || UraRecap.decisions("")!=0 ||
                !UraRecap.isDecision("训练 耐 52% [700, 600, 400, 220, 400]") ||
                !UraRecap.isDecision("休息 39% [700, 600, 400, 220, 400]") ||
                UraRecap.isDecision("确认合宿休息和外出") || UraRecap.isDecision("查看 80%") ||
                UraRecap.isDecision("预览 智") || UraRecap.isDecision("训练 智 未确认")) throw new AssertionError("count");
        UraRecap score=new UraRecap("评分 14900 · 战绩待核对 · 因子 蓝智力2★、白前列直線1★\n"+trace);
        if(!score.title.equals("战绩待核对  ·  14900 分 S") || score.partial || !score.targets.contains("前列直線")
                || !score.strategy.equals("自己设置 · 稍偏耐力\n目标 · 1150/950/900/400/1100 · 前期多练"))
            throw new AssertionError(score.title+" "+score.strategy);
        UraRecap races=new UraRecap("评分 ? · 12战11胜 · 因子 蓝智力2★、白前列直線1★\n"+header+
                "早期记录已精简\n12:00:10  休息 35% [700, 600, 400, 220, 400]\n");
        if(!races.title.equals("12战11胜  ·  评分待核对") || races.partial ||
                !races.choices.contains("剩余记录") || !races.choices.contains("休息 1 次")) throw new AssertionError(races.title);
        if(!new UraRecap("评分 14900 · 11战10胜").partial) throw new AssertionError("no factors");
        UraRecap lineup=new UraRecap("评分 14900\n最后确认 · URA\n已核对双亲 · 相性◎\n卡名 6/6\n"+trace);
        if(!lineup.lineup.equals("已核对双亲 · 相性◎\n卡名 6/6") || !r.lineup.isEmpty())throw new AssertionError("lineup");
        if(!new UraRecap("评分 13000 · 因子 蓝意志力2★、白豎起尾巴1★").confirmed)throw new AssertionError("TW guts");
        UraRecap only=new UraRecap("评分 13000 · 因子 蓝耐力3★、白中山賽場1★\n已确认习得 · 前列直線");
        UraRecap other=new UraRecap("评分 14000 · 因子 蓝力量3★、白豎起尾巴3★");
        UraRecap duplicate=new UraRecap("评分 13000 · 因子 蓝速度3★、蓝持久力3★、白前列直線2★");
        UraRecap bad=new UraRecap("评分 13000 · 因子 蓝持久力3★、白前列直線1★、白?3★");
        UraRecap suffix=new UraRecap("评分 13000 · 因子 蓝速度3★ · 计划 白前列直線1★");
        if(!r.staminaThree || !r.goalWhite || !only.staminaThree || only.goalWhite || other.staminaThree ||
                !other.goalWhite || duplicate.confirmed || bad.confirmed || suffix.goalWhite)throw new AssertionError("target attribution");
        String stats=UraRecap.goals(java.util.Arrays.asList(r,only,other,duplicate,missing));
        UraRecap paired=new UraRecap("评分 14500 · 因子 蓝速度2★\n目标 · 中段兼顾耐力和力量\n"+
                "10:10:01  训练 力 80% 力量兼补耐力\n10:11:02  训练 耐 90% 耐力收益偏低，补看力量\n"+
                "10:12:03  训练 力 70% 耐力收益偏低，补看力量 力量兼补耐力\n10:13:04  预览 力\n");
        if(!paired.choices.contains("多看力量 2 次，其中改练力量 1 次") ||
                !paired.choices.contains("另有 1 次") || r.choices.contains("多看力量"))
            throw new AssertionError(paired.choices);
        if(!stats.contains("同时命中 1/3") || !stats.contains("耐力三星 2/3") ||
                !stats.contains("目标白 2/3") || !stats.contains("2 局待核对"))throw new AssertionError(stats);
        System.out.println("URA history, separate receipts, goals and progress OK");
    }
}
