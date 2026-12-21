package io.github.umafarm.local;

/** A pause before the first job. No screenshots, taps or login decisions here. */
final class DailyLogin {
    static final int MISSING=0, GAME_WINDOW=1, OTHER=2;
    static final int WAIT=0, RESUME=1, STOP=2, TIMEOUT=3, SWITCH_SOURCE=4;
    private boolean switched;
    private long overlapSince;
    private int overlapped=-1;
    private int original,main=-1,login=-1,candidate=-1;
    private long began,missingSince=-1,stableSince;
    void begin(int id,long now) {
        original=id;
        began=now;
        main=login=candidate=overlapped=-1;
        switched=false;
        missingSince=-1;
    }
    static boolean signIn(String name) {
        return "com.gs.android.menu.contracts.PreLoginContractsActivity".equals(name) ||
               "com.gs.android.accountloginlib.activity.CacheLoginActivity".equals(name) ||
               "com.gs.android.menu.WelcomeActivity".equals(name);
    }
    // Called only for TYPE_WINDOW_STATE_CHANGED events of the game package.
    boolean window(String name,int id) {
        if (signIn(name)) {
            candidate=main=overlapped=-1;
            login=id;
            return true;
        }
        if (id>=0 && ("jp.co.cygames.umamusume_activity.UmamusumeActivity".equals(name) ||
                name.matches("com[.]buma[.]appiconchanger[.]UmamusumeActivityAlias[0-9]*"))) {
            main=id;
            login=-1;
        }
        return false;
    }
    boolean mayRead(int id) {
        return id>=0 && id!=login && (id==original || id==main);
    }
    // A possible duplicate surface is a reason to release our own projection,
    // never a reason to look through an obstruction or authorize a gesture.
    static boolean sameSurface(CharSequence title,CharSequence other,boolean application,
                               boolean full,boolean focused,boolean active) {
        return application && full && !focused && !active && title!=null && other!=null &&
                !title.toString().trim().isEmpty() && title.toString().contentEquals(other);
    }
    int poll(long now,int owner,int id,boolean clear) {
        return poll(now,owner,id,clear,false);
    }
    int poll(long now,int owner,int id,boolean clear,boolean duplicate) {
        if (owner==OTHER) return STOP;
        if (now-began>=90000) return TIMEOUT;
        if (owner!=GAME_WINDOW || !mayRead(id) || !duplicate || clear) overlapped=-1;
        if (owner==MISSING) {
            candidate=-1;
            if (missingSince<0) missingSince=now;
            return now-missingSince>=1800 ? STOP : WAIT;
        }
        missingSince=-1;
        if (owner!=GAME_WINDOW || !clear || duplicate || !mayRead(id)) {
            candidate=-1;
            if (owner==GAME_WINDOW && mayRead(id) && duplicate && !clear && !switched) {
                if (overlapped!=id) {overlapped=id;overlapSince=now;}
                if (now-overlapSince>=1800) {
                    switched=true;
                    return SWITCH_SOURCE;
                }
            }
            return WAIT;
        }
        // The switch between two login activities can expose the game for a few hundred ms.
        if (candidate!=id) {candidate=id;stableSince=now;}
        return now-stableSince>=1200 ? RESUME : WAIT;
    }
}
