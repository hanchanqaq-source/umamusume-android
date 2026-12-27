package io.github.umafarm.local;

/** Quality gate for fixed-size daily screens. It never authorizes a gesture. */
final class DailyFrames {
    static final int ATTEMPTS=12;
    // A small stripe inside the stop button proves the mirrored frame
    // actually contains this run's overlay on the verified game display.
    private static final int[] STRIPE={0xfff9fbfd,0xff164e5a,0xffefaa53,0xff59eabd};
    static int stripe(int i,int seed) {return STRIPE[i<4 ? i : (seed>>>(2*(i-4)))&3];}
    static boolean sameScreen(FrameHealth.Pixels pixels,int x,int y,int seed) {
        if (x<0 || y<0 || x+48>720 || y+4>1280) return false;
        for (int i=0;i<12;i++) {
            int a=pixels.getPixel(x+4*i+2,y+2),b=stripe(i,seed);
            for(int shift=0;shift<24;shift+=8)
                if (Math.abs(((a>>shift)&255)-((b>>shift)&255))>18) return false;
        }
        return true;
    }
    // Only an active and focused, package-verified game root can propose a
    // screen. Never transfer a pending action or its screenshot to another one.
    static boolean displayAllowed(int bound,int candidate,boolean routine,boolean available,
                                  boolean restricted,boolean focused,boolean active,boolean sameRoot) {
        return candidate>=0 && (bound<0 || bound==candidate) && available && !restricted &&
                (candidate==0 || routine) && focused && active && sameRoot;
    }
    // Leave both the first inventory delta and the second item clear.
    static final int STOP_Y=276, STOP_W=164, STOP_H=54, SALE_Y=248;
    // In the refill list the normal left dock covers the bottle, the right one covers Use.
    static int stopY(boolean supplying) {return supplying ? 990 : STOP_Y;}
    // Fixed 720 x 1280 game surface. Keep OCR source regions and taps outside
    // the chosen dock, including text padding and a small edge margin.
    static boolean overlapsStop(boolean left,int x0,int y0,int x1,int y1) {
        return overlapsStop(left,false,x0,y0,x1,y1);
    }
    static boolean overlapsStop(boolean left,boolean supplying,int x0,int y0,int x1,int y1) {
        int y=stopY(supplying);
        return y1>=y-4 && y0<=y+STOP_H+4 &&
                (left ? x0<=STOP_W+4 : x1>=720-STOP_W-4);
    }

    // Keep total taps for the log. Only a verified return from a race entered by
    // this run releases its own taps. Other jobs and incomplete rounds stay charged.
    static final class ArenaTaps {
        private int settled,open;
        private boolean entered;
        void delivered(boolean join) {open++;entered|=join;}
        int spent(int total) {return total-settled;}
        boolean allows(int total,int limit,boolean readingLobby) {
            int n=spent(total);
            return n<limit || n==limit && entered && readingLobby;
        }
        void result(boolean lobbyReceipt) {
            if (entered && lobbyReceipt) settled+=open;
            open=0;
            entered=false;
        }
        void reset() {settled=0;result(false);}
    }
    // Only one exploratory move while waiting on the same step. A previous
    // title-screen move must not disable recovery later in the run.
    static final class Dock {
        private boolean tried;
        boolean shouldSearch(boolean checked,boolean unknown) {return !tried && checked && unknown;}
        boolean shouldMove(boolean left,boolean needsLeft,boolean checked,boolean unknown,boolean obscured) {
            if (obscured) return true;
            if (needsLeft) return left;
            return shouldSearch(checked,unknown);
        }
        void moved() {tried=true;}
        void progress() {tried=false;}
    }

    // One budget for the current run, including the part after a shop receipt.
    // Retry reads only. A successful read never replenishes the total budget.
    static final class Recovery {
        private int consecutive,errors,reconnects;
        private long checkedHome=-1;
        int retry(Throwable error) {
            if (!(error instanceof Exception) || error instanceof SecurityException ||
                    error instanceof InterruptedException || errors>=6 || consecutive>=3) return 0;
            errors++;
            return 400 * ++consecutive;
        }
        void accepted() {consecutive=0;}
        boolean reconnect() {
            if (reconnects>=2) return false;
            reconnects++;
            return true;
        }
        boolean recheckHome(long began,long age) {
            if (age<=15000 || checkedHome==began) return false;
            checkedHome=began;
            return true;
        }
    }

    // Count time spent waiting specifically for buffers. OCR, login and gesture
    // durations must not be charged to the next image request.
    static final class StreamWatch {
        private long firstMiss=-1,lastDraw=-1;
        private boolean received;
        private int intervalRetries,loginPauses;
        private boolean repaired;
        // Per-run limits survive fresh frames and a reset of the request timer.
        boolean reconnect(boolean stalled) {
            if (!stalled) return ++loginPauses<=3;
            if (repaired) return false;
            repaired=true;
            return true;
        }
        boolean missing(long now) {return missing(now,false);}
        boolean missing(long now,boolean opening) {
            if (firstMiss<0) firstMiss=now;
            // MuMu may create a new display with a stationary splash before the game
            // starts presenting. Allow this only before the first verified game image.
            long limit=opening && !received ? (repaired ? 12000 : 20000) : 4000;
            return now-firstMiss>=limit;
        }
        boolean redraw(long now) {
            if (lastDraw>=0 && now-lastDraw<450) return false;
            lastDraw=now;
            return true;
        }
        void frameAccepted() {received=true;reset();}
        boolean intervalRetry() {
            if (intervalRetries>=2) return false;
            intervalRetries++;
            return true;
        }
        void reset() {firstMiss=-1;intervalRetries=0;}
    }

    static final int FLOW=613, PAGES=614, BEFORE_TRAIN=615, OBSERVE=616, TRAIN=617, ADVICE=618, URA=619;
    static final int ONE=640;
    private static final String PREFIX="daily_only_";
    private static boolean single(int job) {
        return job>=0 && job<DailyChecklist.NAMES.length && job!=DailyChecklist.TOUR;
    }
    static int only(String mode) {
        if (mode==null || mode.length()!=PREFIX.length()+1 || !mode.startsWith(PREFIX)) return -1;
        int id=mode.charAt(PREFIX.length())-'0';
        return single(id)?id:-1;
    }
    static boolean batch(String mode) {return "daily_flow".equals(mode) || only(mode)>=0;}
    static int scope(String mode,int available) {
        int id=only(mode);
        return id>=0 ? available & (1<<id) : "daily_flow".equals(mode) ? available : 0;
    }
    static boolean observe(String mode) {
        return "daily_probe".equals(mode) || "daily_probe_stream".equals(mode);
    }
    static String action(int request) {
        if (single(request-ONE)) return PREFIX+(request-ONE);
        if (request==URA) return "ura_full";
        if (request==TRAIN) return "run";
        return request==FLOW || request==BEFORE_TRAIN ? "daily_flow" : request==PAGES ? "mission_pages" : "";
    }
    static boolean supported(String mode) {
        return "ura_full".equals(mode) || "run".equals(mode) || batch(mode) || "mission_pages".equals(mode);
    }

    static String prompt(boolean projection,int misses,String issue) {
        String channel=projection ? "系统共享" : "无障碍截图";
        if (misses<ATTEMPTS) return channel+" · "+issue+" · "+misses+"/"+ATTEMPTS;
        return channel+"连续 "+misses+" 帧未读到游戏内容（"+issue+"）。"+
                (projection ? "请核对共享的是完整游戏画面，关闭遮挡后重试。" : "请打开「系统共享取图」后重新启动。");
    }
}
