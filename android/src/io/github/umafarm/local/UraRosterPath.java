package io.github.umafarm.local;

/** Only proposes a direction. Never predicts which portrait is at a position. */
final class UraRosterPath {
    private int last=-1, moves;
    private boolean topSeen,bottomSeen,up;

    // Progress in thousandths, with three pixels of tolerance at each end.
    static int position(int top,int height) {
        if(top<655 || height<12 || height>290 || top+height>1009)return -1;
        if(top<=658)return 0;
        if(top+height>=1006)return 1000;
        return 1000*(top-655)/(354-height);
    }
    int count(){return moves;}
    int next(int pos) {
        if(pos<0 || pos>1000 || pos==last || moves>=19)return 0;
        topSeen|=pos==0;
        bottomSeen|=pos==1000;
        if(topSeen && bottomSeen)return 0;
        if(moves==0)up=pos<500;
        if(topSeen)up=false;
        if(bottomSeen)up=true;
        last=pos;
        moves++;
        return up?-1:1;
    }
}
