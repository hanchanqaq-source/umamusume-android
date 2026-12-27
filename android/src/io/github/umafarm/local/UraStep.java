package io.github.umafarm.local;

final class UraStep {
    static final int TAP=1,SWIPE=2,WAIT=3,STOP=4,DONE=5;
    final int kind,x,y,x2,y2,duration,delay,hold;
    final String msg;
    final boolean submit;
    private UraStep(int kind,int x,int y,int x2,int y2,int duration,String msg,int delay) {
        this(kind,x,y,x2,y2,duration,msg,delay,false);
    }
    private UraStep(int kind,int x,int y,int x2,int y2,int duration,String msg,int delay,boolean submit) {
        this(kind,x,y,x2,y2,duration,msg,delay,submit,0);
    }
    private UraStep(int kind,int x,int y,int x2,int y2,int duration,String msg,int delay,boolean submit,int hold) {
        this.hold=hold;
        this.submit=submit;
        this.kind=kind;this.x=x;this.y=y;this.x2=x2;this.y2=y2;
        this.duration=duration;this.msg=msg;this.delay=delay;
    }
    static UraStep tap(int x,int y,String msg,int delay) {
        return new UraStep(TAP,x,y,x,y,95,msg,delay);
    }
    static UraStep inspectParent(int x,int y,String msg) {
        return new UraStep(TAP,x,y,x,y,850,msg,900);
    }
    static UraStep scrollParents(int shift,String msg) {
        if(shift==0 || shift==Integer.MIN_VALUE)throw new IllegalArgumentException();
        boolean far=Math.abs(shift)>=920;
        int from=shift>0?947:718;
        int distance=far?229:Math.min(195,Math.max(74,Math.abs(shift)));
        int to=from-(shift>0?distance:-distance);
        // Use inertia only far from the target. Stop small corrections under
        // the same pointer, then require stationary scores and thumb again.
        return new UraStep(SWIPE,355,from,355,to,far?155:505,msg,far?3000:610,false,far?0:485);
    }
    static UraStep displayToggle(int x,String msg) {
        return new UraStep(TAP,x,988,x,988,155,msg,1030);
    }
    UraStep opening() {
        if(kind!=TAP)return this;
        return new UraStep(kind,x,y,x2,y2,duration,msg,delay,true);
    }
    static UraStep swipe(int x,int y,int x2,int y2,int duration,String msg,int delay) {
        return new UraStep(SWIPE,x,y,x2,y2,duration,msg,delay);
    }
    // The usable row centres span y=512..944. Keep at least one full row in
    // common even on an exact 292 px drag. Release on the same finger.
    static UraStep skillScroll(boolean down,String message) {
        int from=down?904:612,to=down?612:904;
        // Stop under the same pointer before release. A short hold left the
        // text drifting after the thumb had already stopped on long lists.
        return new UraStep(SWIPE,322,from,322,to,500,message,335,false,485);
    }
    static UraStep waitFor(String msg,int delay) {return new UraStep(WAIT,0,0,0,0,0,msg,delay);}
    static UraStep stop(String msg) {return new UraStep(STOP,0,0,0,0,0,msg,0);}
    static UraStep done(String msg) {return new UraStep(DONE,0,0,0,0,0,msg,0);}
}
