# Reinhardt's HBM NeoforgePort R26102601

Minecraft 1.21.1 · NeoForge 21.1.250+

本文仅记录 `R26102501` 之后新增并纳入本次构建的内容，不重复上一版及更早版本已记录的更新、流体清单和机器配方清单。

This note covers changes added after `R26102501` and included in this build. It does not repeat changes, fluid inventories, or machine-recipe inventories already documented in earlier releases.

## 本版本新增与修复 / Changes and Fixes

### 基岩矿脉与高版本地质 / Bedrock Deposits and Modern Geology

- 补全基岩矿生成开关关闭时的经典模式链路：按旧版每三个区块尝试一次，在选取中心坐标前按配置权重抽取单一矿种；新式丰度模式仍为默认模式，天体矿床保留独立组成分支。
- 将主世界和下界矿物生成适配到 1.21.1 的原生基岩层与宿主岩石：主世界使用石头/深板岩地质，下界钕矿使用下界岩和现代下界矿物；移除不再适用于现代主世界的旧深层石注册，保留航天分支自身的深层岩石路径。
- 补齐旧版阶段型与现代等级型基岩矿的粉碎、离心、结晶、电解、热解、组合熔炉及电弧炉处理入口；相关专用处理配方现可在 JEI 中查看。丰度扫描仪也能识别深层矿石与奥斯矿石。
- 修正放射性矿石方块被错误当作整区块持续辐射源的问题。矿石掉落物仍保留自身辐射属性，地下矿脉不再把无关地表玩家卷入环境辐射。

- Completed the classic bedrock-ore generation branch used when the new-abundance switch is disabled: it attempts once per three chunks and rolls a single resource from configured weights before choosing the deposit center. The new abundance mode remains the default, and celestial deposits retain their separate composition branch.
- Adapted Overworld and Nether ore generation to Minecraft 1.21.1 host geology: Overworld deposits use stone/deepslate, while Nether neodymium uses netherrack and the modern Nether ore. Retired legacy depth-stone registration that no longer fits modern Overworld geology while preserving the Space Travel branch's separate depth-rock path.
- Completed processing entry points for legacy-stage and modern-grade bedrock ores across shredding, centrifuging, crystallizing, electrolysis, pyrolysis, combination smelting, and arc furnaces. Their dedicated processing recipes are now visible in JEI. The abundance scanner also recognizes depth ores and Australium ore.
- Fixed radioactive ore blocks being treated as continuous chunk-wide radiation sources. Dropped ore items retain their radiation traits, while underground ore veins no longer expose unrelated surface players to environmental radiation.

### 异虫旧版行为核对 / Glyphid Legacy Behavior Parity

- 递归核对异虫属性、索敌、任务路点、攀爬、挖掘、巢穴生成、专属攻击、伤害判定、投射物和死亡副产物。普通放射性异虫现在保持旧版实际刷出时的 1.0 移速与 2 点攻击；旧版源码中的移速×2和攻击×5因刷怪器在构造后才写入子型而没有生效，新版不再额外施加这两项倍率。专属变体仍使用各自旧版属性。
- 移除新版导航在路径结束后额外等待 10 tick 的重试间隔，使异虫能在路径完成后的首个 AI tick 继续执行任务路点；收紧 Brawler 坠落豁免至旧版对应伤害类型。
- 补全旧版伤害类别差异：添加非绝对的 `electric` 伤害类型供 EMP 使用，并与绝对伤害 `electricity` 分离；补回 `BOXCAR` 豁免及旧版核爆、激光、电类、亚原子和爆炸伤害的异虫阈值/减伤处理。
- 修正自然巢穴支撑与 Scout 选址的实心方块判定、巢穴中心凋灵骷髅映射及睡眠引导坐标更新；酸液喷射物的发射方向、速度、水中阻力和延迟自伤判定按旧版行为校准。

- Recursively audited Glyphid attributes, targeting, task waypoints, climbing, digging, hive generation, variant attacks, damage rules, projectiles, and death drops. Ordinary radioactive Glyphids now retain the legacy spawned values of 1.0 movement speed and 2 attack damage. The old source's 2x speed and 5x attack modifiers were not applied because the spawner assigned the subtype after construction; the port no longer adds those multipliers. Dedicated variants retain their own legacy stats.
- Removed the extra 10-tick navigation retry delay so Glyphids resume waypoint tasks on the first AI tick after a path completes. Restricted Brawler fall immunity to the legacy damage type.
- Restored legacy damage-category distinctions: EMP now uses the non-absolute `electric` damage type, separate from absolute `electricity`; `BOXCAR` immunity and the legacy Glyphid damage-threshold/resistance handling for nuclear, laser, electric, subatomic, and explosion damage are restored.
- Corrected solid-block checks for natural-hive supports and Scout site selection, the wither-skeleton skull used at hive centers, and sleep-guidance coordinate updates. Acid-spray direction, velocity, water drag, and delayed self-hit behavior now follow the legacy implementation.

### 充电与燃料补充设备 / Charger and Refueler

- 修复充电站对多块电池的需求计算与供电分配；仅在设备进入工作周期后请求电力，并按剩余容量分配输入。调整充电站模型方向以匹配方块朝向。
- 修复燃料补充站的流体端口朝向和抽取方向；补充目标现包括手持物、装备栏中的喷气背包/护甲，以及护甲模块中的可填充容器。

- Corrected charger demand and power distribution for multiple batteries. The charger requests power only after entering its operating cycle and distributes input according to remaining capacity. Fixed the charger model's orientation to match the block facing.
- Corrected the refueler's fluid-port facing and drain direction. Refueling now handles held items, equipped jetpacks/armor, and fillable containers installed in armor modules.

### 配方、物品容器与模型 / Recipes, Containers, and Item Models

- 对齐旧版罩灯的光照等级：三个亮灯变体发出 15 级光照，三个熄灭变体保持 0 级；旧版方向光束的独立发光行为不变。
- Restored the legacy spotlight light levels: all three lit variants emit level 15 and all three off variants emit level 0. The separate legacy directional-beam emission remains unchanged.
- 为高级合金护甲补齐头盔、胸甲、护腿和靴子的合成配方。
- 消辐宁注射器使用后返还空 IV 袋；背包已满时将空袋掉落在地。
- 修正电动斧、电钻、铲子和电锯物品模型引用的动画贴图与 handheld 模型类型，消除贴图错误和扁平物品姿态。

- Added crafting recipes for all four advanced-alloy armor pieces: helmet, chestplate, leggings, and boots.
- RadAway syringes now return an empty IV bag after use, dropping it if the inventory is full.
- Corrected the animated textures and handheld model parents for the electric axe, drill, shovel, and chainsaw items.

### 卫星坐标界面背景 / Satellite Coordinate Screen Background

- 在上一版禁用常规界面背景后，再明确禁用坐标界面的专用模糊后处理入口，避免其他 Screen 绘制路径直接调用 blur hook 时重新模糊世界画面。坐标面板、输入框和连接指示不变。

- In addition to disabling the normal screen background, the coordinate screen now explicitly disables its dedicated blur post-processing hook, preventing alternate Screen rendering paths from blurring the world. The coordinate panel, text fields, and connection indicators are unchanged.

## 验证与发布状态 / Verification and Release Status

- 发布版本：`R26102601`；NeoForge 元数据版本：`1.0.0-R26102601`。
- `compileJava` 通过（有 4 条 NeoForge 过时 API 警告）。`validateModernOreGeology`、`validateBedrockOreAbundanceParity` 和 `validateGlyphidSpawnSafety` 均通过。
- 常规、528、昂贵配方及 528+昂贵配方四种运行时审计均通过，分别载入 5,694、5,703、5,672 和 5,681 条配方；常规与 528 模式的物品获取审计均为 0 个未解决物品组。机器配方覆盖审计为 564 个方块、48 个工作类型、0 个问题。
- `validateJarIntegrity` 检查了 JAR 中 32,826 个可读条目。`deployClientMod` 成功部署到 `1.21.1-NeoForge_21.1.250/mods`；部署文件与构建产物 SHA-256 一致：`68F215FD2D38876392A5F461BE8F350FC0ED919CA3A9022B7807704F0E17063E`，目标目录仅保留一个本模组 JAR。
- 自动化校验不能替代游戏内实测；卫星坐标界面的模糊效果仍需在客户端确认。本次未上传到 CurseForge 或其他发布平台。

- Release identifier: `R26102601`; NeoForge metadata version: `1.0.0-R26102601`.
- `compileJava` passed (with four NeoForge deprecated-API warnings). `validateModernOreGeology`, `validateBedrockOreAbundanceParity`, and `validateGlyphidSpawnSafety` passed.
- Runtime recipe audits passed in regular, 528, expensive, and 528+expensive modes with 5,694, 5,703, 5,672, and 5,681 loaded recipes respectively. Item-acquisition audits found zero unresolved groups in regular and 528 modes. Machine-recipe coverage reported 564 blocks, 48 work families, and zero problems.
- `validateJarIntegrity` verified all 32,826 readable JAR entries. `deployClientMod` deployed successfully to `1.21.1-NeoForge_21.1.250/mods`; the deployed file matches the build artifact SHA-256: `68F215FD2D38876392A5F461BE8F350FC0ED919CA3A9022B7807704F0E17063E`. The target directory contains one mod JAR.
- Automated checks do not replace in-game confirmation; the satellite coordinate screen's blur behavior still needs client verification. This release has not been uploaded to CurseForge or another distribution platform.
