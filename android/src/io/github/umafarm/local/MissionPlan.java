package io.github.umafarm.local;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Display-only estimates. Only unconstrained counters can share a run. */
final class MissionPlan {
    private static final Pattern ROW=Pattern.compile("(.+?)\\s+([0-9]{1,9})/([1-9][0-9]{0,8})");
    private static final Pattern START=Pattern.compile(
            "(?:(?:參加|進行)(?:隊伍)?競技場(?:競賽|比賽)?|(?:在)?(?:隊伍)?競技場(?:參賽|出賽|參加比賽))([1-9][0-9]{0,3})次(?:吧)?[!。]?");
    private static final Pattern TRAIN=Pattern.compile("完成(?:培育|育成)([1-9][0-9]{0,3})次(?:吧)?[!。]?");
    int arena,training,done,check,sensitive;
    private int arenaCount,trainingCount;
    MissionPlan(List<String> rows) {
        for (String row:rows) {
            if (DailyText.sensitive(row)) {sensitive++;continue;}
            Matcher m=ROW.matcher(row.trim());
            if (!m.matches()) {check++;continue;}
            int value=Integer.parseInt(m.group(2)),target=Integer.parseInt(m.group(3));
            if (value>target) {check++;continue;}
            String text=MissionBook.key(m.group(1)).replace('参','參').replace('进','進');
            Matcher a=START.matcher(text),b=TRAIN.matcher(text);
            boolean race=a.matches(),train=b.matches();
            if (race && Integer.parseInt(a.group(1))!=target || train && Integer.parseInt(b.group(1))!=target) {
                check++;
            } else if (value==target) done++;
            else if (race) {arena=Math.max(arena,target-value);arenaCount++;}
            else if (train) {training=Math.max(training,target-value);trainingCount++;}
            else check++;
        }
    }

    String summary() {
        StringBuilder text=new StringBuilder();
        if (arena>0) text.append("竞技场参赛  ·  还差 ").append(arena).append(" 次\n");
        if (training>0) text.append("普通培育  ·  还差 ").append(training).append(" 次\n");
        if (arenaCount>1 || trainingCount>1)
            text.append("同一场能推进多条时，按差得最多的一条估算。跑完后再查进度。\n");
        if (check>0) text.append("单独核对 ").append(check).append(" 条  ·  查看具体条件\n");
        if (sensitive>0) text.append("特殊提醒 ").append(sensitive).append(" 条  ·  仅本人处理\n");
        if (done>0) text.append("进度已满 ").append(done).append(" 条  ·  奖励另行核对\n");
        return text.toString().trim();
    }
}
