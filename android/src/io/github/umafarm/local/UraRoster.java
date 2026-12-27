package io.github.umafarm.local;

/** Read-only until we have a recognisable list, a stable scroll bar and two matching frames. */
final class UraRoster {
    private RosterScan scanner;
    private int lastTop=-1,scrolls;
    private boolean reversed,selected;
    private String pending="";
    private long seen;

    void interrupted() {pending="";seen=0;}

    private boolean stable(String value,long now) {
        if(!pending.equals(value) || now<=seen || now-seen>5500) {
            pending=value;seen=now;
            return false;
        }
        interrupted();
        return true;
    }
    private static int thumb(UraFrame f) {
        int top=-1,n=0,track=0;
        for(int y=655;y<=1008;y++) {
            int c=f.pixel(695,y);
            int r=(c>>16)&255,g=(c>>8)&255,b=c&255;
            if(Math.abs(r-124)<10 && Math.abs(g-121)<10 && Math.abs(b-141)<10) {
                if(top<0)top=y;
                if(top+n!=y)return -1;
                n++;
            } else if(Math.abs(r-211)<10 && Math.abs(g-209)<10 && Math.abs(b-217)<10)track++;
        }
        if(n<12 || n>290 || n+track<345)return -1;
        return top+n>=1006?1009:top;
    }
    UraStep find(UraFrame f,UraProfile profile) throws Exception {
        if(selected)return UraStep.waitFor("已选头像，等待核实"+profile.label(),450);
        if(scanner==null) {
            scanner=RosterImport.liveTemplates(f.context);
            return UraStep.waitFor("载入本机头像，核对"+profile.label(),180);
        }
        if(scanner.size()<2)return UraStep.stop("本机缺少头像资料，未选马或开局");
        int[] pixels=new int[RosterScan.WIDTH*RosterScan.HEIGHT];
        f.b.getPixels(pixels,0,720,0,0,720,1280);
        RosterScan.Grid grid=scanner.training(pixels);
        int at=grid.location(profile.id);
        if(grid.batch.conflicts.contains(profile.id))return UraStep.stop("列表角色重复，未选马或开局");
        int top=thumb(f);
        String frame=top+" "+grid.centers;
        if(grid.batch.seen.isEmpty() || !stable(frame,f.now))
            return UraStep.waitFor("核对可见头像 · "+profile.label(),240);
        if(at>=0) {
            selected=true;
            return UraStep.tap(at%720,at/720,"选择头像 · "+profile.label(),950);
        }
        if(top<0 || scrolls>18 || top==lastTop || reversed && top<=658)
            return UraStep.stop("当前列表里未核实"+profile.label()+"，请检查筛选，未扣 TP");
        if(top==1009)reversed=true;
        lastTop=top;
        scrolls++;
        return UraStep.swipe(416,reversed?734:923,416,reversed?923:734,470,
                "在角色列表查找"+profile.name+" · "+scrolls,1000);
    }
}
