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

        Frame(Stage stage, String unit, long before, long cost, long after, int[] stock) {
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
                    after == other.after && Arrays.equals(stock, other.stock);
        }

        // The confirmation list resamples the item icons. Compare every colour block
        // with the initial shop, without accumulating tolerances between steps.
        private boolean sameSale(Frame other) {
            if (before != other.before || !unit.equals(other.unit)) return false;
            for (int i = 0; i < stock.length; i++) {
                if (Math.abs((long) stock[i] - other.stock[i]) > 10) return false;
            }
            return true;
        }
    }

    private Stage expected = Stage.EMPTY;
    private Frame initial;
    private long selectedCost;

    // Consume the expected step before returning. A mismatch, repeated frame, completed
    // receipt or interrupted transaction cannot produce a retry on this instance.
    synchronized Action decide(Frame first, Frame second) {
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
                expected = Stage.RECEIPT;
                return Action.CONFIRM;
            case RECEIPT:
                return second.cost == selectedCost ? Action.DONE : Action.HOLD;
            default:
                return Action.HOLD;
        }
    }
}
