package io.github.umafarm.local;

import io.github.umafarm.local.LegendTarget.Frame;
import static io.github.umafarm.local.LegendTarget.Verdict.*;

public final class LegendTargetTest {
    private static final String NAME = "小栗帽";
    private static final String RACE = "中山草地2500m(長距離)顺·内";
    private static final String FACE = repeat('a'), SHARD = repeat('b');
    private static int checks;

    private static String repeat(char c) {
        char[] characters = new char[64];
        java.util.Arrays.fill(characters, c);
        return new String(characters);
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Legend check " + checks);
        checks++;
    }

    private static Frame sample() {
        return new Frame(NAME, RACE, FACE, SHARD);
    }

    public static void main(String[] args) {
        String[] choices = RunnerNames.presets();
        check(choices.length == 2);
        check("小栗帽［星光躍動］（原皮）".equals(choices[0]));
        check("小栗帽［奇蹟白星］（圣诞帽）".equals(choices[1]));
        check(choices[0].equals(RunnerNames.display(NAME, "星光跃动", "原皮")));
        check(choices[1].equals(RunnerNames.display(NAME, "［奇迹白星］", "（聖誕帽）")));
        check(choices[1].equals(RunnerNames.display(NAME, "[奇跡白星]", "(圣诞帽)")));
        check("小栗帽".equals(RunnerNames.display(NAME, "", "")));
        check("小栗帽（圣诞帽）".equals(RunnerNames.display(NAME, null, "圣诞帽")));
        check("角色甲［自选］（简）".equals(RunnerNames.display("　角色甲［自选］ ", null, " 简 ")));
        check("角色甲［自选］".equals(RunnerNames.display("角色甲", "自选", null)));
        check("".equals(RunnerNames.display(null, "衣装", "简称")));
        choices[0] = "";
        check(!RunnerNames.presets()[0].isEmpty());
        LegendTarget bound = LegendTarget.bind("　圣诞衣装 ", sample());
        check(bound != null && bound.label.equals("圣诞衣装"));
        check(LegendTarget.compare(null, sample(), sample()) == UNBOUND);
        check(LegendTarget.compare(bound, sample(), sample()) == MATCH);
        Frame single = sample();
        check(LegendTarget.compare(bound, single, single) == UNCERTAIN);
        for (String label : new String[]{null, "", "  ", "　", "衣装\n甲", repeat('x')}) {
            check(LegendTarget.bind(label, sample()) == null);
        }
        for (Frame bad : new Frame[]{null, new Frame(null,RACE,FACE,SHARD),
                new Frame("?",RACE,FACE,SHARD), new Frame(NAME,"",FACE,SHARD),
                new Frame(NAME,"2500m",FACE,SHARD), new Frame(NAME,RACE,FACE,null),
                new Frame(NAME,RACE,"",SHARD), new Frame(NAME,RACE,FACE,FACE),
                new Frame(NAME,RACE,FACE,repeat('g'))}) {
            check(LegendTarget.bind("普通衣装",bad) == null);
            check(LegendTarget.compare(bound,bad,sample()) == UNCERTAIN);
            check(LegendTarget.compare(bound,sample(),bad) == UNCERTAIN);
        }
        for (Frame other : new Frame[]{
                new Frame(NAME,RACE,repeat('c'),SHARD),
                new Frame(NAME,RACE,FACE,repeat('d')),
                new Frame(NAME,RACE,repeat('c'),repeat('d')),
                new Frame("另一角色",RACE,FACE,SHARD),
                new Frame(NAME,"東京草地1600m(英里)逆",FACE,SHARD)}) {
            Frame second = new Frame(other.name, other.course, other.portrait, other.fragment);
            check(LegendTarget.compare(bound, other, second) == DIFFERENT);
            check(LegendTarget.compare(bound, other, sample()) == UNCERTAIN);
            check(LegendTarget.compare(null, sample(), other) == UNCERTAIN);
        }
        long reset=21*3600000L;
        String label=NAME+"［试用］";
        LegendTarget.Today one=new LegendTarget.Today(1000,LegendTarget.bind(label,sample()),FACE);
        check(one.valid(reset-1,label,sample(),FACE));
        check(!one.valid(reset,label,sample(),FACE));
        check(!one.valid(999,label,sample(),FACE));
        check(!one.valid(1001,label+"1",sample(),FACE));
        check(!one.valid(1001,label,new Frame(NAME,RACE,SHARD,FACE),FACE));
        check(!one.valid(1001,label,sample(),SHARD));
        check(!one.valid(1001,label,null,FACE));
        check(LegendTarget.reviewable(1000,reset-1,label,label,sample(),FACE));
        check(!LegendTarget.reviewable(1000,reset,label,label,sample(),FACE));
        check(!LegendTarget.reviewable(1000,999,label,label,sample(),FACE));
        check(!LegendTarget.reviewable(1000,1000,label+"1",label,sample(),FACE));
        check(!LegendTarget.reviewable(1000,1000,label,label,null,FACE));
        check(!LegendTarget.reviewable(1000,1000,label,label,sample(),""));
        check(!LegendTarget.reviewable(1000,1000,"乙［试用］","乙［试用］",sample(),FACE));
        check(LegendTarget.fresh(1000,1000));
        check(LegendTarget.fresh(1000,120999));
        check(!LegendTarget.fresh(1000,121000));
        check(!LegendTarget.fresh(1000,999));
        check(!LegendTarget.fresh(-1,0));
        System.out.println("LegendTarget OK: " + checks + " checks");
    }
}
