# Reinhardt's HBM NeoforgePort R26121201

Minecraft 1.21.1 × NeoForge 21.1.250+

本说明只记录 `R26120601` 之后纳入 `R26121201` 的修复。

## 中文更新说明

### 修复

- 修复基岩矿石处理机（`machine_ore_slopper`）的电线连接显示：把电线接到处理器外壁后，电线会显示为未连接，但处理器仍能从该电网取电。
  原因是处理器把自己占用的 8 个代理方块格子直接当成了电力连接器位置，而电力接口约定返回的是**电线一侧**的格子（代理方块沿其朝向再向外一格），连接校验也没有核对朝向。现在连接器位置与朝向社会与其它机器一致，电线的连接外观和实际供电一致。

## English Changelog

### Fixes

- Fixed the cable connection display of the bedrock ore processor (`machine_ore_slopper`): a cable attached to the processor's outer wall rendered as disconnected even though the processor still drew power from that grid.
  The processor reported its own eight proxy cells as power connector positions, while `PowerEndpoint` connectors are the cable-side cells (one step further out along the proxy's facing), and its connection check ignored the machine side. The connector positions and facing check now match every other machine, so the cable's rendered connections agree with the actual transfer.