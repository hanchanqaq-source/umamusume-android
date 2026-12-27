package io.github.umafarm.local;

import java.util.Arrays;

/** Taiwanese mechanical chip editor. No reset button and no interactions with currency prompts. */
final class MechaPanel {
    static final String SENT="提交机械调整 · ";
    private static final String[] CORE={"頭部核心","胸部核心","腳部核心"};
    private static final String[] CHIP={"智力研究","技能靈感","擅長率提升","持久力研究","意志力研究",
            "友情強化","速度研究","力量研究","技能Pt"};
    private static final int[] TINT={0xfbd6d6,0xcfdef8,0xccf3c7};
    private final MechaTuning.Plan strategy;
    private int stage;
    private boolean pending,confirmed;
    private MechaGrid grid;
    private String candidate="";
    private long since=-1;

    MechaPanel(int saved,MechaTuning.Plan strategy) {
        this.strategy=strategy;
        pending=saved<0;
        confirmed=saved<=-11;
        stage=confirmed?-saved-11:pending?-saved-1:saved;
    }
    // A negative checkpoint latches a submitted decision until a later career page is verified.
    int checkpoint() {return confirmed?-stage-11:pending?-stage-1:stage;}
    boolean finalTuningDone() {return stage==6 && !pending || stage==5 && confirmed;}
    void acknowledge() {
        if(!pending)return;
        pending=false;confirmed=false;stage++;grid=null;interrupted();
    }
    void interrupted() {candidate="";since=-1;}
    private static boolean similar(int pixel,int target,int delta) {
        return Math.abs((pixel>>16&255)-(target>>16&255))<=delta &&
                Math.abs((pixel>>8&255)-(target>>8&255))<=delta &&
                Math.abs((pixel&255)-(target&255))<=delta;
    }
    private static int tab(UraFrame f) {
        if(!similar(f.pixel(319,994),0x4ac84a,23) || !similar(f.pixel(546,1000),0xffffff,20))return -1;
        for(int j=0;j<3;j++)
            if(similar(f.pixel(132,820),TINT[j],13) && similar(f.pixel(364,820),TINT[j],13))return j;
        return -1;
    }
    private static int points(UraFrame f,int l,int t,int r,int b,int max)throws Exception {
        int p=MechaGrid.points(f.alt(l,t,r,b),max);
        if(p<0)p=MechaGrid.points(f.text(l,t,r,b),max);
        return p;
    }
    private UraStep unclear(String what) {
        interrupted();
        return UraStep.waitFor("机械调整 · 核对"+what,390);
    }
    private static boolean editButton(UraFrame f,int x,boolean plus) {
        int ink=0;
        for(int y=906;y<936;y+=2)for(int u=x-13;u<=x+13;u+=2){
            int c=f.pixel(u,y);
            if(plus?f.green(u,y) && (c>>8&255)>173:similar(c,0xffffff,50))ink++;
        }
        return ink>=92;
    }
    private UraStep confirmation(UraFrame f)throws Exception {
        if(!pending || stage<0 || stage>5 || !f.green(150,53) || !f.green(610,56) ||
                !f.green(410,1180) || !f.green(611,1183))return null;
        if(!"調整確認".equals(f.text(263,39,457,89)))return null;
        if(confirmed)return UraStep.waitFor("等待调整结束，未重复点击",420);
        if(!"研究Lv上升量".equals(f.text(21,109,164,137)) ||
                !"要結束調整嗎?".equals(f.text(251,1051,463,1087)) ||
                !MechaTuning.matchesWarning(stage,f.text(221,1092,541,1127)) ||
                !"取消".equals(f.text(145,1160,255,1206)) ||
                !"結束".equals(f.text(463,1161,566,1205)))return unclear("调整确认与结束按钮");
        if(!"confirm".equals(candidate) || since<0 || f.now<since || f.now-since>4000) {
            candidate="confirm";since=f.now;
        }
        if(f.now-since<100)return UraStep.waitFor("复核本次机械调整确认页",180);
        confirmed=true;interrupted();
        return UraStep.tap(517,1181,"结束机械调整 · 第 "+(stage+1)+" 次",1550);
    }
    UraStep read(UraFrame f)throws Exception {
        UraStep ending=confirmation(f);
        if(ending!=null)return ending;
        int tab=tab(f);
        if(tab<0) {interrupted();return null;}
        if(!"調整".equals(f.text(6,3,78,35)) || !"調整效果一覽".equals(f.text(383,14,614,60)) ||
                !"持有機械EN".equals(f.text(187,981,326,1019)))return unclear("标题与机械 EN");
        if(pending || grid!=null && grid.submitted())return UraStep.waitFor("等待调整结果，未重复确认",420);
        if(stage<0 || stage>5)return unclear("调整次数");
        int en=points(f,379,982,508,1018,37);
        if(en<0)return unclear("剩余点数");
        int[] totals=new int[3],shown=new int[3];
        boolean[] open={true,true,false};
        for(int j=0;j<3;j++) {
            boolean selected=j==tab;
            int x=selected?175+229*j:164+227*j;
            String name=selected?f.text(x-68,655,x+68,693):f.text(x-55,691,x+55,720);
            if(!CORE[j].equals(name))return unclear(CORE[j]+"标签");
            x=selected?175+229*j:162+228*j;
            totals[j]=selected?points(f,x-47,695,x+47,741,15):points(f,x-45,716,x+45,745,15);
            if(totals[j]<0)return unclear(CORE[j]+"点数");
        }
        if(!CHIP[3*tab].equals(f.text(110,824,234,858)) ||
                !CHIP[3*tab+1].equals(f.text(331,824,461,858)))return unclear(CORE[tab]+"晶片名称");
        String unlock=f.text(533,851,664,882);
        if(unlock.equals(tab==0?"第2次UGE":"第4次UGE") && "結束時開放".equals(f.text(533,880,665,910))) {
            if(MechaTuning.unlocked(stage,3*tab+2))return unclear("尚未解锁的晶片");
        } else {
            if(!MechaTuning.unlocked(stage,3*tab+2) ||
                    !CHIP[3*tab+2].equals(f.text(552,824,691,858)))return unclear("第三枚晶片");
            open[2]=true;
        }
        for(int j=0;j<3;j++)if(open[j]) {
            int x=138+221*j;
            shown[j]=points(f,x-42,900,x+43,941,5);
            if(shown[j]<0)return unclear(CHIP[3*tab+j]+"等级");
        }
        boolean ready=en==0 && f.green(251,1077) && f.green(461,1077) &&
                (f.pixel(251,1077)>>8&255)>165 && TrainingHud.decision(f.text(307,1058,414,1100));
        String key=tab+":"+en+Arrays.toString(totals)+Arrays.toString(shown)+ready;
        if(!key.equals(candidate) || since<0 || f.now<since || f.now-since>4600) {
            candidate=key;since=f.now;
        }
        if(f.now-since<100)return UraStep.waitFor("复核"+CORE[tab]+"和机械 EN",150);
        if(grid==null)grid=new MechaGrid(stage,strategy);
        int move=grid.observe(tab,en,totals,shown,open,ready);
        if(move==MechaGrid.WAIT)return UraStep.waitFor("等待机械点数、晶片和按钮回执",370);
        if(move==MechaGrid.BLOCK)return unclear("三项总点数和晶片等级是否相符");
        interrupted();
        if(move==MechaGrid.SUBMIT) {
            pending=true;
            return UraStep.tap(360,1081,SENT+grid.summary(),1200);
        }
        if(move>=MechaGrid.TAB) {
            int dest=move-MechaGrid.TAB;
            return UraStep.tap(138+229*dest,716,"核对机械 · "+CORE[dest],490);
        }
        int slot=Math.abs(move)-1,j=slot%3,x=(move>0?206:70)+221*j;
        if(!editButton(f,x,move>0))return UraStep.stop("机械调整 · 加减按钮不清，保留当前点数");
        String label=CHIP[slot]+" "+shown[j]+"→"+(shown[j]+Integer.signum(move))+" · 剩余 "+en+" EN";
        return UraStep.tap(x,921,"调整晶片 · "+label,390);
    }
}
