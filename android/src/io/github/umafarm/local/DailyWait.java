package io.github.umafarm.local;

/** Per-operation allowance for positively identified game transitions. Never authorizes input. */
final class DailyWait {
    static final int NET=1, LOAD=2;
    private static final long CAP=60000;
    private long start=-1, spent;
    private int kind;
    private final DailyLoading loading=new DailyLoading();
    private DailyLoading.Reading meter;
    private String notice="";
    private long noticeAt=-1;
    boolean confirmNotice(String reason,long captured) {
        boolean same=!reason.isEmpty() && reason.equals(notice) && noticeAt>=0 &&
                captured>noticeAt && captured-noticeAt<=3500;
        notice=reason;
        noticeAt=captured;
        return same;
    }
    // Screen-space ink probes decide only whether the expensive wait-label OCR is useful.
    // They can never grant a tap. A visible Connecting label has a dark brown shadow.
    private static final int[] NET_INK={497,86,516,87,519,85,542,87,553,87,576,86,577,87,606,85,
            607,86,627,87,646,87,657,86,676,87,684,90,698,89};
    private static final int[] LOAD_INK={402,1232,405,1237,431,1238,447,1237,459,1237,477,1235,480,1245,495,1238,
            523,1238,527,1238,549,1235,560,1237,570,1235,591,1242,602,1241,620,1245};
    private static boolean shadow(int r,int g,int b) {
        return r>=65 && r<=228 && r-g>=13 && g>=b && r-b>=36;
    }
    private static boolean possible(FrameHealth.Pixels pixels,int[] points) {
        int matches=0,fading=0;
        for (int i=0;i<points.length;i+=2) {
            int value=pixels.getPixel(points[i],points[i+1]);
            int r=value>>16&255,g=value>>8&255,b=value&255;
            if (shadow(r,g,b) && ++matches>=3) return true;
            // During a fade to white the shadow is faint. Require more aligned probes.
            if (r>=175 && r-g>=9 && g>=b && r-b>=13 && ++fading>=8) return true;
        }
        return false;
    }
    static int detect(FrameHealth.Pixels pixels,DailyNavigation.Text read) throws Exception {
        if (possible(pixels,NET_INK) && identify(read.read(472,46,720,104),"")==NET) return NET;
        return loading(pixels,read);
    }
    private static int loading(FrameHealth.Pixels pixels,DailyNavigation.Text read) throws Exception {
        return possible(pixels,LOAD_INK) ? identify("",read.read(390,1207,645,1269)) : 0;
    }
    // The career goal banner surrounds this caption. A broad crop can
    // include the goal text. Check the small crop first, and fall back
    // to the shared crop for shifted or fading lettering.
    static int career(FrameHealth.Pixels pixels,DailyNavigation.Text read) throws Exception {
        boolean aligned=possible(pixels,NET_INK);
        if(aligned || shifted(pixels)) {
            String caption=read.read(487,56,713,98);
            if(caption!=null && caption.toLowerCase(java.util.Locale.ROOT).contains("connect"))return NET;
            if(aligned && identify(read.read(472,46,720,104),"")==NET)return NET;
        }
        return loading(pixels,read);
    }
    private static boolean shifted(FrameHealth.Pixels pixels) {
        int white=0,brown=0;
        for(int y=58;y<96;y+=3)for(int x=492;x<705;x+=3) {
            int c=pixels.getPixel(x,y),r=c>>16&255,g=c>>8&255,b=c&255;
            if(r>225 && g>225 && b>225)white++;
            else if(shadow(r,g,b))brown++;
            if(white>=48 && brown>=6)return true;
        }
        return false;
    }
    static int identify(String network,String loading) {
        if (network!=null && network.matches("(?i)Connecting[.]*")) return NET;
        if (loading!=null && loading.matches("(?i)Now\\s*Loading[.]*")) return LOAD;
        return 0;
    }
    static String label(int type) {return type==NET ? "游戏联网中" : "游戏加载中";}
    boolean active() {return start>=0;}
    String label() {return meter==null ? label(kind) : meter.label();}
    void seen(int value,long now) {
        seen(value,now,null);
    }
    void seen(int value,long now,DailyLoading.Reading progress) {
        if (start<0) start=now;
        kind=value;
        notice="";
        meter=progress;
        if (meter!=null) loading.observe(meter,now);
    }
    void resume(long now) {
        if (start>=0) spent=Math.min(CAP,spent+Math.max(0,now-start));
        start=-1;
    }
    long elapsed(long began,long now) {
        long extra=spent+(start>=0 ? Math.max(0,now-start) : 0);
        return Math.max(0,now-loading.since(began)-Math.min(CAP,extra));
    }
    boolean stalled(long began,long now) {return active() && now-loading.since(began)>=120000;}
    boolean downloading(long began,long now) {return loading.extended(began,now);}
    void reset() {
        start=-1;spent=0;kind=0;notice="";noticeAt=-1;
        meter=null;loading.reset();
    }
}
