package io.github.umafarm.local;

/** A pause before the first job. No screenshots, taps or login decisions here. */
final class DailyLogin {
    static final int MISSING=0, GAME_WINDOW=1, OTHER=2;
    static final int WAIT=0, RESUME=1, STOP=2, TIMEOUT=3;
    private int original,main=-1,login=-1,candidate=-1;
    private long began,missingSince=-1,stableSince;
    void begin(int id,long now) {
        original=id;
        began=now;
        main=login=candidate=-1;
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
            candidate=main=-1;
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
    int poll(long now,int owner,int id,boolean clear) {
        if (owner==OTHER) return STOP;
        if (now-began>=90000) return TIMEOUT;
        if (owner==MISSING) {
            candidate=-1;
            if (missingSince<0) missingSince=now;
            return now-missingSince>=1800 ? STOP : WAIT;
        }
        missingSince=-1;
        if (owner!=GAME_WINDOW || !clear || !mayRead(id)) {
            candidate=-1;
            return WAIT;
        }
        // The switch between two login activities can expose the game for a few hundred ms.
        if (candidate!=id) {candidate=id;stableSince=now;}
        return now-stableSince>=1200 ? RESUME : WAIT;
    }
}
