package io.github.umafarm.local;

/** Only the user can attest to a completed game action. Never infer it from a click or a read. */
final class DailyChecklist {
    static final int CLUB=0, LEGEND=1, ARENA=2, SHOP=3, EVENT=4, TOUR=5, REWARD=6;
    static final int[] ORDER = {EVENT, ARENA, CLUB, LEGEND, TOUR, SHOP, REWARD};
    static final String[] NAMES = {"社团道具请求","每日传奇","竞技场","限时特卖","活动任务","全国巡演","任务与邮箱"};
    final int mask, goal, done, rounds, refills, budget;
    final boolean limited, empty;
    final long day;

    DailyChecklist(int selected, int goal, int done, int rounds, long recorded, long now) {
        this(selected,goal,done,rounds,recorded,now,true,false,0,0);
    }

    DailyChecklist(int selected,int goal,int done,int rounds,long recorded,long now,
                   boolean limited,boolean empty,int refills,int budget) {
        mask = selected & 127;
        this.goal = goal >= 1 && goal <= 999 ? goal : 1;
        day = day(now);
        boolean today = recorded == day;
        this.done = today ? done & 123 : 0;
        this.rounds = today ? Math.max(0,Math.min(999,rounds)) : 0;
        this.refills = today ? Math.max(0,Math.min(999,refills)) : 0;
        this.budget = budget>=0 && budget<=999 ? budget : 0;
        this.limited = limited;
        this.empty = today && empty;
    }

    static long day(long millis) {
        // Taipei 05:00 corresponds to the previous UTC day at 21:00.
        return Math.floorDiv(millis + 3 * 3600000L,86400000L);
    }

    boolean selected(int i) { return i>=0 && i<NAMES.length && (mask & (1<<i))!=0; }
    boolean capped() { return limited && rounds >= goal; }
    boolean complete(int i) {
        return i==ARENA ? capped() : i>=0 && i<NAMES.length && (done & (1<<i))!=0;
    }
    boolean canRefill() { return selected(ARENA) && limited && !capped() && empty && refills < budget; }
    boolean pending(int i) { return selected(i) && !complete(i) && (i!=ARENA || !empty || canRefill()); }

    static int job(String mode) {
        if ("stadium".equals(mode)) return ARENA;
        if ("mission_stream".equals(mode)) return EVENT;
        if ("stock_stream".equals(mode) || "club".equals(mode) || "club_stream".equals(mode)) return CLUB;
        if ("shard_stream".equals(mode) || "legend".equals(mode) || "legend_bind".equals(mode)) return LEGEND;
        if ("shop".equals(mode) || "shop_preview".equals(mode) || "shop_stream".equals(mode)) return SHOP;
        if (mode != null && mode.startsWith("claim_")) return REWARD;
        return -1;
    }

    boolean permits(String mode) {
        int i = job(mode);
        return i<0 || pending(i) && (i!=ARENA || !empty);
    }

    int next() {
        for (int i : ORDER) if (pending(i)) return i;
        return -1;
    }

    String arenaStatus() {
        String count = limited ? rounds + " / " + goal + " 轮" : "已打 " + rounds + " 轮";
        return count + (capped() ? " · 达到上限" : empty ? canRefill() ? " · 等你确认补充" : " · 等待恢复" :
                limited ? " · 已补 " + refills + "/" + budget + " 次" : " · 自然 RP 用完即停");
    }

    String summary() {
        return "已开启 "+Integer.bitCount(mask)+" 项";
    }

    String greeting() {
        if (mask==0) return "今天想做什么？";
        int next=next();
        if (next<0) return selected(ARENA) && empty && !capped() ? "等竞技场 RP 恢复" : "今天的安排已完成";
        String[] verbs={"发社团请求","打每日传奇","打竞技场","检查限时特卖","看活动任务","安排全国巡演","领任务和邮箱奖励"};
        return "今天先"+(next==ARENA && canRefill() ? "核对竞技场 RP" : verbs[next]);
    }

    String following() {
        java.util.List<String> rest=new java.util.ArrayList<>();
        int first=next();
        for (int i : ORDER) if (i!=first && pending(i)) rest.add(NAMES[i]);
        if (!rest.isEmpty()) return "接着做　"+String.join("、",rest);
        if (mask==0) return "勾选想做的项目，以后每天自动沿用。";
        if (first<0) return selected(ARENA) && empty && !capped() ? "恢复后到「次数与补充」取消暂停。" :
                "明天会保留目标，从头记录进度。";
        return "点下方卡片设置目标，完成后再登记。";
    }
}
