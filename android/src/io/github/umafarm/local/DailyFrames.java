package io.github.umafarm.local;

/** Quality gate for fixed-size daily screens. It never authorizes a gesture. */
final class DailyFrames {
    static final int ATTEMPTS=12;
    static final int FLOW=613, PAGES=614, BEFORE_TRAIN=615, OBSERVE=616, TRAIN=617, ADVICE=618;
    static final int ONE=640;
    private static final String PREFIX="daily_only_";
    private static boolean single(int job) {
        return job>=0 && job<DailyChecklist.NAMES.length && job!=DailyChecklist.TOUR && job!=DailyChecklist.EVENT;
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
        if (request==TRAIN) return "run";
        return request==FLOW || request==BEFORE_TRAIN ? "daily_flow" : request==PAGES ? "mission_pages" : "";
    }
    static boolean supported(String mode) {
        return "run".equals(mode) || batch(mode) || "mission_pages".equals(mode);
    }

    static String prompt(boolean projection,int misses,String issue) {
        String channel=projection ? "系统共享" : "无障碍截图";
        if (misses<ATTEMPTS) return channel+" · "+issue+" · "+misses+"/"+ATTEMPTS;
        return channel+"连续 "+misses+" 帧未读到游戏内容（"+issue+"）。"+
                (projection ? "请核对共享的是完整游戏画面，关闭遮挡后重试。" : "请打开「系统共享取图」后重新启动。");
    }
}
