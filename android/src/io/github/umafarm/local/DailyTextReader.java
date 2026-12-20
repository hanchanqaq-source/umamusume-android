package io.github.umafarm.local;

import android.graphics.Bitmap;
import java.util.ArrayList;
import java.util.List;

/** Find dark text on light panels. Never used to locate a gesture. */
final class DailyTextReader {
    static String read(Bitmap image,Ocr ocr,boolean tasks,boolean special) throws Exception {
        int[] rgb=new int[720*1280];
        image.getPixels(rgb,0,720,0,0,720,1280);
        List<String> lines=new ArrayList<>();
        int calls=0;
        for (int left : new int[]{145,48,245}) {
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
                    if (last-start>=13 && last-start<=39) {
                        int l=665,r=0;
                        for (int v=start;v<=last;v++) for (int u=left;u<665;u++) {
                            int c=rgb[v*720+u];
                            if ((c>>>8&255)<142 && (c&255)<158 && (c>>>16&255)<178) {
                                l=Math.min(l,u); r=Math.max(r,u);
                            }
                        }
                        if (r-l>=39) {
                            String text=ocr.readEvent(image,l-4,start-4,r+5,last+5);
                            if (!text.isEmpty()) lines.add(text);
                            if (++calls>=35) return DailyText.find(lines,tasks,special);
                        }
                    }
                    start=-1;
                }
            }
        }
        return DailyText.find(lines,tasks,special);
    }
}
