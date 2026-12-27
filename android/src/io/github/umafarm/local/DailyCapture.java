package io.github.umafarm.local;

import android.content.SharedPreferences;
import java.util.function.LongSupplier;

/** Main-thread state for one shop transaction or one read-only club or legend pair. */
final class DailyCapture {
    final ShopPolicy shop;
    final boolean legend, bind, preview;
    final LiveRoster roster;
    final String claim;
    final int scan;
    final MissionBook.Pages pages;
    String firstText;
    final boolean batch,observe;
    int observations;
    final DailyWait transition=new DailyWait();
    final DailyFrames.StreamWatch watch=new DailyFrames.StreamWatch();
    int badFrames,lateFrames;
    long upgradeSeen=-1;

    boolean sale() {return preview || shop!=null;}

    String previewResult(ShopPolicy.Frame next) {
        if (!preview || firstSale==null || !firstSale.agrees(next)) return "特卖 · 两帧不同，请停在商品列表顶部";
        if (next.stage!=ShopPolicy.Stage.EMPTY) return "特卖 · 请取消所有勾选并返回商品列表顶部";
        return "特卖 · 已核对列表和余额 "+next.before+" 金币，未选择、未兑换";
    }
    private final SharedPreferences ledger;
    private static final long DAY_MS = 86400000L, RESET_OFFSET = 3 * 3600000L;
    private final LongSupplier clock;
    private final long day;
    private long lastStamp = -1, lastCapture = -1;
    private long pairStart;
    private int width, height;
    private boolean waiting;
    private ShopPolicy.Frame firstSale;
    private ShopPolicy.Frame confirmation;
    private boolean confirmed, done;
    private ClubReader.Result firstClub;
    private LegendTarget.Frame firstLegend;
    private int reserved;

    DailyCapture(String mode, SharedPreferences shopLedger) {
        this(mode, shopLedger, System::currentTimeMillis);
    }

    DailyCapture(String mode, SharedPreferences shopLedger, LongSupplier clock) {
        observe=DailyFrames.observe(mode);
        batch="daily_flow".equals(mode) || observe;
        pages="mission_pages".equals(mode) ? new MissionBook.Pages() : null;
        scan=pages==null ? DailyScanDialog.type(mode) : DailyScanDialog.TASKS;
        roster="roster_stream".equals(mode) ? new LiveRoster() : null;
        if (roster!=null) LiveRoster.reset();
        preview="shop_preview".equals(mode) || "shop_stream".equals(mode);
        claim=RewardPolicy.index(mode)<0 ? "" : mode;
        bind = "legend_bind".equals(mode);
        legend = bind || "legend".equals(mode);
        if ("shop".equals(mode) != (shopLedger != null) ||
                (shopLedger == null && !legend && !batch && !"club".equals(mode) && !"club_stream".equals(mode) &&
                        !preview && roster==null && claim.isEmpty() && scan<0)) throw new IllegalArgumentException();
        ledger = shopLedger;
        shop = ledger == null ? null : new ShopPolicy();
        this.clock = clock;
        day = shopDay(clock.getAsLong());
    }

    // UTC+8 server, with the new business day starting at 05:00.
    static long shopDay(long millis) {
        return Math.floorDiv(millis + RESET_OFFSET, DAY_MS);
    }

    long day() {return day;}

    private boolean currentDay() {
        return shop == null || day == shopDay(clock.getAsLong());
    }

    // Leave time for dispatch and the game's response before the 05:00 reset.
    boolean canTap() {
        long now = clock.getAsLong();
        return shop != null && day == shopDay(now) &&
                Math.floorMod(now + RESET_OFFSET, DAY_MS) < DAY_MS - 30000;
    }

    private int carry(long saved) {
        if (saved == day) return ledger.getInt("carry", 0);
        // An interrupted exchange could have settled on the other side of the reset.
        return saved == day - 1 && ledger.getInt("attempts", -1) > ledger.getInt("receipts", -1) ? 1 : 0;
    }

    String unavailable() {
        if (shop == null) return null;
        long saved = ledger.getLong("day", -1);
        if (!currentDay() || day < saved || day <= 0)
            return "日期变化，请核对本机时间";
        if (!canTap()) return "临近 05:00 换日，请稍后重新核对";
        if (saved < 0 && ledger.getAll().isEmpty()) return null;
        int attempts = ledger.getInt("attempts", -1), receipts = ledger.getInt("receipts", -1);
        int carried = ledger.getInt("carry", 0);
        if (saved <= 0 || attempts < 0 || receipts < 0 || attempts > 3 || receipts > attempts ||
                attempts - receipts > 1 || carried < 0 || carried > 1 || attempts + carried > 3)
            return "本机次数记录异常";
        if (saved < day) return null;
        if (attempts != receipts)
            return "上次兑换未核实，今天请手动处理";
        return attempts + carried >= 3 ? "今天已达本机 3 次上限" : null;
    }

    // Commit before dispatch. A cancelled gesture or missing receipt must not reopen the sale.
    boolean reserve() {
        if (shop == null || confirmation == null || reserved != 0 || unavailable() != null) return false;
        long saved = ledger.getLong("day", -1);
        int receipts = saved == day ? ledger.getInt("receipts", -1) : 0;
        int carried = carry(saved);
        if (receipts < 0 || receipts + carried >= 3) return false;
        if (!ledger.edit().putLong("day", day).putInt("attempts", receipts + 1)
                .putInt("receipts", receipts).putInt("carry", carried).commit() || !canTap()) return false;
        reserved = receipts + 1;
        return true;
    }

    // Discard both halves after an unreadable frame. The final reserved
    // confirmation must still agree immediately with the third sample.
    boolean rereadShop() {
        if (shop==null || verifying() || !shop.reread()) return false;
        return interruptShopPair();
    }

    // A positive loading label invalidates the pair without consuming a read
    // retry. Never extend the deadline or resume a reserved confirmation.
    boolean interruptShopPair() {
        if (shop==null || verifying()) return false;
        firstSale=null;
        waiting=false;
        return true;
    }

    boolean verifying() { return confirmation != null; }

    boolean verify(ShopPolicy.Frame third) {
        ShopPolicy.Frame expected = confirmation;
        confirmation = null;
        confirmed = reserved > 0 && expected != null && firstSale != third && expected.agrees(third) && canTap();
        return confirmed;
    }

    boolean receipt() {
        if (shop == null || !done || !confirmed || !currentDay() || reserved == 0 ||
                ledger.getLong("day", -1) != day || ledger.getInt("attempts", -1) != reserved ||
                ledger.getInt("receipts", -1) != reserved - 1) return false;
        return ledger.edit().putInt("receipts", reserved).commit();
    }

    boolean fresh(long captured, long now) {
        return currentDay() && captured >= 0 && now >= captured &&
                now - captured <= (shop == null ? ScreenReview.MAX_AGE : 1800);
    }

    // Keep monotonicity across every pair, including the frames after a gesture.
    boolean accept(long captured, long now, long stamp, int w, int h) {
        if (!fresh(captured, now) || captured <= lastCapture || stamp <= lastStamp || stamp < 0 ||
                ((waiting || verifying()) && now - pairStart > ScreenReview.MAX_AGE) ||
                (lastCapture >= 0 && (width != w || height != h))) return false;
        lastCapture = captured;
        lastStamp = stamp;
        width = w;
        height = h;
        return true;
    }

    boolean first(ShopPolicy.Frame sale, ClubReader.Result club, LegendTarget.Frame target) {
        if (waiting || verifying()) return false;
        pairStart = lastCapture;
        firstSale = sale;
        firstClub = club;
        firstLegend = target;
        waiting = true;
        return true;
    }

    boolean matches(ClubReader.Result club) {
        return waiting && shop == null && !legend && firstClub != null && firstClub.same(club);
    }

    String reviewLegend(android.content.Context context, LegendTarget.Frame target) {
        if (!legend || !waiting || firstLegend == null || target == null || firstLegend == target)
            return "传奇赛事 · 未取得两帧独立读数，已停止";
        return LegendTargetDialog.review(context, firstLegend, target, bind);
    }

    ShopPolicy.Action decide(ShopPolicy.Frame sale) {
        if (!waiting || shop == null) return ShopPolicy.Action.HOLD;
        waiting = false;
        ShopPolicy.Action action = shop.decide(firstSale, sale);
        if (action == ShopPolicy.Action.CONFIRM) confirmation = sale;
        done = action == ShopPolicy.Action.DONE;
        return action;
    }
}
