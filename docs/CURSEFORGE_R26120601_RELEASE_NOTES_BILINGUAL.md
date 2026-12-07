# Reinhardt's HBM NeoforgePort R26120601

Minecraft 1.21.1 · NeoForge 21.1.250+

本文只记录 `R26120201` 之后并纳入 `R26120601` 的更新和修复；`R26120201` 文档已有的内容不重复列出。

This note covers only changes made after `R26120201` and included in `R26120601`. Changes already documented for `R26120201` are not repeated.

> 升级提示：RBMK 组件已按组件拆分为独立方块实体类型，旧存档中已放置的 RBMK 组件需要拆除后重新放置；组件内的物品与流体不会随旧方块实体保留。物品栏里的 RBMK 方块物品不受影响。
>
> Upgrade note: RBMK components now use one block entity type per component. RBMK components placed in an existing world before this update must be broken and replaced; their stored items and fluids will not carry over from the old block entity. RBMK block items in inventories are unaffected.

## 中文更新说明

### RBMK 方块实体彻底拆分

- 删除共享的 `rbmk_component` 方块实体类型，拆分为 15 个独立类型：燃料棒、控制棒、锅炉、加热器、冷却器、排气机、LOADER、蒸汽口、自动装料器、储罐、被动柱、控制台、吊车控制台、显示屏、迷你面板。
- 每个组件自己持有原本堆在 `RbmkComponentBlockEntity` 里的状态与 NBT：控制棒的抽插位置/目标/自动控制阈值/颜色组、锅炉的水与蒸汽及压缩档位、加热器与冷却器的双罐、排气机的气体与进度、ReaSim 端口罐、自动装料器活塞、控制台 15×15 扫描缓存、显示屏 7×7 扫描缓存、吊车几何与运行状态。
- 基类现在只保留所有柱体共享的热量、中子通量与 ReaSim 内部水汽、盖子、物品栏、渲染快照同步；组件数据通过虚访问器读取，非该组件的默认值不会产生副作用。
- 保持 1.7.10 行为：控制棒插入浪涌与移动耗电、自动控制函数、控制台十 tick 扫描与每 tick 同步双节奏、吊车标定与旋转偏移、自动装料器音效与粒子、锅炉四档蒸汽压缩换算、冷却器计时与邻接采样均保持不变。
- 流体能力按组件独立实现，LOADER 只通过源机器的输出罐代理；删除基类中按组件类型分发的大 switch。
- 删除全部旧存档键回退与兼容分支，只读写当前格式的 NBT。

### 结构战利品卡死修复

- 修复世界生成阶段给 HBM 结构容器掷战利品时可能造成的区块死锁：Immersive Engineering 的战利品修正会在世界生成线程上通过 `ServerLevel` 读取方块状态，进而同步请求当前正在生成的区块，使生成线程与主线程互相等待，表现为游戏 tick 卡死。
- 现在世界生成阶段只登记待填充的容器位置、池名与随机种子；服务器 tick 中、区块完整加载后，再用原有战利品表在主线程填充。只有仍然为空的容器会被填充，超过 24,000 tick 仍未加载的登记会被丢弃，避免长期占用内存。
- 战利品表、保险箱专用表、备用池与 Wand 替换行为均保持不变。

### 修复

- 修复 RBMK 方块实体类型注册在类初始化阶段提前解析方块、导致启动时 `Trying to access unbound value` 崩溃的问题；方块与类型现在在注册阶段按需绑定。
- 修复定日镜（太阳能镜）朝向反转：1.7.10 的 `RenderMirror` 通过 `Vec3#rotateAroundX` 旋转镜面，其俯仰手性与 JOML 的 +X 旋转相反。之前直接用原始 pitch，镜面法线会指向目标的反方向，整块镜子看起来是反的；现在按旧版取反。

## English Changelog

### RBMK Block Entities Fully Split

- Removed the shared `rbmk_component` block entity type and split it into 15 dedicated types: fuel rod, control rod, boiler, heater, cooler, outgasser, loader, steam port, autoloader, storage, passive column, console, crane console, display and mini panel.
- Each component now owns the state and NBT that used to be packed into `RbmkComponentBlockEntity`: control rod insertion/target/auto thresholds/colour group, boiler water and steam with the compression tier, heater and cooler twin tanks, outgasser gas and progress, ReaSim port tanks, autoloader piston, the console 15×15 scan cache, the display 7×7 scan cache, and the crane geometry and runtime state.
- The base class now only keeps the shared column heat, neutron flux, ReaSim internal water/steam, lid, inventory and render-snapshot sync. Component values are read through virtual accessors, and defaults for unrelated components have no side effects.
- 1.7.10 behaviour is preserved: control rod insertion surge and movement power, automatic control functions, the console's ten-tick scan plus per-tick sync cadence, crane calibration and rotation offset, autoloader sounds and particles, boiler four-tier steam conversion, and cooler timing/neighbour sampling.
- Fluid capabilities are implemented per component. The LOADER only proxies the source machine's output tank; the base class no longer dispatches fluid behaviour through a component-kind switch.
- Removed every legacy NBT key fallback and compatibility branch; only the current format is read and written.

### Structure Loot Tick Deadlock Fix

- Fixed a possible chunk deadlock when rolling loot for HBM structure containers during world generation: Immersive Engineering's loot modifier reads block states through `ServerLevel` on the worldgen worker, which synchronously requests the chunk currently being generated and leaves the generation worker and the main thread waiting on each other.
- World generation now only records the container position, pool and random seed. The existing loot table is rolled on the server thread after the chunk is fully loaded. Only containers that are still empty are filled, and entries not loaded within 24,000 ticks are discarded so the queue cannot grow forever.
- Loot tables, safe-specific tables, the backup pool and Wand replacement behaviour are unchanged.

### Fixes

- Fixed RBMK block entity type registration resolving blocks during class initialisation and crashing with `Trying to access unbound value` at startup. Blocks and types are now bound lazily during registration.
- Fixed the solar mirror facing away from its target. 1.7.10 `RenderMirror` rotates the mirror with `Vec3#rotateAroundX`, whose pitch handedness is the opposite of JOML's +X rotation; using the raw pitch pointed the mirror normal exactly away from the target and made the model look reversed. The pitch is now negated to match the old renderer.
