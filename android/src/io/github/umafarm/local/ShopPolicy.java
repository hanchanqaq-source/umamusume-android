package io.github.umafarm.local;

import java.util.Arrays;

/** One instance per limited sale. The caller checks foreground and fresh capture times. */
final class ShopPolicy {
    enum Action { SELECT_ALL, DECIDE, CONFIRM, DONE, HOLD }
    enum Stage { EMPTY, SELECTED, QUESTION, RECEIPT }
    static final String COINS = "金币";
    static final int STOCK_SIZE = 3 * 6 * 6 * 3;

    // The shopkeeper may advertise a different shop during an anniversary.
    static boolean saleHeader(String title,String daily,String remaining) {
        return "商店".equals(title) && "本日開放次數".equals(daily) &&
                remaining!=null && remaining.matches("還剩[0-3]次");
    }

    // The measured UI groups every three digits. A missing comma can mean a lost digit.
    static long amount(String text) {
        if (text == null || !text.matches("0|[1-9][0-9]{0,2}(,[0-9]{3}){0,3}")) return -1;
        return Long.parseLong(text.replace(",", ""));
    }

    static final class Frame {
        final Stage stage;
        final long before, cost, after;
        private final String unit;
        private final int[] stock;
        private final boolean paired;

        Frame(Stage stage, String unit, long before, long cost, long after, int[] stock) {
            this(stage,unit,before,cost,after,stock,false);
        }

        Frame(Stage stage, String unit, long before, long cost, long after, int[] stock, boolean paired) {
            this.paired=paired;
            this.stage = stage;
            this.unit = unit;
            this.before = before;
            this.cost = cost;
            this.after = after;
            this.stock = stock == null ? null : stock.clone();
        }

        private boolean valid() {
            if (stage == null || !COINS.equals(unit) || before <= 0 || cost < 0 || cost > before ||
                    stock == null || stock.length != STOCK_SIZE) return false;
            if (stage == Stage.EMPTY) return cost == 0 && after == -1;
            if (cost == 0) return false;
            return stage == Stage.SELECTED ? after == -1 : after == before - cost;
        }

        boolean agrees(Frame other) {
            return other != null && this != other && valid() && other.valid() &&
                    stage == other.stage && before == other.before && cost == other.cost &&
                    after == other.after && paired==other.paired && Arrays.equals(stock, other.stock);
        }

        // A two-row item in the shop may become one x2 in the exchange dialog.
        // Verify both original thumbnails, including equality of their count badges.
        boolean twins() {
            if (stock==null || stock.length!=STOCK_SIZE) return false;
            boolean distinct=false;
            for (int i=0;i<108;i++) {
                if (stock[i+108]!=stock[i+216]) return false;
                if (Math.abs(stock[i]-stock[i+108])>10) distinct=true;
            }
            return distinct;
        }

        // Compare every visible colour block with the original, except the
        // independently verified x2 badge in a merged pair. Never chain tolerances.
        private boolean sameSale(Frame other) {
            if (before != other.before || !unit.equals(other.unit)) return false;
            boolean merge=stage==Stage.EMPTY && (other.stage==Stage.QUESTION || other.stage==Stage.RECEIPT)
                    && other.paired;
            if (merge && (!paired || !twins())) return false;
            for (int i = 0; i < stock.length; i++) {
                int j=merge && i>=216 ? i-108 : i;
                if (merge && j>=213) continue;
                if (Math.abs((long) stock[i] - other.stock[j]) > 10) return false;
            }
            return true;
        }
    }

    private Stage expected = Stage.EMPTY;
    private Frame initial, question;
    private int misses;

    // No action is repeated. A missing frame discards the incomplete pair.
    synchronized boolean reread() {
        if (expected==null) return false;
        if (++misses<=3) return true;
        expected=null;
        return false;
    }
    private long selectedCost;

    // Consume the expected step before returning. A mismatch, repeated frame, completed
    // receipt or interrupted transaction cannot produce a retry on this instance.
    synchronized Action decide(Frame first, Frame second) {
        misses=0;
        Stage step = expected;
        expected = null;
        if (step == null || first == null || first.stage != step || !first.agrees(second) ||
                (initial != null && !initial.sameSale(second))) return Action.HOLD;
        switch (step) {
            case EMPTY:
                initial = second;
                expected = Stage.SELECTED;
                return Action.SELECT_ALL;
            case SELECTED:
                selectedCost = second.cost;
                expected = Stage.QUESTION;
                return Action.DECIDE;
            case QUESTION:
                if (second.cost != selectedCost) return Action.HOLD;
                question = second;
                expected = Stage.RECEIPT;
                return Action.CONFIRM;
            case RECEIPT:
                return second.cost == selectedCost && question.paired==second.paired &&
                        question.sameSale(second) ? Action.DONE : Action.HOLD;
            default:
                return Action.HOLD;
        }
    }
}
