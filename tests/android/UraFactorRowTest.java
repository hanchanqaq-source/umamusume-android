package io.github.umafarm.local;
class UraFactorRowTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(UraFactorRow.layout(true,false)==UraFactorRow.Layout.NARROW);
        check(UraFactorRow.layout(true,true)==UraFactorRow.Layout.NARROW);
        check(UraFactorRow.layout(false,true)==UraFactorRow.Layout.WIDE);
        check(UraFactorRow.layout(false,false)==UraFactorRow.Layout.UNKNOWN);
        check(UraFactorRow.covered(0xffa04335,0xff9e4133,0xff9e4133));
        check(UraFactorRow.covered(0xffa04335,0xffffffff,0xff9e4133));
        check(!UraFactorRow.covered(0xffffffff,0xff9e4133,0xffeeeeee));
        check(!UraFactorRow.covered(0xfffc6881,0xfffc6881,0xfffc6881));
        check(UraFactorRow.blocks(64,238,false) && !UraFactorRow.blocks(64,238,true));
        check(!UraFactorRow.blocks(64,966,false) && UraFactorRow.blocks(64,966,true));
        check(!UraFactorRow.blocks(281,766,true) && !UraFactorRow.blocks(518,1177,true));
        check(UraFactorRow.CLEAR_Y>900 && UraFactorRow.CLEAR_Y+46<1040);
        for(int mask=0;mask<8;mask++){
            int n=UraFactorRow.stars((mask&1)>0,(mask&2)>0,(mask&4)>0);
            check(n==(mask==1?1:mask==3?2:mask==7?3:0));
        }
        System.out.println("Narrow and wide factor rows, missing icons and contiguous stars checked");
    }
}
