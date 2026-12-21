package io.github.umafarm.local;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Collections;

/** PP-OCRv4 detection is lazy and only used after fast screen readers miss. */
final class TextDetector implements AutoCloseable {
    private static final int W=448,H=800,N=W*H;
    private final OrtEnvironment env=OrtEnvironment.getEnvironment();
    private final OrtSession session;
    private final int[] data=new int[N];
    private final float[] map=new float[N];
    private final FloatBuffer in=Ocr.floats(3*N),out=Ocr.floats(N);
    TextDetector(Context c) throws Exception {session=Ocr.load(c.getAssets(),"ocr/det.onnx");}

    DailyRecovery inspect(Bitmap frame,Ocr reader,boolean stopLeft) throws Exception {
        Bitmap small=Bitmap.createScaledBitmap(frame,W,H,true);
        small.getPixels(data,0,W,0,0,W,H);
        if(small!=frame) small.recycle();
        in.clear();out.clear();
        for (int shift=0;shift<=16;shift+=8) for (int c:data) in.put(((c>>shift)&255)/127.5f-1f);
        in.flip();
        try (OnnxTensor pixels=OnnxTensor.createTensor(env,in,new long[]{1,3,H,W});
             OnnxTensor scores=OnnxTensor.createTensor(env,out,new long[]{1,1,H,W});
             OrtSession.Result ignored=session.run(Collections.singletonMap(session.getInputNames().iterator().next(),pixels),
                     Collections.singletonMap(session.getOutputNames().iterator().next(),scores))) {
            out.get(map);
        }
        DailyRecovery found=new DailyRecovery();
        ArrayList<Rect> lines=regions(stopLeft);
        // Prefer centered dialog titles and buttons. Ignore the stop-overlay area.
        lines.sort((a,b)->Integer.compare(priority(a),priority(b)));
        for(int i=0;i<Math.min(lines.size(),14);i++) {
            Rect line=lines.get(i);
            String text=reader.read(frame,line.left,line.top,line.right,line.bottom);
            found.add(text,line.centerX(),line.centerY());
        }
        return found;
    }
    private int priority(Rect r) {
        return Math.abs(r.centerX()-360)+(r.centerY()>460 && r.centerY()<740 ? 145 : 0);
    }

    // Android UI text is horizontal. Convert contiguous output pixels into line crops.
    private ArrayList<Rect> regions(boolean stopLeft) {
        ArrayList<Rect> result=new ArrayList<>();
        for(int start=0;start<N;start++) {
            if (!(map[start]>.30f)) continue;
            int count=1,l=W,r=0,t=H,b=0;
            data[0]=start;map[start]=0;
            for(int j=0;j<count;j++) {
                int pt=data[j],x=pt%W,y=pt/W;
                l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y);
                for(int v=Math.max(0,y-1);v<=Math.min(H-1,y+1);v++)
                    for(int u=Math.max(0,x-1);u<=Math.min(W-1,x+1);u++) {
                        int k=v*W+u;
                        if(map[k]>.30f) {map[k]=0;data[count++]=k;}
                    }
            }
            int h=b-t+1,w=r-l+1,p=h/2;
            if (h<5 || h>46 || w<11 || w*10<11*h || w>20*h || count<40) continue;
            Rect line=new Rect(Math.max(0,(l-p)*720/W),Math.max(0,(t-p)*1280/H),
                    Math.min(720,(r+1+p)*720/W),Math.min(1280,(b+1+p)*1280/H));
            if (DailyFrames.overlapsStop(stopLeft,line.left,line.top,line.right,line.bottom)) continue;
            result.add(line);
        }
        return result;
    }
    @Override public void close() throws OrtException {session.close();}
}
