package io.github.umafarm.local;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** One manual career ledger. No Android dependencies, purchases or retry actions. */
public final class ClockPolicy {
    public enum Race { DEBUT, G1, G2, G3, OP, CLIMAX, UNKNOWN }

    /** The same race keeps its instance ID across retries. Each actual retry has its own receipt. */
    public static final class Input {
        public final String raceId;
        public final Race race;
        public final boolean lost, retryVisible, free, gemsOrPurchase;
        public final int inventory;

        /** Pass -1 for unknown stock. Treat any uncertain payment method as gemsOrPurchase. */
        public Input(String raceId, Race race, boolean lost, boolean retryVisible,
                     boolean free, int inventory, boolean gemsOrPurchase) {
            this.raceId = key(raceId);
            this.race = race;
            this.lost = lost;
            this.retryVisible = retryVisible;
            this.free = free;
            this.inventory = inventory;
            this.gemsOrPurchase = gemsOrPurchase;
        }
    }

    public static final class Decision {
        public final boolean allowed, free;
        public final String reason;

        private Decision(boolean allowed, boolean free, String reason) {
            this.allowed = allowed;
            this.free = free;
            this.reason = reason;
        }
    }

    private boolean enabled, oncePerRace;
    private int limit = 1, used;
    private EnumSet<Race> allowed = EnumSet.of(Race.DEBUT);
    private final Map<String, Race> types = new HashMap<>();
    private final Map<String, Integer> clocks = new HashMap<>();
    private final Set<String> freeRaces = new HashSet<>(), receipts = new HashSet<>();

    private static String key(String raw) {
        if (raw == null) return "";
        String id = Normalizer.normalize(raw, Normalizer.Form.NFKC).trim();
        return id.matches("(?s).*[\\p{C}?].*") ? "" : id;
    }

    /** Replace only the settings. Lowering the cap never refunds a recorded clock. */
    public synchronized boolean configure(boolean enabled, boolean oncePerRace, int limit, Set<Race> allowed) {
        if (allowed == null || limit < 0 || limit > 99) return false;
        EnumSet<Race> selection = EnumSet.noneOf(Race.class);
        for (Race race : allowed) {
            if (race == null || race == Race.UNKNOWN) return false;
            selection.add(race);
        }
        this.enabled = enabled;
        this.oncePerRace = oncePerRace;
        this.limit = limit;
        this.allowed = selection;
        return true;
    }

    public synchronized boolean enabled() { return enabled; }
    public synchronized boolean oncePerRace() { return oncePerRace; }
    public synchronized int limit() { return limit; }
    public synchronized EnumSet<Race> allowed() { return allowed.clone(); }
    public synchronized int used() { return used; }
    public synchronized int used(String raceId) { return clocks.getOrDefault(key(raceId), 0); }
    public synchronized int freeUsed() { return freeRaces.size(); }

    // Serialize settings alone. Never copy receipts, race IDs or usage into a new career.
    public synchronized String rules() {
        StringBuilder value = new StringBuilder((enabled ? "1" : "0") + "," + (oncePerRace ? "1" : "0") + "," + limit);
        for (Race race : allowed) value.append(",").append(race.name());
        return value.toString();
    }

    static ClockPolicy restore(String settings) {
        ClockPolicy policy = new ClockPolicy();
        if (settings == null || !settings.matches("[01],[01],[0-9]{1,2}(,[A-Z0-9]+)*")) return policy;
        String[] parts = settings.split(",");
        EnumSet<Race> races = EnumSet.noneOf(Race.class);
        try {
            for (int i=3; i<parts.length; i++) races.add(Race.valueOf(parts[i]));
            if (races.isEmpty() && "1".equals(parts[0])) return policy;
            policy.configure("1".equals(parts[0]),"1".equals(parts[1]),Integer.parseInt(parts[2]),races);
        } catch (IllegalArgumentException invalid) { return new ClockPolicy(); }
        return policy;
    }

    static String warning(int stock, int threshold) {
        return stock < 0 || stock > threshold ? "" : stock == 0 ? "库存已用完" : "库存仅剩 " + stock + " 个";
    }

    private static Decision hold(String reason) {
        return new Decision(false, false, reason);
    }

    /** Non-consuming preview. Missing information never implies a free retry. */
    public synchronized Decision review(Input in) {
        if (!enabled) return hold("闹钟开关已关闭");
        if (in == null || in.raceId.isEmpty()) return hold("请填写本场唯一编号");
        if (in.gemsOrPurchase) return hold("支付方式不明或涉及宝石、购买，不使用");
        if (in.race == null || in.race == Race.UNKNOWN) return hold("赛别未确认");
        if (!allowed.contains(in.race)) return hold("未选择该赛别");
        Race prior = types.get(in.raceId);
        if (prior != null && prior != in.race) return hold("本场编号与已有赛别冲突");
        if (!in.lost) return hold("未确认落败");
        if (!in.retryVisible) return hold("未确认可重赛按钮");
        if (in.inventory < 0) return hold("实际闹钟库存未确认");
        if (in.free) {
            if (freeRaces.contains(in.raceId)) return hold("本场免费机会已记录");
            return new Decision(true, true, "已确认免费机会，不消耗闹钟，请手动核对");
        }
        if (in.inventory == 0) return hold("闹钟不足，不购买");
        if (used >= limit) return hold("已到本局闹钟上限");
        if (oncePerRace && used(in.raceId) > 0) return hold("本场已使用一个闹钟");
        return new Decision(true, false, "符合使用一个库存闹钟的设置，请手动核对");
    }

    /** Call only after the user confirms that this retry actually happened. */
    public synchronized Decision confirm(Input in, String receiptId) {
        String id = key(receiptId);
        if (id.isEmpty()) return hold("请填写本次重赛回执编号");
        if (receipts.contains(id)) return hold("本局已记录此回执");
        Decision current = review(in);
        if (!current.allowed) return current;
        receipts.add(id);
        types.put(in.raceId, in.race);
        if (current.free) {
            freeRaces.add(in.raceId);
            return new Decision(true, true, "本场免费重赛已记录，闹钟用量不变");
        }
        int count = used(in.raceId) + 1;
        clocks.put(in.raceId, count);
        used++;
        return new Decision(true, false, "已记录一个闹钟，本场 " + count + " 个，本局 " + used + " 个");
    }
}
