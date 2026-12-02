# 任务清单：结构战利品数据驱动化

1. [x] 生成容器池 JSON
   - 用一次性脚本（置于 `build/tmp`，生成后删除）解析 `HbmStructureLoot.java` 中的 `pool(...)` 定义；
   - 排除 `POOL_PILE_*`；
   - 输出到 `src/main/resources/data/reinhardtshbm/loot_table/structure/*.json`；
   - 额外生成 `backup.json`（bread/stick/scrap/dust）。

2. [x] 新增 loot 扩展类型
   - `loot/HbmLootTypes.java`：注册 entry type / function type / condition type，并提供 `register(IEventBus)`；
   - `loot/TaczRandomGunEntry.java`；
   - `loot/TaczGunsAvailableCondition.java`；
   - `loot/LegacyVariantFunction.java`；
   - `loot/LegacyLootStacks.java`。

3. [x] 注册入口
   - `ReinhardtsHBM.java` 构造器中加入 `HbmLootTypes.register(modEventBus);` 及 import。

4. [x] 新增 `loot/HbmLootTables.java`
   - `key()`、`randomStack()`、`fillContainer()`、`containerPoolNames()`；
   - 表缺失回退到 `structure/backup`；
   - 保持旧 `insert` 与堆叠数量语义。

5. [x] 精简 `HbmStructureLoot`
   - 删除容器池、`fillContainer`、`insert`、`BACKUP_POOL`、`containerPoolNames`；
   - `Entry.stack` 委托 `LegacyLootStacks.apply`；
   - 保留 `DecoLoot` 相关全部逻辑。

6. [x] 切换调用点
   - `HbmLegacyScatterTemplate`、`HbmLegacyProceduralPiece`、`LegacySurfaceWorldgenFeature`、`WandLootBlockEntity` 改用 `HbmLootTables.fillContainer(level, ...)`；
   - `LegacyScrapFishEntity`、`MeteoriteTreasureBlock`、`StoneKeyholeBlock` 改用 `HbmLootTables.randomStack(...)`。

7. [x] 构建与校验
   - `.\gradlew.bat jar --offline`；
   - 校验所有 JSON 可解析、命名一致；
   - grep 确认无残留旧 API 调用。

8. [x] 部署
   - 覆盖 `E:\MC\1.21.1\.minecraft\versions\1.21.1-NeoForge_21.1.250\mods\reinhardtshbm-R26112201.jar`；
   - 若游戏进程运行中先结束。
