package io.github.umafarm.local;

import java.util.Arrays;

/** One instance per limited sale. The caller checks foreground and fresh capture times. */
final class ShopPolicy {
    enum Action { SELECT_ALL, DECIDE, CONFIRM, DONE, HOLD }
    enum Stage { EMPTY, SELECTED, QUESTION, RECEIPT }
    enum Merge {
        NONE(-1,-1), FIRST(0,1), SECOND(1,2), OUTER(0,2);
        final int row,other;
        Merge(int row,int other) {this.row=row;this.other=other;}
        Merge inDialog() {return this==OUTER ? FIRST : this;}
    }
    static final String COINS = "金币";
    static final int EXIT_ONLY=-2;
    private static final int ICON_SIZE = 6 * 6 * 3;
    static final int STOCK_SIZE = 3 * ICON_SIZE;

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
        private final Merge merge;
        private final int held;

        Frame(Stage stage, String unit, long before, long cost, long after, int[] stock) {
            this(stage,unit,before,cost,after,stock,Merge.NONE,-1);
        }

        Frame(Stage stage, String unit, long before, long cost, long after, int[] stock, Merge merge, int held) {
            this.merge=merge;
            this.held=held;
            this.stage = stage;
            this.unit = unit;
            this.before = before;
            this.cost = cost;
            this.after = after;
            this.stock = stock == null ? null : stock.clone();
        }

        private boolean valid() {
            if (stage == null || merge==null || !COINS.equals(unit) || before <= 0 || cost < 0 || cost > before ||
                    stock == null || stock.length != STOCK_SIZE) return false;
            boolean needsStock=merge!=Merge.NONE && (stage==Stage.QUESTION || stage==Stage.RECEIPT);
            if (needsStock ? held<0 || held>997 : held!=-1) return false;
            if (stage == Stage.EMPTY) return cost == 0 && after == -1;
            if (cost == 0) return false;
            return stage == Stage.SELECTED ? after == -1 : after == before - cost;
        }

        boolean agrees(Frame other) {
            return other != null && this != other && valid() && other.valid() &&
                    stage == other.stage && before == other.before && cost == other.cost &&
                    after == other.after && merge==other.merge && held==other.held && Arrays.equals(stock, other.stock);
        }

        // A two-row item in the shop may become one x2 in the exchange dialog.
        // Verify both original thumbnails, including equality of their count badges.
        boolean twins() {return twins(Merge.SECOND);}
        boolean twins(Merge position) {
            if (stock==null || stock.length!=STOCK_SIZE || position==Merge.NONE) return false;
            int start=position.row*ICON_SIZE;
            int other=position.other*ICON_SIZE;
            int odd=(3-position.row-position.other)*ICON_SIZE;
            boolean distinct=false;
            for (int i=0;i<ICON_SIZE;i++) {
                if (stock[start+i]!=stock[other+i]) return false;
                if (Math.abs((long)stock[start+i]-stock[odd+i])>10) distinct=true;
            }
            return distinct;
        }

        // Compare every visible colour block with the original, except the
        // independently verified x2 badge in a merged pair. Never chain tolerances.
        private boolean sameSale(Frame other) {
            if (before != other.before || !unit.equals(other.unit)) return false;
            boolean dialog=other.stage==Stage.QUESTION || other.stage==Stage.RECEIPT;
            if (dialog && (merge.inDialog()!=other.merge || stage==Stage.QUESTION && held!=other.held)) return false;
            boolean packed=stage==Stage.EMPTY && dialog && merge!=Merge.NONE;
            if (packed && !twins(merge)) return false;
            for (int i = 0; i < stock.length; i++) {
                // A,A,B and A,B,A map to 2A,B. A,B,B maps to A,2B.
                // Compare the badge separately only on the packed product.
                int j=i;
                if (packed && i/ICON_SIZE==merge.other) j=merge.row*ICON_SIZE+i%ICON_SIZE;
                else if (packed && i/ICON_SIZE>merge.other) j=i-ICON_SIZE;
                if (packed && j/ICON_SIZE==merge.row && j%ICON_SIZE>=ICON_SIZE-3) continue;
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

    // A confirmed conflict consumes the step without granting a cancellation.
    // Only an exhausted read budget after Decide may enter this read-only path.
    synchronized boolean canCheckCancel() {
        return expected==null && misses>3 && initial!=null && selectedCost>0 && question==null;
    }

    // The inventory count may be obscured. The original product sequence,
    // quantities, unit, balance and amount must still identify our own order.
    private boolean sameOrder(Frame candidate) {
        return initial!=null && candidate!=null && candidate.held==EXIT_ONLY &&
                candidate.cost==selectedCost && candidate.after==initial.before-selectedCost &&
                candidate.stock!=null && candidate.stock.length==STOCK_SIZE && initial.sameSale(candidate);
    }

    boolean ownsPrompt(Frame candidate) {
        return canCheckCancel() && sameOrder(candidate) && candidate.stage==Stage.QUESTION;
    }

    boolean ownsReceipt(Frame candidate) {
        return question!=null && sameOrder(candidate) && candidate.stage==Stage.RECEIPT;
    }

    boolean receiptPair(Frame first,Frame second) {
        return first!=second && ownsReceipt(first) && ownsReceipt(second) &&
                Arrays.equals(first.stock,second.stock);
    }

    boolean cancelPair(Frame first,Frame second) {
        return first!=second && ownsPrompt(first) && ownsPrompt(second) &&
                Arrays.equals(first.stock,second.stock);
    }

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
                return second.cost == selectedCost && question.sameSale(second) ? Action.DONE : Action.HOLD;
            default:
                return Action.HOLD;
        }
    }
}
