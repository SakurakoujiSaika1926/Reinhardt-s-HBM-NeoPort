# Reinhardt's HBM NeoforgePort R26110401

Minecraft 1.21.1 · NeoForge 21.1.250+

本说明只记录 `R26102901` 之后并纳入 `R26110401` 的更新和修复。已在 `R26102901` 文档记录的内容不重复列出。

This note covers changes made after `R26102901` and included in `R26110401`. Items already documented for `R26102901` are not repeated.

## 新增与玩法补全 / Additions and Gameplay

### Tekto 原油与烷基化 / Tekto Crude and Alkylation

- 补齐 Tekto 原油 `TCRUDE` 的独立获取与处理链路：区分普通原油，恢复 Tekto 油泡和基岩油田的开采产物及伴生气，并补上相应机器处理配方，避免把两种原油混用。
- 新增烷基化装置及其 JEI 配方类别，加入芳香烃、氯乙烷、氯甲烷、石油、烯烃和二甲苯处理配方。

- Completed the separate acquisition and processing chain for Tekto crude (`TCRUDE`). It remains distinct from ordinary crude oil; Tekto surface deposits and bedrock fields yield their own crude and associated gas, with corresponding machine recipes.
- Added the alkylation machine and JEI category, with recipes for aromatics, chloroethane, chloromethane, petroleum, unsaturated hydrocarbons, and xylene.

### 流体设备交互 / Fluid-Machine Interaction

- 储罐与换热器可用手持流体标识符右键切换工作流体；只有手持标识符时执行切换，普通右键仍打开机器 GUI。
- 方形和完整方块流体管道根据当前流体更新贴图着色；流体标识符切换变体后，管道外观会同步更新。
- 补齐机器流体槽对物品流体容器的输入和输出交互，包括适用的无限流体容器；容器可像旧版一样直接放入对应机器槽位完成转移。
- 按旧版流体损坏规则校正普通储罐、大型储罐、磁约束储罐及重型磁约束储罐（Orbus）的损坏判定和适用流体。

- Tanks and heat exchangers can change their working fluid by right-clicking with a fluid identifier in hand. The identifier action is specific to that held item; ordinary right-click still opens the machine GUI.
- Square and full-block fluid pipes tint their textures from the selected fluid and refresh their appearance when the fluid variant changes.
- Restored item-fluid-container input and output handling for machine fluid slots, including supported infinite containers. Containers can be placed directly into compatible machine slots to transfer fluid as in the old version.
- Corrected damage behavior and fluid eligibility for standard, large, magnetic-containment, and heavy magnetic-containment (Orbus) tanks against the old rules.

## 修复项 / Fixes

### 目标指示器 / Target Designators

- 按普通 HBM 1.7.10 恢复手动目标指示器的坐标编辑界面：支持 X/Z 坐标以 1、5、10、50、100 为步长增减，以及直接设为玩家当前位置；移除旧版不存在的潜行右键清除行为。
- 修复短程和远程目标指示器误将普通、大型及锈蚀发射台记录为坐标目标的问题，保持旧版对三类发射台的交互排除规则。
- 修复卫星目标指示器按卫星接口分发操作：轨道激光卫星现在使用面板点击逻辑与 10 秒冷却，其余坐标卫星走坐标动作；没有对应动作的卫星保持静默。
- 将远程、卫星和火炮目标指示器的物品持握模型对齐旧版 Full3D 设置；远程目标指示器使用旧版实际指定的 `designator_range_alt` 贴图。
- 保留测距仪偏振元数据的旧版表现：偏振模式的名称和测距提示使用淡紫色，测距范围与 0.1 米精度保持旧版数值。

- Restored the manual designator's 1.7.10 coordinate editor, including X/Z changes in steps of 1, 5, 10, 50, and 100 and setting either coordinate to the player's current position. Removed the sneak-right-click clearing action, which did not exist in the old version.
- Fixed short- and long-range designators recording coordinates on standard, large, and rusted launch pads; all three retain the old interaction exclusion.
- Corrected satellite designator dispatch by satellite interface. Orbital laser satellites now use panel-click behavior with the old 10-second cooldown, while coordinate satellites use coordinate actions; satellites without a matching action remain silent.
- Matched the old Full3D held-item models for the range, satellite, and artillery designators. The range designator now references the old `designator_range_alt` texture.
- Preserved the rangefinder's polarized metadata behavior: its name and range notification use light purple, while its 300-block reach and 0.1-meter precision match the old implementation.

### 流体加工与机器逻辑 / Fluid Processing and Machine Logic

- 修复电解机通过流体标识符切换工作配方异常的问题；输入流体变体和对应配方会一并更新。
- 修复 ICF 聚变反应堆流体选择与槽位交互：反应堆核心、聚变反应堆容器保持各自独立的功能；容器不会再错误吞掉流体，配方选择按钮也不会被电池槽点击逻辑拦截。
- 修复高炉烟道气无法正常导出的问题，并恢复可用的流体容器输入、输出交互。
- 修复浇注盆内块铸模为空白的问题，并检查其他铸造模具的显示路径，避免放入模具后模型缺失。

- Fixed fluid-identifier recipe switching in the electrolyzer so its input-fluid variant and selected recipe update together.
- Fixed ICF fusion-reactor fluid selection and slot interaction. The reactor core and fusion-reactor container retain separate functions; the container no longer consumes fluid incorrectly, and clicking the battery slot no longer intercepts the recipe-selection button.
- Fixed blast-furnace flue gas export and restored fluid-container input/output interaction.
- Fixed the blank block mold in the casting basin and checked the display path for other casting molds so inserted molds render correctly.

### 战利品容器假物品 / Loot-Container Ghost Items

- 修复生成结构中的档案柜、保险箱和储物箱取出物品后仍显示假物品的问题。档案柜不再每 tick 发送包含整份库存的方块实体快照；这些容器的菜单负责同步物品槽，方块更新只同步动画、加热和锁定状态，避免旧库存覆盖新槽位状态。

- Fixed ghost items remaining in structure-generated filing cabinets, safes, and storage crates after items were taken. Filing cabinets no longer send a full inventory block-entity snapshot every tick; container menus synchronize item slots while block updates carry only animation, heat, and lock state, preventing stale inventory from overwriting newer slot contents.

### 防护、空袭与爆炸反馈 / Protection, Airstrikes, and Blast Feedback

- 恢复 SA326 防具套装的成套防护机制，并按旧版伤害类别核对防护判定，修复穿齐套装仍会受到应免疫攻击的问题。
- 修复空袭指示器使用后没有效果的问题；有效使用时会生成并启动轰炸机实体。
- 恢复核爆时的白色爆闪反馈。

- Restored the SA326 armor set's protection mechanics and checked the damage-category rules against the old version, fixing attacks that should have been blocked while the complete set was worn.
- Fixed the airstrike indicator doing nothing; a valid use now creates and starts the bomber entity.
- Restored the white flash effect during nuclear detonations.

### 盖革计数器辐射抗性读数 / Geiger Counter Resistance Readout

- 修复盖革计数器把玩家辐射抗性固定显示为 `0.000000% (0.00)` 的问题。现在按旧版汇总护甲、Rad-X 和旧版特殊玩家加成，并显示实际减免百分比及抗性系数。

- Fixed the Geiger counter's hardcoded `0.000000% (0.00)` resistance line. It now totals armor, Rad-X, and the legacy special-player bonus and displays the actual reduction percentage and resistance coefficient.

### 污染行为 / Pollution Behavior

- 按旧版核对柴油发电机、内燃机、加热炉和火力发电机的污染来源、排放位置与更新频率；修正污染被记到相邻位置以及燃料消耗量放大污染量的问题。
- 污染仍按旧版 64 格区域扩散规则结算。设备污染不再因为现代流体缓存或多个调用者重复累计而偏离旧版结果。

- Compared the diesel generator, combustion engine, heating furnace, and coal-fired generator with the old pollution sources, emission positions, and update rates. Fixed pollution being attributed to neighboring positions and pollution output being multiplied by fuel consumption.
- Pollution continues to use the old 64-block regional diffusion rule. Fluid buffering and multiple callers no longer cause these machines to accumulate extra pollution.

### 输送带提取器界面与模型 / Conveyor Extractor Screen and Model

- 用旧版专用 GUI 贴图和开关图标恢复输送带提取器界面；移除推测绘制的通用灰色面板、字母按钮和额外方向文字，保留旧版过滤区、缓存区、升级槽、最大提取开关及黑白名单指示位置。
- 恢复提取器六面贴图，并让方块外观随输入面、输出面配置更新；覆盖六个方向的输入/输出组合，包含旧版方向贴图资源。
- 移除机器状态提示中的可见“Legacy/旧版”标签，改用普通设备名称。

- Restored the conveyor extractor's dedicated old GUI texture and icon controls. Removed the speculative gray panel, letter buttons, and extra direction text; retained the old filter, buffer, upgrade slots, maximum-eject control, and whitelist/blacklist indicator positions.
- Restored face-specific extractor textures and update the block model when input/output sides are configured. All six-direction input/output combinations are represented with the original directional texture set.
- Removed visible “Legacy” labels from machine status text in favor of normal machine names.

### 结构生成充电站朝向 / Charger Orientation in Generated Structures

- 按旧版朝向约定修正结构中的充电站：旧版结构元数据与新版 `FACING` 相反，迁移时现已正确换算后再应用结构旋转，修复充电站在生成建筑中朝向反转的问题。

- Corrected charger orientation in generated structures to match the old version. Legacy structure metadata is opposite to the modern `FACING` property, so migration now converts it before applying the structure rotation; generated chargers no longer face the wrong way.

### 超级计算机液槽显示 / Supercomputer Fluid Gauge Display

- 修正超级计算机输入和输出液体显示的纵向位置。液体填充现在与背景槽框对齐，并沿用旧版槽位高度。

- Corrected the vertical position of the supercomputer's input and output fluid fills so they align with the tank frames and retain the old slot height.

### 蓝图 JEI 查询与档案柜悬停信息 / Blueprint JEI Lookup and Filing-Cabinet Tooltips

- 对照 1.7.10 蓝图配方显示方式，修复蓝图在 JEI 中无法按所属蓝图库查询配方的问题。机器配方现在将蓝图注册为隐藏输入用途，并按蓝图库与册子变体区分 JEI 物品子类型；可在 JEI 中查看相应蓝图参与的配方，以及蓝图册的制造配方。
- 修复办公档案柜 GUI 不显示槽内物品悬停信息的问题；屏幕现在显式绘制容器槽位的物品提示，与旧版容器 GUI 行为一致。

- Matched the 1.7.10 blueprint recipe presentation and fixed JEI lookup by blueprint pool. Machine recipes now register blueprints as invisible usage inputs, with JEI subtypes distinguishing blueprint pools and booklet variants. JEI can show recipes associated with a blueprint and recipes that produce each booklet variant.
- Fixed missing item hover information in the filing-cabinet GUI by explicitly rendering container-slot tooltips, matching the old container screen behavior.

## 构建信息 / Build Information

- 版本：`R26110401` (`1.0.0-R26110401`)
- Minecraft：`1.21.1`
- NeoForge：`21.1.250+`
- 构建：`gradlew.bat jar` 成功；仅有现存 API 弃用警告。

- Version: `R26110401` (`1.0.0-R26110401`)
- Minecraft: `1.21.1`
- NeoForge: `21.1.250+`
- Build: `gradlew.bat jar` succeeded; existing API deprecation warnings remain.
