package io.github.umafarm.local;

import java.util.HashSet;
import java.util.Set;

/** After the run's details only. A time-limited reward has progress bands
 * inside a results sheet. Never treat the campaign artwork as a button. */
final class UraExtraReward {
    interface Pixels {int get(int x,int y);}
    interface Caption {String read(int x,int y,int r,int b) throws Exception;}
    private final Set<String> seen=new HashSet<>();
    private String prior="";
    private long observed;

    private static boolean green(int p) {
        int r=p>>16&255,g=p>>8&255,b=p&255;
        return r>=80 && r<180 && g>166 && g-r>23 && b<79;
    }
    private static boolean line(Pixels p,int y) {
        return green(p.get(415,y)) && green(p.get(520,y)) && green(p.get(630,y));
    }
    // An exact centre button, separated from either side. A second
    // green action or off-centre pair is never accepted.
    private static boolean middle(Pixels p) {
        for(int y=1160;y<=1196;y+=12) {
            if(!green(p.get(248,y)) || !green(p.get(451,y))
                    || green(p.get(168,y)) || green(p.get(545,y)))return false;
        }
        return true;
    }
    private static boolean safe(String s) {
        return s!=null && s.matches("[\\u3400-\\u9fff]{2,14}") &&
                !s.matches(".*[購购買买換换費费付消石寶宝選选領领取確認认挑戰战抽].*");
    }
    static String bands(Pixels p,Caption c) throws Exception {
        if(!middle(p))return "";
        String label="";
        int start=-1,count=0;
        for(int y=180;y<=1070;y++) {
            if(line(p,y)) {
                if(start==-1)start=y;
            } else if(start!=-1) {
                if(y-start>=17 && y-start<=32) {
                    int center=(start+y)/2;
                    String s=c.read(36,center-19,253,center+16);
                    if(!safe(s))return "";
                    if(count++==0)label=s;
                    else if(!label.equals(s))return label;
                }
                start=-1;
            }
        }
        return "";
    }
    boolean confirm(String label,long now) {
        if(!safe(label) || seen.contains(label) || seen.size()>=4) {
            prior="";
            return false;
        }
        if(!prior.equals(label) || now<=observed || now-observed>2400) {
            prior=label;
            observed=now;
            return false;
        }
        if(now-observed<145)return false;
        prior="";
        seen.add(label);
        return true;
    }
}
