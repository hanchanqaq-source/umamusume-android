package io.github.umafarm.local;

/** The same 46 x 45 check area appears in sales and the inheritance dialog.
 *  In the off state there is still a visible grey check. Missing is not off. */
final class GameTick {
    static final int WIDTH=46, HEIGHT=45;
    enum State { UNKNOWN, OFF, ON }
    static State read(int[] data) {
        if(data==null || data.length!=WIDTH*HEIGHT)return State.UNKNOWN;
        int active=0, neutral=0, white=0;
        for(int pixel:data) {
            if(pixel>>>24!=255)return State.UNKNOWN;
            int r=pixel>>16&255,g=pixel>>8&255,b=pixel&255;
            if(g>165 && g-r>25 && g-b>40)active++;
            if(Math.abs(r-g)<8 && Math.abs(r-b)<14)neutral++;
            if(r>=222 && g>=222 && b>=222)white++;
        }
        if(white<=1450 || white>=1810)return State.UNKNOWN;
        if(active>340 && active<480)return State.ON;
        return active==0 && neutral>=2050?State.OFF:State.UNKNOWN;
    }
}
