package io.github.umafarm.local;

/** Skip only an explicit completion or a matched game receipt. */
final class DailyChecklist {
    static final int CLUB=0, LEGEND=1, ARENA=2, SHOP=3, EVENT=4, TOUR=5, REWARD=6, RACE=7;
    static final int[] ORDER = {EVENT, ARENA, CLUB, RACE, LEGEND, TOUR, SHOP, REWARD};
    static final String[] NAMES = {"社团道具请求","每日传奇","竞技场","限时特卖","活动任务","全国巡演","任务与邮箱","每日竞赛"};
    final int mask, goal, done, rounds, refills, budget;
    final boolean limited, empty;
    final long day;

    DailyChecklist(int selected, int goal, int done, int rounds, long recorded, long now) {
        this(selected,goal,done,rounds,recorded,now,true,false,0,0);
    }

    DailyChecklist(int selected,int goal,int done,int rounds,long recorded,long now,
                   boolean limited,boolean empty,int refills,int budget) {
        mask = selected & 255;
        this.goal = goal >= 1 && goal <= 999 ? goal : 1;
        day = day(now);
        boolean today = recorded == day;
        this.done = today ? done & 251 : 0;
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

    int automatic(int blocked) {
        int bits=0;
        for(int job:ORDER) if(job!=TOUR && pending(job)) bits|=1<<job;
        return bits & ~blocked;
    }
    static int first(int bits) {
        for(int job:ORDER) if((bits & (1<<job))!=0) return job;
        return -1;
    }
    static int job(String mode) {
        if (DailyFrames.only(mode)>=0) return DailyFrames.only(mode);
        if ("stadium".equals(mode)) return ARENA;
        if ("race_daily".equals(mode)) return RACE;
        if ("club_send".equals(mode)) return CLUB;
        if ("mission_stream".equals(mode) || "mission_pages".equals(mode)) return EVENT;
        if ("stock_stream".equals(mode) || "club".equals(mode) || "club_stream".equals(mode)) return CLUB;
        if ("shard_stream".equals(mode) || "legend".equals(mode) || "legend_bind".equals(mode)) return LEGEND;
        if ("shop".equals(mode) || "shop_preview".equals(mode) || "shop_stream".equals(mode)) return SHOP;
        if (mode != null && mode.startsWith("claim_")) return REWARD;
        return -1;
    }

    boolean permits(String mode) {
        if ("daily_flow".equals(mode)) return next()>=0;
        int i = job(mode);
        return i<0 || pending(i) && (i!=ARENA || !empty);
    }

    int next() {
        for (int i : ORDER) if (pending(i)) return i;
        return -1;
    }

    String arenaStatus() {
        return arenaStatus(budget>0,false,false);
    }
    String arenaStatus(boolean useSmall,boolean automatic,boolean reserved) {
        String progress=limited ? "活动 · "+rounds+" / "+goal+" 轮" : "现有队伍 · 自然 RP";
        if (reserved) return progress+" · 补给待核对";
        if (capped()) return progress+" · 已达上限";
        if (empty) return progress+" · 等待恢复";
        if (!limited) return progress;
        if (!useSmall || budget==0) return progress+" · 不补 RP";
        if (refills>=budget) return progress+" · 补给已达上限";
        return progress+(automatic?" · 小果冻 "+refills+" / "+budget:" · 手动补给");
    }

    static String sequence(int bits,int first,boolean pt,String separator) {
        java.util.ArrayList<String> names=new java.util.ArrayList<>();
        String[] shortName={"社团","传奇","竞技场","特卖","活动","巡演","领奖",pt?"支援 Pt":"金币赛"};
        for(int i:ORDER) if (i!=first && (bits & 1<<i)!=0) names.add(shortName[i]);
        return String.join(separator,names);
    }

    // Per-run status is separate from the user's persistent selection and today's ledger.
    static String runReport(int scope,int checked,int started,int review,int skipped,boolean pt) {
        String[] labels={"已核对","已跳过","待核对","未完成","未开始"};
        int[] groups={checked & ~(review|skipped),skipped & ~review,review,started,scope};
        java.util.ArrayList<String> lines=new java.util.ArrayList<>();
        for(int i=0;i<groups.length;i++) {
            int jobs=groups[i] & scope;
            if (jobs!=0) lines.add(labels[i]+" · "+sequence(jobs,-1,pt,"、"));
            scope&=~jobs;
        }
        return String.join("\n",lines);
    }

    String summary() {
        return "已开启 "+Integer.bitCount(mask)+" 项";
    }

    String greeting() {
        if (mask==0) return "今天想做什么？";
        int next=next();
        if (next<0) return selected(ARENA) && empty && !capped() ? "等竞技场 RP 恢复" : "今天的安排已完成";
        String[] verbs={"发社团请求","打每日传奇","打竞技场","检查限时特卖","看活动任务","安排全国巡演","领任务和邮箱奖励","打每日竞赛"};
        return "今天先"+(next==ARENA && canRefill() ? "核对竞技场 RP" : verbs[next]);
    }

    String following() {
        java.util.List<String> rest=new java.util.ArrayList<>();
        int first=next();
        String[] brief={"社团请求","传奇","竞技场","特卖","活动","巡演","领奖","每日竞赛"};
        for (int i : ORDER) if (i!=first && pending(i)) rest.add(brief[i]);
        if (!rest.isEmpty()) return "接着做　"+String.join("、",rest);
        if (mask==0) return "勾选想做的项目，以后每天自动沿用。";
        if (first<0) return selected(ARENA) && empty && !capped() ? "RP 恢复后可以重新启动日常。" :
                "明天会保留目标，从头记录进度。";
        return "按下面的设置执行，完成的项目会跳过。";
    }
}
