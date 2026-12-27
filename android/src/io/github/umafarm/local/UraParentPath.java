package io.github.umafarm.local;

import java.util.HashMap;
import java.util.Map;

/** Five columns, in registration order, with an unequip cell at index zero.
 * An old index is a hint for scrolling, never permission to choose a horse. */
final class UraParentPath {
    static final int UNKNOWN=Integer.MIN_VALUE;
    private final Map<Integer,Integer> order=new HashMap<>();
    private int moves,priorBar=-1,direction;
    private String priorPage="";

    UraParentPath(HallBook hall) {
        if(hall!=null)for(HallBook.Entry entry:hall.entries) {
            String id=entry.id.substring(2);
            if(!id.matches("[0-9]{1,6}"))continue;
            int score=entry.race.rating;
            order.put(score,order.containsKey(score)?-1:Integer.parseInt(id));
        }
    }

    // Each row holds its score baseline followed by the five visible ratings.
    // At least two neighbours must agree. Refuse a stale or reordered roster.
    int travel(int[][] rows,int target) {
        Integer index=order.get(target);
        if(index==null || index<=0)return UNKNOWN;
        int found=0,predicted=UNKNOWN,count=0;
        for(int[] row:rows) {
            if(row==null || row.length!=6 || row[0]<700 || row[0]>958)return UNKNOWN;
            for(int col=0;col<5;col++) {
                int rating=row[1+col];
                Integer ordinal=order.get(rating);
                if(ordinal==null || ordinal<=0)continue;
                if(ordinal%5!=col)return UNKNOWN;
                int y=row[0]+(index/5-ordinal/5)*157;
                if(predicted!=UNKNOWN && Math.abs(y-predicted)>4)return UNKNOWN;
                predicted=y;
                if(rating==target)found++;
                count++;
            }
        }
        if(count<2 || found>1)return UNKNOWN;
        if(predicted>=782 && predicted<=951)return found==1?0:UNKNOWN;
        // If the exact row is clipped by the filter bar or the top edge, bring
        // it into the middle. A later screen still needs a new rating check.
        return predicted-856;
    }

    boolean canMove(int bar,String page,int shift) {
        if(moves>=30 || shift==UNKNOWN || shift==0 || bar<0 || page==null || page.isEmpty())return false;
        if(priorBar<0)return true;
        return !page.equals(priorPage) && (bar-priorBar)*direction>=2;
    }
    void moved(int bar,String page,int shift) {
        direction=shift>0?1:-1;
        priorBar=bar;
        priorPage=page;
        moves++;
    }
    int moves() {return moves;}
}
