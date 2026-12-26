package io.github.umafarm.local;

/** Screen-free pause during sign-in or a foreground transition. */
final class DailyLogin {
    static final int MISSING=0, GAME_WINDOW=1, OTHER=2;
    static final int WAIT=0, RESUME=1, STOP=2, TIMEOUT=3, OVERLAP_TIMEOUT=4;
    static final int HELPER=3, REOPEN=5, EXHAUSTED=6;
    // One budget for an entire daily run. A disappearing game window alone
    // is not proof of an exit. Wait for a stable return to our own activity.
    static final class ReturnGate {
        private long lost=-1,helperSince=-1,sentAt=-1;
        private int attempts;
        int poll(long now,int owner) {
            if (owner==GAME_WINDOW) {lost=helperSince=-1;return RESUME;}
            if (owner!=HELPER && owner!=MISSING) return STOP;
            if (sentAt>=0) return now-sentAt>=15000 ? TIMEOUT : WAIT;
            if (lost<0) lost=now;
            if (now-lost>=8500) return STOP;
            if (owner!=HELPER) {helperSince=-1;return WAIT;}
            if (helperSince<0) helperSince=now;
            if (now-helperSince<2400) return WAIT;
            return attempts<2 ? REOPEN : EXHAUSTED;
        }
        void sent(long now) {attempts++;sentAt=now;}
        boolean launching() {return sentAt>=0;}
        int attempts() {return attempts;}
        void resumed() {sentAt=lost=helperSince=-1;}
    }
    static boolean verifiedTwin(boolean shared,boolean sameSurface,boolean sameGame,boolean notSigningIn) {
        return shared && sameSurface && sameGame && notSigningIn;
    }
    // The task id is not part of the public window API on all supported versions.
    // Only use a positive, unambiguous id from both system descriptions as corroboration.
    private static int task(String s) {
        if (s==null) return -1;
        if(!s.contains(", type=TYPE_APPLICATION")) return -1;
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(", taskId=([0-9]{1,9})(?=,|\\])").matcher(s);
        if (!m.find()) return -1;
        int n=Integer.parseInt(m.group(1));
        return m.find() ? -1 : n;
    }
    static boolean sameTask(String app,String other) {
        int n=task(app);
        return n>0 && n==task(other);
    }
    // MuMu can retain a destroyed welcome window in the system list, even
    // after the service's own cache is cleared. Never delete an account ID
    // or treat an empty list / window removal event as a successful login.
    static final class Refresh {
        private long since=-1;
        private int attempts;
        void interrupted() {since=-1;}
        void reset() {interrupted();attempts=0;}
        boolean due(long now,boolean overlap) {
            if (!overlap) {since=-1;return false;}
            if (since<0 || now<since) {since=now;return false;}
            if (attempts>=4 || now-since<(1500L<<attempts)) return false;
            attempts++;
            since=now;
            return true;
        }
        int attempts() {return attempts;}
        boolean cycleOutput() {return attempts==2 || attempts==4;}
        // A no-op setServiceInfo does not restart the system window observer.
        // Restore synchronously, even if updating the service throws. Never
        // run a window check or yield to the event loop between these calls.
        boolean relist(int flags,int interactive,java.util.function.IntConsumer apply,
                       java.util.function.BooleanSupplier subscribed) {
            if ((flags & interactive)==0) return false;
            try {apply.accept(flags & ~interactive);}
            finally {
                // A failed or ignored second IPC must not leave window retrieval
                // switched off for later runs. Retry only the original settings.
                boolean restored=false;
                try {
                    apply.accept(flags);
                    restored=subscribed.getAsBoolean();
                } catch (RuntimeException transientFailure) { /* retry below */ }
                if (!restored) {
                    apply.accept(flags);
                    if (!subscribed.getAsBoolean()) throw new IllegalStateException("window list unavailable");
                }
            }
            return true;
        }
    }
    final Refresh refresh=new Refresh();
    static boolean mirrorCandidate(boolean shared,boolean restored,boolean signed,boolean task,
                                   boolean rootAbsent,boolean gameRoot,boolean pointsToMain) {
        return shared && restored && signed && task && (rootAbsent || gameRoot && pointsToMain);
    }
    static final class Mirror {
        private int active=-1,shadow=-1;
        private long since;
        void reset(){active=shadow=-1;}
        boolean accept(long now,int game,int other) {
            if (game<0 || other<0 || game==other) {reset();return false;}
            if (active!=game || shadow!=other) {
                active=game;shadow=other;since=now;return false;
            }
            return now-since>=2400;
        }
    }
    private final java.util.Set<Integer> accountIds=new java.util.HashSet<>();
    boolean accountWindow(int id) {return id>=0 && accountIds.contains(id);}
    private int original,main=-1,login=-1,candidate=-1;
    private long began,missingSince=-1,stableSince;
    void begin(int id,long now) {
        accountIds.clear();
        refresh.reset();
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
            if(id>=0)accountIds.add(id);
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
        return id>=0 && id!=login && !accountWindow(id) && (id==original || id==main);
    }
    void interrupted() {candidate=-1;refresh.interrupted();}
    // Diagnose a persistent duplicate separately. It never authorizes input.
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
        if (now-began>=90000) return duplicate && !clear ? OVERLAP_TIMEOUT : TIMEOUT;
        if (owner==MISSING) {
            candidate=-1;
            if (missingSince<0) missingSince=now;
            return now-missingSince>=1800 ? STOP : WAIT;
        }
        missingSince=-1;
        if (owner!=GAME_WINDOW || !clear || duplicate || !mayRead(id)) {
            candidate=-1;
            return WAIT;
        }
        // The switch between two login activities can expose the game for a few hundred ms.
        if (candidate!=id) {candidate=id;stableSince=now;}
        return now-stableSince>=1200 ? RESUME : WAIT;
    }
}
