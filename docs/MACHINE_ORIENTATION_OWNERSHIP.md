# Machine Orientation Ownership

机器朝向归属清单 / orientation-debt ledger.

## 为什么需要这个文件

1.7.10 的机器朝向由三部分共同决定，而不是一个"通用旋转"：

1. `BlockDummyable#getDimensions` 给出的 footprint；
2. `getOffset()` 的每面偏移表；
3. 渲染器里的 metadata → 角度查表。

早期移植用一套共享旋转/镜像实现，把这三件事当成同一套约定，结果是模型与碰撞体积相差 90°、放置位置整体偏移。因此现在采用**逐台归属**：每台机器的方块类必须自己声明

- `getStateForPlacement` / `rotate` / `mirror`（`validateObjModels` 已强制，禁止 `super.` 委托）；
- 传给 `super(...)` 的 `OffsetMapper`（每台机器自带，不再存在共享表可选）。

`validateObjModels` 里的 `legacyKindOrientationMachines` 就是本文件的欠账表：新机器不允许再走 `Kind` 表；已迁移的机器必须从该表里删除，否则门禁报 stale。

## 已完成归属的机器

| 机器 | 方块类 | 归属内容 |
|---|---|---|
| `machine_rtg_grey`（放射性同位素发电机） | `GreyRtgMachineBlock` | 三个朝向方法 + 自有 `mapOffset` + 自有 BE/渲染器 |
| `machine_lpw2`（LPW-2 空间站推进器） | `Lpw2MachineBlock` | 同上 |
| `machine_thresher`（自动脱粒机） | `ThresherMachineBlock` | 同上 |
| `machine_autosaw`（自动嗡嗡锯） | `AutosawMachineBlock` | 同上 |
| `machine_radgen`（辐射能量发电机） | `RadgenMachineBlock` | 同上 |
| `machine_teleporter`（传送机） | `TeleporterMachineBlock` | 同上 |
| `machine_autocrafter`（自动工作台） | `AutocrafterMachineBlock` | 同上 |
| `machine_orbus`（重型磁约束储罐） | `OrbusMachineBlock` | 同上 |
| `machine_forcefield`（力场发生器） | `ForcefieldMachineBlock` | 同上 |
| `machine_radar`（雷达） | `RadarMachineBlock` | 同上 |
| `machine_radar_large`（大型雷达） | `RadarMachineBlock` | 同上 |
| `machine_radiolysis`（放射性同位素热电机和辐射裂解室） | `RadiolysisMachineBlock` | 同上 |
| `machine_pyrooven`（热解炉） | `PyroOvenMachineBlock` | 同上 |
| `machine_turbofan`（涡扇发动机） | `TurbofanMachineBlock` | 同上 |
| `machine_annihilator`（焚毁炉） | `AnnihilatorMachineBlock` | 同上 |
| `machine_precass`（精密装配机） | `PrecisionAssemblerMachineBlock` | 同上 |
| `machine_conveyor_press`（冲压传送机） | `ConveyorPressBlock` | 三个朝向方法 + `mapConveyorPressOffset` |
| `machine_sawmill`（斯特林锯木机） | `SawmillBlock` | 三个朝向方法 + `mapSawmillOffset` + 自有 BE/渲染器 |
| `machine_satlinker`（卫星链路器） | `SatelliteLinkerBlock` | 单方块，无 footprint 旋转 |

## 欠账表（0 台）

所有机器都已拥有自己的方块类、`OffsetMapper` 与阵营方法；共享的 `LegacyMachineBlock.Kind` 表、
`LegacyMachineProfile` 与 `LegacyMachineBlockEntity` 已全部删除。`validateObjModels` 的欠账门禁现在应始终报告 `0 machine(s)`。

| 机器 | footprint（1.7.10 授权） | Kind | item offset |
|---|---|---|---|

> `box(x1,x2,y1,y2,z1,z2)`，数值直接抄自 1.7.10 `getDimensions`/`getOffset`，不要凭模型外观反推。

## 迁移一台机器的步骤

1. 新建方块类 `XxxMachineBlock extends LegacyMachineBlock`；
2. 把该机器在 `HbmBlocks` 里的 footprint 方法搬进该类（保持数值不变，保留旧版注释）；
3. 显式写三个朝向方法（放置 = 玩家水平朝向反方向；rotate/mirror 直接作用于 `FACING`）；
4. 把 `Kind` 对应的 `map*Offset` 复制成该类的 `private static mapOffset`，用 `super(properties, footprint, shape, XxxMachineBlock::mapOffset)`；
5. `HbmBlocks` 改用 `legacyMachineOwned(...)`；
6. 从 `build.gradle` 的 `legacyKindOrientationMachines` 删掉该 id（否则门禁报 stale）；
7. 同批把 BE 逻辑迁到独立机器 BE（`LegacyMachineBlockEntity` 已删除，见下）。

## 尚未覆盖的一致性（已知缺口）

现在门禁只保证"归属"，**不保证"模型角度 == footprint 角度"**。这正是 90° 错位的直接成因，目前仍需人工核对。

后续计划：给每台机器引入一个 `MachineOrientation` 常量（footprint + 每面 offset + 渲染 yaw），让碰撞与渲染共用同一份数据，并加一条构建期断言：`machineOccupiedPositions(core, facing)` 与渲染器使用的 yaw 表一致。

在此之前用游戏内描边逐台目测：`/rhbmoutline` 切换后，准星对准机器会同时画出

- 绿色：碰撞 footprint 外框（`machineOccupiedPositions`）
- 红色：核心单格
- 黄色：渲染器 `getRenderBoundingBox`

动作栏会显示 `footprint 9.0x3.0x9.0 | render 8.0x2.5x9.0`；当两侧 X/Z 尺寸互换时，会额外提示
`<-- X/Z swapped, likely 90 degrees off`。
