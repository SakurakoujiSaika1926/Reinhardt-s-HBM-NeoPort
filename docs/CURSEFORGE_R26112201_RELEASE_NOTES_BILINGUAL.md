# Reinhardt's HBM NeoforgePort R26112201

Minecraft 1.21.1 · NeoForge 21.1.250+

本文只记录 `R26110801` 之后并纳入 `R26112201` 的更新和修复；`R26110801` 文档已有的内容不重复列出。

This note covers only changes made after `R26110801` and included in `R26112201`. Changes already documented for `R26110801` are not repeated.

> 升级提示：旧存档里在本次更新之前放置的机器方块，其方块实体类型已经改变，需要拆除后重新放置；物品栏里的机器物品不受影响。
>
> Upgrade note: machines placed in an existing world before this update use the old block entity type. Break and replace those blocks; the machine items themselves are unaffected.

## 中文更新说明

### 机器架构迁移完成

- 把最后三台仍托管在通用机器类里的机器（`machine_precass` 精密装配机、`machine_missile_assembly` 导弹装配台、`machine_rocket_assembly` 火箭装配基地 VAB）迁移成各自的方块、方块实体与渲染器。
- 删除通用 `LegacyMachineBlockEntity`、`LegacyMachineProfile`、`LegacyMachineBlock.Kind` 朝向分发表与 `legacy_machine` 方块实体类型；18 台机器不再共享任何方块实体、配方档案或朝向映射。
- 每台机器现在自己拥有放置映射、`rotate`/`mirror`、渲染器、菜单、能力注册与 NBT 键；朝向欠账门禁从 3 台降为 0 台。
- 迁移后的机器保留旧版槽位顺序、物品/流体端口、能量与液体容量、配方选择、进度与动画语义。

### 渲染修复

- 修复导弹装配台与火箭装配基地在世界中完全不可见的问题：两者使用空占位模型，但迁移时漏掉了方块实体渲染器注册。
- 修复机器模型光照像自发光的问题。自定义无剔除四边形路径没有应用原版方块面着色（顶 1.0、南北 0.8、东西 0.6、底 0.5），所有面都是满亮度；现在按面方向衰减。
- 进一步修复 LPW-2 空间站推进器与导弹装配台的整机全亮：`lpw2.mtl` 与 `missile_assembly.mtl` 的 `Ka` 为 1，NeoForge 会把环境光烘成 15/15 顶点光并关闭面着色。现在机器渲染忽略这份烘焙环境光、只使用世界光照，同时仍对这类模型按面着色。
- 修复 RBMK 小型面板（显示器、空白显示器、仪表、图表、拉杆、指示灯、键盘、数码管、终端）底板错位：底板是方块空间元素模型，却用了以原点为中心的 OBJ 变换，整体偏移半格且显示画板被底板包住。现在绕方块中心旋转。

### 界面与交互修复

- 修复机器 GUI 打开即断线（网络协议错误）：机器方块打开界面时没有把方块坐标写进客户端菜单数据，客户端在空缓冲区上读取坐标越界。现在由机器方块实体基类统一写入。
- 修复火箭装配基地永远无法放置：旧版 `MachineRocketAssembly` 的 `getHeightOffset()` 为 2，核心需要抬高两格，两条腿才能立在点击位置上方；移植时丢失了该高度偏移，脚部被判定在地面内，放置检查永远失败。
- 锆诺克斯反应堆的槽位禁用状态现在通过菜单数据同步，客户端在方块实体尚未就绪时也能正确显示灰底叉号与“燃料装载已禁用/已启用”提示，并阻止客户端预测把燃料棒放进被禁用槽。
- 修复钚还原提取设备（PUREX）第一个流体槽装满煤油后仍继续抽取煤油、导致无限销毁流体的问题：现在只向配方预留的流体槽灌入，非空且不匹配的槽保持原样。

### 构建门禁

- 新增 `validateMachineRendererCoverage`：所有使用空占位模型或纯粒子模型的机器方块必须有对应方块实体渲染器，否则构建失败。
- 新增 `validateMachineMenuData`：机器方块实体必须通过 `writeClientSideData` 把方块坐标发给客户端菜单。
- 新增 `validateRocketAssemblyPlacement`：火箭装配基地必须保留两格放置高度偏移。
- 扩展 `validateRendererCullingBounds` 的源码契约：机器模型必须保留面着色衰减表，并且不得让 OBJ 材质环境光覆盖世界光照。

## English Changelog

### Machine Architecture Migration Completed

- Migrated the last three machines that still lived in the shared machine class: `machine_precass` (Precision Assembler), `machine_missile_assembly` (Missile Assembly) and `machine_rocket_assembly` (Rocket Assembly / VAB). Each now has its own block, block entity and renderer.
- Removed the shared `LegacyMachineBlockEntity`, `LegacyMachineProfile`, the `LegacyMachineBlock.Kind` orientation table and the `legacy_machine` block entity type. The eighteen machines no longer share a block entity, a profile table or an orientation mapping.
- Every machine now owns its placement mapping, `rotate`/`mirror`, renderer, menu, capability registration and NBT keys. The orientation-debt gate dropped from 3 machines to 0.
- Slot order, item/fluid ports, energy and tank capacities, recipe selection, progress and animation semantics are preserved from the legacy implementation.

### Rendering Fixes

- Fixed the missile assembly and the VAB being completely invisible in world: both use an empty placeholder model and were missing their block entity renderer registration.
- Fixed machine models looking self-illuminated. The custom unculled quad path did not apply vanilla block face shading (up 1.0, north/south 0.8, east/west 0.6, down 0.5), so every face received full brightness. Face shading is now applied.
- Fixed the LPW-2 space thruster and missile assembly staying fully bright everywhere: the `Ka` value of `lpw2.mtl` and `missile_assembly.mtl` is 1, so NeoForge bakes 15/15 vertex light and disables shading. Machine rendering now ignores that baked ambient light, uses the world light only, and still shades those quads by face direction.
- Fixed the offset RBMK mini-panel base (display, blank display, gauge, graph, lever, indicator, keypad, numitron, terminal): the base is a block-space element model but was rendered with an origin-centred OBJ transform, shifting it half a block and burying the display board inside the plate. It now rotates around the block centre.

### Interface and Interaction Fixes

- Fixed an instant disconnect (network protocol error) when opening a machine GUI: the machine block did not write its position into the open-screen payload, so the client read past the end of an empty buffer. The machine block entity base class now writes it for every machine.
- Fixed the rocket assembly never being placeable: the legacy `MachineRocketAssembly#getHeightOffset()` was 2, raising the core two blocks so the legs stand in the gap above the clicked position. The port had lost that offset, so the legs were tested inside the ground and placement always failed.
- Zirnox reactor rod-loading disables now travel through the menu data, so the client still draws the disabled cross and the enabled/disabled tooltip when its block entity is not ready yet, and client-side prediction no longer accepts a rod into a disabled slot.
- Fixed the PUREX unit continuing to drain kerosene after its first fluid tank filled, which voided fluid indefinitely. Only recipe-reserved tanks are filled now, and non-empty mismatched tanks are left untouched.

### Build Gates

- Added `validateMachineRendererCoverage`: every machine block whose blockstate is an empty placeholder or a bare particle sprite must have a block entity renderer, otherwise the build fails.
- Added `validateMachineMenuData`: every machine block entity must ship its block position to the client menu through `writeClientSideData`.
- Added `validateRocketAssemblyPlacement`: the rocket assembly must keep its two-block placement height offset.
- Extended the `validateRendererCullingBounds` source contracts so machine models must keep the face-shading table and must not let the OBJ material ambient colour override world light.
