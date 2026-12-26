package io.github.umafarm.local;

import android.content.SharedPreferences;

import java.util.ArrayList;

/** The Oguri URA pilot has its own preferences. Freeze the policy when reserving TP. */
final class UraSettings {
    final UraPolicy policy;
    final boolean auto;
    final String why;

    private UraSettings(boolean auto,UraPolicy policy,String why) {
        this.auto=auto;
        this.policy=policy;
        this.why=why;
    }

    static String[] recent(SharedPreferences prefs) {
        ArrayList<String> result=new ArrayList<>();
        int n=prefs.getInt("finished",0);
        for (int i=n-1;i>=Math.max(0,n-5) && result.size()<2;i--) {
            String row=prefs.getString("round"+i%5,"");
            // Old releases stored the mode only in the human-readable trace.
            if (row.isEmpty() || !prefs.getBoolean("roundAuto"+i%5,!row.contains("\n练法 · 自己设置"))) continue;
            result.add(row.split("\n",2)[0]);
        }
        return result.toArray(new String[0]);
    }

    static UraSettings read(SharedPreferences prefs) {
        if (prefs.getBoolean("started",false)) {
            boolean auto=prefs.getBoolean("runAuto",true);
            return new UraSettings(auto,
                    UraPolicy.of(prefs.getInt("runFocus",0),prefs.getInt("runRest",40),
                            prefs.getInt("runRisk",5)).withGoals(goals(prefs,"run"),prefs.getInt("runPace",0))
                            .withPairGains(auto && prefs.getBoolean("runPairGains",false)),
                    "接续时保留开局设置，结算后才调整。");
        }
        if (prefs.getBoolean("autoTune",true)) {
            String[] last=recent(prefs);
            return new UraSettings(true,UraPolicy.automatic(last),UraPolicy.reason(last));
        }
        return new UraSettings(false,manual(prefs),"已保存你的选择。切回自动时，手动偏好也会保留。");
    }

    static UraPolicy manual(SharedPreferences p) {
        return UraPolicy.of(p.getInt("myFocus",0),p.getInt("myRest",40),p.getInt("myRisk",5))
                .withGoals(goals(p,"my"),p.getInt("myPace",0));
    }

    private static int[] goals(SharedPreferences p,String key) {
        int[] result=new int[5];
        for(int i=0;i<5;i++) result[i]=p.getInt(key+"Goal"+i,UraPolicy.DEFAULT.goal(i));
        return result;
    }

    static void save(SharedPreferences p,UraPolicy policy) {
        SharedPreferences.Editor e=p.edit().putBoolean("autoTune",false)
                .putInt("myFocus",policy.focus).putInt("myRest",policy.rest)
                .putInt("myRisk",policy.risk).putInt("myPace",policy.pace);
        for(int i=0;i<5;i++) e.putInt("myGoal"+i,policy.goal(i));
        e.apply();
    }

    String description() {
        return (auto?"自动调优":"自己设置")+" · "+policy.summary()+
                "\n目标 · "+policy.goal(0)+"/"+policy.goal(1)+"/"+policy.goal(2)+"/"+
                policy.goal(3)+"/"+policy.goal(4)+" · "+new String[]{"均衡推进","前期多练","后期追赶"}[policy.pace]+
                (policy.pairGains?" · 中段兼顾耐力和力量":"");
    }

    SharedPreferences.Editor freeze(SharedPreferences.Editor e) {
        for(int i=0;i<5;i++) e.putInt("runGoal"+i,policy.goal(i));
        return e.putInt("runPace",policy.pace).putBoolean("runAuto",auto).putInt("runFocus",policy.focus)
                .putInt("runRest",policy.rest).putInt("runRisk",policy.risk)
                .putBoolean("runPairGains",auto && policy.pairGains);
    }
}
