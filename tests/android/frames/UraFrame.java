package io.github.umafarm.local;

/** JVM frame source, compiled only in the isolated frame-test invocation. */
abstract class UraFrame {
    final UraFrame b=this;
    long now;
    abstract int pixel(int x,int y);
    abstract String text(int l,int t,int r,int bottom);
    String alt(int l,int t,int r,int bottom) {return text(l,t,r,bottom);}
    void getPixels(int[] data,int offset,int stride,int x,int y,int w,int h) {
        for(int j=0;j<h;j++)for(int i=0;i<w;i++)data[offset+j*stride+i]=pixel(x+i,y+j);
    }
    boolean green(int x,int y) {
        int c=pixel(x,y),g=c>>8&255;
        return g>=140 && g>(c>>16&255)+17 && g>(c&255)+65;
    }
}
