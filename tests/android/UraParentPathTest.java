package io.github.umafarm.local;

import java.io.StringReader;

public final class UraParentPathTest {
    static void check(boolean v) {if(!v)throw new AssertionError();}
    public static void main(String[] args)throws Exception {
        StringBuilder t=new StringBuilder();
        for(int id=1;id<=160;id++)
            t.append((1000+id)+"\t编号"+id+"\t衣装\t"+(30000+id)+"\tAGGAGGGAEG\t\t3耐\t6耐\t\t无标记\n");
        UraParentPath p=new UraParentPath(HallBook.read(new StringReader(t.toString())));
        int[][] first={{844,0,30001,30002,30003,30004}};
        int[][] next={{728,30005,30006,30007,30008,30009},{885,30010,30011,30012,30013,30014}};
        check(p.travel(first,30002)==0);
        check(p.travel(first,30011)>200);
        check(p.travel(next,30011)==0);
        check(p.travel(next,30006)<0);
        check(p.travel(next,30121)>2000);
        check(p.travel(new int[][]{{885,30010,30011,0,0,0}},30011)==0);
        check(p.travel(new int[][]{{885,30010,0,30012,30013,30014}},30011)==UraParentPath.UNKNOWN);
        check(p.travel(new int[][]{{885,30011,30010,30012,30013,30014}},30011)==UraParentPath.UNKNOWN);
        check(p.travel(new int[][]{{885,30010,30011,30017,0,0}},30011)==UraParentPath.UNKNOWN);
        check(p.travel(new int[][]{{885,0,30011,0,0,0}},30011)==UraParentPath.UNKNOWN);
        check(p.travel(first,32000)==UraParentPath.UNKNOWN);
        check(p.canMove(706,"one",204));
        p.moved(706,"one",204);
        check(!p.canMove(706,"one",204));
        check(!p.canMove(710,"one",204));
        check(!p.canMove(705,"two",204));
        check(p.canMove(718,"two",-90));
        p.moved(718,"two",-90);
        check(!p.canMove(720,"three",99));
        check(p.canMove(714,"three",99));
        for(int j=2;j<30;j++)p.moved(714+j,"next"+j,100);
        check(!p.canMove(895,"limit",123));
        System.out.println("Registration-order hints, clipped rows, repeat movements and missing scores checked");
    }
}
