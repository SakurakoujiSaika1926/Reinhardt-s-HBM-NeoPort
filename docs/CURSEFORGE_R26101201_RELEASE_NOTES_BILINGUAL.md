# Reinhardt's HBM NeoforgePort R26101201

Minecraft 1.21.1 · NeoForge 21.1.250+

This consolidated release notes document includes the verified changes from both `R26101001` and `R26101201`, relative to `R26100601`.

本合并更新说明包含相对 `R26100601` 而言，在 `R26101001` 与 `R26101201` 中完成并经过构建校验的全部改动。

---

## 中文更新说明

### 聚变、卫星与传送

- 聚变环容器恢复最新版 1.7.10 的启动门槛和耦合器即时能量转发：低储能时不再因错误的首 tick 缩放门槛拒绝启动；耦合器收到能量的同一 tick 即会转交到反应堆网络。
- 聚变环转子动画改回纯客户端状态。转速、帧间插值与循环音效不再被服务端同步包反复覆写，修复跳帧、动画抽搐和循环音效重启。
- 持续核验聚变反应堆周边设备：等离子锻炉缓冲、聚变环启动链路及相关客户端音画效果保持稳定。
- 修复卫星绑定器的物品能力与槽位规则：手动和自动化仅接受卫星芯片；自动化只可访问复制结果槽，且会等待频率同步完成后再取出。
- 逐项核验最新版旧版的全部 13 类卫星：间谍卫星命令、联盟号入轨登记、地面站频率绑定、卫星码头返航投递，以及科研卫星零重力装配产物均恢复正确链路；入轨时恢复旧版 `SAT_LINK` 无线连接广播。
- 核验传送机的链接器坐标绑定、跨维度目标、六面供能、能量缓存、实体传送、音效与带电粒子。传送机为单向坐标传送板，不需要在终点额外建造第二台机器。

### 机器、配方与自动化

- 修复离心机在进料变化时错误重置加工进度的问题，并继续校正装配机、化工厂、结晶器、研磨机、回转炉等机器的配方注册、输入匹配与 JEI 展示。
- 装配配方会忽略电池物品的已存储电量；只要电池种类正确，已充电电池也可用于对应配方。普通模式与 528 模式配方继续独立校验。
- 继续补齐并审计机器制作配方、工作配方、砧配方、熔炼配方及标签配方，移除错误的捷径配方和不应公开的隐藏内容。
- 大型装配厂与大型化工厂的配方选择界面现与对应小型设备一致，支持通用拼音搜索。
- 修复液压活塞的重复注册，并清理无效的润滑油罐物品、配方和模型；现有的正确润滑油容器链路保持不变。
- 锻压机压力预热器恢复为旧版的单方块相邻加速器：紧贴燃烧式锻压机即可生效，按旧版逻辑提高加工速度。

### 流体、管道、辐射与机械动力联动

- 重新整理流体识别符与 JEI 流体展示：流体条目可见，并显示可用的危害、燃烧值、HE 值、燃料等级及容器信息。
- 低压蒸汽可装入现有通用气体容器，并补齐装配机的 32,000 mB 装填/倒出配方。它仍然是气体，不会获得桶装或可放置流体方块；容器仅用于提供标准流体样本，以支持 AE2 存储、输入、输出和流体总线过滤。
- 保持低压蒸汽原有的机器处理逻辑和配方语义；本次只补齐现代模组环境中的容器与筛选互操作性。
- 修复密封辐射流体管道的完整方块外观、模型和可见性；管道连接、拆除和渲染继续按具体管道类型处理。
- 加入 HBM 加热设备至机械动力锅炉热源的兼容桥，并区分常规与高温热源等级；相关热源不再只显示自身燃烧状态而完全不向 Create 热力系统报告。
- 校正辐射装备、吸收器、屏蔽管道及相关 GUI/模型资源的注册和显示链路。

### 渲染、界面与资源修复

- 修复铸造盆、锭铸模与浇铸内容物的尺寸和定位，避免模型超出容器或出现错误边缘。
- 修复门、爆破门、输送设备、储灰槽、雷达/显示设备、物品栏与手持模型，以及多方块机器的模型、朝向、碰撞和破坏粒子问题。
- 逐项核对机器 JEI 布局，移除错误的额外背景和错位坐标；修复等离子锻炉、PWR、乏燃料池、研磨机等界面展示问题。
- 强化模型与资源校验，防止紫黑贴图、缺失破坏粒子、错误物品缩放，以及模型/碰撞体积相差 90 度的回归。

### 内容、世界生成与服务器稳定性

- 补齐最新版旧版范围内的物品、作物、矿石/页岩变体、结构、机器、端口、战利品和生产链，同时保持扁平化注册与现代资源格式。
- 调整石油气泡生成，避免跨未加载区块写入方块，同时保留最大半径范围内的完整生成；核爆对流体与含水方块执行一致清理，减少爆炸后的悬空水源。
- 修复结构生成中重复核心、错误 Dummy、地下截断和定位失败等问题；保留玩家手动搭建多方块与动态机械结构之间的安全限制。
- 核融元素可由服务端配置 `enableMeltdownElementals` 控制。关闭后不再生成新的实体，方便服务器限制熔毁后的环境干扰。
- 延续大型设备、粒子与连接线的渲染优化：静态数据缓存、可见性裁剪和按需重建避免不可见或未变化内容的重复工作，并避免使用可能导致模型消失的激进通用策略。

### 发布信息

- 版本号：`R26101201`
- NeoForge 模组元数据版本：`1.0.0-R26101201`
- 本说明合并 `R26101001` 与 `R26101201` 的内容，可直接作为从 `R26100601` 升级至本版的发布说明。
- OpenComputers / MS-ES 脚本扩展及铀矿石的旧版氡气逸散仍不在本版本范围内。

---

## English Changelog

### Fusion, Satellites, and Teleportation

- Restored the latest 1.7.10 fusion-torus startup gate and immediate coupler forwarding. A low stored-energy buffer no longer fails the first processing tick because of an incorrect scaled gate, and couplers forward received energy to the reactor network during the same tick.
- Fusion-torus rotor animation is client-owned again. Speed, frame interpolation, and the loop sound are no longer repeatedly overwritten by server sync packets, eliminating snapping animation, stuttering, and repeated sound restarts.
- Continued verification of fusion-adjacent equipment, including plasma-forge buffering, torus startup flow, and associated client audio/visual effects.
- Fixed satellite-linker item capability and slot rules: manual and automated insertion accept satellite chips only; automation can access only the copied-result slot and waits for frequency synchronization before extraction.
- Audited all thirteen latest-legacy satellite classes. Spy-satellite commands, Soyuz orbital registration, ground-station frequency binding, satellite-dock return delivery, and science-satellite zero-gravity products now follow the correct chain; orbit insertion restores the legacy `SAT_LINK` RTTY connection broadcast.
- Audited the complete teleporter path: linker coordinate binding, cross-dimension targets, six-sided power input, energy buffering, entity transport, sound, and charged particles. The teleporter is a one-way coordinate pad and does not require a second machine at its destination.

### Machines, Recipes, and Automation

- Fixed centrifuge input changes incorrectly resetting processing progress, while continuing recipe registration, input matching, and JEI fixes for the assembly machine, chemical factory, crystallizer, rock mill, rotary furnace, and related machines.
- Assembly recipes now ignore stored charge differences on battery ingredients, allowing charged batteries of the correct type to be used. Normal-mode and 528-mode recipes remain independently validated.
- Continued audits of machine crafting, work, anvil, smelting, and tag recipes; removed incorrect shortcut recipes and content that should not be exposed.
- Large Assembly Factory and Large Chemical Plant recipe selectors now support the same generic Pinyin search as their smaller counterparts.
- Removed duplicate hydraulic-piston registration and the invalid lubricant-canister item, recipe, and model while preserving the valid lubricant-container chain.
- Restored the Press Preheater as the legacy single-block adjacent accelerator: placing it directly beside a fuel-fired press raises processing speed according to the original behavior.

### Fluids, Pipes, Radiation, and Create Compatibility

- Reworked fluid-identifier and JEI fluid presentation. Fluid entries are visible and show available hazard, combustion value, HE value, fuel tier, and container information.
- Low-pressure steam can now be filled into the existing generic gas container, with matching 32,000 mB assembly-machine fill and drain recipes. It remains a gas and does not gain a bucket or placeable fluid block; the container simply provides a standard fluid sample for AE2 storage, import, export, and fluid-bus filters.
- Existing low-pressure-steam machine behavior and recipe semantics are unchanged. This update only restores modern container and filtering interoperability.
- Corrected the full-block appearance, model, and visibility of sealed radiation fluid ducts. Connections, removal, and rendering continue to use concrete duct types.
- Added an HBM-heater bridge for Create boiler heat, including separate ordinary and high-temperature heat tiers. Relevant heat sources no longer only show local combustion while reporting no heat to Create.
- Corrected registration and presentation paths for radiation equipment, absorbers, shielded pipes, and their GUI/model resources.

### Rendering, UI, and Resource Repairs

- Corrected foundry basin, ingot-mould, and casting-content dimensions and placement so models no longer exceed their container or show incorrect edges.
- Fixed a range of model, facing, collision, and break-particle issues affecting doors, blast doors, conveyors, ash storage, radar/display devices, inventory/hand models, and multiblock machines.
- Audited machine JEI layouts individually, removing incorrect added backgrounds and misplaced coordinates. Plasma forge, PWR, spent-fuel pool, rock mill, and related display issues were corrected.
- Strengthened model and resource validation against missing textures, missing break particles, incorrect item scale, and 90-degree model/collision mismatches.

### Content, World Generation, and Server Stability

- Filled in in-scope latest-legacy items, crops, ore/schist variants, structures, machines, ports, loot, and production chains while retaining flattened registrations and modern resource formats.
- Updated oil-bubble generation to avoid writing blocks across unloaded chunks while preserving complete maximum-radius generation work. Nuclear explosions now treat fluids and waterlogged blocks consistently, reducing suspended water sources after a blast.
- Corrected structure-generation cases involving duplicate cores, invalid dummies, underground clipping, and failed locating. The safety restriction between player-built multiblocks and dynamic mechanical structures remains in place.
- Meltdown elementals can be controlled with the server-side `enableMeltdownElementals` setting. When disabled, new elementals do not spawn, allowing servers to limit post-meltdown environmental disruption.
- Continued rendering-path optimization for large machines, particles, and connections. Static caching, visibility culling, and rebuild-on-change avoid repeated work for unseen or unchanged content without reintroducing an aggressive generic strategy that can make models disappear.

### Release Information

- Release version: `R26101201`
- NeoForge mod metadata version: `1.0.0-R26101201`
- These notes merge `R26101001` and `R26101201`, and can be used directly for upgrades from `R26100601`.
- OpenComputers / MS-ES scripting support and legacy uranium-ore radon release remain outside this release's scope.
