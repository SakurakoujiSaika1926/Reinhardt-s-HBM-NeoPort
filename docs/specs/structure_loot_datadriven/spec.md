# 结构战利品数据驱动化（容器/散落掉落）

## 1. 目标与范围

把 HBM 结构中的 **容器战利品池** 与 **少量非 DecoLoot 的随机掉落** 从 `HbmStructureLoot` 的硬编码 Java 池迁移为 Minecraft 1.21.1 原生 `LootTable`（JSON 数据包），使数据包/附属模组可以直接覆盖或扩展。

### 明确保留（用户指令）
- **`DecoLoot`（可见堆叠战利品）机制完全保留**：`HbmStructureLoot.applyPileLoot(...)`、`POOL_PILE_*` 池、摆放偏移、`LOOT_*` 分派逻辑均不改动、不数据化。
- 翻译文本、legacy id 路径、旧存档兼容策略均不变（开发阶段不考虑旧存档兼容）。

### 迁移对象
| 调用点 | 旧调用 | 迁移后 |
| --- | --- | --- |
| `HbmLegacyScatterTemplate`（TSV `L` 行） | `HbmStructureLoot.fillContainer` | `HbmLootTables.fillContainer(level, ...)` |
| `HbmLegacyProceduralPiece` | `HbmStructureLoot.fillContainer` | 同上 |
| `LegacySurfaceWorldgenFeature`（天线箱、4 个保险箱池、蓝图箱） | `HbmStructureLoot.fillContainer` | 同上 |
| `WandLootBlockEntity`（容器替换） | `HbmStructureLoot.fillContainer` / `containerPoolNames` | `HbmLootTables.*` |
| `LegacyScrapFishEntity` | `HbmStructureLoot.randomStack("POOL_MACHINE_PARTS")` | `HbmLootTables.randomStack(level, pos, ...)` |
| `MeteoriteTreasureBlock` | `HbmStructureLoot.randomStack("POOL_METEORITE_TREASURE")` | 同上 |
| `StoneKeyholeBlock` | `HbmStructureLoot.randomStack("POOL_RED_PEDESTAL")` | 同上 |

## 2. 数据格式

### 2.1 目录与 ID
- 路径：`src/main/resources/data/reinhardtshbm/loot_table/structure/<pool_lowercase>.json`
- ID：`reinhardtshbm:structure/<pool_lowercase>`
- 例：`POOL_GENERIC` → `reinhardtshbm:structure/pool_generic`
- 后备池：`reinhardtshbm:structure/backup`（替代原 `BACKUP_POOL`：bread/stick/scrap/dust）。

### 2.2 表结构
每个原“池”= 单次抽取，`rolls = 1`：

```json
{
  "type": "minecraft:chest",
  "pools": [
    {
      "rolls": 1.0,
      "bonus_rolls": 0.0,
      "entries": [
        {
          "type": "minecraft:item",
          "name": "reinhardtshbm:scrap",
          "weight": 10,
          "functions": [
            {
              "function": "minecraft:set_count",
              "count": { "type": "minecraft:uniform", "min": 1.0, "max": 3.0 }
            }
          ]
        }
      ]
    }
  ]
}
```

映射规则（与原 `Entry` 语义一一对应）：
- `e(id,min,max,w)` → `item` + `weight=w` + `set_count(uniform min..max)`
- `e(id,min,max,w,variant)` → 追加 `{"function":"reinhardtshbm:legacy_variant","variant":"..."}`
- `eDamaged(id,min,max,w,damage)` → 追加 `{"function":"reinhardtshbm:legacy_variant","damage":N}`
- `eTaczGun(w)` → `{"type":"reinhardtshbm:random_tacz_gun","weight":w,"conditions":[{"condition":"reinhardtshbm:tacz_guns_available"}]}`
- 原 `POOL_GENERIC` 等池的 `weight` 原样保留。

`set_count` 的 uniform 为闭区间，与原 `low + randInt(high-low+1)` 一致；count 为 0 时产生空栈，由原版 `getRandomItems` 的分栈/去空逻辑丢弃。

## 3. 代码改动

### 3.1 新增 `com.reinhardt.hbm.loot.HbmLootTypes`
注册三类自定义对象：
- `DeferredRegister<LootPoolEntryType>` on `Registries.LOOT_POOL_ENTRY_TYPE`
  - `random_tacz_gun` → `TaczRandomGunEntry.CODEC`
- `DeferredRegister<LootItemFunctionType<?>>` on `Registries.LOOT_FUNCTION_TYPE`
  - `legacy_variant` → `LegacyVariantFunction.CODEC`
- `DeferredRegister<LootItemConditionType>` on `Registries.LOOT_CONDITION_TYPE`
  - `tacz_guns_available` → `TaczGunsAvailableCondition.CODEC`

`register(IEventBus)` 在 `ReinhardtsHBM` 构造器中调用（与其他 `Hbm*.register(modEventBus)` 并列）。

### 3.2 `TaczRandomGunEntry extends LootPoolSingletonContainer`
```java
public static final MapCodec<TaczRandomGunEntry> CODEC =
        RecordCodecBuilder.mapCodec(i -> singletonFields(i).apply(i, TaczRandomGunEntry::new));

private TaczRandomGunEntry(int weight, int quality,
                           List<LootItemCondition> conditions, List<LootItemFunction> functions) {
    super(weight, quality, conditions, functions);
}

@Override protected void createItemStack(Consumer<ItemStack> out, LootContext ctx) {
    ItemStack s = TaczWeaponCrateCompat.randomGunDrop(ctx.getLevel().registryAccess(), ctx.getRandom());
    if (!s.isEmpty()) out.accept(s);
}

@Override public LootPoolEntryType getType() { return HbmLootTypes.TACZ_RANDOM_GUN.get(); }
```

### 3.3 `TaczGunsAvailableCondition implements LootItemCondition`
```java
public static final MapCodec<TaczGunsAvailableCondition> CODEC =
        MapCodec.unit(TaczGunsAvailableCondition::new);
@Override public boolean test(LootContext ctx) { return TaczWeaponCrateCompat.hasRandomGuns(); }
@Override public LootItemConditionType getType() { return HbmLootTypes.TACZ_GUNS_AVAILABLE.get(); }
```
作用：TaCZ 未安装或无枪械时该 entry 被禁用，权重自动在剩余条目间重新归一化——与旧 `Entry.exists()` 过滤行为一致。

### 3.4 `LegacyVariantFunction implements LootItemFunction`
```java
public record LegacyVariantFunction(Optional<String> variant, int damage) implements LootItemFunction {
    public static final MapCodec<LegacyVariantFunction> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.STRING.optionalFieldOf("variant").forGetter(LegacyVariantFunction::variant),
        Codec.INT.optionalFieldOf("damage", 0).forGetter(LegacyVariantFunction::damage)
    ).apply(i, LegacyVariantFunction::new));

    @Override public LootItemFunctionType<? extends LootItemFunction> getType() {
        return HbmLootTypes.LEGACY_VARIANT.get();
    }
    @Override public ItemStack apply(ItemStack stack, LootContext ctx) {
        return LegacyLootStacks.apply(stack, variant.orElse(null), damage);
    }
}
```

### 3.5 `LegacyLootStacks`
把现 `HbmStructureLoot.Entry.stack(...)` 中“按物品类型构造特殊栈”的分支原样抽出：
- `apply(ItemStack stack, String variant, int damage)`：保留 `empty`/Blowtorch、blueprint_folder、LegacyConserve、HbmFluidContainer、BombCaller、UniversalGrenade、RtgDepletedPellet、StampBook、LegacyVariant 全部判断；最后 `setCount`、`setDamageValue`。
- `HbmStructureLoot.Entry.stack(...)` 改为调用该方法，DecoLoot 行为保持逐字节一致。

### 3.6 `HbmLootTables`
```java
public static final String BACKUP = "BACKUP";

public static ResourceKey<LootTable> key(String legacyPool) {
    return ResourceKey.create(Registries.LOOT_TABLE,
            ReinhardtsHBM.id("structure/" + legacyPool.toLowerCase(Locale.ROOT)));
}

public static ItemStack randomStack(ServerLevel level, Vec3 origin, String legacyPool, RandomSource random);
public static void fillContainer(ServerLevelAccessor level, Container container, String legacyPool,
                                 int min, int max, RandomSource random);
public static List<String> containerPoolNames(); // 迁移后的池名常量表，供 wand 循环
```
行为：
- 查表：`level.getLevel().getServer().reloadableRegistries().getLootTable(key(pool))`；若返回 `LootTable.EMPTY`（表缺失）则改用 `structure/backup`。
- `LootParams`：`new LootParams.Builder(serverLevel).withParameter(LootContextParams.ORIGIN, origin).create(LootContextParamSets.CHEST)`。
- `fillContainer` 保持旧堆叠数量语义：`count = max(0,min); if (max>min) count += random.nextInt(max-min);`，每次 `table.getRandomItems(params, random)` 取回物品并沿用旧 `insert` 顺序（同物品先叠加，否则首个可放槽位）。
- `randomStack` 取回列表中第一个非空栈。

### 3.7 `HbmStructureLoot` 精简
- 删除：`fillContainer`、`insert`、`BACKUP_POOL`、`containerPoolNames`、所有容器池注册（`POOL_GENERIC`、`POOL_MACHINE_PARTS`、`POOL_FILING_CABINET`、`POOL_BLUEPRINTS`、`POOL_SUPPLIES`、`POOL_AMMO`、`POOL_ANTENNA`、`POOL_EXPENSIVE`、`POOL_NUKE_FUEL`、`POOL_OFFICE_TRASH`、`POOL_SOLID_FUEL`、`POOL_VAULT_*`、`POOL_OIL_RIG`、`POOL_RTG`、`POOL_REPAIR_MATERIALS`、`POOL_SILO`、`POOL_VERTIBIRD`、`POOL_WEAPONS`、`POOL_NUKE_TRASH`、`POOL_NUKE_MISC`、`POOL_SPACESHIP`、`POOL_METEOR_SAFE`、`POOL_METEORITE_TREASURE`、`POOL_RED_PEDESTAL`、`POOL_BLACK_SLAB`、`POOL_BLACK_PART`）。
- 保留：`POOL_PILE_*`、`applyPileLoot`、`applyVisiblePile`、`lootNames`、pile 内部 `randomStack(List)` / `Entry` / 辅助方法。
- `Entry.stack` 委托 `LegacyLootStacks.apply`。

### 3.8 调用点
- `fillContainer` 新签名首参为 `ServerLevelAccessor`（`WorldGenLevel`、`ServerLevel` 均实现）：
  - `HbmLegacyScatterTemplate.fillHbmLootIfInside(level, ...)` → `HbmLootTables.fillContainer(level, container, ...)`
  - `HbmLegacyProceduralPiece` → 传 `level`
  - `LegacySurfaceWorldgenFeature` 4 处 → 传 `level`
  - `WandLootBlockEntity.replace` → 传 `level`（ServerLevel）
- `WandLootBlockEntity.poolNamesForReplacement()` 容器分支改用 `HbmLootTables.containerPoolNames()`。
- `LegacyScrapFishEntity`：`HbmLootTables.randomStack(level, position(), "POOL_MACHINE_PARTS", random)`。
- `MeteoriteTreasureBlock`：`params.getLevel()` + 方块中心坐标。
- `StoneKeyholeBlock`：仅当 `level instanceof ServerLevel` 时调用，否则跳过（原行为在非服务端无实际掉落意义）。

## 4. 非目标
- 不把 `LOOT_*` 可见堆叠的布局/选择数据化。
- 不改动 DecoLoot 渲染、NBT、堆积偏移、`POOL_PILE_*` 权重。
- 不新增旧存档兼容代码。
- 不修改既有 `loot_table/blocks/*` 与 `loot_modifiers/*`。

## 5. 验证
1. `.\gradlew.bat jar --offline` 编译通过。
2. 生成的每个 `loot_table/structure/*.json` 均能被 `JSON.parse` 解析；无 `POOL_PILE_` 名称出现在 JSON 中。
3. 全仓库 grep：不再存在 `HbmStructureLoot.fillContainer` / `HbmStructureLoot.randomStack(String,...)` / 已删容器池注册。
4. 构建产物 `build\libs\reinhardtshbm-R26112201.jar` 覆盖到
   `E:\MC\1.21.1\.minecraft\versions\1.21.1-NeoForge_21.1.250\mods`（游戏运行中则结束进程）。

## 6. 待批准
本规格需用户批准后再进入实现。
