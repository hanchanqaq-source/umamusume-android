package io.github.umafarm.local;

final class UraWaitTest {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[]args) {
        UraWait w=new UraWait();
        long action=w.receiptTime(10000);
        check(action==10000);
        w.observe(DailyWait.NET,12000);
        w.observe(DailyWait.NET,23500);
        check(w.receiptTime(36500)-action==2000);
        w.observe(0,36500);
        check(w.receiptTime(37000)-action==2500);
        w.observe(DailyWait.LOAD,37500);
        check(w.receiptTime(100000)-action==30000);
        check(w.elapsed(10000,100000)==30000);
        w.observe(0,100000);
        check(w.elapsed(10000,122001)==52001);
        long before=w.receiptTime(122001);
        w.reset();
        check(w.receiptTime(122001)==before);
        check(w.elapsed(122001,174002)==52001);
        w.observe(DailyWait.NET,180000);
        check(w.receiptTime(195000)==120000);
        w.reset();
        check(w.receiptTime(208000)==133000);
        check(w.elapsed(195000,208000)==13000);
        for(int i=0;i<120;i++){
            long now=210000+i*1000L;
            w.observe(i%2==0?DailyWait.NET:0,now);
            check(w.elapsed(210000,now)>=i*1000L-60000L);
        }
        check(w.elapsed(210000,330000)==60000);
        check(w.receiptTime(330000)==195000);
        System.out.println("Career wait credit is bounded across flicker and preserves receipt deadlines");
    }
}
