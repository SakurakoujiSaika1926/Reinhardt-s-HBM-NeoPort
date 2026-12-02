# Reinhardt's HBM NeoforgePort R26120201

Minecraft 1.21.1 · NeoForge 21.1.250+

本文只记录 `R26112201` 之后并纳入 `R26120201` 的更新和修复；`R26112201` 文档已有的内容不重复列出。

This note covers only changes made after `R26112201` and included in `R26120201`. Changes already documented for `R26112201` are not repeated.

> 兼容提示：结构战利品改为数据驱动后，已生成区块里已经掷过的容器内容不会改变；只有新生成的区块会使用新表。数据包可以通过 `data/<namespace>/loot_table/chests/*.json` 覆盖或追加战利品池，保险箱专用表位于 `loot_table/chests/safe/*.json`。
>
> Compatibility note: structure container loot is now data-driven. Containers already rolled in existing chunks keep their contents; only newly generated chunks use the new tables. Datapacks can override or extend the pools through `data/<namespace>/loot_table/chests/*.json`, and safe-specific tables live in `loot_table/chests/safe/*.json`.

## 中文更新说明

### 结构战利品数据驱动化

- 把原先硬编码在 `HbmStructureLoot` 里的 31 个结构容器池迁移到 `data/reinhardtshbm/loot_table/chests/*.json`，池名、成员、权重、数量范围与旧实现逐项一致；保险箱专用的四档战利品表单独放在 `loot_table/chests/safe/` 下。
- 新增 `HbmLootTables` 作为旧池名与数据包战利品表之间的桥接，保留 `POOL_*` 名称，结构标记、TSV 与 Wand 设置无需改动。
- 新增战利品扩展类型：随机 TACZ 枪械条目、TACZ 可用条件、`legacy_variant` 函数，用来表达旧版的随机枪械与物品变体。
- 新增 `backup` 兜底池。表缺失或某一轮掷骰为空时回退到备用池，避免出现空箱；武器池补充了无条件保底条目。
- 使用 Wand 的战利品替换改为先填充再上锁，避免锁定容器拒绝所有物品而变成空箱。
- 按旧版结构表数量填充保险箱放置器放下的保险箱，放置时即生成正常战利品。

### 保险箱源石回路解谜重做

- 新玩法：把右侧元件栏里的多格拼块拖入中央网格，拼块之间不能重叠；预置锁定块固定不动，也不能被拼块覆盖。
- 网格左侧与上方用条状需求块显示每行、每列必须占满的格数：已达到的部分实心，未达到的部分空心，超出需求时整组变红报错。
- 只有所有拼块都放入网格、且每行每列的实际格数与需求完全相等时才解锁。
- 生成器从中心成对添加镜像拼块，完成后的整体轮廓必定左右对称或上下对称；锁定块同样成对锁定，并严格校验区域与锁定区的对称性。
- 保证有解：生成后使用与玩家完全相同的放置规则回放标准解，必须成功且行列计数匹配，否则重新生成或自动降级。
- 难度分级：简单 5×5、3-4 块、无锁定块、只用简单形状；普通 6×6、5-6 块、2 个锁定块；困难 7×7、7-8 块、3 个锁定块；极限 8×8、9-10 块、4 个锁定块。新增 `shape_tier` 数据字段控制形状复杂度。
- 每个难度档位通过 `safe_lock/*.json` 的 `loot_pool` 绑定独立战利品表：简单→`POOL_VAULT_RUSTY`、普通→`POOL_VAULT_STANDARD`、困难→`POOL_VAULT_REINFORCED`、极限→`POOL_VAULT_UNBREAKABLE`。保险箱放置器、地表金库与结构保险箱都按难度取表；结构显式指定金库品质时会同步锁具等级，避免弱战利品配高难度解谜。
- 解谜成功后直接打开保险箱容器界面，不再需要二次右键；蜘蛛陷阱与开锁音效保持原版行为。
- 界面支持拖拽幽灵预览（合法绿色、非法红色）、R 或右键旋转、拖回元件栏收回；拼块整块连续填充并只在交界处描边，配色统一为青绿色。

### 拆弹终端小游戏

- 拆弹改为《绝地潜兵 2》超级地球终端式交互：右键炸弹打开终端，显示随机方向序列与 10 秒倒计时。
- 输入直接读取游戏内方向键位（默认 W/A/S/D），不再写死按键；改键后立即生效。
- 按错任意一步立即引爆；倒计时结束或按 ESC 则取消拆弹并关闭界面，下次打开重新生成序列。
- 序列长度按炸弹类型区分：地雷 3、定时炸药 4、壁挂炸药 4、常规坠毁炸弹 6、核级坠毁炸弹 8。
- 界面放大到 340×160，方向图标改为 33×33 PNG 素材，包含已完成、当前、未输入三种状态。
- 拆弹器门槛保持不变：地雷与坠毁炸弹仍只认高科技拆弹器，定时炸药与壁挂炸药沿用旧判定；苦力怕与核弹蠹虫仍是右键瞬间拆除，黄金剪线钳的护甲自动拆弹不变。

### 修复

- 修复 FEL 光束会破坏 SILEX 的问题：SILEX 朝向不符、距离小于 5 格或光路上已有第二台 SILEX 时，现在只是不建立耦合，不再破坏方块。
- 修复装甲改装台关闭或取出装甲后升级槽展示副本残留的问题，避免 shift-click 取出时改装件被复制或丢失。
- 修复结构战利品改造后锁定容器与保险箱放置器可能产出空箱的问题。

## English Changelog

### Data-Driven Structure Loot

- Moved the 31 structure container pools previously hardcoded in `HbmStructureLoot` into `data/reinhardtshbm/loot_table/chests/*.json`, preserving every pool name, entry, weight and count range from the legacy implementation. The four safe-specific tables live in `loot_table/chests/safe/`.
- Added `HbmLootTables` to bridge legacy pool names to data-pack loot tables. `POOL_*` names are kept verbatim so structure markers, TSVs and Wand settings keep working.
- Added loot extension types: a random TACZ gun entry, a TACZ-availability condition and a `legacy_variant` function that reproduces legacy gun rolls and item variants.
- Added a `backup` fallback pool. A missing table or an empty roll now falls back to the backup pool instead of producing an empty container, and the weapon pool received unconditional fallback entries.
- Wand loot replacement now fills the container before locking it, so locked containers no longer reject every item and end up empty.
- Safes placed by the safe placer now roll normal loot at placement time.

### Safe Circuit Puzzle Rework

- New puzzle: drag polyomino pieces from the right-hand palette into the central grid. Pieces cannot overlap, and pre-placed locked cells can neither move nor be covered.
- Row and column tallies on the left and top show how many cells each line must contain. Reached cells are filled, remaining cells are hollow outlines, and exceeding the requirement turns the whole tally red.
- The safe unlocks only when every piece is placed and every row and column matches its tally exactly.
- The generator adds mirrored piece pairs around a centre seed, so the finished outline is always horizontally or vertically symmetric. Locked cells are locked in pairs, and both the filled region and the locked region are verified for symmetry.
- Solvability is guaranteed: the generated standard solution is replayed with the exact rules available to the player and must succeed with matching tallies, otherwise the puzzle is regenerated or automatically simplified.
- Difficulty tiers: Easy is 5×5 with 3-4 pieces, no locked cells and simple shapes only; Normal is 6×6 with 5-6 pieces and 2 locked cells; Hard is 7×7 with 7-8 pieces and 3 locked cells; Impossible is 8×8 with 9-10 pieces and 4 locked cells. A new `shape_tier` data field controls shape complexity.
- Every tier binds its own loot table through `loot_pool` in `safe_lock/*.json`: Easy → `POOL_VAULT_RUSTY`, Normal → `POOL_VAULT_STANDARD`, Hard → `POOL_VAULT_REINFORCED`, Impossible → `POOL_VAULT_UNBREAKABLE`. The safe placer, surface vaults and structure safes all roll from the tier table, and a structure that explicitly picks a vault quality also syncs the lock tier so weak loot never pairs with a hard puzzle.
- Solving the puzzle now opens the safe container immediately instead of requiring a second interaction. Spider traps and the unlock sound keep their vanilla behaviour.
- The screen supports drag ghost previews (green when legal, red when not), R or right-click rotation and dragging a piece back to the palette. Pieces are drawn as one continuous body with outlines only at boundaries, using a uniform teal palette.

### Defusal Terminal Minigame

- Defusal is now a Helldivers 2-style Super Earth terminal: right-click a bomb to open a terminal showing a random direction sequence and a 10-second countdown.
- Input reads the game's own directional key bindings (W/A/S/D by default) instead of hardcoded keys, so rebinding works immediately.
- Any wrong input detonates the bomb instantly. Running out of time or pressing ESC cancels defusal and closes the screen; the next attempt generates a new sequence.
- Sequence length depends on the bomb: landmine 3, timed explosive 4, wall charge 4, conventional crashed bomb 6 and nuclear-grade crashed bomb 8.
- The screen grew to 340×160, and the direction icons are now 33×33 PNG assets with completed, current and pending states.
- Defuser requirements are unchanged: landmines and crashed bombs still require the high-tech defuser, while timed explosives and wall charges keep the legacy check. Creepers and nuclear glyphids are still defused instantly by right-click, and the golden wire cutter's automatic creeper defusal is untouched.

### Fixes

- Fixed FEL beams destroying SILEX. When a SILEX faces the wrong way, sits closer than five blocks or already has a second SILEX on the beam path, FEL now simply skips the coupling instead of breaking the block.
- Fixed stale upgrade-slot display copies in the armor modification table, which could duplicate or lose armor mods when the armor was shift-clicked out.
- Fixed empty containers produced by locked containers and the safe placer after the structure loot migration.
