package io.github.umafarm.local;

final class ShardCount {
    static int next(int stars) {
        return stars>=1 && stars<=4 ? new int[]{0,50,100,200,300}[stars] : 0;
    }

    static boolean met(int held,int stars,int custom) {
        int target=custom>0 ? custom : next(stars);
        return stars==5 || target>0 && held>=target;
    }

    static String describe(int held,int stars,int custom) {
        int target=custom>0 ? custom : next(stars);
        String have=held<0 ? "待识别" : "持有 "+held;
        if (stars==5) return "已满星";
        if (target==0) return have;
        if (held<0) return "待读取 · 目标 "+target;
        return have+(held>=target ? " · 已够" : " · 差 "+(target-held));
    }
}
