package io.github.umafarm.local;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import static io.github.umafarm.local.DailyNavigation.at;

/** Read-only TW startup meters. Only monotonic progress can renew a wait. */
final class DailyLoading {
    private static final Pattern PERCENT=Pattern.compile("([0-9]{1,3})[.]([0-9]{1,2})%");
    private static final int FILL=0xbeeb3c;
    private static final long MAX_DOWNLOAD=3*60*60*1000L;
    static final class Reading {
        final boolean download;
        final int hundredth;
        private Reading(boolean download,int hundredth) {
            this.download=download;
            this.hundredth=hundredth;
        }
        String label() {
            int fraction=hundredth%100;
            return (download ? "资料下载 " : "游戏启动 ")+hundredth/100+"."+
                    (download ? (fraction<10 ? "0" : "")+fraction : Integer.toString(fraction/10))+"%";
        }
    }
    // The download bar fades from lime into a bright white moving halo.
    private static boolean downloadFill(int c) {
        int r=c>>16&255,g=c>>8&255,b=c&255;
        return r>=170 && g>=215 && b>=35 && g>=r-10 && g>=b-10;
    }
    // Test the bright fill and dark track on opposite sides of the OCR estimate.
    private static Reading meter(FrameHealth.Pixels p,boolean download,String raw) {
        return meter(p,download,raw,download?32:130,download?688:590,download?1121:1168);
    }
    private static Reading meter(FrameHealth.Pixels p,boolean download,String raw,int left,int right,int y) {
        Matcher m=PERCENT.matcher(DailyFlow.normalize(raw));
        if (!m.matches() || m.group(2).length()!=(download ? 2 : 1)) return null;
        int value=Integer.parseInt(m.group(1))*100+Integer.parseInt(m.group(2))*(download ? 1 : 10);
        if (value>10000) return null;
        int edge=left+(right-left)*value/10000;
        int before=edge-(download ? 9 : 4),after=edge+(download ? 19 : 4);
        if (download) {
            if (before>=left+3 && !downloadFill(p.getPixel(before,y))) return null;
            if (after<=right-3 && !at(p,after,y,0x545454)) return null;
        } else {
            if (before>=left+3 && !at(p,before,y,FILL)) return null;
            if (after<=right-3) {
                int c=p.getPixel(after,y);
                if ((c>>16&255)>125 || (c>>8&255)>125 || (c&255)>125) return null;
            }
        }
        return new Reading(download,value);
    }
    // The smaller, in-career progress bar is already downloading. It
    // cannot authorize a start, retry or network prompt of any kind.
    static Reading career(FrameHealth.Pixels p,DailyNavigation.Text t) throws Exception {
        if(!at(p,29,1170,0xe6e6e6) || !at(p,347,1248,0xe6e6e6)
                || !at(p,358,1176,0xe6e6e6)
                || !t.read(23,1164,137,1203).matches("下[載载]中")
                || !t.read(26,1224,332,1253).equals("建議於連線環境良好的場所進行"))return null;
        return meter(p,true,t.read(185,1160,367,1205),33,361,1211);
    }
    static Reading read(FrameHealth.Pixels p,DailyNavigation.Text t) throws Exception {
        if ((at(p,660,1121,0x545454) || at(p,55,1121,FILL))
                && (t.read(16,1073,168,1115).matches("[資资]料下[載载]中") ||
                    t.read(19,1069,174,1110).matches("[資资]料下[載载]中"))) {
            Reading primary=meter(p,true,t.read(575,1070,693,1113));
            // A wider crop can recover a clipped leading digit without guessing it.
            return primary!=null ? primary : meter(p,true,t.read(546,1068,700,1110));
        }
        if (at(p,54,1221,0x005aad) && DailyNavigation.BLINK.equals(DailyNavigation.title(720,1280,p,t))) {
            return meter(p,false,t.read(391,1124,500,1162));
        }
        return null;
    }

    private int titleHigh=-1,downloadHigh=-1;
    private long advanced=-1,lastDownload=-1;
    boolean observe(Reading r,long captured) {
        if (captured<=advanced) return false;
        if (r.download) {
            if (r.hundredth<=downloadHigh) return false;
            downloadHigh=r.hundredth;
            lastDownload=captured;
        } else {
            if (r.hundredth<=titleHigh) return false;
            titleHigh=r.hundredth;
        }
        advanced=captured;
        return true;
    }
    long since(long began) {return Math.max(began,advanced);}
    // A long download must still be progressing. Do not prolong transactions,
    // static movies or a series of ordinary network banners.
    boolean extended(long began,long now) {
        return lastDownload>=began && now>=advanced && now-advanced<120000 && now-began<MAX_DOWNLOAD;
    }
    void reset() {titleHigh=downloadHigh=-1;advanced=lastDownload=-1;}
}
