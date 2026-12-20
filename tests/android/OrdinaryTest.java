package io.github.umafarm.local;

import static io.github.umafarm.local.ScreenClassifier.Page.*;
import io.github.umafarm.local.ScreenClassifier.Page;

public final class OrdinaryTest {
    private static long clock;
    private static int checks;
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("ordinary check " + checks);
        checks++;
    }

    private static ScreenReview pair(Page page, String marks) {
        ScreenReview r = new ScreenReview(++clock, null);
        long t = ++clock;
        check(r.accept(t,t,t,true,page,marks,720,1280,0,null) == null);
        r.accept(++clock,clock,clock,true,page,marks,720,1280,0,null);
        return r;
    }

    private static ScreenReview event(boolean match) { return event(match, 100); }

    private static ScreenReview event(boolean match, int first) {
        EventPolicy.Entry entry = new EventPolicy.Entry("T",new String[]{"A","B"},"B","test");
        ScreenReview r = new ScreenReview(++clock, match ? new EventPolicy.Entry[]{entry} : null);
        for (int i = 0; i < 2; i++) {
            EventPolicy.Frame f = new EventPolicy.Frame(true,"T",new String[]{"A","B"},new int[]{first,200});
            r.accept(++clock,clock,clock,true,EVENT,"banner",720,1280,0,f);
        }
        return r;
    }

    private static void checkRaceResults() {
        Ordinary run = new Ordinary();
        run.receive(pair(TEAM,"team"));
        run.receive(pair(CAREER,"menu|8|90"));
        check(run.receive(pair(RACE,"race")).contains("比赛"));
        check(run.receive(pair(CAREER,"menu|7|90")).contains("训练"));
        int steps = run.steps;
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.steps == steps && !run.needsFactors());
        check(run.receive(pair(SKILLS,"skills")).contains("技能点"));
        check(run.receive(pair(CAREER,"menu|7|90")).contains("训练"));
        check(run.receive(pair(PREVIEW,"失敗率3%|7|90")).contains("确认训练"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(event(true)).contains("第 2 项"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(pair(RACE,"race")).contains("比赛"));
        check(run.receive(pair(SKILLS,"skills")).contains("技能点"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(pair(RACE,"race")).contains("比赛"));
        check(run.receive(event(true)).contains("第 2 项"));
        check(run.receive(pair(RESULT,"result")).contains("因子"));
        check(run.needsFactors() && !run.done());
    }

    public static void main(String[] args) throws Exception {
        check(ScreenClassifier.classify(r -> "", null, "保存完成").page == SAVED);
        for (String line : new String[]{"確認保存", "培育結束", "保存完成?", "自主培育", "已保存嗎"})
            check(ScreenClassifier.classify(r -> "", null, line).page == UNKNOWN);
        check(ScreenClassifier.classify(r -> r == ScreenClassifier.Region.PENDING ?
                "自主培育" : "", null, "保存完成").page == UNKNOWN);
        check(ScreenClassifier.classify(r -> "", null, "普通培育編組").page == TEAM);
        check(ScreenClassifier.classify(r -> "", null, "技能習得").page == SKILLS);
        check(ScreenClassifier.classify(r -> "", null, "TP不足").page == SHORTAGE);
        check(ScreenClassifier.classify(r -> "", null, "目標未達成").page == LOST);
        check(Ordinary.crop("") == null && Ordinary.crop("1,2,101,42")[2] == 101);
        for (String bad : new String[]{"0,0,721,100","a","1,2,3,4","-1,1,100,100"}) {
            try { Ordinary.crop(bad); throw new AssertionError(); }
            catch (IllegalArgumentException expected) { checks++; }
        }
        check(ScreenClassifier.classify(r -> r == ScreenClassifier.Region.TURN ? "回合" :
                r == ScreenClassifier.Region.ENERGY ? "體力" : "", null, "失敗率3%").page == PREVIEW);
        check(ScreenClassifier.classify(r -> "", null, "失敗率3%").page == UNKNOWN);
        Ordinary run = new Ordinary();
        check(run.receive(pair(SAVED,"saved")).contains("暂停"));
        ScreenReview team = pair(TEAM,"team");
        check(run.receive(team).contains("TP"));
        check(run.receive(team).contains("暂停"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(pair(CAREER,"menu|8|20")).contains("休息"));
        check(run.receive(pair(CAREER,"menu|8|90")).contains("暂停"));
        check(run.receive(pair(CAREER,"menu|7|90")).contains("训练"));
        check(run.receive(pair(SKILLS,"skills")).contains("技能点"));
        check(run.receive(pair(CAREER,"menu|7|90")).contains("训练"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(pair(PREVIEW,"失敗率6%|7|90")).contains("暂停"));
        check(run.receive(pair(PREVIEW,"失敗率3%|6|90")).contains("暂停"));
        check(run.receive(pair(PREVIEW,"失敗率3%|7|90")).contains("确认训练"));
        check(run.receive(pair(PREVIEW,"失敗率3%|7|90")).contains("暂停"));
        check(run.receive(event(false)).contains("暂停"));
        check(run.receive(event(true)).contains("第 2 项"));
        check(run.receive(event(true)).contains("暂停"));
        check(run.receive(event(true,110)).contains("暂停"));
        check(run.receive(pair(RACE,"race")).contains("比赛"));
        check(run.receive(pair(RACE,"race")).contains("暂停"));
        check(run.receive(pair(HOME,"home")).contains("暂停"));
        check(run.receive(pair(RESULT,"result")).contains("因子"));
        check(run.receive(pair(SAVED,"saved")).contains("暂停"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.confirmFactors().contains("保存"));
        check(run.receive(pair(HOME,"home")).contains("暂停"));
        check(run.receive(pair(RESULT,"result")).contains("暂停"));
        check(run.receive(pair(SAVED,"saved")).contains("手动确认"));
        check(!run.done() && run.confirmSaved().contains("成功"));
        int n = run.steps;
        run.receive(pair(SAVED,"saved"));
        check(run.steps == n && run.done());
        Ordinary other = new Ordinary();
        other.receive(pair(TEAM,"team"));
        check(other.receive(pair(SHORTAGE,"TP")).contains("失败"));
        check(other.done());
        Ordinary invalid = new Ordinary();
        check(invalid.confirmSaved().contains("暂停"));
        check(invalid.confirmFactors().contains("暂停"));
        invalid.receive(pair(TEAM,"team"));
        check(invalid.receive(pair(CAREER,"menu|8|-1")).contains("暂停"));
        check(invalid.receive(pair(SKILLS,"skills")).contains("暂停"));
        for (int i=0; i<4; i++) {
            ScreenReview r = new ScreenReview(++clock, null);
            long t = ++clock;
            r.accept(t,t,t,true,CAREER,"menu|8|90",720,1280,0,null);
            r.accept(t+1,t+(i==0?6001:1),i==1?t:t+1,i!=2,CAREER,
                    i==3?"menu|8|91":"menu|8|90",720,1280,0,null);
            check(invalid.receive(r).contains("暂停") && invalid.steps == 1);
        }
        check(invalid.receive(pair(LOST,"lost")).contains("失败"));
        Ordinary stopped = new Ordinary();
        stopped.cancel();
        stopped.receive(pair(TEAM,"team"));
        check(stopped.steps == 0 && stopped.done());
        checkRaceResults();
        System.out.println("Ordinary OK: " + checks + " checks");
    }
}
