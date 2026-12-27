package io.github.umafarm.local;
class UraFactorRowTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        check(UraFactorRow.layout(true,false)==UraFactorRow.Layout.NARROW);
        check(UraFactorRow.layout(true,true)==UraFactorRow.Layout.NARROW);
        check(UraFactorRow.layout(false,true)==UraFactorRow.Layout.WIDE);
        check(UraFactorRow.layout(false,false)==UraFactorRow.Layout.UNKNOWN);
        for(int mask=0;mask<8;mask++){
            int n=UraFactorRow.stars((mask&1)>0,(mask&2)>0,(mask&4)>0);
            check(n==(mask==1?1:mask==3?2:mask==7?3:0));
        }
        System.out.println("Narrow and wide factor rows, missing icons and contiguous stars checked");
    }
}
