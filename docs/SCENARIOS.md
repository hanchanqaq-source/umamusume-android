# 按用途挑选繁中服剧本

在「培育计划」中先选角色，再按需要选用途、距离或属性，点剧本卡片查看训练目标、双亲试配和支援卡建议。推荐排序不会隐藏其他剧本。种马选主属性和可选的副属性，优先展示同时匹配的剧本。大赛马选场地、距离和跑法，初始适性用于推荐已拥有的角色。计划不会改游戏的卡组或赛程。游戏仍需手动进本。非 URA 计划下禁用旧版 URA 自主开局。

下表按本次繁中服剧本列表的顺序整理。推荐方向是攻略和玩法的归纳，未测定各剧本的出货率或当前版本的最强排名。重点分清两种属性。

- **蓝因子**看本体结算。目标属性优先争取 1100，多项达到该值仍有随机性。大丰食祭的耐力上限偏低，想刷耐力蓝因子可先看机械或无人岛。[因子周回](https://gamewith.jp/uma-musume/article/show/258843) · [社区统计](https://umamusustation.com/blue_factor_analysis.html)
- **剧本白因子**看继承触发时的加成。表中的加号表示同一因子带来的组合。写“一项”的行有不同分支，不保证抽到其中哪一种。[剧本因子资料表](https://kamigame.jp/umamusume/page/236712404531020391.html)

| 剧本 | 先看这个本的情况 | 剧本白因子方向 |
|---|---|---|
| URA 决胜系列赛 | 熟悉角色目标，测试日常和基础配队 | 速度＋耐力 |
| 青春杯 | 团队强化，想给后代补力智 | 力量＋智力 |
| [巅峰杯](https://gamewith.jp/uma-musume/article/show/320070) | 历战与比赛因子。对照双亲的共同胜场，自行安排 GⅠ 和休整 | 耐力＋毅力 |
| [繁星演唱会](https://gamewith.jp/uma-musume/article/show/353546) | 以友情训练、学歌和表演为主 | 速度＋毅力 |
| [顶尖大师赛](https://gamewith.jp/uma-musume/article/show/388788) | 控制知识碎片与女神睿智，补速力 | 速度＋力量 |
| [L’Arc 计划](https://gamewith.jp/uma-musume/article/show/409161) | 较短周回。远征与凯旋门压缩常规赛历 | 耐力＋力量 |
| [U.A.F.](https://gamewith.jp/uma-musume/article/show/435363) | 一哩或中距离实战，利用商量调整训练 | 速度、力量、毅力中的一项＋技能点 |
| [大丰食祭](https://gamewith.jp/uma-musume/article/show/455170) | 短距离或一哩。力量、毅力训练和料理配合 | 五维中的一项＋技能点 |
| [机械赛马娘](https://gamewith.jp/uma-musume/article/show/465315) | 中长距离，优先长距离耐力需求 | 五维中的一项＋技能点 |
| [The Twinkle Legends](https://gamewith.jp/uma-musume/article/show/483380) | 多距离实战，兼顾力量与毅力 | 力量＋毅力 |
| [欢迎来到无人岛](https://gamewith.jp/uma-musume/article/show/499493) | 按用途安排设施，先核对剧本友人和卡组 | 耐力＋智力 |

在「查看赛程」选年度，点「增减本年比赛」可从三条草地参考路线的同年比赛增减，同一半月只保留一场。连续三场会提示。点「恢复本年」撤销该路线本年调整。点「选用路线」返回后，仍需「保存计划」才会保存。调整不改变原始攻略，额外比赛须自行核对适性和报名资格。

## V0.6 参考赛程

在「培育计划」选巅峰杯，点「查看赛程」，顶部可切换草地路线。新手级、经典级和资深级分别查看。赛期与粉丝门槛参考[繁中赛事表](https://wiki.biligame.com/umamusume/繁中比赛)。路线依据[轮换思路](https://gamewith.jp/uma-musume/article/show/320515)、[比赛组合](https://kamigame.jp/umamusume/page/201199570305184520.html)和[一哩至中距离案例](https://www.mukakin-blog.com/487713240.html)另行编排。可在 [ClimaxCalendar.java](../android/src/io/github/umafarm/local/ClimaxCalendar.java) 核对每个半月的赛事。

| 草地路线 | 新手 / 经典 / 资深 | GⅠ 场次 | 练习重点 |
| --- | --- | --- | --- |
| 短距＋一哩 | 6 / 11 / 10 | 11 | 速度、力量和短途与一哩赛事 |
| 一哩＋中距 | 6 / 10 / 10 | 14 | 以三后冠为例，顾及 2400 米耐力 |
| 一哩＋中长距 | 6 / 11 / 12 | 17 | 经典三冠及资深春秋三冠。先核对长距离适性和回复技能 |

三条路线都只列常规候选，未计出道与最终三场。每个半月只排一场，最多连续两场，经典与资深级七八月留给集训。优先 GⅠ，其余按成绩点、体力、粉丝和训练收益取舍。错过或未胜时须自己调整。列表不会预订比赛。其他剧本目前有练法和卡组示例，尚无逐月赛程。

## 剧本支援卡示例

[模板](../android/src/io/github/umafarm/local/ScenarioBuilds.java)按下列攻略归纳，卡名可与[繁中支援卡图鉴](https://wiki.biligame.com/umamusume/繁中支援卡图鉴)核对。初始适性可对照[繁中角色图鉴](https://wiki.biligame.com/umamusume/繁中赛马娘图鉴)。每行是对应路线的一种试配，包含可借用的位置。不同版本、卡面、技能与突破会影响结果，实际选择须复核。

| 剧本与配队参考 | 六个位置 |
| --- | --- |
| [URA](https://altema.jp/umamusume/ikuseikotu) | 3 速 2 智 1 友 |
| [青春杯](https://kamigame.jp/umamusume/page/174267897143647501.html) | 2 速 3 智 1 友 |
| [巅峰杯](https://kamigame.jp/umamusume/page/199209050850761650.html) | 2 速 3 智 1 友，长距离时用 1 耐换下 1 智 |
| [繁星演唱会](https://kamigame.jp/umamusume/page/225282655699127679.html) | 3 速 2 智 1 友 |
| [顶尖大师赛](https://altema.jp/umamusume/glandmasterssupport) | 2 速 1 力 2 智 1 团队 |
| [L’Arc](https://kamigame.jp/umamusume/page/278241793512886692.html) | 3 速 1 耐 1 智 1 友 |
| [U.A.F.](https://kamigame.jp/umamusume/page/303700448433467722.html) | 2 速 1 耐 1 毅 1 智 1 友 |
| [大丰食祭](https://kamigame.jp/umamusume/page/322466089235653999.html) | 2 速 1 力 1 毅 1 智 1 友 |
| [机械](https://gamewith.jp/uma-musume/article/show/470418) | 2 速 2 耐 1 力 1 智 |
| [The Twinkle Legends](https://gamewith.jp/uma-musume/article/show/483380) | 2 速 1 耐 1 力 1 智 1 团队 |
| [无人岛](https://gamewith.jp/uma-musume/article/show/499493) | 2 速 1 耐 1 力 1 智 1 友 |

计划里的「想传的技能」指结算时要核对的技能因子。大赛马的「想学的技能」用于规划本局。试配会带入首项名称，请根据实际白因子调整。

「我的卡池」使用手填卡片试配。按目标调整六个位置时，会从重复的类型中抽一个位置补上缺少的主、副属性，剧本友人或团队卡保留。按同名角色去重，最多借一张。会提示缺口，尚不能替玩家读取卡池。双亲的共同 GⅠ 胜场是[相性参考因素](https://gamerch.com/uma/846359)之一。候选排序不等于游戏相性数值。

## 小栗帽［星光躍動］的历战路线

[小栗帽［星光躍動］（原皮）](https://gamewith.jp/uma-musume/article/show/260895)可按草地一哩或中距离前列起步。长距离先查继承后的适性和有效回复。沙地适性另查。[小栗帽［奇蹟白星］（圣诞帽）](https://gamewith.jp/uma-musume/article/show/348121)另看回复发动次数。只看到角色名时不能判断衣装。

1. 出道前优先羁绊、干劲和低风险训练。看卡组缺哪一类，避免单纯追逐已经很高的属性。
2. 新手级按粉丝数和状态选一哩重赏，12 月前段按实际可选场次择一，后段评估希望锦标。经典级核对皋月赏、日本德比、菊花赏。资深级评估大阪杯、春季天皇赏和宝冢纪念。秋季可考虑秋季天皇赏、日本杯和有马纪念。名单是候选，须核对剧本日期、参赛条件、连赛与剩余体力。
3. 把夏季集训和剧本商店的临时补给一起规划。剧本商店使用本局点数，日常限时特卖使用持有金币，两者必须分别判断。不要以固定场次掩盖属性落后或连续出赛风险。
4. 先看本回合能否过目标赛。足够时保留技能点等待提示降价，长距离有明确缺口时考虑适配回复，最后按实际费用、前置和目标白因子学习。见[回合与技能策略](STRATEGY.md)。

可交叉核对 [BWIKI 配卡与起手](https://wiki.biligame.com/umamusume/巅峰杯竞技场配卡及育成思路%28已施工完毕%29)、[繁中服巅峰杯攻略](https://forum.gamer.com.tw/C.php?bsn=34421&snA=11552)、[历战赛程示例](https://forum.gamer.com.tw/C.php?bsn=34421&snA=11620)和 [B 站小栗帽育成分享](https://www.bilibili.com/video/BV1hPaYzrEi8/)。视频页面只用作进一步查阅的线索。不同服务器或旧版本的固定赛程不能直接当作当前版本胜率依据。

## 事件包与复盘

先查[角色和支援卡事件索引](https://gamewith.jp/uma-musume/article/show/259587)。相同卡片与版本可跨角色复用，角色衣装专属事件另行保存。库中建议只适用于其写明的前提。未知来源、同名、选项变化或资料冲突时停止推断。用游戏的「選項效果」核对新分支，记录各个可能结果，并另记这次实际结果。

| 核对对象 | 应记录的差异 |
|---|---|
| [原皮小栗帽晚餐](https://gamewith.jp/uma-musume/article/show/300818) | 速度和毅力之间的取舍随当前差距与配卡变化 |
| [中山庆典独食](https://gamewith.jp/uma-musume/article/show/300638) | 羁绊相同时比较后续中山、阪神赛场的覆盖 |
| [神鹰法国菜](https://gamewith.jp/uma-musume/article/show/414368) | 第一项的速度、羁绊和提示等级有分支，第二项偏回复和技能点 |

「历战复盘」可修改五维，比较两种属性事件。它不读取本局数值。需要完整匹配的静态规则可按 [UMA1 格式](V0.3.md)本地导入，全量更新前核对来源和版本。「事件笔记」的未核实记录不会自动变成规则。开发用的实机画面、玩家数据、私有导入包均不随源码分发。
