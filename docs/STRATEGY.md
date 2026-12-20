# 巅峰杯历战种马的离线比较

适用于用户明确指定的 **小栗帽［星光躍動］（原皮）**。输入本回合可选行动，得到分数、理由和被排除的候选。只填「小栗帽」或指定圣诞衣装都会暂停。这个 Java 模块独立运行，不读屏、不点击，尚未接入普通培育的操作流程。

## 先确定这一局的目的

| 目标 | 选择方法 | 复盘时看什么 |
|---|---|---|
| 比赛白因子 `RACE_WHITE` | 把需要争取胜利的 G1 写进清单。完成一场后，手动确认是否获胜，再更新清单。其余赛事按选修赛计分。 | 指定 G1 的胜场、实际生成的比赛因子、因连赛或体力放弃的场次 |
| 属性蓝因子 `STAT_BLUE` | 明确要补的属性及目标值。默认偏速度，想补力量时可改为 `{1,1,6,1,1}`。 | 目标属性的最终值和实际因子星级 |
| 实战大赛 `COMPETITION` | 按目标赛道设置五维缺口及拟用技能的点数预算，再比较训练和参赛。 | 目标属性、学到的技能和同条件比赛表现 |

[GameWith 的因子周回说明](https://gamewith.jp/uma-musume/article/show/258843)把获胜的 G1 列为比赛白因子的抽选来源，蓝因子部分建议关注目标属性 600 和 1100。可据此设置阶段目标，到达这些数值仍无法保证出货。日服攻略与繁中服版本可能有差异。

[GameWith 的巅峰杯攻略](https://gamewith.jp/uma-musume/article/show/320070)介绍了自由选赛和年度成绩点要求。比较前应先检查当前版本的年度目标、赛道适性、道具和必需场次。若有必须完成的赛事或成绩点缺口未核实，请先手动处理。本模块没有模拟全年赛历、胜率、商店、道具和最终三战。

## 怎么输入

在同一 Java 包内可使用下例。全部数值均为合成数据。五维的顺序固定为速度、耐力、力量、毅力、智力，体力单独按 0 至 100 填写。例中只跟踪两张支援卡，其他候选也必须按同样顺序提交两项羁绊变化。

```java
import static io.github.umafarm.local.ClimaxStrategy.*;

// 以下语句放在方法内
Config config = new Config(Goal.RACE_WHITE, new int[]{600,600,650,400,650}, "目标杯");
State now = new State(RunnerNames.presets()[0], 72, 0, 160,
        new int[]{575,610,520,350,500}, new int[]{76,85});
Option cup = new Option(Kind.G1, "目标杯", new int[]{4,4,4,4,4},
        -15, 18, 0, new int[]{0,0});
Option speed = new Option(Kind.TRAIN, "速度", new int[]{22,0,4,0,0},
        -18, 3, 2, new int[]{7,7});
Report result = ClimaxStrategy.rank(config, now, 2, cup, speed);
System.out.println(result.best == null ? "暂停" : result.best.name);
System.out.println(result.reason);
```

- `State` 依次填已核对的角色标记、当前体力、此前连续参赛场数、现有技能点、当前五维、各支援卡羁绊。
- `Option` 依次填类型、完整名称、五维增减、体力增减、技能点增减、失败率百分数、各卡羁绊增减。技能点与属性变化取用户提供的预估值。比赛和休息的失败率字段填 0，表示该项不计训练失败惩罚，比赛仍可能失利。
- `rank` 的第三个参数是核对过的完整候选数。二选一或三选一事件单独传一组 `EVENT`，每行写完整选项和已核实收益。未知收益不能填 0 冒充无变化。任何缺项、候选数不一致、事件混入训练、重名、最高分并列或全部被排除时，`best` 为空，应暂停。调用方必须如实提供候选总数，模块无法发现调用方漏报的整行。

## 默认权重与调整

下列数值是便于复算的策略假设，均可通过 `Config` 调整。每一分代表候选之间的取舍，不代表概率。

| 参数 | 比赛白因子 | 属性蓝因子 | 实战大赛 |
|---|---:|---:|---:|
| 指定 G1 加分 `targetRace` | 110 | 15 | 5 |
| 选修赛加分 `optionalRace` | 24 | 6 | 0 |
| 五维权重 `statWeights` | 2 / 1 / 2 / 1 / 1 | 6 / 1 / 1 / 1 / 1 | 4 / 3 / 3 / 1 / 3 |
| 技能点权重 `skillWeight` | 1 | 1 | 2 |

1. **先排除风险。** 默认赛前体力低于 35 或已有两场连赛时排除比赛。预计体力为负，或训练、事件失败率高于 5% 也会排除。对应字段为 `minRaceEnergy`、`maxStreak`、`maxFailure`。提高指定 G1 加分不能越过这些限制。
2. **按缺口给分。** 正收益只算尚缺的部分，负收益全额扣分。五维按各自目标和权重计算。技能点预算 `skillTarget` 默认为 200，每张卡的羁绊目标 `bondTarget` 默认为 80，羁绊权重 `bondWeight` 默认为 1。
3. **合计本回合。** 加上比赛奖励和体力净变化，体力上限按 100 计算，`energyWeight` 默认为 1，当前体力低于 40 时体力项加倍。参赛时每已有一场连赛扣 `streakPenalty` 20 分。每个百分点失败率扣 `failurePenalty` 3 分。

例如上面的目标杯按比赛白因子计算，耐力已达到目标，五维只计 24 分。加上指定 G1 的 110 分和 18 点技能收益，扣除 15 点体力，合计 **137 分**。把 `config.targetRace` 改为 0 后，该场只剩 27 分。

## 历战时争取五维 SS

将上例配置替换为 `Config.allSS(Goal.RACE_WHITE, "目标杯")`。五维各自以 1100 为目标，可参照[属性等级对照](https://www.wpstud.com/UmaMusume/UmaRanking.htm)。这一设置保留指定 G1 的优先级，并让落后的属性获得额外权重。它只比较当前一步，无法保证五项都达到 SS。

每回合重算每一维的附加权重，公式为 `向上取整(当前缺口 ÷ 该维目标 × catchUpWeight)`。缺口最小为 0。五维 SS 配置的 `catchUpWeight` 默认是 4，普通构造器默认是 0。报告的「短板」一项单列加权后的分数。

举例来说，速度 1000、力量 400，两种训练分别提高对应属性 10 点，其他收益和风险相同。比赛白因子配置里两者基础权重都是 2，附加权重分别为 1 和 3，力量以 50 分超过速度的 30 分。交换两项当前值后改选速度。关闭附加权重后，两项各 20 分，暂停等待选择。

## 技能点什么时候花

[GameWith 的技能点说明](https://gamewith.jp/uma-musume/article/show/257505)指出，获得提示可以降低学习费用。因此用 [SkillTiming](../android/src/io/github/umafarm/local/SkillTiming.java) 在三个时机复核。以下阈值、排序和测试费用都属于本地策略假设。

| 时机 | 已核实条件 | 输出 |
|---|---|---|
| 平时 `EARLY` | 当前耐力达到这一阶段的要求，其他属性和风险也已核对为够用 | `SAVE`，暂不花点，等待提示。存在风险则 `HOLD`，临赛再核对 |
| 临赛 `BEFORE_RACE` | 无明确风险 | `SAVE`。若长距离且耐力低于本场门槛，优先核对有效回复 |
| 临赛 `BEFORE_RACE` | 已明确缺回复、速度或加速等效果 | 只选一个能补该风险的目标技能，含未学前置总价最低优先。找不到可用组合时 `HOLD`，请人工处理 |
| 最后学习 `FINAL` | 费用、适性和前置均已核实 | 每轮优先选择 `(目标适配分 + 指定白因子加分) ÷ 本轮需付总价` 最高的组合，再重算余点和未学前置。没有适配项则留点 |

**先核对适用条件。** 目标脚质、距离、场地必须具体。前列用 `Style.PACE`，领头用 `Style.FRONT`，居中用 `Style.LATE`，后追用 `Style.END`。只有技能本身确实通用的条件才填 `ANY`。目标技能及其未学前置都须适配。其余发动条件、回复时机和回复量需本人确认，只有效果足以用于本次目的时才填 `effective=true`。耐力门槛按本场手动估算，不用固定数值猜胜率。

**再核对价格。** 每个技能填当前显示的单级费用，已打折的价格直接使用。若界面显示合计价，请先核清各级增量，避免重复计费。前置填完整名称，已确认无需前置填空串。支持单一前置逐级串联、共享前置和已经学过的前置。遗漏、循环、同名或无法核对的分支均应暂停。实际可用点数为当前技能点减保留点。

**最后比较收益。** 目标适配分由用户按 1 到 5 填写，指定技能白因子加 3 分。该加分只用于最后分配，学习后仍须经过游戏抽选。每轮只按目标技能计算收益，计入所需全部前置的增量费用。比值相同时取总价低者，再按适配优先级和名称排序。逐轮选择可能错过更好的整体组合。手动学习一步后若价格或可选范围改变，须重新输入。

```java
import static io.github.umafarm.local.SkillTiming.*;

// 以下语句放在方法内。技能名、门槛和费用均为合成示例
State now = new State(Stage.BEFORE_RACE, Style.PACE, Distance.LONG, Surface.TURF,
        Effect.NONE, 750, 800, 220, 20);
Skill recovery = new Skill("回复甲", 70, "", Effect.RECOVERY, Style.PACE,
        Distance.LONG, Surface.TURF, true, 2, false);
Skill expensive = new Skill("回复乙", 100, "", Effect.RECOVERY, Style.ANY,
        Distance.ANY, Surface.ANY, true, 5, true);
Report plan = SkillTiming.plan(now, true, 2, recovery, expensive);
System.out.println(plan.reason);
for (Pick choice : plan.picks) System.out.println(choice.steps + " " + choice.reason);
```

两个示例各自独立使用相应类的导入。技能例中 `State` 的最后四个数字依次为当前耐力、目标耐力、技能点和保留点，其后可传入已学技能全名。`plan` 的第二项只在清单和费用均已核实时传 `true`，第三项为完整候选数。输出的 `PLAN` 是人工复核顺序，不会学习技能或点击参赛。

[技能测试](../tests/android/SkillTimingTest.java) 中，平时耐力达到 800 且无风险时花费 0。临赛耐力为 750、目标为 800 的长距离场景只建议回复甲，花 70 点。最后分配另用一组样例，170 点留 20 点，前置 50 点、目标 60 点、补充 40 点，共用前置只计一次，总花费 150 点。

### 哪些情况需要提前学习

[繁中支援卡图鉴](https://wiki.biligame.com/umamusume/【燦爛】目白拉茉奴)与[卡片攻略](https://gamewith.jp/uma-musume/article/show/388776)列出「燦爛」目白拉茉奴的固有效果。每个符合条件的已学速度技能使该卡训练效果提高 4%，最多五个。这只影响该卡的训练效果，不能直接加到五维或胜率上。

已确认该卡和固有效果、仍有训练机会、且候选是有折扣的新速度技能时，可用 `SkillTiming.trainingBonus` 替代单纯等待提示。输入已计入加成的技能数、可提前支出的上限和完整候选列表。保留预算后，择一项适配度至少 4、无需前置、成本最低的速度技能，再重新核对。该门槛是开发假设。未知计数要暂停，加速、回复与重复升级不按新速度技能计算。赛前有明确风险时仍优先处理风险。

## 合成回放

[ClimaxStrategyTest.java](../tests/android/ClimaxStrategyTest.java) 在上例基础上加入选修赛、智力训练和休息。三列使用相同的五维目标与候选，只切换目标权重。

| 候选 | 比赛白因子 | 速度蓝因子 | 实战大赛 |
|---|---:|---:|---:|
| 目标杯 | **137** | 54 | 70 |
| 选修赛 | 38 | 26 | 38 |
| 速度训练 | 35 | **119** | 86 |
| 智力训练 | 47 | 63 | **105** |
| 休息 | 28 | 28 | 28 |

切回比赛白因子，已连续参赛两场时两场比赛都被排除，智力训练以 47 分居首。体力改成 25、此前无连赛时，休息以 80 分居首。单独比较事件时，正常体力优先拿技能点和羁绊，低体力优先恢复，漏掉一行会暂停。

在仓库根目录用 JDK 17 和 PowerShell 可单独复跑，测试采用 Java 8 语法和目标字节码。

```powershell
$src = "android/src/io/github/umafarm/local"
$out = "build/climax-test"
New-Item -ItemType Directory -Force -Path $out | Out-Null
javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -proc:none -d $out "$src/RunnerNames.java" "$src/ClimaxStrategy.java" "$src/SkillTiming.java" tests/android/ClimaxStrategyTest.java tests/android/SkillTimingTest.java
if ($LASTEXITCODE -eq 0) {
    java -cp $out io.github.umafarm.local.ClimaxStrategyTest
    if ($LASTEXITCODE -eq 0) { java -cp $out io.github.umafarm.local.SkillTimingTest }
}
```

回合策略和技能时机的合成检查只验证上述输入下的排序和暂停行为，未测实机胜率、因子产率或整局完成率。
