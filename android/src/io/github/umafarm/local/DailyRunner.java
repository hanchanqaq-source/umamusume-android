package io.github.umafarm.local;

import static io.github.umafarm.local.DailyChecklist.RACE;
import static io.github.umafarm.local.DailyFlow.*;

/** TW five-column race roster. A portrait tap is a preview, never race confirmation. */
final class DailyRunner {
    private DailyRunner() {}
    static int score(String text) {
        String s=normalize(text);
        if (!s.matches("[1-9][0-9]?,?[0-9]{3}")) return -1;
        return Integer.parseInt(s.replace(",",""));
    }
    private static boolean grey(int c) {
        return Math.abs((c>>16&255)-210)<=7 && Math.abs((c>>8&255)-210)<=7 && Math.abs((c&255)-210)<=7;
    }
    private static boolean bar(FrameHealth.Pixels p,int x,int y) {
        // Both edges of the score pill. Partial rows behind the sort bar are excluded.
        if (!grey(p.getPixel(x,y)) || !grey(p.getPixel(x-38,y)) || !grey(p.getPixel(x+35,y))) return false;
        for (int h=19;h<=21;h++)
            if (grey(p.getPixel(x,y+h)) && grey(p.getPixel(x-38,y+h)) && grey(p.getPixel(x+35,y+h))) return true;
        return false;
    }
    private static boolean selected(FrameHealth.Pixels p,int x,int y) {
        for (int side=-1;side<=1;side+=2) {
            int count=0;
            for (int d=50;d<=64;d+=2) for (int h=15;h<=30;h+=3) {
                int c=p.getPixel(x+side*d,y-h);
                if ((c&255)<80 && (c>>8&255)>174 && (c>>8&255)>(c>>16&255)+18) count++;
            }
            if (count<12) return false;
        }
        return true;
    }
    static Step read(DailyRace race,FrameHealth.Pixels pixels,DailyNavigation.Text text) throws Exception {
        String by=normalize(text.read(414,979,536,1009)),direction=normalize(text.read(602,978,656,1009));
        if (!"評價".equals(by) || !"降序".equals(direction)) return race.order(by,direction);
        // Require the top of the scrollbar. A later page cannot prove the highest score.
        int thumb=pixels.getPixel(700,648);
        if ((thumb>>16&255)>157 || (thumb>>8&255)>157 || (thumb&255)>175) return null;
        int[] rows=new int[2], scores=new int[10];
        int count=0,active=-1;
        for(int y=710;y<=951 && count<2;y++) {
            boolean any=false;
            for (int c=0;c<5 && !any;c++) any=bar(pixels,87+c*136,y);
            if (!any) continue;
            if (count>0 && Math.abs(y+10-rows[0]-156)>2) return null;
            rows[count]=y+10;
            for(int col=0;col<5;col++) {
                int x=87+136*col,i=count*5+col;
                if (!bar(pixels,x,y)) continue;
                scores[i]=score(text.read(x-57,y-2,x+58,y+23));
                if (selected(pixels,x,y+10)) {
                    if (active>=0) return null;
                    active=i;
                }
            }
            count++;
            y+=148;
        }
        if (count==0 || scores[0]<1000) return null;
        int previous=100000;
        for (int score:scores) if (score!=0) {
            if (score<1000 || score>previous) return null;
            previous=score;
        }
        return choose(race,scores,rows,active,normalize(text.read(539,194,578,237)),
                normalize(text.read(541,241,575,269)));
    }
    static Step choose(DailyRace race,int[] scores,int[] rows,int active,String turf,String distance) {
        if (!race.choosing() || active>=scores.length || scores.length!=rows.length*5) return null;
        if (race.candidate!=0 && (active<0 || scores[active]!=race.candidate)) return null;
        int best=-1;
        for(int i=0;i<scores.length;i++) {
            if (scores[i]<1000 || race.candidate>0 && scores[i]>race.candidate) continue;
            if (best<0 || scores[i]>scores[best] || scores[i]==scores[best] && i==active) best=i;
        }
        if (best<0) return null;
        if (best==active) {
            if (!turf.matches("[SABCDEFG]") || !distance.matches("[SABCDEFG]")) return null;
            if (turf.matches("[SA]") && distance.matches("[SA]")) return race.step(RUNNER,race.available());
            int second=-1;
            for(int i=0;i<scores.length;i++) if (scores[i]>=1000 && scores[i]<scores[best] &&
                    (second<0 || scores[i]>scores[second])) second=i;
            if (second<0) return null;
            best=second;
        }
        Step step=new Step(PICK_RUNNER,RACE,87+136*(best%5),rows[best/5]-70,scores[best],race.target);
        return race.accepts(step) ? step : null;
    }
}
