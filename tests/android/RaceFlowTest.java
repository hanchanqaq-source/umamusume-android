package io.github.umafarm.local;

import io.github.umafarm.local.RacePageReader.Page;
import io.github.umafarm.local.RaceFlow.Step;

public final class RaceFlowTest {
    private static int checks;
    private static void expect(Step actual, Step expected) {
        if (actual != expected) throw new AssertionError(actual + " != " + expected);
        checks++;
    }
    private static Step see(RaceFlow f, Page p, long n) {
        return f.observe(p, n, n, n + 10, true);
    }
    private static void win(Page... pages) {
        long n = 0;
        RaceFlow f = new RaceFlow();
        for (Page p : pages) {
            if (n != 0) expect(see(f, Page.UNKNOWN, n+=650), Step.WAIT);
            expect(see(f, p, n+=500), Step.WAIT);
            Step action = see(f, p, n+=500);
            expect(action, Step.valueOf(p.name()));
            if (action.x <= 0 || action.x >= 720 || action.y <= 0 || action.y >= 1280)
                throw new AssertionError("point");
            if (action == Step.NEXT && action.x < 370) throw new AssertionError("retry");
            if (action != Step.REWARD) expect(see(f, p, n+=650), Step.WAIT);
        }
        expect(see(f, Page.WIN_EVENT, n+800), Step.STOP);
    }
    public static void main(String[] args) {
        win(Page.WATCH,Page.FIRST,Page.RIVAL,Page.SCORE,Page.NEXT,Page.REWARD);
        win(Page.WATCH,Page.FIRST,Page.SCORE,Page.NEXT,Page.REWARD);
        for (Page p : Page.values()) {
            if (p != Page.WATCH && p != Page.UNKNOWN) expect(see(new RaceFlow(),p,10),Step.STOP);
            RaceFlow f = new RaceFlow();
            expect(see(f,Page.WATCH,1),Step.WAIT);
            if (p != Page.WATCH) expect(see(f,p,503),p == Page.UNKNOWN ? Step.WAIT : Step.STOP);
        }
        for (Page p : new Page[]{Page.NEXT,Page.RIVAL,Page.SCORE,Page.WIN_EVENT,Page.REWARD}) {
            RaceFlow f = new RaceFlow();
            expect(see(f,Page.WATCH,1),Step.WAIT);
            expect(see(f,Page.WATCH,500),Step.WATCH);
            expect(see(f,p,1900),Step.STOP);
            expect(see(f,Page.FIRST,2900),Step.STOP);
        }
        RaceFlow resume = new RaceFlow();
        expect(see(resume,Page.WATCH,1),Step.WAIT);
        expect(resume.observe(Page.WATCH,500,500,4200,true),Step.WAIT);
        expect(see(resume,Page.WATCH,4600),Step.WAIT);
        expect(see(resume,Page.UNKNOWN,5200),Step.WAIT);
        expect(see(resume,Page.WATCH,6000),Step.WAIT);
        expect(see(resume,Page.WATCH,6600),Step.WATCH);
        expect(resume.observe(Page.FIRST,7000,7000,8300,true),Step.STOP);
        RaceFlow startup = new RaceFlow();
        expect(see(startup,Page.UNKNOWN,100),Step.WAIT);
        expect(see(startup,Page.UNKNOWN,4000),Step.WAIT);
        expect(see(startup,Page.WATCH,4550),Step.WAIT);
        expect(see(startup,Page.WATCH,5150),Step.WATCH);
        RaceFlow cold = new RaceFlow();
        expect(see(cold,Page.UNKNOWN,100),Step.WAIT);
        expect(see(cold,Page.WATCH,10900),Step.WAIT);
        expect(see(cold,Page.WATCH,11500),Step.WATCH);
        RaceFlow blocked = new RaceFlow();
        expect(see(blocked,Page.UNKNOWN,100),Step.WAIT);
        expect(see(blocked,Page.WATCH,15101),Step.STOP);
        expect(new RaceFlow().observe(Page.WATCH,10,1,20,false),Step.STOP);
        RaceFlow f = new RaceFlow();
        expect(see(f,Page.WATCH,1),Step.WAIT);
        expect(f.observe(Page.WATCH,500,1,510,true),Step.STOP);
        f = new RaceFlow();
        expect(see(f,Page.WATCH,1),Step.WAIT);
        expect(see(f,Page.WATCH,2002),Step.STOP);
        f = new RaceFlow();
        expect(see(f,Page.WATCH,1),Step.WAIT);
        expect(see(f,Page.WATCH,500),Step.WATCH);
        expect(see(f,Page.UNKNOWN,9500),Step.WAIT);
        expect(see(f,Page.WATCH,16000),Step.WAIT);
        expect(see(f,Page.UNKNOWN,22501),Step.STOP);
        System.out.println("RaceFlow OK " + checks);
    }
}
