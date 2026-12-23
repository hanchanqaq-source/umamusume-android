package io.github.umafarm.local;

import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Compare a planned trajectory with the last observed progression. */
final class UraChart extends View {
    private final float dp;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ArrayList<int[]> previous=new ArrayList<>();
    private int stat=1;
    private boolean settled;
    private UraPolicy automatic,current;
    private static final Pattern FRAME=Pattern.compile(
            "(?:训练 [速耐力毅智]|休息) \\d+% \\[([0-9, ]+)\\]");
    private static final Pattern LAST=Pattern.compile("速耐力毅智 (\\d+(?:/\\d+){4})");

    UraChart(MainActivity host) {
        super(host);
        dp=getResources().getDisplayMetrics().density;
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
    }

    void history(String trace) {
        previous.clear();
        int[] end=null;
        for(String line:trace.split("\n")) {
            Matcher m=FRAME.matcher(line);
            if(m.find()) {
                int[] frame=values(m.group(1),", *");
                if(frame!=null) previous.add(frame);
            } else if(end==null) {
                Matcher last=LAST.matcher(line);
                if(last.find()) end=values(last.group(1),"/");
            }
        }
        settled=end!=null && !previous.isEmpty();
        if(settled) previous.add(end);
    }

    private static int[] values(String s,String separator) {
        String[] cells=s.split(separator);
        if(cells.length!=5) return null;
        int[] v=new int[5];
        for(int i=0;i<5;i++) {
            if(!cells[i].matches("[0-9]{1,4}")) return null;
            v[i]=Integer.parseInt(cells[i]);
        }
        return v;
    }

    int last() {return previous.size()<2?-1:previous.get(previous.size()-1)[stat];}
    String lastLabel() {return (settled?"上局结算 ":"上局末次观测 ")+last();}
    void plot(int stat,UraPolicy automatic,UraPolicy current) {
        this.stat=stat;this.automatic=automatic;this.current=current;
        setContentDescription("开局到结算的目标。中期 "+current.target(stat,50)+"，最终 "+
                current.goal(stat)+(last()<0?"":"，"+lastLabel()));
        invalidate();
    }

    private void line(Canvas canvas,Path path,int color,float width,boolean dotted) {
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp*width);pen.setColor(color);
        if(dotted) pen.setPathEffect(new DashPathEffect(new float[]{5*dp,4*dp},0));
        canvas.drawPath(path,pen);
        pen.setPathEffect(null);
    }

    @Override protected void onDraw(Canvas c) {
        super.onDraw(c);
        if(current==null) return;
        float left=38*dp,top=12*dp,bottom=getHeight()-26*dp,right=getWidth()-15*dp;
        int max=Math.max(automatic.goal(stat),current.goal(stat));
        for(int[] row:previous) max=Math.max(max,row[stat]);
        max=((max+199)/200)*200;
        float height=bottom-top,width=right-left;
        pen.setTextSize(11*dp);
        pen.setStyle(Paint.Style.FILL);
        for(int i=0;i<=2;i++) {
            float y=bottom-height*i/2;
            pen.setColor(0xffdbe6df);pen.setStrokeWidth(dp);
            c.drawLine(left,y,right,y,pen);
            pen.setTextAlign(Paint.Align.RIGHT);pen.setColor(MainActivity.MUTED);
            c.drawText(""+(max*i/2),left-6*dp,y+4*dp,pen);
            pen.setTextAlign(Paint.Align.CENTER);
            c.drawText(new String[]{"开局","中期","结算"}[i],left+width*i/2,bottom+19*dp,pen);
        }
        Path path=new Path();
        if(previous.size()>1) {
            int span=settled?previous.size()-1:Math.max(66,previous.size());
            for(int i=0;i<previous.size();i++) {
                float x=left+width*i/span,y=bottom-height*previous.get(i)[stat]/max;
                if(i==0) path.moveTo(x,y);else path.lineTo(x,y);
            }
            line(c,path,0xffbf791f,1.9f,false);
        }
        for(int k=0;k<2;k++) {
            UraPolicy p=k==0?automatic:current;
            path.reset();
            for(int j=0;j<=100;j+=5) {
                float x=left+width*j/100,y=bottom-height*p.target(stat,j)/max;
                if(j==0) path.moveTo(x,y);else path.lineTo(x,y);
            }
            line(c,path,k==0?0xff819795:MainActivity.GREEN,k==0?2:2.7f,k==0);
        }
        pen.setStyle(Paint.Style.FILL);
        for(int j=0;j<=100;j+=50)
            c.drawCircle(left+width*j/100,bottom-height*current.target(stat,j)/max,3.5f*dp,pen);
    }
}
