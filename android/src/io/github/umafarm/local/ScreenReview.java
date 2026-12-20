package io.github.umafarm.local;

import io.github.umafarm.local.ScreenClassifier.Page;

/** One pair only. A null response requests the second screenshot. Results never contain tap data. */
final class ScreenReview {
    static final long MAX_AGE = 6000;
    final GameViewport.Startup startup = new GameViewport.Startup();
    private EventSequence events;
    private Library.Snapshot snapshot;
    Library.Snapshot snapshot() { return snapshot; }
    private String libraryWarning = "";
    private final long session;
    private long firstTime, firstStamp, firstCheck;
    private int width, height, top;
    private Page page;
    private String signature;
    private EventPolicy.Frame event, notebookEvent;
    private boolean prepared, closed, verified;
    private long lastStamp;
    private String suggestion;

    Page verifiedPage() { return verified ? page : Page.UNKNOWN; }
    String marks() { return verified ? signature : ""; }
    long startStamp() { return firstStamp; }
    long endStamp() { return lastStamp; }
    String suggestion() { return suggestion; }
    EventPolicy.Frame eventFrame() { return event; }
    EventPolicy.Frame notebookEvent() { return notebookEvent; }

    ScreenReview(long session, EventPolicy.Entry[] rules) {
        this.session = session;
        this.events = new EventSequence(session, MAX_AGE, rules);
    }

    // Pin one snapshot on the serial worker before starting the first screenshot.
    void prepare(Library library, String manual) {
        if (prepared || page != null || closed) return;
        Library.Snapshot data = library.load();
        snapshot = data;
        events = new EventSequence(session, MAX_AGE, data.rules(manual));
        if (data.damaged) libraryWarning = data.status() + " · ";
        prepared = true;
    }

    static String frameIssue(long captured, long now, long stamp, boolean foreground) {
        if (!foreground) return "不在游戏前台，暂停";
        if (stamp < 0 || captured < 0 || now < captured || now - captured > MAX_AGE)
            return "画面已过期，暂停";
        return null;
    }

    String accept(long captured, long now, long stamp, boolean foreground, Page current, String marks,
                  int w, int h, int offset, EventPolicy.Frame frame) {
        if (closed) return "核对已结束";
        closed = true;
        String issue = frameIssue(captured, now, stamp, foreground);
        if (issue != null) return issue;
        if (w < 720 || w * 16L != h * 9L || offset < 0) return "无法确认游戏画面区域，暂停";
        if (current == null || current == Page.UNKNOWN || marks == null || marks.isEmpty())
            return "页面未知或标记冲突，暂停";
        if (current == Page.EVENT && (frame == null || !frame.usable()))
            return "事件信息不完整，暂停";
        if (page == null) {
            firstTime = captured;
            firstCheck = now;
            firstStamp = stamp;
            width = w;
            height = h;
            top = offset;
            page = current;
            signature = marks;
            event = frame;
            if (page == Page.EVENT) events.observe(session, 1, captured, now, w, h, true, frame);
            closed = false;
            return null;
        }
        if (stamp <= firstStamp || captured <= firstTime || now - firstTime > MAX_AGE)
            return "两帧重复或已过期，暂停";
        if (page != current || width != w || height != h || top != offset || !signature.equals(marks))
            return "页面或标记变化，暂停";
        lastStamp = stamp;
        verified = page != Page.EVENT;
        switch (page) {
            case PREVIEW: return "训练预览";
            case TEAM: return "普通培育编组";
            case SKILLS: return "技能学习";
            case SAVED: return "保存完成标记";
            case SHORTAGE: return "资源不足";
            case LOST: return "培育失败";
            case HOME: return "游戏主页";
            case CAREER: return "培育页面";
            case RACE: return "比赛页面";
            case RESULT: return "结算页面 · 未计入完成局数";
            case EVENT:
                if (!event.sameObservation(frame)) return "事件内容或位置变化，暂停";
                EventPolicy.Decision d = events.observe(session, 2, captured, now, w, h, true, frame);
                verified = d.matched;
                // An unmatched but stable observation is useful as a note, never as a verified step.
                if (!verified && now >= firstCheck && (long) w * h <= Integer.MAX_VALUE)
                    notebookEvent = frame;
                if (notebookEvent != null && snapshot != null && d.reason.equals(EventPolicy.MISSING)) {
                    String info = snapshot.guide(frame.title());
                    if (!info.isEmpty()) return "未核实选项，暂停 · 同名离线攻略 · " + info;
                }
                if (d.matched) suggestion = libraryWarning + "事件 · 第 " + d.row + " 项 · " + d.effect;
                if (d.matched && "自选规则".equals(d.effect))
                    return libraryWarning + "事件 · 自选规则对应第 " + d.row + " 项，未点击";
                return libraryWarning + "事件 · " + (d.matched
                        ? "对应第 " + d.row + " 项，未点击 · " + d.effect
                        : d.reason + "，暂停");
            default: return "页面未知，暂停";
        }
    }
}
