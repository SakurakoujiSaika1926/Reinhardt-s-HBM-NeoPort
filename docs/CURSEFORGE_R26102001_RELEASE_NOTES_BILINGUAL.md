# Reinhardt's HBM NeoforgePort R26102001

Minecraft 1.21.1 · NeoForge 21.1.250+

本版本承接 `R26101901`，发布包涵盖材料/矿石与核内容、食物作物和地形装饰、创造栏整理、航空航天与空间站交互、机器/模型修复，以及航天分支流体的完整移植：补齐 36 种流体及其属性、递归加工链、获取路径、双向封装、贴图与汉化；普通熔岩和牛奶继续复用原版/NeoForge 内容，不重复注册。

This release follows `R26101901`. The package covers materials/ores and nuclear content, foods/crops and terrain decoration, creative-tab organization, aerospace/orbital-station interaction, machine/model fixes, and the complete space-branch fluid port: 36 fluids and their properties, recursive processing chains, acquisition paths, reversible packaging, textures, and localization. Ordinary lava and milk reuse vanilla/NeoForge content rather than being registered again.

## 本版本完整更新范围 / Complete Update Scope

以下总览列出本次发布包中除流体外的移植与修复；流体逐项清单及属性见下文。它汇总了本构建实际包含的航天内容、物品分类、机器交互和一致性修复，不把流体当作唯一更新。

The overview below covers the non-fluid ports and fixes included in this release package; the complete fluid inventory and properties follow. It summarizes the aerospace content, inventory organization, machine interaction, and parity fixes actually included in this build rather than presenting fluids as the only change.

### 材料、矿石、核材料与兼容性

- 补齐航天分支特有材料及其加工物，包括不锈钢、镍、锌、铪、铌、镧系材料、矿物粉尘/洁净晶体/矿物碎块等；移植放射性和毒性数据时保留旧版数值与属性，不用贴图颜色推断危险性。
- 补充对应矿石、粗矿/碎块、粉末、晶体、锭、粒及加工配方，并接入石质与深层矿石生成。镍相关配方和方块识别改为使用共通矿物标签，避免写死 HBM 方块 ID，允许与沉浸工程等模组的镍矿兼容。
- 核相关材料、燃料和加工内容补齐相应物品、制造/加工路径及世界生成；检查并清理镍、锌、镓粒等重复注册或重复呈现条目。

### 食物、作物、地形与装饰

- 新增独立的 **HBM 食物** 创造栏，迁入 HBM 食物；咖啡、茶、草莓、薄荷及空间分支作物关联到对应作物方块与收获物，保留各自的食用属性。
- 移植航天分支作物、行星地表植被与装饰，并沿用当前版本已注册的等价方块/资源映射，避免为同一内容重复注册方块；补齐相应模型、贴图、物品名称与掉落/获取路径。
- 接入 11 个航天分支天体/轨道维度及其群系、结构与生成数据；校正维度生成配置，包含 Orbit 空间维度和行星地形。生成审计确认 11/11 维度与 134/134 结构模板对齐。

### 创造物品栏与物品归类

- 新增 **HBM 航空航天** 创造栏，集中放置航天版火箭、发射台、火箭总装机、联盟号及相关组件；这些条目从原有火箭/导弹栏移出，避免重复展示。
- 将 HBM 食物独立归栏；铸造废料与铸造板归入 **HBM 铸造**；电池归入 **储能**，修正马铃薯电池在杂项中的重复呈现。
- 将内燃机活塞组、星型发动机活塞、灰色 RTG 与放射性发电机归入发电机分类，且不在其他分类重复出现；涡扇发动机同样只显示在发电机分类。
- 恢复旧版高级合金工具与武器套装，并清除该套装的遗留占位字样；补齐本次新迁入物品的双语名称、模型和图标引用。

### 航天设备、戴森系统与空间站

- 移植航天版火箭、发射台和联盟号内容，并修复火箭总装机/发射台条目的汉化、模型与贴图引用。发射台按大型设备的完整结构放置和破坏，而非留下零散方块；空间站物品恢复右键交互与正确破坏/清理行为。
- 轨道空间站发射器、靠停口和计算机三台设备的制造配方按旧版来源核对后接入；没有用猜测配方补空。空间站相关物品的模型、贴图、分类与翻译一并修复。
- 补齐戴森系统卫星/设备的物品资源引用，并修正戴森设备物品模型的单项呈现偏移；没有对所有模型套用通用偏移。
- 空间维度世界生成、矿物资源和结构模板纳入审计；航空航天页集中展示新建标签清单中的火箭、发射台、联盟号和空间站设备。

### 机器、配方与交互修复

- 按旧版逐朝向位置修复 FEnSU 电力连接端口；端口不依赖通用旋转推算。修正 ICF 结构/交互端口位置与碰撞范围，并对照旧版确认结构布局；双极磁铁 GUI 按旧版控件布局对齐。
- 乳品加工链直接使用原版/NeoForge 牛奶流体，补齐乳品加工器制造配方、流体管道变体、工作配方及其下游产品递归配方；普通牛奶不再被改成 HBM 新流体或牛奶桶输入。
- 修正计时爆炸实体的重力速度积分和爆炸抛射处理，并阻止核废料桶在爆炸掉落阶段重复生成；这类物理表现仍需在游戏中实际引爆复测，配方/服务端审计不等于视觉验收。
- 化工厂恢复严格输出校验；新版不可堆叠蛋糕保持原版规则，旧版四份蛋糕产出表示为四个单件，不为机器增加堆叠特例。
- 其他旧版一致性修复包括 PWR 燃料曲线、寿命、冷却识别与熔毁流程，芝加哥反应堆装填反馈与信息显示，导弹/黑洞渲染，发射台 GUI，连续铸造混凝土标签，以及回转炉添加剂流体配方选择。

### 资源、汉化与验证边界

- 修正移植物品和机器中已发现的缺贴图、缺汉化、模型偏移或透明模型引用；流体图标和桶模型数量与可装容器种类匹配。新版本 JAR 和本机测试配置已部署。
- 自动验证涵盖资源包可读性、注册、配方结构与运行时配方、普通/528/昂贵模式、物品获取链、机器配方覆盖、旧版配方表及机器断言。它不代表逐个 GUI、世界地形和实体动画都完成了人工游戏内目视验收；上文明确标出的物理/视觉项目仍应在游戏中复测。

---

## 完整流体登记清单 / Complete Fluid Inventory

下表列出本次追加的全部 36 种流体。`ID / 旧版ID` 分别是当前持久化流体 ID 与 1.7.10 旧版 ID；`P/F/R` 是旧版毒性、可燃性、反应性数值，后列保留旧版温度、符号与特性标记。温度单位为摄氏度。`NOCON`/`NOID` 表示旧版不可使用常规容器/无流体图标标记，不代表可删去其配方或燃料属性。

The table lists all 36 fluids added in this port. `ID / Legacy ID` are the current persistent fluid ID and the 1.7.10 ID. `P/F/R` retain the legacy poison, flammability, and reactivity values; the final column preserves legacy temperature, symbol, and trait flags. Temperatures are in °C. `NOCON`/`NOID` are legacy container/icon flags, not permission to discard a fluid's recipes or fuel properties.

| ID / 旧版ID | Fluid ID | English | 简体中文 | P/F/R · 温度 / Temperature · 旧版特性 / Legacy traits |
|---:|---|---|---|---|
| 221 / 179 | `ammonia` | Ammonia | 氨 | 2/0/1 · 20°C · `GASEOUS`, `POISON:true:4`, symbol `ASPHYXIANT` |
| 222 / 180 | `aqueous_copper` | Aqueous Copper | 硫酸铜溶液 | 0/0/0 · 20°C · `LIQUID`, `VISCOUS` |
| 223 / 181 | `aqueous_nickel` | Aqueous Nickel | 二氯化镍溶液 | 0/0/0 · 20°C · `LIQUID` |
| 224 / 182 | `bloodgas` | Blood Fuel | 血液燃料 | 3/1/1 · 20°C · `LIQUID`, `FLAMMABLE:1000000`, `COMBUSTIBLE:AERO:2500000` |
| 225 / 183 | `cbenz` | Chlorinated Benzenes | 氯苯 | 0/0/0 · 20°C · `LIQUID` |
| 226 / 184 | `chloroethane` | Chloroethane | 氯乙烷 | 2/0/0 · 20°C · `GASEOUS` |
| 227 / 185 | `chloromethane` | Chloromethane | 氯甲烷 | 2/4/0 · 20°C · `GASEOUS`, `CORROSIVE:15`, `FLAMMABLE:50000` |
| 228 / 186 | `conglomera` | Conglomera | 砾岩溶解物 | 0/0/2 · 20°C · `LIQUID`, `VISCOUS` |
| 229 / 187 | `coppersulfate` | Copper Sulfate | 硫酸铜 | 0/0/0 · 20°C · `LIQUID`, `VISCOUS` |
| 230 / 188 | `dicyanoacetylene` | Dicyanoacetylene | 二氰乙炔 | 1/2/1 · 20°C · `GASEOUS`, `FLAMMABLE:4000000` |
| 231 / 189 | `elbowgrease` | Elbow Grease | 用力擦™肘部润滑液 | 1/3/0 · 20°C · `LIQUID`, `FLAMMABLE:600000` |
| 232 / 190 | `fluorine` | Fluorine | 氟 | 4/4/4 · 20°C · `GASEOUS`, `CORROSIVE:40`, `POISON:true:1`, `FLAMMABLE:10000`, symbol `OXIDIZER` |
| 233 / 191 | `gas_watz` | Gaseous Poisonous Mud | 气态毒泥 | 4/0/3 · 2500°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:1200:700000`, symbol `ACID` |
| 234 / 192 | `gaseous_plutonium_bromide` | Gaseous Plutonium Bromide | 气态溴化钚 | 0/0/0 · 2600°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:2000:700000` |
| 235 / 193 | `gaseous_schrabidium_bromide` | Gaseous Schrabidium Bromide | 气态溴化Sa | 0/0/0 · 3000°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:3000:700000` |
| 236 / 194 | `gaseous_thorium_bromide` | Gaseous Thorium Bromide | 气态溴化钍 | 0/0/0 · 2300°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:1300:700000` |
| 237 / 195 | `gaseous_uranium_bromide` | Gaseous Uranium Bromide | 气态溴化铀 | 0/0/0 · 2500°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:1500:700000` |
| 238 / 196 | `halolight` | Light Halocarbons | 轻质卤化烃 | 0/0/0 · 20°C · `LIQUID` |
| 239 / 197 | `honey` | Honey | 蜂蜜 | 0/0/0 · 20°C · `LIQUID`, `DELICIOUS` |
| 240 / 198 | `htco4` | Pertechnetic Acid | 高锝酸 | 1/3/0 · 20°C · `LIQUID`, `CORROSIVE:10`, `RADIATION:0.5`, symbol `RADIATION` |
| 241 / 199 | `lithcarbonate` | Lithium Bicarbonate Aerosol | 碳酸氢锂气雾剂 | 0/0/0 · 20°C · `GASEOUS` |
| 242 / 200 | `lithydro` | Lithium Hydroxide Aerosol | 氢氧化锂气雾剂 | 0/0/0 · 20°C · `GASEOUS` |
| 243 / 201 | `magma` | Magma | 熔岩 | 3/3/3 · 20°C · `LIQUID`, `VISCOUS` |
| 244 / 202 | `methanol` | Methanol | 甲醇 | 3/4/0 · 20°C · `GASEOUS`, `LIQUID`, `FLAMMABLE:400000`, `COMBUSTIBLE:HIGH:600000` |
| 245 / 203 | `minsol` | Mineral Slurry | 矿浆 | 3/0/3 · 20°C · `LIQUID`, `CORROSIVE:10`, symbol `ACID` |
| 246 / 204 | `neon` | Neon Gas | 氖气 | 0/0/0 · 20°C · `GASEOUS`, symbol `CRYOGENIC` |
| 247 / 205 | `nmass` | N-MASS(II) Driver Fuel | N-MASS(II)航行燃料 | 1/2/0 · 20°C · `LIQUID`, `CORROSIVE:10`, `POISON:true:0`, `RADIATION:0.04` |
| 248 / 206 | `nmasstetranol` | N-MASS(III) Tetrahexaethanol | N-MASS(III)超级乙醇 | 1/3/0 · 20°C · `LIQUID`, `FLAMMABLE:1000000`, `CORROSIVE:70`, `POISON:true:0`, `RADIATION:0.01` |
| 249 / 207 | `polythylene` | Polyethylene | 聚乙烯 | 1/2/0 · 20°C · `LIQUID`, `FLAMMABLE:50000` |
| 250 / 208 | `smilk` | Strawberry Milk | 草莓牛奶 | 0/0/0 · 20°C · `LIQUID`, `DELICIOUS` |
| 251 / 209 | `superheated_hydrogen` | Superheated Hydrogen | 超热氢 | 0/0/0 · 2200°C · `GASEOUS`, `NOCON`, `NOID`, `ROCKET:900:700000` |
| 252 / 210 | `tea` | Tea | 茶 | 0/0/0 · 20°C · `LIQUID`, `DELICIOUS` |
| 253 / 211 | `thorium_bromide` | Thorium Bromide | 溴化钍 | 0/0/0 · 200°C · `LIQUID`, `VISCOUS`, `CORROSIVE:65`, `RADIATION:0.1` |
| 254 / 212 | `titanium_tetrachloride` | Titanium Tetrachloride | 四氯化钛 | 3/0/2 · 20°C · `LIQUID`, symbol `NOWATER` |
| 255 / 213 | `uranium_bromide` | Uranium Bromide | 溴化铀 | 0/0/0 · 200°C · `LIQUID`, `VISCOUS`, `CORROSIVE:65`, `RADIATION:0.1` |
| 256 / 214 | `vinyl` | Vinyl Chloride | 氯乙烯 | 0/0/0 · 20°C · `LIQUID` |

## 中文更新说明

### 流体与属性

- 按旧版空间分支 ID 179–214 追加 36 种流体，使用新的持久化 ID 221–256，不覆盖既有存档中的流体 ID。
- HBM 咖啡作为独立流体移植并补齐双语名称、图标与加工路线；原版可可豆仍是配方物品，不另造重复原版物品。表中的 `magma` 是旧版独立岩浆流体，不是原版熔岩的第二份注册。
- 保留各流体的旧版温度、毒性、可燃性、反应性、燃烧热、腐蚀性、放射性、氧化剂/酸性/低温标识及火箭推进参数；放射性和毒性数据均纳入清单，不以外观颜色替代属性。
- 30 种允许常规容器处理的流体新增成对封装/拆包配方，共 60 条；每包 32,000 mB，耗时 40 tick、功耗 100 HE。6 种旧版 `NOCON`/`NOID` 火箭气体保持不可常规封装，不生成虚假的桶或封装路线。

### 递归配方与生存获取路径

- 在 59 条递归加工/获取配方基础上，连通搅拌机、化工厂、电解、加氢处理、重整、分馏、减压蒸馏、气体离心、热解、回转炉、固化、结晶、焊接、裂解、粉碎及配方台等旧版来源路径；总计新增 119 条配方记录（含上述 60 条封装/拆包）。
- 逐层追踪输入，补齐氨水—硝酸铵—矿物土壤、矿物溶液—晶体/粉尘/矿块、硫化物电解、氯乙烷与氯苯裂解、肘部润滑液等分支；修正硫粉物品 ID 和旧版 `schrabidic` 流体引用，避免链路指向不存在的条目。
- 补上旧版有明确来源的资源入口：Duna 沙、Tekto 的 PET 树叶与 PVC 原木、成熟茶作物、矿物矿脉，以及 Mun/Ike/Minmus 的砾岩资源层；补齐对应掉落、木板与粉碎配方。普通与 528 模式的获取路径审计均无未解决原料。
- 对缺少旧版对应设备/配方的烷基化、低温/大气设备流程，以及仅通过热状态改变产生的流体，不虚构机器行为；这类流程不计作旧版配方漏移植。

### 原版流体与乳品加工

- 熔岩继续使用 `minecraft:lava`；HBM 仅保留其 1200°C 等旧版计算元数据，不注册第二份熔岩或 HBM 熔岩桶。
- 普通牛奶直接使用既有牛奶流体入口；不注册 HBM 普通牛奶流体/桶。`emilk`、`cmilk`、`cream`、`smilk` 是不同的加工产物，不与普通牛奶合并。
- 补齐乳品加工器的制造配方、牛奶流体输入及递归产品配方；配方不再用牛奶桶替代流体输入。咖啡及乳品的贴图与双语名称随流体界面资源一并核对。

### 贴图、汉化与配方行为

- 36 种新增流体 GUI 图标逐项核对并打入发布包，双语名称完整；30 种可封装流体对应的桶模型已补齐，不能装桶的气体不伪造桶模型。
- 补齐递归链所需硝酸铵、矿物粉尘、洁净晶体、矿物碎块等物品的名称、模型与贴图。
- 恢复化工厂的严格物品输出校验，不再为新版不可堆叠蛋糕添加堆叠特例；旧版 4 个蛋糕产出改为 4 个独立单件输出，未改动机器工作规则。

### 验证与版本信息

- 运行时配方审计：普通模式 5,689 条、528 模式 5,698 条；昂贵模式分别为 5,667 / 5,676 条。两种常规模式的原料获取审计均为 0 个未解决项。
- 资源/配方门禁通过：36/36 流体图标在 JAR 中存在，语言文件、配方结构、严格配方基线（5,969 条）、机器配方覆盖、48 张上游配方表及 4,652 项上游机器配方断言通过。
- 发布版本：`R26102001`
- NeoForge 模组元数据版本：`1.0.0-R26102001`
- Minecraft：`1.21.1`；NeoForge：`21.1.250+`

---

## Complete Update Scope

The following overview records the non-fluid ports and fixes included in this release package. The fluid inventory and properties are documented separately above; fluids are not the only update in this build.

### Materials, Ores, Nuclear Content, and Compatibility

- Completed space-branch materials and processing outputs, including stainless steel, nickel, zinc, hafnium, niobium, lanthanide materials, mineral dust, cleaned crystals, and mineral clumps. Radiation and toxicity retain legacy values and traits instead of being inferred from texture color.
- Added the corresponding ores, raw materials/fragments, powders, crystals, ingots, nuggets, and processing recipes, including stone and deepslate world generation. Nickel recipes and block matching now use shared ore tags instead of hard-coded HBM block IDs, allowing interoperability with Immersive Engineering and other mods.
- Filled out nuclear-material, fuel, processing, and world-generation entries. Audited repeated nickel, zinc, and gallium nuggets/particles and removed duplicate registration or duplicate creative presentation where applicable.

### Food, Crops, Terrain, and Decoration

- Added a dedicated **HBM Food** creative tab and moved HBM foods into it. Coffee, tea, strawberries, mint, and space-branch crops are linked to their respective crop blocks and harvests with their legacy food properties.
- Ported space-branch crops, planetary surface vegetation, and decoration using the current registrations/resource mappings rather than registering duplicate blocks for the same content; completed associated models, textures, names, and acquisition/drop paths.
- Included all 11 space-branch celestial/orbital dimensions with their biomes, structures, and generation data. Corrected dimension-generation configuration for Orbit and planetary terrain. The world-generation audit confirms 11/11 dimensions and 134/134 structure templates match.

### Creative Inventory and Item Classification

- Added **HBM Aerospace** for space-branch rockets, launch pads, the rocket assembly machine, Soyuz, and related components. These entries are removed from the general rockets/missiles tab to avoid duplicate display.
- Gave HBM foods their own tab; placed foundry scraps and cast plates under **HBM Foundry**; and moved batteries to **Energy Storage**, removing the potato battery's duplicate entry from Miscellaneous.
- Moved combustion-engine piston sets, the radial-engine piston, grey RTG, and radiation generator to the generator category without duplicate listings elsewhere. The turbofan also appears only in the generator category.
- Restored the complete legacy advanced-alloy tool and weapon set and removed its deprecated placeholder text. Added bilingual names and completed model/icon references for the newly ported items.

### Aerospace Equipment, Dyson System, and Orbital Station

- Ported space-branch rockets, launch pads, and Soyuz. Fixed translation, model, and texture references for the rocket assembly machine and launch pads. Launch pads now place and break as full large-device structures instead of scattered blocks; orbital-station items regain right-click interaction and correct break/cleanup behavior.
- Added manufacturing recipes for the orbital station launcher, docking port, and computer after checking the legacy source. No guessed recipes were used to fill gaps. Their model, texture, category, and localization references were repaired together.
- Completed missing item-resource references for Dyson satellites/equipment and corrected item presentation offsets per affected device; no generic offset was applied to every model.
- Space-dimension generation, mineral resources, and structure templates are covered by the validation suite; the new Aerospace tab contains the registered rocket, launch-pad, Soyuz, and orbital-station entries listed above.

### Machine, Recipe, and Interaction Fixes

- Corrected FEnSU power-port positions per facing using explicit legacy layouts rather than a generic rotation transform. Corrected ICF structure/interaction port locations and collision extents against the legacy layout. Aligned the bipolar magnet GUI controls with the old interface.
- The dairy processing chain uses the existing vanilla/NeoForge milk fluid directly. Added the dairy processor's manufacturing recipe, milk pipe variants, work recipes, and recursive downstream recipes; ordinary milk is not replaced by an HBM fluid or bucket input.
- Corrected timed-explosive gravity integration and blast impulse handling, and prevented nuclear-waste barrels from being duplicated during explosion drops. These physical behaviors still need an in-game detonation retest; recipe/server audits are not visual or gameplay sign-off.
- Restored strict Chemical Plant output validation. Modern non-stackable cakes keep vanilla behavior; the legacy four-cake output is represented as four single items without a machine stack-size exception.
- Other legacy-parity fixes include PWR fuel curves, lifetime, coolant validation and meltdown flow; Chicago Pile loading feedback and status display; missile/black-hole rendering; launch-pad UI; tag-based concrete for continuous casting; and additive-fluid matching in rotary-furnace recipe selection.

### Assets, Localization, and Validation Boundary

- Corrected identified missing textures, localization, item-model offsets, and transparent model references among ported items and machines. Fluid icons and bucket models now match the set of fluids that support containers. The new-version JAR was deployed to the local test profile.
- Automated gates cover readable JAR assets, registry data, recipe schemas and runtime recipes, normal/528/expensive modes, item acquisition, machine recipe coverage, upstream recipe tables, and machine assertions. These checks do not constitute manual visual inspection of every GUI, generated landscape, or entity animation; physical/visual items explicitly marked above still need in-game retesting.

---

## English Changelog

### Fluids and Preserved Properties

- Added all 36 fluids from legacy space-branch IDs 179–214 under new persistent IDs 221–256, without overwriting IDs already used by existing worlds.
- Ported HBM coffee as its own fluid with bilingual names, icon, and processing route; vanilla cocoa beans remain the recipe item. The listed `magma` is a distinct legacy fluid, not a second registration of vanilla lava.
- Preserved legacy temperature, poison, flammability, reactivity, combustion energy, corrosivity, radiation, oxidizer/acid/cryogenic markers, and rocket-propulsion parameters. Radiation and toxicity are explicitly represented in the inventory above rather than inferred from color.
- Added paired pack/unpack recipes for all 30 fluids that support regular containers: 60 recipes total, 32,000 mB per pack, 40 ticks, and 100 HE. Six legacy `NOCON`/`NOID` rocket gases remain non-container fluids; no fake buckets or pack routes were created for them.

### Recursive Recipes and Survival Acquisition

- Added 59 recursive processing/acquisition recipes and 60 pack/unpack recipes, for 119 recipe records. The chains cover legacy mixer, chemical plant, electrolysis, hydrotreating, reforming, fractionation, vacuum distillation, gas centrifuging, pyrolysis, rotary furnace, solidification, crystallization, soldering, cracking, shredding, and crafting routes.
- Traced inputs recursively and completed the ammonia-to-ammonium-nitrate-to-mineral-soil path; mineral solution to crystals, dust, and clumps; sulfide electrolysis; chloroethane/chlorinated-benzene cracking; elbow grease; and other source-backed branches. Corrected invalid sulfur item references and the legacy `schrabidic` fluid ID.
- Added exact legacy acquisition sources for Duna sand, PET leaves and PVC logs from Tekto trees, mature tea crops, mineral veins, and conglomerate deposits on Mun, Ike, and Minmus, including drops, planks, and shredding routes. Both normal and 528 acquisition audits report no unresolved ingredients.
- No machine behavior was invented for alkylation, cryogenic/atmospheric equipment processes without a legacy counterpart, or fluids produced only by temperature-state changes. These are not missing legacy recipe ports.

### Vanilla Fluids and Dairy Processing

- Lava continues to use `minecraft:lava`. HBM keeps only its legacy calculation metadata, including 1200°C, and does not register a second lava fluid or HBM lava bucket.
- Ordinary milk uses the existing milk-fluid route directly; no separate HBM milk fluid or bucket is registered. `emilk`, `cmilk`, `cream`, and `smilk` remain distinct processed products.
- Completed the dairy processor's manufacturing recipe, milk-fluid input, and recursive product recipes; recipes no longer substitute a milk bucket for fluid input. Coffee and dairy fluid textures and bilingual names were checked with the fluid UI assets.

### Textures, Localization, and Recipe Behavior

- Verified and packaged all 36 new fluid GUI icons and bilingual names. Added bucket models for the 30 container-capable fluids; gases that cannot be bucketed do not receive fabricated bucket models.
- Added the localization, models, and textures required by the recursive chains, including ammonium nitrate, mineral dust, cleaned crystals, and mineral clumps.
- Restored strict Chemical Plant output validation; no stack-size exception remains for non-stackable modern cakes. The legacy four-cake output is represented by four separate single-item outputs, without changing machine behavior.

### Validation and Release Information

- Runtime recipe audits: 5,689 active recipes in normal mode and 5,698 in 528 mode; expensive mode loads 5,667 / 5,676 respectively. Both regular-mode acquisition audits report zero unresolved ingredients.
- Resource and recipe gates passed: 36/36 fluid icons are present in the JAR; language, recipe structure, strict recipe baseline (5,969), machine coverage, all 48 upstream recipe tables, and 4,652 upstream machine-recipe assertions passed.
- Release: `R26102001`
- NeoForge mod metadata version: `1.0.0-R26102001`
- Minecraft: `1.21.1`; NeoForge: `21.1.250+`
