# Reinhardt's HBM NeoforgePort R26101501

Minecraft 1.21.1 · NeoForge 21.1.250+

This release follows `R26101201` and focuses on correcting legacy crafting visibility and the shared JEI presentation path.

本版本承接 `R26101201`，重点修复旧版合成链路的可见性，以及共用 JEI 配方展示路径。

---

## 中文更新说明

### 锆诺克斯反应堆与燃料循环

- 锆诺克斯的每个**空燃料槽**现在都可左键单独切换“允许装填／禁止装填”。被禁用的槽位会显示灰色叉号背景，手动放入、漏斗和 AE2 等自动化都不能向其中插入燃料棒。
- 禁用只限制后续装填：已装入的燃料棒不会被移除，反应堆的热量、压力、冷却、产汽和熔毁计算也不会因槽位被禁用而改变。玩家可借此固定隔行燃料布局，避免自动化逐格填满而产生危险压力。
- 槽位禁用状态会保存到方块实体数据中，并在重进存档、区块卸载或服务器重启后保持；空槽位可以随时重新启用。
- 补齐并扁平化锆诺克斯燃料棒及枯竭燃料棒变体，移除旧式重复注册与错误掉落入口。JEI、创造栏和自动化使用统一的变体物品，不再产生重复条目。
- 完整恢复锆诺克斯乏燃料后处理门槛：枯竭棒拆卸后得到带“需冷却”状态的高温废料；废料必须先经过乏燃料池／废料冷却槽处理，之后才能被 PUREX 等后续工艺接受，不能直接跳过冷却进入再处理。

### 配方与 JEI

- 修复 BDCL 的旧版无序合成配方展示。JEI 现会显示 HBM 原版配方：任意焦油固体、恰好 1,000 mB 水（包括水桶或兼容容器）与白色染料类材料；机械动力搅拌配方不再是唯一可见来源。
- BDCL 配方恢复为正常、玩家可见的合成配方，不再因动态容器匹配实现而被 JEI 作为“特殊配方”过滤。实际合成、流体容器排空和余物返还逻辑保持正确。
- 修复旧版 NEI 风格通用机器配方页的流体图标显示。流体槽现在按旧版行为显示完整的 16×16 图标，而不再按机器真实储罐容量缩成底部细线。
- 本项同步覆盖自动搅拌、PUREX、化工厂、装配机、回转炉及其他使用同一通用配方布局的机器；悬浮提示仍会显示真实流体用量。

### 发布信息

- 发布版本：`R26101501`
- NeoForge 模组元数据版本：`1.0.0-R26101501`
- 适用于从 `R26101201` 升级。

---

## English Changelog

### Zirnox Reactor and Fuel Cycle

- Every **empty fuel position** in the Zirnox core can now be toggled independently between loading enabled and disabled with a left click. Disabled positions display a grey crossed background and reject fuel-rod insertion from the player, hoppers, AE2, and other automation.
- The lock controls future insertion only: it never removes an installed rod and never changes the reactor's heat, pressure, cooling, steam, or meltdown simulation. It lets players preserve a staggered fuel layout instead of having automation fill every position and create unsafe pressure.
- Loading-lock state is persisted in block-entity data and survives world reloads, chunk unloads, and server restarts. Any empty position can be enabled again at any time.
- Completed and flattened the Zirnox fuel-rod and depleted-rod variants, removing legacy duplicate registrations and invalid drop paths. JEI, the creative inventory, and automation use one canonical variant item rather than duplicate entries.
- Restored the Zirnox spent-fuel processing gate: unloading a depleted rod yields hot waste marked for cooling; it must pass through the spent-fuel pool / waste drum before PUREX and other downstream reprocessing can accept it. Cooling can no longer be bypassed.

### Recipes and JEI

- Fixed the legacy shapeless BDCL recipe display. JEI now shows the original HBM recipe: any solid tar, exactly 1,000 mB of water (a water bucket or compatible container), and a white-dye ingredient. The Create mixer recipe is no longer the only visible source.
- BDCL is now exposed as a normal player-facing crafting recipe instead of being filtered by JEI as a special recipe because of its dynamic container matching. Crafting, fluid-container draining, and remaining-item handling retain their intended behavior.
- Fixed fluid icons in legacy NEI-style generic machine recipe pages. Fluids now render as complete 16×16 icons, matching legacy behavior, rather than shrinking into a thin line according to the machine's physical tank capacity.
- This applies consistently to Automatic Mixing, PUREX, Chemical Plant, Assembly Machine, Rotary Furnace, and other machines using the same generic recipe layout. Tooltips still show the real fluid amount.

### Release Information

- Release version: `R26101501`
- NeoForge mod metadata version: `1.0.0-R26101501`
- Intended for upgrades from `R26101201`.
