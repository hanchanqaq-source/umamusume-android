package io.github.umafarm.local;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

/** Find dark text on light panels. Never used to locate a gesture. */
final class DailyTextReader {
    static String read(Bitmap image,Ocr ocr,boolean tasks,boolean special) throws Exception {
        if (tasks) {
            if (MissionCards.tab(image,ocr)==1) return MissionCards.read(image,ocr,true,special);
            if (MissionCards.detail(image,ocr)) return MissionCards.read(image,ocr,false,special);
        }
        return DailyText.find(lines(image,ocr),tasks,special);
    }

    static List<String> lines(Bitmap image,Ocr ocr) throws Exception {
        return lines(image,ocr,"",false);
    }

    static List<String> lines(Bitmap image,Ocr ocr,String target,boolean races) throws Exception {
        PrintedLabel labels=races || !target.isEmpty() ? new PrintedLabel(target,races) : null;
        boolean[] known=new boolean[1280];
        int[] rgb=new int[720*1280];
        image.getPixels(rgb,0,720,0,0,720,1280);
        List<String> lines=new ArrayList<>();
        int calls=0;
        for (int left : new int[]{48,145,245}) {
            int start=-1,last=0;
            for (int y=105;y<1165;y++) {
                int ink=0,light=0;
                for (int x=left;x<665;x++) {
                    int c=rgb[y*720+x], green=(c>>>8)&255;
                    if (green>200) light++;
                    if (green<142 && (c&255)<158 && (c>>>16&255)<178) ink++;
                }
                if (ink>=4 && light>(665-left)/2) {
                    if (start<0) start=y;
                    last=y;
                } else if (start>=0 && y-last>=3) {
                    if (!known[last] && last-start>=13 && last-start<=39) {
                        int l=665,r=0;
                        for (int v=start;v<=last;v++) for (int u=left;u<665;u++) {
                            int c=rgb[v*720+u];
                            if ((c>>>8&255)<142 && (c&255)<158 && (c>>>16&255)<178) {
                                l=Math.min(l,u); r=Math.max(r,u);
                            }
                        }
                        if (r-l>=39) {
                            String text=left==48 && labels!=null ? labels.match(rgb,l,start,r-l+1,last-start+1) : "";
                            if (text.isEmpty()) text=ocr.readEvent(image,l-4,start-4,r+5,last+5);
                            else known[last]=true;
                            if (!text.isEmpty()) lines.add(text);
                            if (++calls>=35) return lines;
                        }
                    }
                    start=-1;
                }
            }
        }
        return lines;
    }
}
