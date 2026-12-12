# Reinhardt's HBM NeoforgePort R26121202

Minecraft 1.21.1 × NeoForge 21.1.250+

本说明只记录 `R26121201` 之后纳入 `R26121202` 的修复。

## 中文更新说明

### 修复

- 修复铸造池 / 铸模（`machine_foundry_basin`、`machine_foundry_mold`）内的模具无法用螺丝刀拆除的问题。
  1.7.10 的 `FoundryCastingBase#onScrew` 允许在**没有残留金属**时用螺丝刀把已安装的模具取回（有金属时先铲掉金属，成品则先取出）。移植时保留了方块实体上的 `removeMold`，但方块交互里漏掉了螺丝刀分支，所以螺丝刀右键没有任何反应。现在按旧版行为补回：螺丝刀右键可拆下模具，模具会回到背包或掉落在方块旁；池内有金属或还有未取走的成品时不会拆模具。

## English Changelog

### Fixes

- Fixed the mold inside the foundry basin / casting mold (`machine_foundry_basin`, `machine_foundry_mold`) being impossible to remove with a screwdriver.
  1.7.10 `FoundryCastingBase#onScrew` lets the screwdriver pull the installed mold back out while the basin holds **no metal** (with metal, the shovel scrapes it first; a finished casting is extracted first). The port kept `removeMold` on the block entity but never called it from the block interaction, so right-clicking with a screwdriver did nothing. The screwdriver branch is now restored: right-clicking with a screwdriver returns the mold to the inventory or drops it next to the block, and the mold is kept while metal remains or a finished casting is still waiting to be taken out.