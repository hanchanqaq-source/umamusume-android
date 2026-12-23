package io.github.umafarm.local;

final class UraStep {
    static final int TAP=1,SWIPE=2,WAIT=3,STOP=4,DONE=5;
    final int kind,x,y,x2,y2,duration,delay;
    final String msg;
    private UraStep(int kind,int x,int y,int x2,int y2,int duration,String msg,int delay) {
        this.kind=kind;this.x=x;this.y=y;this.x2=x2;this.y2=y2;
        this.duration=duration;this.msg=msg;this.delay=delay;
    }
    static UraStep tap(int x,int y,String msg,int delay) {
        return new UraStep(TAP,x,y,x,y,55,msg,delay);
    }
    static UraStep swipe(int x,int y,int x2,int y2,int duration,String msg,int delay) {
        return new UraStep(SWIPE,x,y,x2,y2,duration,msg,delay);
    }
    static UraStep waitFor(String msg,int delay) {return new UraStep(WAIT,0,0,0,0,0,msg,delay);}
    static UraStep stop(String msg) {return new UraStep(STOP,0,0,0,0,0,msg,0);}
    static UraStep done(String msg) {return new UraStep(DONE,0,0,0,0,0,msg,0);}
}
