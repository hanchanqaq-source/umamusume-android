package io.github.umafarm.local;
final class MechaGuideTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        int g=0xff9cde18,b=0xff794016;
        for(int flags=0;flags<16;flags++) {
            int[] dots={b,b,b,b};
            for(int i=0;i<4;i++)if((flags>>i&1)==1)dots[i]=g;
            check(MechaGuide.page(dots)==(Integer.bitCount(flags)==1?1+Integer.numberOfTrailingZeros(flags):0));
        }
        check(MechaGuide.page(g,b,b,0)==0);
        MechaGuide guide=new MechaGuide();
        check(!guide.matches(2,"確定","往前","機械齒輪驅動加速量條"));
        check(!guide.matches(3,"繼續","往前","驅動加速"));
        check(guide.matches(2,"繼續","往前","機械齒輪驅動加速量條"));
        guide.sent(2);
        check(guide.seen(2) && guide.seen(1) && !guide.seen(3));
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        check(!guide.matches(3,"繼續","往前","機械EN調整並購買"));
        check(!guide.matches(3,"繼續","往前","驅動加速"));
        check(guide.matches(3,"繼續","往前","UGE結束，機械EN調整"));
        guide.sent(3);
        check(!guide.matches(4,"繼續","","機械EN調整"));
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        check(!guide.matches(4,"繼續","往前","驅動加速量條，發動驅動加速"));
        check(guide.matches(4,"關閉","往前","驅動加速量條，發動驅動加速"));
        guide.sent(4);
        check(!guide.matches(4,"關閉","往前","機械EN調整"));
        System.out.println("Mechanical slides, ambiguous indicators, restart, order and repeated arrivals OK");
    }
}
