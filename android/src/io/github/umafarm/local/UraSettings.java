package io.github.umafarm.local;

import android.content.SharedPreferences;

import java.util.ArrayList;

/** Keep single runs apart from saved plans. Freeze scenario, edition and policy when reserving TP. */
final class UraSettings {
    final UraProfile profile;
    final UraScenario scenario;
    final UraPolicy policy;
    final boolean auto;
    final String why;

    private UraSettings(UraScenario scenario,UraProfile profile,boolean auto,UraPolicy policy,String why) {
        this.scenario=scenario;
        this.profile=profile;
        this.auto=auto;
        this.policy=policy;
        this.why=why;
    }

    static UraProfile selected(SharedPreferences prefs) {
        String key=prefs.getBoolean("started",false)?"runEdition":"edition";
        return UraProfile.legacy(prefs.getString(key,null));
    }
    static UraScenario scenario(SharedPreferences prefs) {
        String key=prefs.getBoolean("started",false)?"runScenario":"scenario";
        return UraScenario.legacy(prefs.getString(key,null));
    }
    static UraScenario round(SharedPreferences prefs,int slot) {
        return UraScenario.legacy(prefs.getString("roundScenario"+slot,null));
    }

    static UraProfile edition(SharedPreferences p,int slot) {
        return UraProfile.legacy(p.getString("roundEdition"+slot,null));
    }

    static String series(SharedPreferences prefs,UraProfile profile) {
        return series(prefs,profile,scenario(prefs));
    }
    static String series(SharedPreferences prefs,UraProfile profile,UraScenario scenario) {
        if(profile==null || scenario==null)return "";
        String key=scenario.samples(profile);
        if(prefs.contains(key))return prefs.getString(key,"");
        String result="";
        int n=prefs.getInt("finished",0);
        for (int i=Math.max(0,n-5);i<n;i++) {
            if(edition(prefs,i%5)!=profile || round(prefs,i%5)!=scenario)continue;
            String row=prefs.getString("round"+i%5,"");
            // Old releases stored the mode only in the human-readable trace.
            if (row.isEmpty() || !prefs.getBoolean("roundAuto"+i%5,!row.contains("\n练法 · 自己设置"))) continue;
            result=UraSeries.add(result,row,0,0);
        }
        return result;
    }

    static String[] recent(SharedPreferences prefs,UraProfile profile) {
        ArrayList<String> result=new ArrayList<>();
        for(String line:series(prefs,profile).split("\n")) {
            if(line.isEmpty())continue;
            result.add(line.substring(line.indexOf('\t')+1));
            if(result.size()==2)break;
        }
        return result.toArray(new String[0]);
    }

    static UraSettings read(SharedPreferences prefs) {
        UraProfile profile=selected(prefs);
        UraScenario scenario=scenario(prefs);
        if(profile==null || scenario==null)
            return new UraSettings(scenario,profile,true,UraPolicy.DEFAULT,"未能确认角色或剧本，请重新选择。");
        if (prefs.getBoolean("started",false)) {
            boolean auto=prefs.getBoolean("runAuto",true);
            return new UraSettings(scenario,profile,auto,
                    UraPolicy.of(prefs.getInt("runFocus",0),prefs.getInt("runRest",40),
                            prefs.getInt("runRisk",5)).withGoals(goals(prefs,"run"),prefs.getInt("runPace",0))
                            .withPairGains(auto && prefs.getBoolean("runPairGains",false)),
                    "接续时保留开局设置，结算后才调整。");
        }
        if (prefs.getBoolean("autoTune",true)) {
            String[] last=recent(prefs,profile);
            return new UraSettings(scenario,profile,true,profile.automatic(last,scenario),UraPolicy.reason(last,scenario));
        }
        return new UraSettings(scenario,profile,false,manual(prefs),"各角色共用你的 DIY 目标，自动调优按角色和剧本分别记录。");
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

    private boolean splitResearch() {
        return auto && scenario==UraScenario.MECHA && profile==UraProfile.SPECIAL && policy.focus==0;
    }
    MechaTuning.Plan researchPlan(SharedPreferences p) {
        if(policy.focus==1)return MechaTuning.Plan.STAMINA;
        // Sessions saved before this variant keep their original choice.
        if(splitResearch() && (!p.getBoolean("started",false) || p.getBoolean("runSplitResearch",false)))
            return MechaTuning.Plan.EARLY_PAIR;
        return MechaTuning.Plan.STANDARD;
    }
    SharedPreferences.Editor freeze(SharedPreferences.Editor e) {
        for(int i=0;i<5;i++) e.putInt("runGoal"+i,policy.goal(i));
        return e.putString("runScenario",scenario.id).putString("runEdition",profile.id)
                .putInt("runPace",policy.pace).putBoolean("runAuto",auto).putInt("runFocus",policy.focus)
                .putBoolean("runSplitResearch",splitResearch())
                .putInt("runRest",policy.rest).putInt("runRisk",policy.risk)
                .putBoolean("runPairGains",auto && policy.pairGains);
    }
}
