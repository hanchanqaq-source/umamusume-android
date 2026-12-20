package io.github.umafarm.local;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Reads only fixed regions. Never use OCR text as device input or write it to a log. */
final class Coach {
    private static final int[] X = {105,232,359,487,614};
    private static final String[] NAMES = {"速度","持久力","力量","意志力","智力"};
    private final int primary, secondary, minimum, ceiling;
    private final TrainingProfile profile;
    Coach(String focus, int secondary, int minimum, int ceiling,TrainingProfile profile) {
        this.profile=profile;
        this.primary = Rules.target(focus);
        this.secondary = secondary;
        this.minimum = minimum;
        this.ceiling = ceiling;
    }
    static class Step {
        final String label, key;
        final int x,y;
        final boolean nativeStart, waiting;
        int offset;
        Step(String message,int x,int y,boolean single,boolean waiting) {
            this.label=message; this.x=x; this.y=y;
            this.nativeStart=single; this.waiting=waiting;
            this.key=message+"|"+x+"|"+y;
        }
    }
    private static Step stop(String s) { return new Step(s,0,0,false,false); }
    private static Step action(String s,int x,int y) { return new Step(s,x,y,false,false); }

    Step inspect(Bitmap full,Ocr o) throws Exception {
        int w=full.getWidth(), h=full.getHeight();
        if ((w%2!=0) || h>Math.round(w*1280f/720f)*1.45) return stop("请使用竖屏 9∶16 游戏画面");
        GameViewport view=GameViewport.find(w,h,
                (y,row) -> full.getPixels(row,0,row.length,0,y,row.length,1));
        if (view==null) return stop("无法核对游戏区域或黑边");
        int top=view.top, height=view.height;
        Bitmap b=top>0 ? Bitmap.createBitmap(full,0,top,w,height) : full;
        try {
            Step s=read(b,o);
            s.offset=top;
            return s;
        } finally { if (b!=full) b.recycle(); }
    }
    private Step read(Bitmap b,Ocr o) throws Exception {
        boolean tabLit=green(b,410,210) && green(b,620,210);
        boolean startLit=green(b,410,1155) && green(b,630,1155);
        if (tabLit && startLit) {
            String name=o.read(b,130,123,418,169);
            if (!Rules.ura(name)) return stop("未确认 URA 剧本");
            String tab=o.read(b,449,190,620,238);
            String button=o.read(b,380,1158,656,1209);
            String cancel=o.read(b,161,1160,240,1204);
            String charge=o.read(b,225,1035,308,1074);
            String cost=o.read(b,152,1030,561,1074);
            if (!Rules.cost(cost)) cost=o.read(b,160,1042,560,1081);
            if (!Rules.cost(cost)) cost=o.read(b,160,1040,390,1084)+o.read(b,395,1042,563,1083);
            String before=o.readNumber(b,335,1084,401,1127);
            String after=o.readNumber(b,427,1084,499,1127);
            String problem=Rules.veto(tab,button,cancel,cost,charge,before,after);
            if (!problem.isEmpty()) return stop("自主培育校验未通过 · "+problem);
            return new Step("URA 自主培育 · 15 TP · "+before+" → "+after,515,1177,true,false);
        }
        if (o.read(b,475,1066,606,1134).equals("培育")) return stop("游戏主页，请手动确认编组");
        if (!o.read(b,49,155,105,181).equals("回合") ||
                !o.read(b,166,146,224,176).matches("[體体]力")) {
            String reason=tabLit?"开始按钮未亮":startLit?"自主模式未选中":"未识别到已支持的培育页";
            if (!tabLit && !startLit && hi(px(b,80,1100))<10 && hi(px(b,360,60))<10)
                reason="画面暗或不可读";
            return new Step(reason,0,0,false,true);
        }
        int turns=turns(b,o);
        boolean preview=o.read(b,48,1212,122,1254).equals("返回");
        int energy=energy(b,preview);
        if (turns<1 || energy<0 || primary<0) return stop("回合、体力或训练参数缺失");
        int target = profile.focus(primary,secondary,turns);
        if (target < 0) return stop("训练目标不明");
        String state="余 "+turns+" 回合 · 体力 "+energy+"%";
        if (turns<=1) return stop(state+" · 临近目标，请手动处理");
        if (profile.weights.length>0 && profile.share(primary,secondary)>0) {
            int a=stat(b,o,primary),sub=stat(b,o,secondary);
            target=profile.adapt(primary,secondary,turns,a,sub);
            if (target<0) return stop(state+" · 两项达到参考值，请确认后续目标");
            state+=a>0 && sub>0 ? " · "+NAMES[primary]+a+" "+NAMES[secondary]+sub : " · 按计划配比";
        }
        boolean summer=!preview && summerButton(b,o);
        if (!preview && (summer || o.read(b,72,991,169,1040).equals("休息")) &&
                trainingButton(b,o) &&
                o.read(b,555,990,650,1042).equals("技能")) {
            if (energy<minimum) return action(state+(summer ? " · 休息和外出" : " · 休息"),116,1018);
            return action(state+" · 查看"+NAMES[target]+"训练",358,1015);
        }
        if (!preview) return stop(state+" · 未确认训练页");
        int selected=-1;
        for (int i=0;i<5;i++) {
            if (TrainingHud.decision(o.read(b,X[i]-37,1120,X[i]+36,1152))) {
                if (selected!=-1) return stop("检测到多个选中项");
                selected=i;
            }
        }
        if (selected<0) return stop(state+" · 预览标记缺失");
        int x=X[selected];
        int risk=Rules.risk(o.read(b,x-64,916,x+63,950));
        if (risk<0) risk=Rules.risk(o.read(b,x-61,913,x+66,949));
        if (risk<0) return stop(state+" · 失败率不明");
        state+=" · "+NAMES[selected]+"失败率 "+risk+"%";
        if (energy<minimum) return stop(state+" · 体力低，请返回休息");
        if (selected!=target) return action(state+" · 预览"+NAMES[target],X[target],1060);
        if (!Rules.canCommit(turns,energy,minimum,risk,ceiling)) return stop(state+" · 超过设定");
        return action(state+" · 确认训练",x,1055);
    }

    static boolean summerButton(Bitmap b,Ocr o) throws Exception {
        String first=o.read(b,69,987,149,1014);
        return "休息&".equals(first) && TrainingHud.summer(first,o.read(b,102,1012,159,1040));
    }

    static boolean trainingButton(Bitmap b,Ocr o) throws Exception {
        if (o.read(b,319,990,399,1036).matches("[訓训][練练]")) return true;
        // Some recognizers lack 練. Also require the blue button on both sides.
        if (!o.read(b,324,995,357,1034).matches("[訓训]")) return false;
        for (int x:new int[]{310,316,403,410}) {
            int c=b.getPixel(Math.round(x*b.getWidth()/720f),Math.round(1013*b.getHeight()/1280f));
            if (Color.blue(c)<190 || Color.red(c)>100 || Color.green(c)<108 || Color.green(c)>192) return false;
        }
        return true;
    }

    private int turns(Bitmap b,Ocr o) throws Exception {
        return TrainingHud.turn(o.readNumber(b,40,95,112,157),o.readNumber(b,42,94,110,156));
    }

    private int stat(Bitmap b,Ocr o,int type) throws Exception {
        int x=79+113*type;
        String first=o.readEvent(b,x-3,855,x+55,882);
        String second=o.readEvent(b,x-4,854,x+56,883);
        return TrainingProfile.read(first,second);
    }

    // Only measurements enter ordinary review. No Step is constructed.
    String turnDetails(Bitmap screen, Ocr ocr) throws Exception {
        return "|" + turns(screen,ocr) + "|" + energy(screen,ocr.read(screen,48,1212,122,1254).equals("返回"));
    }

    private int px(Bitmap b,int x,int y) {
        return b.getPixel(Math.round(x*b.getWidth()/720f), Math.round(y*b.getHeight()/1280f));
    }
    private boolean green(Bitmap b,int x,int y) {
        int lit=0;
        for (int dy=-3;dy<=6;dy+=3) for (int dx=-15;dx<=15;dx+=3) {
            int p=px(b,x+dx,y+dy);
            if (Color.green(p)>145 && Color.green(p)>Color.red(p)+25 && Color.blue(p)<110) lit++;
        }
        return lit>=28;
    }
    private static int hi(int c) { return Math.max(Color.red(c),Math.max(Color.green(c),Color.blue(c))); }
    private static int lo(int c) { return Math.min(Color.red(c),Math.min(Color.green(c),Color.blue(c))); }
    private int energy(Bitmap b,boolean preview) {
        int min=101, max=-1;
        for (int y=159;y<=163;y+=2) {
            if (hi(px(b,222,y))>=135 || lo(px(b,225,y))<=210) return -1;
            int end=-1;
            for (int x=500;x<=566;x++) {
                if (lo(px(b,x,y))>185 && lo(px(b,x+1,y))>215 &&
                        Math.min(hi(px(b,x+3,y)),hi(px(b,x+4,y)))<115 &&
                        Math.min(lo(px(b,x+6,y)),lo(px(b,x+7,y)))>200) {
                    if (end<0) end=x;
                    if (x-end>2) return -1;
                }
            }
            if (end<0) return -1;
            int[] row=new int[end-228];
            for (int i=0;i<row.length;i++) row[i]=px(b,228+i,y);
            int fill=TrainingHud.fill(row,preview);
            if (fill<0) return -1;
            int pct=Math.round(100f*fill/(end-228));
            min=Math.min(min,pct); max=Math.max(max,pct);
        }
        return max-min<=1 ? min : -1;
    }
}
