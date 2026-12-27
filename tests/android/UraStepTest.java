package io.github.umafarm.local;
final class UraStepTest {
    private static void check(boolean c) {if(!c)throw new AssertionError();}
    public static void main(String[] args) {
        UraStep a=UraStep.skillScroll(true,"scan"),b=UraStep.skillScroll(false,"review");
        check(a.y2==b.y && a.y==b.y2 && a.y>a.y2);
        for(UraStep step:new UraStep[]{a,b}){
            check(!step.submit && step.kind==UraStep.SWIPE && step.hold>=430 && step.delay>=300);
            check(step.duration>=460 && step.duration+step.hold<=1000);
            check(step.x==step.x2 && step.x>=200 && step.x<=400);
            check(Math.min(step.y,step.y2)>520 && Math.max(step.y,step.y2)<941);
            check(Math.abs(step.y2-step.y)+125<944-512);
        }
        check(UraStep.tap(15,17,"button",250).hold==0);
        UraStep toggle=UraStep.displayToggle(130,"switch");
        check(!toggle.submit && toggle.duration>95 && toggle.duration<200 && toggle.y==988 && toggle.hold==0);
        check(UraStep.tap(15,17,"entry",250).opening().hold==0);
        check(UraStep.swipe(300,420,302,700,780,"list",400).hold==0);
        System.out.println("Skill list retains overlap, same pointer release only for list scrolling");
    }
}
