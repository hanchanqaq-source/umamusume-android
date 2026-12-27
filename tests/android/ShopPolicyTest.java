package io.github.umafarm.local;

import io.github.umafarm.local.ShopPolicy.Action;
import io.github.umafarm.local.ShopPolicy.Frame;
import io.github.umafarm.local.ShopPolicy.Merge;
import io.github.umafarm.local.ShopPolicy.Stage;
import static io.github.umafarm.local.ShopPolicy.Action.*;
import static io.github.umafarm.local.ShopPolicy.Stage.*;

public final class ShopPolicyTest {
    private static int checks;
    private static final int[] STOCK = new int[ShopPolicy.STOCK_SIZE];

    private static void check(boolean pass) {
        if (!pass) throw new AssertionError("ShopPolicy check " + checks);
        checks++;
    }

    private static Frame frame(Stage stage, long before, long cost, long after) {
        return new Frame(stage, ShopPolicy.COINS, before, cost, after, STOCK);
    }

    private static void pair(ShopPolicy policy, Stage stage, long before, long cost,
                             long after, Action expected) {
        check(policy.decide(frame(stage, before, cost, after),
                frame(stage, before, cost, after)) == expected);
    }

    private static ShopPolicy selected() {
        ShopPolicy p = new ShopPolicy();
        pair(p, EMPTY, 12000, 0, -1, SELECT_ALL);
        return p;
    }

    private static ShopPolicy question() {
        ShopPolicy p = selected();
        pair(p, SELECTED, 12000, 2500, -1, DECIDE);
        return p;
    }

    private static Frame merged(Stage stage,int[] stock,boolean proved) {
        return new Frame(stage,ShopPolicy.COINS,12000,stage==EMPTY?0:2500,
                stage==QUESTION || stage==RECEIPT ? 9500 : -1,stock,proved ? Merge.SECOND : Merge.NONE,
                proved && (stage==QUESTION || stage==RECEIPT) ? 75 : -1);
    }

    private static ShopPolicy twoItems(int[] list,boolean proved) {
        ShopPolicy p=new ShopPolicy();
        check(p.decide(merged(EMPTY,list,proved),merged(EMPTY,list,proved))==SELECT_ALL);
        check(p.reread() && p.reread() && p.reread());
        check(p.decide(merged(SELECTED,list,false),merged(SELECTED,list,false))==DECIDE);
        return p;
    }

    private static Frame row(Stage stage,int[] stock,Merge merge,int held) {
        return new Frame(stage,ShopPolicy.COINS,12000,stage==EMPTY?0:2500,
                stage==QUESTION || stage==RECEIPT ? 9500 : -1,stock,merge,held);
    }

    private static Action observe(ShopPolicy p,Stage stage,int[] stock,Merge merge,int held) {
        return p.decide(row(stage,stock,merge,held),row(stage,stock,merge,held));
    }

    private static ShopPolicy listed(int[] stock,Merge merge) {
        ShopPolicy p=new ShopPolicy();
        check(observe(p,EMPTY,stock,merge,-1)==SELECT_ALL);
        check(observe(p,SELECTED,stock,Merge.NONE,-1)==DECIDE);
        return p;
    }

    private static void verifyOuter() {
        int[] source=new int[ShopPolicy.STOCK_SIZE];
        java.util.Arrays.fill(source,0,108,75);
        java.util.Arrays.fill(source,108,216,120);
        java.util.Arrays.fill(source,216,324,75);
        int[] packed=source.clone();
        packed[105]+=25;
        java.util.Arrays.fill(packed,216,324,150);
        check(row(EMPTY,source,Merge.OUTER,-1).twins(Merge.OUTER));
        check(!row(EMPTY,source,Merge.OUTER,-1).twins(Merge.FIRST));
        check(!row(EMPTY,source,Merge.OUTER,-1).twins(Merge.SECOND));
        ShopPolicy current=listed(source,Merge.OUTER);
        check(observe(current,QUESTION,packed,Merge.FIRST,5)==CONFIRM);
        check(observe(current,RECEIPT,packed,Merge.FIRST,5)==DONE);
        check(observe(current,RECEIPT,packed,Merge.FIRST,5)==HOLD);
        for(Merge wrong:new Merge[]{Merge.NONE,Merge.OUTER,Merge.SECOND})
            check(observe(listed(source,Merge.OUTER),QUESTION,packed,wrong,5)==HOLD);
        for(int index:new int[]{6,104,108,213}) {
            int[] changed=packed.clone();changed[index]+=20;
            check(observe(listed(source,Merge.OUTER),QUESTION,changed,Merge.FIRST,5)==HOLD);
        }
        source[220]++;
        check(observe(listed(source,Merge.OUTER),QUESTION,packed,Merge.FIRST,5)==HOLD);
    }
    private static void verifyMerge(Merge position) {
        Merge wrong=position==Merge.FIRST ? Merge.SECOND : Merge.FIRST;
        int[] source=new int[ShopPolicy.STOCK_SIZE], packed=new int[source.length];
        int offset=position.row*108;
        java.util.Arrays.fill(source,offset,offset+216,75);
        System.arraycopy(source,0,packed,0,108);
        System.arraycopy(source,216,packed,108,108);
        java.util.Arrays.fill(packed,216,324,120);
        packed[offset+105]+=25;
        ShopPolicy exit=listed(source,position);
        check(!exit.canCheckCancel() && exit.reread() && exit.reread() && exit.reread());
        check(!exit.canCheckCancel() && !exit.reread() && exit.canCheckCancel());
        Frame cancel=row(QUESTION,packed,position,-2);
        Frame copy=row(QUESTION,packed,position,-2);
        check(exit.cancelPair(cancel,copy) && !exit.cancelPair(cancel,cancel));
        check(!exit.cancelPair(cancel,row(RECEIPT,packed,position,-2)));
        check(!exit.ownsPrompt(row(QUESTION,packed,wrong,-2)));
        check(!exit.ownsPrompt(new Frame(QUESTION,ShopPolicy.COINS,12000,2000,10000,packed,position,-2)));
        check(!exit.ownsPrompt(new Frame(QUESTION,ShopPolicy.COINS,13000,2500,10500,packed,position,-2)));
        check(!exit.ownsPrompt(new Frame(QUESTION,"宝石",12000,2500,9500,packed,position,-2)));
        int[] diff=packed.clone();
        diff[1]++;
        check(!exit.cancelPair(cancel,row(QUESTION,diff,position,-2)));
        diff[1]+=50;
        check(!exit.ownsPrompt(row(QUESTION,diff,position,-2)));
        ShopPolicy conflict=listed(source,position);
        check(conflict.decide(cancel,copy)==HOLD && !conflict.canCheckCancel());
        check(!conflict.reread() && !conflict.ownsPrompt(cancel));
        ShopPolicy delayed=listed(source,position);
        Frame receipt=row(RECEIPT,packed,position,ShopPolicy.EXIT_ONLY);
        check(!delayed.ownsReceipt(receipt));
        check(observe(delayed,QUESTION,packed,position,40)==CONFIRM);
        check(delayed.reread() && delayed.reread() && delayed.reread() && !delayed.reread());
        check(!delayed.canCheckCancel() && !delayed.ownsReceipt(cancel));
        check(delayed.receiptPair(receipt,row(RECEIPT,packed,position,ShopPolicy.EXIT_ONLY)));
        check(!delayed.receiptPair(receipt,receipt));
        check(!delayed.ownsReceipt(new Frame(RECEIPT,ShopPolicy.COINS,12000,2000,10000,packed,position,ShopPolicy.EXIT_ONLY)));
        check(!delayed.ownsReceipt(row(RECEIPT,diff,position,ShopPolicy.EXIT_ONLY)));
        check(row(EMPTY,source,position,-1).twins(position));
        check(!row(EMPTY,source,position,-1).twins(wrong));
        ShopPolicy p=listed(source,position);
        check(observe(p,QUESTION,packed,position,40)==CONFIRM);
        check(observe(p,RECEIPT,packed,position,40)==DONE);
        check(observe(p,RECEIPT,packed,position,40)==HOLD);

        // A quantity badge alone cannot replace matching original items.
        check(observe(listed(source,Merge.NONE),QUESTION,packed,position,40)==HOLD);
        check(observe(listed(source,position),QUESTION,packed,wrong,40)==HOLD);
        check(observe(listed(source,position),QUESTION,source,Merge.NONE,-1)==HOLD);
        int[] changed=source.clone();changed[offset+108+6]++;
        check(observe(listed(changed,position),QUESTION,packed,position,40)==HOLD);
        // A missing or swapped adjacent item and its badge are not exempt.
        for (int index:new int[]{offset+104,wrong.row*108+15,wrong.row*108+105}) {
            changed=packed.clone();changed[index]+=20;
            check(observe(listed(source,position),QUESTION,changed,position,40)==HOLD);
        }
        Frame q=row(QUESTION,packed,position,40);
        check(observe(listed(source,position),QUESTION,packed,position,-1)==HOLD);
        check(!row(RECEIPT,packed,position,-1).agrees(row(RECEIPT,packed,position,-1)));
        check(!q.agrees(row(QUESTION,packed,position,41)));
        check(!q.agrees(row(QUESTION,packed,wrong,40)));
        check(!q.agrees(row(QUESTION,packed,Merge.NONE,40)));
        check(!row(QUESTION,packed,position,998).agrees(row(QUESTION,packed,position,998)));
        p=listed(source,position);
        check(observe(p,QUESTION,packed,position,40)==CONFIRM);
        check(observe(p,RECEIPT,packed,position,41)==HOLD);
        check(observe(p,QUESTION,packed,position,40)==HOLD);
        p=listed(source,position);
        check(observe(p,QUESTION,packed,position,40)==CONFIRM);
        changed=packed.clone();changed[290]+=25;
        check(observe(p,RECEIPT,changed,position,40)==HOLD);
    }

    public static void main(String[] args) {
        verifyOuter();
        verifyMerge(Merge.FIRST);
        verifyMerge(Merge.SECOND);
        ShopPolicy blocked=selected();
        check(blocked.reread() && blocked.reread() && blocked.reread() && !blocked.reread());
        pair(blocked,SELECTED,12000,2500,-1,HOLD);
        int[] list=STOCK.clone();
        java.util.Arrays.fill(list,108,324,80);
        int[] packed=list.clone();
        packed[213]=118; // the 2 on the second icon
        java.util.Arrays.fill(packed,216,324,145);
        Frame q=merged(QUESTION,packed,true);
        ShopPolicy p=twoItems(list,true);
        check(p.decide(q,merged(QUESTION,packed,true))==CONFIRM);
        check(p.reread());
        check(p.decide(merged(RECEIPT,packed,true),merged(RECEIPT,packed,true))==DONE);
        check(!p.reread());
        check(twoItems(list,false).decide(q,merged(QUESTION,packed,true))==HOLD);
        check(twoItems(list,true).decide(q,merged(QUESTION,packed,false))==HOLD);
        check(twoItems(list,true).decide(merged(QUESTION,packed,false),merged(QUESTION,packed,false))==HOLD);
        int[] other=packed.clone();
        other[215-3]+=52;
        check(twoItems(list,true).decide(merged(QUESTION,other,true),merged(QUESTION,other,true))==HOLD);
        p=twoItems(list,true);
        check(p.decide(q,merged(QUESTION,packed,true))==CONFIRM);
        other=packed.clone();other[262]+=80;
        check(p.decide(merged(RECEIPT,other,true),merged(RECEIPT,other,true))==HOLD);
        list[277]+=22;
        check(twoItems(list,true).decide(q,merged(QUESTION,packed,true))==HOLD);
        check(ShopPolicy.saleHeader("商店","本日開放次數","還剩0次"));
        check(ShopPolicy.saleHeader("商店","本日開放次數","還剩2次"));
        check(!ShopPolicy.saleHeader("商店","紀念商店","還剩0次"));
        check(!ShopPolicy.saleHeader("商店","本日開放次數","還剩41天"));
        check(!ShopPolicy.saleHeader("商店","本日開放次數",""));
        check(!ShopPolicy.saleHeader("轉蛋","本日開放次數","還剩1次"));
        check(ShopPolicy.amount("0") == 0);
        check(ShopPolicy.amount("999") == 999);
        check(ShopPolicy.amount("1,234,567") == 1234567);
        for (String bad : new String[]{null,"","00","012","1.234","12,34","-1","+3",
                "10,0O0","1,000元","10%","1 000","1000","000,100","999,999,999,999,999"}) {
            check(ShopPolicy.amount(bad) == -1);
        }
        ShopPolicy paid = question();
        pair(paid, QUESTION, 12000, 2500, 9500, CONFIRM);
        pair(paid, RECEIPT, 12000, 2500, 9500, DONE);
        pair(paid, RECEIPT, 12000, 2500, 9500, HOLD);
        pair(paid, EMPTY, 9500, 0, -1, HOLD);
        ShopPolicy exact = selected();
        pair(exact, SELECTED, 12000, 12000, -1, DECIDE);
        pair(exact, QUESTION, 12000, 12000, 0, CONFIRM);
        pair(exact, RECEIPT, 12000, 12000, 0, DONE);

        Frame first = frame(EMPTY,12000,0,-1);
        check(new ShopPolicy().decide(first,first) == HOLD);
        for (Frame bad : new Frame[]{null, frame(null,12000,0,-1), frame(EMPTY,12001,0,-1),
                frame(EMPTY,12000,1,-1), frame(SELECTED,12000,2500,-1),
                new Frame(EMPTY, "宝石", 12000,0,-1,STOCK),
                new Frame(EMPTY, null, 12000,0,-1,STOCK),
                new Frame(EMPTY, ShopPolicy.COINS, 12000,0,-1,null)}) {
            check(new ShopPolicy().decide(first,bad) == HOLD);
            check(new ShopPolicy().decide(bad,first) == HOLD);
        }
        pair(new ShopPolicy(), SELECTED, 12000, 2500, -1, HOLD);
        pair(new ShopPolicy(), QUESTION, 12000, 2500, 9500, HOLD);
        pair(new ShopPolicy(), RECEIPT, 12000, 2500, 9500, HOLD);
        pair(new ShopPolicy(), EMPTY, 0, 0, -1, HOLD);
        pair(selected(), EMPTY, 12000, 0, -1, HOLD);
        pair(selected(), QUESTION, 12000, 2500, 9500, HOLD);
        pair(selected(), SELECTED, 12000, 0, -1, HOLD);
        pair(selected(), SELECTED, 12000, 12001, -1, HOLD);
        pair(selected(), SELECTED, 12001, 2500, -1, HOLD);
        check(selected().decide(frame(SELECTED,12000,2500,-1),
                frame(SELECTED,12000,2501,-1)) == HOLD);
        pair(question(), SELECTED, 12000, 2500, -1, HOLD);
        pair(question(), QUESTION, 12000, 2499, 9501, HOLD);
        pair(question(), QUESTION, 12000, 2500, 9499, HOLD);
        pair(question(), QUESTION, 12001, 2500, 9501, HOLD);
        pair(question(), QUESTION, 12000, 2500, -1, HOLD);
        pair(question(), QUESTION, 12000, 2500, 14500, HOLD);
        pair(question(), RECEIPT, 12000, 2500, 9500, HOLD);
        for (String unit : new String[]{"宝石","金","付费",null}) {
            check(question().decide(new Frame(QUESTION,unit,12000,2500,9500,STOCK),
                    new Frame(QUESTION,unit,12000,2500,9500,STOCK)) == HOLD);
        }
        int[] changed = STOCK.clone();
        changed[12] = 100;
        check(question().decide(new Frame(QUESTION, ShopPolicy.COINS,12000,2500,9500,changed),
                new Frame(QUESTION, ShopPolicy.COINS,12000,2500,9500,changed)) == HOLD);
        ShopPolicy stopped = question();
        check(stopped.decide(null,null) == HOLD);
        pair(stopped, QUESTION, 12000, 2500, 9500, HOLD);
        ShopPolicy duplicate = question();
        pair(duplicate, QUESTION, 12000, 2500, 9500, CONFIRM);
        pair(duplicate, QUESTION, 12000, 2500, 9500, HOLD);
        ShopPolicy invalidReceipt = question();
        pair(invalidReceipt, QUESTION, 12000, 2500, 9500, CONFIRM);
        pair(invalidReceipt, RECEIPT, 12000, 2501, 9499, HOLD);
        // An unreadable receipt only permits fresh reads, never a second confirmation.
        ShopPolicy delayed = question();
        pair(delayed, QUESTION, 12000, 2500, 9500, CONFIRM);
        check(delayed.reread() && delayed.reread());
        pair(delayed, RECEIPT, 12000, 2500, 9500, DONE);
        check(!delayed.reread());
        ShopPolicy conflicted = question();
        pair(conflicted, QUESTION, 12000, 2500, 9500, CONFIRM);
        check(conflicted.reread());
        check(conflicted.decide(frame(RECEIPT,12000,2500,9500),
                frame(RECEIPT,12000,2501,9499))==HOLD);
        pair(conflicted, QUESTION, 12000, 2500, 9500, HOLD);
        System.out.println("ShopPolicy OK: " + checks + " checks");
    }
}
