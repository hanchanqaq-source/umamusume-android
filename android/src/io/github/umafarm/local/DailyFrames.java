package io.github.umafarm.local;

/** Quality gate for fixed-size daily screens. It never authorizes a gesture. */
final class DailyFrames {
    static final int ATTEMPTS=12;
    static final int FLOW=613, PAGES=614, BEFORE_TRAIN=615, OBSERVE=616, TRAIN=617, ADVICE=618;
    static boolean observe(String mode) {
        return "daily_probe".equals(mode) || "daily_probe_stream".equals(mode);
    }
    static String action(int request) {
        if (request==TRAIN) return "run";
        return request==FLOW || request==BEFORE_TRAIN ? "daily_flow" : request==PAGES ? "mission_pages" : "";
    }
    static boolean supported(String mode) {
        return "run".equals(mode) || "daily_flow".equals(mode) || "mission_pages".equals(mode);
    }

    static String prompt(boolean projection,int misses,String issue) {
        String channel=projection ? "系统共享" : "无障碍截图";
        if (misses<ATTEMPTS) return channel+" · "+issue+" · "+misses+"/"+ATTEMPTS;
        return channel+"连续 "+misses+" 帧未读到游戏内容（"+issue+"）。"+
                (projection ? "请核对共享的是完整游戏画面，关闭遮挡后重试。" : "请打开「系统共享取图」后重新启动。");
    }
}
