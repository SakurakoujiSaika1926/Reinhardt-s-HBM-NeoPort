# Reinhardt's HBM NeoforgePort R26102501

Minecraft 1.21.1 · NeoForge 21.1.250+

本文仅记录 `R26102401` 之后新增并纳入本次构建的修复，不重复上一版的更新内容。

This note covers only fixes added after `R26102401` and included in this build. It does not repeat the previous release's changes.

## 修复 / Fixes

- 修复卫星指示器坐标界面的世界背景模糊蒙版。Minecraft 1.21.1 的 `Screen.render()` 会在控件绘制前调用 `renderBackground()`；此前仅删除界面中显式的背景调用仍会经由父类渲染触发默认模糊。现在该轻量坐标面板覆写背景渲染为空实现，保留坐标界面和输入控件，不再模糊或压暗世界画面。

- Fixed the blurred world overlay on the satellite designator coordinate screen. In Minecraft 1.21.1, `Screen.render()` calls `renderBackground()` before drawing widgets; removing only the screen's explicit background call still left the superclass render path applying the default blur. The compact coordinate panel now overrides background rendering with an empty implementation while retaining the panel and input widgets, so it no longer blurs or dims the world.

## 验证与发布状态 / Verification and Release Status

- 发布版本：`R26102501`；NeoForge 元数据版本：`1.0.0-R26102501`。
- `compileJava` 通过；`validateJarIntegrity` 通过，确认 JAR 中 32,829 个条目可读；并检查了打包后的 `SatelliteCoordinateScreen`，确认背景覆写字节码为空实现。
- 完整 `build` 尚未通过：`validateModernOreGeology` 与当前深层地质实现不一致，报告把仍在使用的下界深层方块资源判为废弃，并要求下界钕矿特征直接使用普通钕矿和地狱岩；当前移植则沿用旧版深层矿石及其深层岩填充路径。此项未在本次界面修复中改动，因此本版本暂不标记为完整发布就绪。
- 250 实例当前仍运行中，且已安装的 `R26102401` JAR 不包含该覆写。本次未结束游戏进程或覆盖运行中的模组文件；需关闭客户端后再部署并实机确认。
- 本次没有上传到 CurseForge 或其他发布平台。

- Release identifier: `R26102501`; NeoForge metadata version: `1.0.0-R26102501`.
- `compileJava` passed. `validateJarIntegrity` also passed with all 32,829 JAR entries readable; the packaged `SatelliteCoordinateScreen` was inspected and contains the no-op background override.
- The full `build` has not passed: `validateModernOreGeology` disagrees with the current depth-geology implementation, treating still-used Nether depth-block resources as retired and requiring the Nether neodymium feature to place the ordinary ore into netherrack. The current port instead follows the legacy depth-ore and depth-rock filler path. This was not changed as part of the UI fix, so this version is not marked fully release-ready yet.
- The 250 profile is currently running, and its installed `R26102401` JAR does not contain the override. This task did not stop the game or replace a mod file in use; deploy after the client is closed and confirm in game.
- This build has not been uploaded to CurseForge or another distribution platform.
