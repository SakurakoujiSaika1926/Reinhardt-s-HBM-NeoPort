# Reinhardt's HBM NeoforgePort R26101901

Minecraft 1.21.1 · NeoForge 21.1.250+

本版本承接 `R26101701`，重点补入航天版内容，并完善矿物资源、ICF 多方块结构及机器连接/区块加载。此前版本的更新内容请参阅对应版本说明。

This release follows `R26101701`. It focuses on porting space-branch content and completing mineral resources, the ICF multiblock, and machine connections/chunk loading. See the earlier release notes for changes from previous versions.

---

## 中文更新说明

### 航天版维度、群系与结构

- 补入航天版的行星与轨道维度数据，涵盖 `Dres`、`Duna`、`Eve`、`Ike`、`Laythe`、`Minmus`、`Moho`、`Mun`、`Orbit`、`Tekto` 和 `Thatmo` 及其对应群系（名称采用游戏内维度标识，方便查找）。
- 接入对应的世界生成配置与旧版结构模板，包括行星基地、通讯设施、遗迹和德雷斯 RBMK 等内容。
- 为高版本世界生成补充相应矿物资源，并保留各维度资源与结构的独立配置。

### 矿物与加工链

- 补入并完善锂、镍、锌、铌、碘、镧等矿物及其石质/深层矿石生成内容；相关矿物可进入现代标签体系，便于与其他科技模组配合。
- 补齐多种矿物的粗矿、副产物、粉末、晶体、锭粒及相关加工配方；锌的粉末、晶体、锭粒和线材等物品也接入对应配方链。
- 补充航天版资源与机器制造所需的材料、组件及配方数据。

### 航天机器与戴森组件

- 补入航天版相关机器、卫星/轨道设施及戴森系统组件，并补齐对应的来源声明和制造配方。
- 恢复 **戴森云蜂群投射器**、**戴森云接收器**、**戴森云热量转换器**、**戴森云能量转换器**和**戴森云大气改造器**所需的模型、贴图、音效和特效资源；相关组件配方纳入机器制造流程。

### ICF 结构与配方展示

- 将 ICF 建造部件和激光结构部件拆分为独立方块，替代依赖元数据变体的旧式组合，便于识别、摆放和维护。
- 调整 ICF 的 JEI 展示，使结构搭建要求与反应堆实际工作配方各自显示，不再把结构提示误当成工作配方。
- 补充 ICF 结构部件及相关机器的制造配方和展示资源。

### 机器连接与区块加载

- 修正 FEnSU（`machine_battery_redd`）各朝向的电网端口坐标，按旧版逐朝向定义连接位置；不使用通用旋转偏移。
- 为水力压裂塔加入可恢复的区块加载票据，并在机器移除时释放票据，方便将设备布置在远离基地的位置。

### 显示、交互与配方修复

- 修复大型机械门开合时门板模型越过门框、互相穿插造成的贴图扭曲；碰撞体按门板实际移动进度逐段更新，不再在动画开始时整体消失。
- 修复多种自动炮台的客户端角度同步与插值基准，网络更新不再反复重置动画采样，减少转动卡顿和跳变。
- 可喷漆通用流体导管恢复旧版完整方块的选取与碰撞体积，外观管线变细不再导致交互体积忽大忽小。
- 基岩矿石丰度扫描仪和开采样品现在按所在天体及世界种子读取资源分布；各天体的样品组成可正确显示，不再出现所有资源均为 `0.00` 的报告。
- 修正核爆初始闪光的混合方式，避免闪光贴图的黑色背景变成异常的大块暗色贴图。
- 回转炉选择配方时会同时核对添加剂槽中的流体，避免固体输入相同但添加剂不同的配方互相遮蔽，导致机器停工。

### 版本信息

- 发布版本：`R26101901`
- NeoForge 模组元数据版本：`1.0.0-R26101901`
- Minecraft：`1.21.1`；NeoForge：`21.1.250+`

---

## English Changelog

### Space Dimensions, Biomes, and Structures

- Added space-branch planet and orbital dimension data for Dres, Duna, Eve, Ike, Laythe, Minmus, Moho, Mun, Orbit, Tekto, and Thatmo, together with their associated biomes.
- Registered the corresponding world-generation configuration and legacy structure templates, including planetary bases, communications facilities, ruins, and the Dres RBMK site.
- Added the related mineral resources for modern world generation while keeping per-dimension resource and structure configuration.

### Ores and Processing

- Added and completed lithium, nickel, zinc, niobium, iodine, and lanthanium ores, including stone and deepslate generation; relevant materials are connected to modern tags for interoperability with other technology mods.
- Completed raw-ore, by-product, powder, crystal, ingot/nugget, and processing-recipe paths for multiple materials. Zinc powder, crystals, nuggets, wire, and related items are also connected to their recipe chains.
- Added material, component, and recipe data required by space-branch resources and machinery.

### Space Machinery and Dyson Components

- Ported space-branch machinery, satellite/orbital facilities, and Dyson-system components, including their acquisition information and manufacturing recipes.
- Restored model, texture, sound, and effect assets required by the Dyson launcher, receiver, and energy converters; component recipes are integrated into the machinery progression.

### ICF Structure and Recipe Views

- Flattened ICF construction and laser-assembly parts into distinct blocks instead of metadata variants, making the pieces easier to identify, place, and maintain.
- Updated ICF JEI views so multiblock construction requirements and reactor operating recipes are presented separately.
- Added manufacturing recipes and presentation assets for ICF structural parts and related machinery.

### Machine Connections and Chunk Loading

- Corrected FEnSU (`machine_battery_redd`) power-grid port coordinates for each facing, using explicit legacy-aligned layouts without generic rotational offsets.
- Added persistent chunk tickets for the Fracking Tower and releases its ticket when the machine is removed, allowing it to operate far from a base.

### Rendering, Interaction, and Recipe Fixes

- Fixed large industrial-door panels clipping through the frame and distorting their textures while opening or closing. Collision sections now follow panel progress instead of disappearing as soon as an animation starts.
- Fixed client-side angle synchronization and interpolation baselines for several automated turrets, reducing stutter and snapping during rotation when network updates arrive.
- Restored the legacy full-block selection and collision volume for paintable universal fluid ducts, so the interaction volume no longer changes unexpectedly as the narrow pipe model connects.
- Bedrock ore abundance scans and mined samples now use the current celestial body and world seed. Deposit composition is reported per body instead of showing `0.00` for every resource.
- Corrected the nuclear-blast opening flash blend mode so the texture's black background no longer appears as an oversized dark billboard.
- Rotary-furnace recipe selection now checks the additive fluid as well as solid inputs, preventing recipes with different additives from shadowing one another and stalling the machine.

### Release Information

- Release: `R26101901`
- NeoForge mod metadata version: `1.0.0-R26101901`
- Minecraft: `1.21.1`; NeoForge: `21.1.250+`
