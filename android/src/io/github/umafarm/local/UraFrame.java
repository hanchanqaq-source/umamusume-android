package io.github.umafarm.local;

import android.content.Context;
import android.graphics.Bitmap;
import java.io.*;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.Map;

final class UraFrame {
    final Context context;
    final Bitmap b;
    final Ocr ocr;
    final long now;
    // Only time out outstanding responses on this clock. Never validate a frame with it.
    final long receiptTime;
    private final Map<String,byte[]> patches;
    private final boolean finalTuningDone;
    UraFrame(Context context,Bitmap b,Ocr ocr,long now,Map<String,byte[]> patches) {
        this(context,b,ocr,now,patches,false);
    }
    UraFrame(Context context,Bitmap b,Ocr ocr,long now,Map<String,byte[]> patches,boolean finalTuningDone) {
        this(context,b,ocr,now,patches,finalTuningDone,now);
    }
    UraFrame(Context context,Bitmap b,Ocr ocr,long now,Map<String,byte[]> patches,boolean finalTuningDone,long receiptTime) {
        this.receiptTime=receiptTime;
        this.context=context;this.b=b;this.ocr=ocr;this.now=now;this.patches=patches;
        this.finalTuningDone=finalTuningDone;
    }
    int pixel(int x,int y) {return b.getPixel(x,y);}
    private static String clean(String s) {
        return s==null?"":Normalizer.normalize(s,Normalizer.Form.NFKC).replaceAll("\\s+","");
    }
    String text(int x,int y,int r,int t) throws Exception {return clean(ocr.readCaption(b,x,y,r,t));}
    String wide(int x,int y,int r,int t) throws Exception {return clean(ocr.readWideCaption(b,x,y,r,t));}
    String alt(int x,int y,int r,int t) throws Exception {return clean(ocr.read(b,x,y,r,t));}

    // Races, training and skill windows share one clock observation per frame.
    private TrainingHud.Clock clock;
    boolean finalTuningDone() {return finalTuningDone;}
    TrainingHud.Clock ugeClock() throws Exception {
        if(clock==null) {
            if(finalTuningDone) {
                clock=TrainingHud.finals(text(28,134,137,181),text(163,82,227,118),
                        text(153,34,373,67),text(230,73,603,103))?
                        TrainingHud.Clock.FINALS:TrainingHud.Clock.NONE;
            } else {
                String upper=text(35,139,145,161);
                clock=TrainingHud.clock(upper,"回合結束後".equals(upper)?text(25,156,146,185):"");
            }
        }
        return clock;
    }

    // Optional device-local 2px colour samples. Missing samples always fail closed.
    static Map<String,byte[]> load(Context context) {
        Map<String,byte[]> out=new HashMap<>();
        File dir=context.getExternalFilesDir(null);
        if (dir==null) return out;
        try (DataInputStream in=new DataInputStream(new BufferedInputStream(
                new FileInputStream(new File(dir,"ura-colors.bin"))))) {
            if(in.readInt()!=0x55524131) return out;
            int count=in.readUnsignedShort();
            if (count>100) return out;
            for(int j=0;j<count;j++) {
                String key=in.readUTF();
                int size=in.readInt();
                if(size<1 || size>65536) throw new IOException();
                byte[] raw=new byte[size];
                in.readFully(raw);
                out.put(key,raw);
            }
        } catch(IOException ignored) {out.clear();}
        return out;
    }
    double diff(String key,int x,int y,int r,int t) {
        byte[] raw=patches.get(key+"_"+x+"_"+y+"_"+r+"_"+t);
        if(raw==null || raw.length!=((r-x+1)/2)*((t-y+1)/2)*3) return 1;
        int n=0,bad=0;
        for (int j=y;j<t;j+=2) for(int i=x;i<r;i+=2) {
            int c=pixel(i,j);
            if (Math.abs((c>>16&255)-(raw[n]&255))>34 ||
                    Math.abs((c>>8&255)-(raw[n+1]&255))>34 ||
                    Math.abs((c&255)-(raw[n+2]&255))>34) bad++;
            n+=3;
        }
        return 3.0*bad/n;
    }
    boolean green(int x,int y) {
        int c=pixel(x,y),g=c>>8&255;
        return g>=140 && g>(c>>16&255)+17 && g>(c&255)+65;
    }
}
