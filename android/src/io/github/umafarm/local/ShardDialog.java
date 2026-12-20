package io.github.umafarm.local;

import android.content.SharedPreferences;

final class ShardDialog {
    static boolean met(MainActivity host,String name) {
        SharedPreferences p=host.getSharedPreferences("legend_shards",0);
        int stars=host.runners.grade(name);
        return ShardCount.met(have(p,name,stars),stars,p.getInt("stars."+name,-1)==stars ? p.getInt("goal."+name,0) : 0);
    }
    private static int have(SharedPreferences p,String name,int stars) {
        return p.getInt("atStars."+name,stars)==stars ? p.getInt("have."+name,-1) : -1;
    }
    static String summary(MainActivity host,String name) {
        SharedPreferences p=host.getSharedPreferences("legend_shards",0);
        int stars=host.runners.grade(name), held=have(p,name,stars);
        int goal=p.getInt("stars."+name,-1)==stars ? p.getInt("goal."+name,0) : 0;
        return ShardCount.describe(held,stars,goal);
    }
}
