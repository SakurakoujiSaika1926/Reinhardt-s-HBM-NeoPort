# Reinhardt's HBM NeoforgePort R26110801

Minecraft 1.21.1 · NeoForge 21.1.250+

本文只记录 `R26110401` 之后并纳入 `R26110801` 的更新和修复；`R26110401` 文档已有的内容不重复列出。

This note covers only changes made after `R26110401` and included in `R26110801`. Changes already documented for `R26110401` are not repeated.

## 中文更新说明

### 结构生成与多方块设备

- 修复结构模板中的大型设备被逐格生成为多个设备核心的问题。对出现于结构文件中的多方块设备按 1.7.10 的 dummy 链路恢复核心与 dummy 方块，避免核心重叠、碰撞箱异常和结构无法正常使用。
- 修正结构在起伏地形上的高度锚定：按旧版结构生成区块的 16×16 高度采样与各结构自身偏移计算放置高度，不再用整座模板的平均地形高度把结构起始侧压入地下。
- 补齐太空维度结构选择数据，并分别保留各结构对应的生物群系条件、生成权重、高度范围和拼接限制；修正普通主世界起重机的旧版高度偏移。

### SA326 装备与武器

- 恢复希布拉迪姆 326 剑命中目标时的辐射效果，并接入统一的目标辐射结算。
- 完善完整 326 护甲套装的伤害抗性：物理伤害按旧版的 10 点阈值与 65% 减免处理，其他可抵抗伤害按 5 点阈值与 50% 减免处理；补上非玩家生物穿戴时的结算，并避免 Sedna 专用伤害路径重复减伤。

### 矿石处理配方

- 补齐核融钻石矿石的结晶器处理链路，并将其加入钻石矿石标签。配方恢复旧版钻石矿石词典覆盖范围、600 tick 基础时间与 0.05 产率；移除错误添加的过氧化物消耗条件。

### 流体容器、储罐与攀爬

- 继续按 1.7.10 校正储罐和桶的物品流体容器槽位判定、装卸顺序及空容器返回规则；机器储罐与桶类设备分别使用各自的槽位行为，避免把普通机器槽规则套到桶上。
- 修复耐强腐蚀桶无法存放强酸、磁约束桶无法存放星流浆的问题。损坏判定按桶的具体类型执行：塑料桶仍会被腐蚀性流体或高温流体破坏，耐腐蚀桶和预定用于星流浆的磁约束桶不再错误套用机器储罐的损坏逻辑。
- 恢复标准大型储罐旧版的攀爬区域：依据储罐朝向检测固定的窄梯形区域，不把其他 dummy 面或储罐类型误判为可攀爬面。

### 装备供能与耐久

- 恢复 Blackjack（月神）动力护甲电量耗尽后的旧版致命处理；护甲失去供能时会触发对应伤害，不再只显示失效状态。
- 重新核对工具和护甲的耐久设置：保留旧版有耐久物品的数值；对旧版免耐久物品设置不可破坏组件，修正零耐久工具、特殊武器及护甲被错误损坏或一击摧毁的问题。
- 修正特殊武器的属性构造，避免通用工具属性覆盖单件物品的耐久配置；零耐久等级的工具、动力护甲和 No.9 头盔按对应旧版行为处理。

### 辐照仓输入

- 确认辐照仓的四种旧版工作配方均已存在，没有新增或臆造配方。
- 将胶囊槽和材料槽改为按已加载配方判定输入，只有可组成有效配方的粒子胶囊和材料锭才能放入；粒子缓存中的胶囊也参与材料槽校验。配方按钮和其他槽位行为保持原样。

## English Changelog

### Structure Generation and Multiblock Machines

- Fixed large machines in structure templates being migrated as a separate machine core at every occupied block. Structure entries now reconstruct the 1.7.10 dummy chain into one core and its dummy blocks, preventing overlapping cores, incorrect collision boxes, and unusable generated machines.
- Corrected structure height anchoring on uneven terrain. Placement now uses the old 16×16 generation-chunk height sample and each structure's own offset instead of averaging the full template footprint, which could bury the template's start side.
- Completed structure-selection data for space dimensions while retaining each structure's biome conditions, generation weight, height range, and jigsaw limits. Corrected the ordinary Overworld crane's old height offset.

### Schrabidium-326 Equipment and Weapons

- Restored radiation on hit for the Schrabidium-326 sword through the common target-radiation calculation.
- Completed full-set damage resistance for Schrabidium-326 armor: physical damage uses the old 10-point threshold and 65% reduction; other resistible damage uses a 5-point threshold and 50% reduction. Resistance now also applies to non-player wearers, without reducing Sedna-specific damage twice.

### Ore Processing Recipe

- Restored the crystallizer processing path for Sellafield diamond ore and included it in the diamond-ore tag. The recipe now follows the old diamond-ore dictionary coverage, 600-tick base duration, and 0.05 productivity, without the incorrectly added peroxide cost.

### Fluid Containers, Tanks, and Climbing

- Continued aligning item-fluid-container slot checks, transfer order, and returned empty containers with 1.7.10. Machine tanks and barrel-type blocks now use their respective slot behavior instead of sharing the machine-tank rules.
- Fixed corrosion-resistant barrels rejecting strong acids and magnetic-containment barrels rejecting Stellar Flux. Damage behavior is variant-specific: plastic barrels remain vulnerable to corrosive or hot fluids, while corrosion-resistant barrels and the magnetic barrel intended for Stellar Flux no longer inherit machine-tank damage checks.
- Restored the standard large fluid tank's narrow 1.7.10 climbing area. Detection follows the tank facing and does not treat unrelated dummy faces or tank variants as climbable.

### Powered Armor and Durability

- Restored the old lethal response when Blackjack powered armor runs out of charge; depleted armor now triggers the corresponding damage instead of only displaying a disabled state.
- Rechecked tool and armor durability against the old version. Items that had durability retain their old values; items that were meant to be unbreakable now carry the unbreakable component, fixing unintended wear and one-hit breakage.
- Corrected special-weapon property construction so shared tool attributes no longer overwrite per-item durability. Zero-use tool tiers, powered armor, and the No. 9 helmet now follow their corresponding old behavior.

### Exposure Chamber Inputs

- Confirmed that all four old exposure-chamber recipes are present; no new or guessed recipes were added.
- Particle-capsule and material slots now validate against loaded recipes, accepting only particle capsules and ingots that form a valid recipe. The cached particle capsule is also considered when checking the material slot. Recipe-button and other slot behavior remain unchanged.

### 本次增补：基岩矿脉、处理链与世界生成

- 对普通主世界及深板岩层的基岩矿脉生成、矿脉类型、丰度、矿物等级、资源采样和放置后处理进行了完整回查。深板岩层使用 1.21.1 原生深板岩适配；矿脉生成不再依赖旧版深层岩石方块映射。
- 按 1.7.10 普通 HBM 的采样路径校正丰度计算、区域采样与矿脉放置参数；核对经典模式关闭时从配置到生成的整条处理链，避免开关状态与实际世界生成分叉。
- 将基岩油田与基岩矿脉的变体身份分开处理，修正不同内容共用变体编号造成的矿脉识别、资源读取和生成混淆。
- 校正矿脉方块实体的初始状态、存档加载和未配置节点回退；避免未初始化资源在内存中显示成虚假的矿物，同时保留旧版对应的默认粉末回退行为。
- 核对开采、采矿扫描、挖掘机及相关机器的资源读取与产出；修复离心机多格输出容量预检，避免满输出槽时先消耗输入或丢失副产物，并按旧配方的分离结果保留重复物品的独立输出堆。
- 复核基岩矿脉各处理设备的配方和缺失链路，移除不成立的配方，修正与旧版不符的输出，并补齐已核实缺失的矿物处理路径。为矿脉等级和六类变体补齐物品模型覆盖；配方 JSON、模型及纹理引用通过静态校验。

### 本次增补：实体、战斗与装备

- 按普通 1.7.10 HBM 对齐异虫的刷新状态、移动速度变化、追击与攻击路径；修正刷怪蛋生成后属性未随子型更新而造成的异常速度，并复查异虫对玩家的实际命中行为。
- 校准地狱煤炭与腐败广播的伤害频率；修复空袭指示器无法召唤轰炸机、手动炮台弹丸异常上飘等实体行为问题。
- 复核鸭子与鸭神的生成、豌豆击杀、召唤压力及冷却逻辑，并对齐核爆伤害行为；恢复核爆白色爆闪及屏幕震荡效果。
- 修复裁决剑攻击能量消耗，核对并恢复 SA326 套装抗性与武器辐射效果；校正铅苹果和 SA326 苹果按粒、锭、块合成时分别保留各自效果。
- 复核锆诺克斯反应堆燃料棒与二氧化碳的热量计算和安全边界，修正碎片贴图颜色；修复 DFC 聚变融毁的立场干扰、爆炸类型和钨箱转换触发链路。
- 修正战利品容器取走物品后仍显示假物品的问题；装备附魔与微型黑洞的物品行为及崩溃风险一并复核。枪械战利品继续从 TACZ 获取随机掉落，不把枪械本体移植进模组。
- 修正 Sable 子层级内多方块 dummy 的核心坐标重连，限制渲染区块对无效跨空间坐标的查询，避免结构移动后触发区块编译越界崩溃。

### 本次增补：机器、流体与界面

- 新增 RoR 计算中继和网络分离器的移植实现，并接入模块化喷气背包相关内容；不在修正文本或玩家可见名称中添加旧版标记。
- 完善 ME 装配机样板供应器与 AE2 的软兼容：保留频道占用、物品输出和漏斗输入等供应器行为，并将配方标识传递给装配机以避免逐 tick 轮询。
- 修复电池座与设备直接相邻供电时的异常；调整柴油发电机工作动画，使运动部件按实际工作状态驱动，不再整机抖动。
- 修复 ICF 聚变反应堆与聚变反应堆容器的物品槽交互、配方选择和流体切换问题；两个设备使用各自独立的 Screen 与 Menu，电解机输入流体也按旧版流体标识符切换。
- 修正储罐、管道和流体容器的流体类型贴图/着色，以及物品容器进入机器流体槽的交互；修复高炉烟道气排出、强酸与星流浆储存、辐照仓输入、铸造模具显示和装甲改装台槽位行为。
- 修复卫星指示器界面的模糊蒙版、超级计算机液体界面偏移、配方按钮提示重叠等界面问题，并复核目标指示器与战利品容器交互。

### 本次增补：世界、结构、渲染与环境效果

- 修复结构中大型设备生成核心/dummy 组合、结构高度锚定及充电站朝向；避免整机核心重复生成、设备碰撞箱重叠及结构过度埋入地形。
- 复核巨型安全门、联盟号发射台及其他大型门的动画轨迹和定格状态，修正门部件碰撞残留；校正定日镜朝向和基岩矿脉外观。
- 校正污染扩散的源区块坐标，核对柴油发电机、内燃机、加热炉和火力发电机的污染接入；肺部燃烧按玩家与车万女仆的累计时间结算，不扩展到所有生物。
- 修复罩灯照明、辐射尘爆炸后处理及流体/矿脉贴图；增补下界深层岩资源贴图并按高版本方块体系使用。

### 发布前复核补充

- 修正钛副产物粉末的配方输入，改为读取钛副产物而不是普通矿石；物品获取审计现无未解析配方输入。
- 将矿渣斜槽的八个流体端口按四种水平朝向逐一列出，并与旧版端口坐标核对；修复网络分离器跨区块渲染边界，并为基岩矿石表层渲染登记了单方块范围。
- 修复激光起爆器 OBJ 的材质绑定，使其使用模型资源定义的材质；几何数据保持原样。

### Additional Updates: Bedrock Deposits, Processing, and World Generation

- Re-audited bedrock-deposit generation, deposit types, abundance, ore grades, resource sampling, and post-placement processing in the Overworld and deepslate layers. The 1.21.1 deepslate layer now uses native deepslate adaptation instead of mapping to the removed old deep-rock block.
- Corrected abundance and placement parameters against the ordinary 1.7.10 HBM sampling path. Verified the full generation path when Classic mode is disabled so configuration and actual world generation stay consistent.
- Separated bedrock oil-field and mineral-deposit variant identities to prevent shared variant indices from mixing deposit recognition, resource lookup, and generation.
- Corrected deposit block-entity defaults, save loading, and unconfigured-node fallback. Uninitialized resources no longer appear as phantom in-memory ores, while the old corresponding powder fallback is retained.
- Audited mining, deposit scanning, excavator, and machine resource reads and outputs. Centrifuge output-capacity checks now simulate allocation across all output slots before consuming inputs; repeated items from old recipes remain separate output stacks where required.
- Rechecked processing recipes and missing bedrock-deposit paths, removed invalid recipes, corrected outputs that differed from the old recipes, and restored verified missing processing routes. Added model coverage for ore grades and six deposit variants; recipe JSON, models, and texture references pass static validation.

### Additional Updates: Entities, Combat, and Equipment

- Aligned glyphid spawning, movement changes, pursuit, and attacks with ordinary 1.7.10 HBM. Fixed subtype attributes not being reapplied after spawn-egg initialization, which caused abnormal movement speed, and rechecked actual hit behavior against players.
- Corrected damage intervals for Hell Coal and Corrupted Broadcast; fixed the airstrike indicator failing to summon bombers and manually controlled turret projectiles drifting upward.
- Rechecked duck and Duck God spawning, pea kills, summoning pressure, and cooldowns, and aligned nuclear-blast damage behavior. Restored the nuclear white flash and screen-shake effects.
- Restored the Verdict sword's energy cost and rechecked SA326 set resistance and weapon radiation. Lead and SA326 apple recipes now retain the effect associated with the powder, ingot, or block ingredient used.
- Rechecked Zirnox fuel-rod and carbon-dioxide heat calculations and safety thresholds, and corrected debris tint. Fixed DFC fusion-meltdown field interference, explosion type, and tungsten-crate conversion trigger path.
- Fixed loot containers retaining ghost items after their contents are taken. Rechecked equipment enchantment and miniature-black-hole item behavior and crash risks. Firearm loot continues to use randomized TACZ drops; firearms themselves are not added to this mod.
- Corrected multiblock dummy core relinking inside Sable sub-levels and guarded chunk rendering from invalid cross-space coordinates to prevent section compilation crashes after structures move.

### Additional Updates: Machines, Fluids, and Interfaces

- Added the RoR calculation relay and network separator, and ported modular jetpack content without adding old-version labels to player-facing text.
- Added optional AE2 integration for the ME Assembly Machine Pattern Provider. It retains channel use, item output, and hopper input while forwarding recipe identity to the machine instead of polling recipes every tick.
- Fixed adjacent battery-socket power transfer and corrected diesel-generator animation so moving parts follow the actual working state rather than shaking the whole machine.
- Fixed item-slot interaction, recipe selection, and fluid switching for the ICF Fusion Reactor and Fusion Reactor Vessel. They use independent Screens and Menus; the electrolyzer input fluid also switches through the fluid-identifier behavior.
- Corrected fluid-container insertion and fluid-dependent texture/tint behavior for tanks and pipes. Fixed blast-furnace off-gas output, strong-acid and Stellar Flux storage, exposure-chamber inputs, casting-mold display, and armor-modification-table slot behavior.
- Fixed the satellite indicator's blur overlay, supercomputer liquid-screen offset, and overlapping recipe-button tooltips; rechecked target indicators and loot-container interaction.

### Additional Updates: World, Structures, Rendering, and Environmental Effects

- Corrected structure placement of large-machine core/dummy assemblies, terrain-height anchoring, and charging-station facing to prevent duplicate cores, overlapping collision boxes, and excessive burial.
- Rechecked giant safety-door and Soyuz launchpad motion paths and final poses, removed residual door-part collisions, and corrected heliostat orientation and bedrock-deposit appearance.
- Corrected pollution source-chunk coordinates and verified pollution behavior for diesel generators, combustion engines, heaters, and coal generators. Lung-burning exposure now accumulates for players and Touhou Maid entities only, rather than all living entities.
- Fixed lamp lighting, fallout post-processing, and fluid/deposit rendering; added the Nether deep-rock texture using the high-version block system.

### Final Release Review

- Corrected the titanium byproduct-powder recipe to consume titanium byproduct rather than ordinary ore; the item-acquisition audit now reports no unresolved recipe inputs.
- Made the ore slopper's eight fluid ports explicit for all four horizontal facings and checked their coordinates against 1.7.10. Fixed the network separator's cross-section render bounds and registered the bedrock-ore overlay under its one-block render envelope.
- Restored the laser detonator OBJ material bindings to the model's declared material without changing its geometry.

## 构建信息 / Build Information

- 版本：`R26110801` (`1.0.0-R26110801`)
- Minecraft：`1.21.1`
- NeoForge：`21.1.250+`
- 构建与发布预检：完整 `build` 构建通过；5,985 条配方基线通过，物品获取审计未解析项为 0，JAR 完整性检查通过（33,177 个条目），渲染边界审计覆盖 177 个注册、170 个渲染类。
- 部署：本次仅准备发布包，未部署到游戏目录。

- Version: `R26110801` (`1.0.0-R26110801`)
- Minecraft: `1.21.1`
- NeoForge: `21.1.250+`
- Build and release preflight: full `build` passed; the 5,985-recipe baseline passed, item-acquisition audit has 0 unresolved inputs, JAR integrity passed (33,177 entries), and render-bound audit covered 177 registrations / 170 renderer classes.
- Deployment: this turn prepares the release package only; no game directory deployment was performed.
