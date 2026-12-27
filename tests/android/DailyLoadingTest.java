package io.github.umafarm.local;

/** All pixels and strings here are synthetic. No recorded game screens needed. */
public final class DailyLoadingTest {
    private static void check(boolean ok) {if (!ok) throw new AssertionError("loading");}
    private static final FrameHealth.Pixels prompt=(x,y)->{
        if (y==404) return 0x85d009;
        if (y==871 && x==200) return 0x625d7d;
        if (y==871 && x==521) return 0x346a00;
        if (y==832 && x==399) return 0x86d00a;
        return 0xf9f9f9;
    };
    private static final DailyNavigation.Text words=(l,t,r,b)->{
        switch(t) {
            case 397: return "下載資料";
            case 604: return "將下載追加資料。";
            case 638: return "（7.15GB）";
            case 808: return "取消";
            case 820: return "oK";
            default:return "";
        }
    };
    private static String notice(FrameHealth.Pixels pixels,DailyNavigation.Text t) throws Exception {
        return new DailyPanels(pixels,t,t).downloadReason();
    }
    private static void prompt() throws Exception {
        String big=notice(prompt,words);
        check(big.contains("7.15 GB") && big.contains("下载"));
        check(notice((x,y)->0xf9f9f9,words).isEmpty());
        check(notice((x,y)->y==871?0x625d7d:prompt.getPixel(x,y),words).isEmpty());
        for (int top:new int[]{397,604,808,820}) {
            check(notice(prompt,(l,t,r,b)->t==top?"確認購買":words.read(l,t,r,b)).isEmpty());
        }
        String small=notice(prompt,(l,t,r,b)->t==638?"(135MB)":words.read(l,t,r,b));
        check(small.contains("135 MB"));
        String unknown=notice(prompt,(l,t,r,b)->t==638?"invalid":words.read(l,t,r,b));
        check(!unknown.isEmpty() && !unknown.contains("invalid") && !unknown.contains("GB"));
        DailyWait w=new DailyWait();
        check(!w.confirmNotice(big,10));
        check(!w.confirmNotice(big,10));
        check(!w.confirmNotice(small,20));
        check(!w.confirmNotice(small,4000));
        check(w.confirmNotice(small,4240));
        w.reset();
        check(!w.confirmNotice(small,4400));
        check(!w.confirmNotice("",4555) && !w.confirmNotice(small,5000));
    }
    private static int titlePixel(int x,int y) {
        if (y==1221) return 0x005aad;
        if (y==1219) return 0xb9713b;
        if (y==1229) return 0x9f5d2c;
        if (y==1243) return 0x7c4218;
        if (y==1168) return x<314 ? 0xbeeb3c : 0x645f62;
        return 0xffffff;
    }
    private static DailyLoading.Reading data(int filled,String percent,String name) throws Exception {
        return DailyLoading.read((x,y)->y==1121 ? (x<filled ? 0xbeeb3c : 0x545454) : 0,
                (l,t,r,b)->l<200 ? name : percent);
    }
    private static void meters() throws Exception {
        DailyNavigation.Text title=(l,t,r,b)->t==9?"Ver.2.30.5-10620":l==391?"40.0%":"";
        DailyLoading.Reading init=DailyLoading.read(DailyLoadingTest::titlePixel,title);
        check(init!=null && !init.download && init.hundredth==4000);
        check(DailyLoading.read(DailyLoadingTest::titlePixel,
                (l,t,r,b)->t==9?"":title.read(l,t,r,b))==null);
        check(DailyLoading.read(DailyLoadingTest::titlePixel,
                (l,t,r,b)->t==1101?"TAP TO START":title.read(l,t,r,b))==null);
        check(DailyLoading.read(DailyLoadingTest::titlePixel,
                (l,t,r,b)->l==391?"90.0%":title.read(l,t,r,b))==null);
        check(DailyLoading.read((x,y)->0x545454,(l,t,r,b)->"確認")==null);
        DailyLoading.Reading one=data(40,"１.１４％","資料下載中");
        check(one!=null && one.download && one.hundredth==114 && one.label().contains("1.14%"));
        check(data(484,"68.92%","资料下载中")!=null);
        check(DailyLoading.read((x,y)->y!=1121?0:x<65?0xbeeb3c:x<=85?0xfefefe:0x545454,
                (l,t,r,b)->l<200?"资料下载中":l==575?"@.56%":"7.56%")!=null);
        check(DailyLoading.read((x,y)->0x545454,(l,t,r,b)->l<200?"资料下载中":"55.28%")==null);
        check(data(688,"100.00%","資料下載中")!=null);
        check(data(33,"0.00%","資料下載中")!=null);
        check(data(40,"1.14%","確認購買")==null);
        for (String bad:new String[]{"85.70%","100.01%","-1%","1.14","1.140%","0/1","任務"})
            check(data(40,bad,"資料下載中")==null);
        DailyLoading clock=new DailyLoading();
        check(clock.since(100)==100 && !clock.extended(100,1200100));
        check(clock.observe(init,20000));
        check(!clock.observe(init,83000) && clock.since(100)==20000);
        check(clock.observe(one,85000));
        check(!clock.observe(one,99000));
        check(!clock.observe(data(40,"1.13%","資料下載中"),105000));
        check(!clock.observe(data(50,"2.90%","資料下載中"),84000));
        check(!clock.extended(100,1200500));
        for (int i=1;i<=16;i++) check(clock.observe(data(32+i*7,i+".00%","資料下載中"),100000+i*75000L) == (i>1));
        check(clock.extended(100,1300100) && !clock.extended(100,1430000));
        check(clock.since(100)==1300000);
        check(!clock.observe(init,1350000)); // returning to an old title cannot reset the clock
        check(!clock.extended(100,4*60*60*1000L));
        clock.reset();
        check(clock.since(150)==150 && clock.observe(one,550));
        DailyWait wait=new DailyWait();
        wait.seen(DailyWait.LOAD,0,init);
        wait.seen(DailyWait.LOAD,83000,init);
        check(!wait.stalled(0,119999) && wait.stalled(0,120000));
        wait.seen(DailyWait.LOAD,95000,one);
        check(wait.label().contains("1.14%") && !wait.stalled(0,130000));
        check(wait.elapsed(0,130000)==0 && wait.stalled(0,215000));
        wait.resume(100000);
        check(!wait.stalled(0,215000) && wait.elapsed(0,225000)==70000);
        wait.reset();
        wait.seen(DailyWait.NET,2500);
        check(!wait.downloading(0,2500) && wait.stalled(0,120000));
        check(!wait.label().contains("%"));
        check(!wait.confirmNotice("download",3000));
        wait.seen(DailyWait.LOAD,3150,one);
        check(!wait.confirmNotice("download",3400));
    }
    private static void longDownload() throws Exception {
        DailyWait w=new DailyWait();
        // Two hours at the download polling interval. Repeated readings,
        // intermittent network captions and transient OCR misses add no time.
        for (int second=0;second<7200;second+=2) {
            long now=second*1000L;
            int percent=second/72;
            DailyLoading.Reading r=data(32+656*percent/100,percent+".00%","資料下載中");
            check(r!=null);
            if (second%58==6) w.resume(now);
            else if (second%44==2) w.seen(DailyWait.NET,now);
            else w.seen(DailyWait.LOAD,now,r);
            check(!w.stalled(0,now) && w.elapsed(0,now)<90000);
            if (second>1200) check(w.downloading(0,now));
        }
        w.seen(DailyWait.LOAD,7200000,data(688,"100.00%","資料下載中"));
        check(w.downloading(0,7200500));
        w.resume(7201000);
        check(w.elapsed(0,7201000)==0);
        // A new confirmed step has its own ordinary deadlines.
        w.reset();
        check(!w.downloading(7202000,7203000));
        check(w.elapsed(7202000,7293000)==91000);
        // Even an advancing meter cannot wait indefinitely.
        w.seen(DailyWait.LOAD,10799000,data(688,"100.00%","資料下載中"));
        check(w.downloading(0,10799999) && !w.downloading(0,10800000));
    }
    private static void timeout() throws Exception {
        DailyNavigation.Text retry=(x,y,r,b)->{
            switch(y) {
                case 397:return "下載錯誤";
                case 604:return "連線逾時。";
                case 637:return "請確認連線環境後再試一次。";
                case 810:return "返回標題";
                case 808:return "重試";
                default:return "";
            }
        };
        check(new DailyPanels(prompt,words,retry).downloadTimeout());
        check(!new DailyPanels(prompt,retry,words).downloadTimeout());
        check(!new DailyPanels((x,y)->x==399?0:prompt.getPixel(x,y),words,retry).downloadTimeout());
        for(int erase:new int[]{397,604,637,810,808})
            check(!new DailyPanels(prompt,retry,(x,y,r,b)->y==erase?"確認":retry.read(x,y,r,b)).downloadTimeout());
        int job=DailyChecklist.ARENA;
        DailyChecklist d=new DailyChecklist(1<<job,1,0,0,0,0,false,false,0,0);
        DailyFlow f=new DailyFlow(true,0);
        check(f.downloadRetry(job)==null);
        f.transfer(data(33,"0.00%","資料下載中"),10);
        check(f.downloadRetry(job)==null);
        for(int i=0;i<3;i++) {
            long t=i*5000+100;
            DailyLoading.Reading meter=data(32+(40+i)*656/100,(40+i)+".00%","資料下載中");
            f.transfer(meter,t);
            DailyFlow.Step s=f.downloadRetry(job);
            check(s!=null && s.x==517 && s.y==833 && f.eligible(s,d,0));
            check(!f.eligible(new DailyFlow.Step(s.type,s.job,200,s.y,s.value,s.key),d,0));
            check(!f.pair(s,d,0,t+40,t+50));
            f.interrupted();
            check(!f.pair(f.downloadRetry(job),d,0,t+100,t+150));
            check(f.pair(f.downloadRetry(job),d,0,t+200,t+230));
            f.submitted(s);
            check(f.beforeFirstJob() && f.canStart(job) && f.downloadRetry(job)==null);
            f.transfer(meter,t+1000);
            check(f.downloadRetry(job)==null);
        }
        f.transfer(data(360,"50.00%","資料下載中"),19000);
        check(f.downloadRetry(job)==null);
        f=new DailyFlow(true,0);
        f.transfer(data(360,"50.00%","資料下載中"),1000);
        check(!f.pair(f.downloadRetry(job),d,0,120800,120850));
        check(!f.pair(f.downloadRetry(job),d,0,120990,121000));
        f.transfer(data(688,"100.00%","資料下載中"),122000);
        check(f.downloadRetry(job)==null);
        f=new DailyFlow(true,0);
        f.completed(job);
        f.transfer(data(360,"50.00%","資料下載中"),1000);
        check(f.downloadRetry(job)==null);
    }
    private static void career() throws Exception {
        FrameHealth.Pixels half=(x,y)->y==1211?(x<197?0xbeeb3c:0x545454):0xe6e6e6;
        DailyNavigation.Text captions=(l,t,r,b)->t==1164?"下載中":t==1224?"建議於連線環境良好的場所進行":"50.00%";
        DailyLoading.Reading sample=DailyLoading.career(half,captions);
        check(sample!=null && sample.download && sample.hundredth==5000);
        check(DailyLoading.read(half,captions)==null);
        check(DailyLoading.career((x,y)->0xe6e6e6,captions)==null);
        for(String bad:new String[]{"0.62%","100.01%","50","50.0%","50.000%","100.00%","-50.00%"})
            check(DailyLoading.career(half,(l,t,r,b)->t==1160?bad:captions.read(l,t,r,b))==null);
        for(int row:new int[]{1164,1224})
            check(DailyLoading.career(half,(l,t,r,b)->t==row?"確認":captions.read(l,t,r,b))==null);
        DailyLoading watch=new DailyLoading();
        check(watch.observe(sample,5000));
        check(!watch.observe(sample,60000) && watch.since(1800)==5000);
        watch.reset();
        check(watch.since(1800)==1800);
    }
    private static void careerTransition() throws Exception {
        int[] reads={0};
        DailyNavigation.Text narrow=(l,t,r,b)->{reads[0]++;return t==56?"Connecting...":"";};
        FrameHealth.Pixels bright=(x,y)->0xffffff;
        check(DailyWait.career(bright,narrow)==0 && reads[0]==0);
        FrameHealth.Pixels banner=(x,y)->y>=78 && y<=91 ?0x945b3a:0xffffff;
        check(DailyWait.career(banner,narrow)==DailyWait.NET && reads[0]==1);
        check(DailyWait.career(banner,(l,t,r,b)->t==46?"Connecting":"")==DailyWait.NET);
        check(DailyWait.detect(banner,narrow)==0);
        FrameHealth.Pixels moved=(x,y)->y==61 && x>=495 && x<=516?0x945b3a:0xffffff;
        check(DailyWait.career(moved,narrow)==DailyWait.NET);
        check(DailyWait.career(moved,(l,t,r,b)->"")==0);
        FrameHealth.Pixels bottom=(x,y)->y>1210?0x945b3a:0xffffff;
        check(DailyWait.career(bottom,(l,t,r,b)->t==1207?"NowLoading...":"")==DailyWait.LOAD);
        check(DailyWait.career(bottom,narrow)==0);
    }
    public static void main(String[] args) throws Exception {
        careerTransition();
        career();
        prompt();
        meters();
        longDownload();
        timeout();
    }
}
