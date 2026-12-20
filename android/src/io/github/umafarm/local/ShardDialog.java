package io.github.umafarm.local;

import android.content.SharedPreferences;

final class ShardDialog {
    static String summary(MainActivity host,String name) {
        SharedPreferences p=host.getSharedPreferences("legend_shards",0);
        int held=p.getInt("have."+name,-1), stars=host.runners.grade(name);
        int goal=p.getInt("stars."+name,-1)==stars ? p.getInt("goal."+name,0) : 0;
        return ShardCount.describe(held,stars,goal);
    }
}
