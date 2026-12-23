package io.github.umafarm.local;

/** Quality gate for fixed-size daily screens. It never authorizes a gesture. */
final class DailyFrames {
    static final int ATTEMPTS=12;
    static final int STOP_Y=276, STOP_W=164, STOP_H=54, SALE_Y=194;
    // Fixed 720 x 1280 game surface. Keep OCR source regions and taps outside
    // the chosen dock, including text padding and a small edge margin.
    static boolean overlapsStop(boolean left,int x0,int y0,int x1,int y1) {
        return y1>=STOP_Y-4 && y0<=STOP_Y+STOP_H+4 &&
                (left ? x0<=STOP_W+4 : x1>=720-STOP_W-4);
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
        private long firstMiss=-1;
        private int intervalRetries,loginPauses;
        private boolean repaired;
        // Per-run limits survive fresh frames and a reset of the request timer.
        boolean reconnect(boolean stalled) {
            if (!stalled) return ++loginPauses<=3;
            if (repaired) return false;
            repaired=true;
            return true;
        }
        boolean missing(long now) {
            if (firstMiss<0) firstMiss=now;
            return now-firstMiss>=4000;
        }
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
