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
        return middle(p,1160);
    }
    private static boolean middle(Pixels p,int first) {
        for(int y=first;y<=first+36;y+=12) {
            if(!green(p.get(248,y)) || !green(p.get(451,y))
                    || green(p.get(168,y)) || green(p.get(545,y)))return false;
        }
        return true;
    }
    private static boolean matchesScore(String value,String score) {
        return value!=null && value.matches("(?:[1-9][0-9]{0,2},[0-9]{3}|[1-9][0-9]{2,5})")
                && score.equals(value.replace(",",""));
    }
    // The last personal milestone puts a white close-only dialog OVER the
    // progress bands. Match both sides of its single outlined button.
    static boolean completed(Pixels p,Caption c) throws Exception {
        if(!green(p.get(43,422)) || !green(p.get(667,422)))return false;
        for(int y:new int[]{811,834,857}) {
            for(int x:new int[]{219,500}) {
                int v=p.get(x,y);
                if((v>>16&255)>190 || (v>>8&255)>190 || (v&255)>206)return false;
            }
            for(int x:new int[]{140,250,470,575}) {
                int v=p.get(x,y);
                if((v>>16&255)<215 || (v>>8&255)<215 || (v&255)<215)return false;
            }
        }
        return "達成報酬制霸!".equals(c.read(85,344,630,446)) &&
                "已獲得所有活動個人報酬!".equals(c.read(182,712,533,765)) &&
                "關閉".equals(c.read(277,794,439,870));
    }
    // The scenario reward grid moves the heading up. The counter animates,
    // so match this run's final score in two crops before confirming a frame.
    static boolean scenario(Pixels p,Caption c,String score) throws Exception {
        return score!=null && score.matches("[1-9][0-9]{2,5}") && middle(p,1092) &&
                "繼續".equals(c.read(306,1090,419,1130)) &&
                "劇本紀錄更新!".equals(c.read(144,165,579,255)) &&
                "評價分數".equals(c.read(199,296,311,352)) &&
                "獲得報酬".equals(c.read(290,383,427,423)) &&
                matchesScore(c.read(339,290,529,356),score) && matchesScore(c.read(348,287,528,352),score);
    }
    // A new personal best may follow the details sheet. The score seen in
    // this run, not simply a button with the word "continue", identifies it.
    static boolean career(Pixels p,Caption c,String score) throws Exception {
        if(score==null || !score.matches("[1-9][0-9]{2,5}") || !middle(p,1092))return false;
        if(!"繼續".equals(c.read(306,1090,419,1130)) ||
                !"歷代評價分數".equals(c.read(151,180,564,269)) ||
                !"更新!".equals(c.read(361,277,577,383)))return false;
        for(int dy:new int[]{0,156,312}) {
            String value=c.read(467,480+dy,652,558+dy);
            if(matchesScore(value,score) &&
                    "評價分數".equals(c.read(334,489+dy,469,546+dy)))return true;
        }
        return false;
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
