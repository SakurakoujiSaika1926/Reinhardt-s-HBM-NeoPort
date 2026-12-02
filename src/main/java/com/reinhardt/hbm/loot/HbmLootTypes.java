package com.reinhardt.hbm.loot;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Data-driven loot extensions used by the structure loot tables.
 */
public final class HbmLootTypes {
    public static final DeferredRegister<LootPoolEntryType> ENTRY_TYPES =
            DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, ReinhardtsHBM.MOD_ID);
    public static final DeferredRegister<LootItemFunctionType<?>> FUNCTION_TYPES =
            DeferredRegister.create(Registries.LOOT_FUNCTION_TYPE, ReinhardtsHBM.MOD_ID);
    public static final DeferredRegister<LootItemConditionType> CONDITION_TYPES =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, ReinhardtsHBM.MOD_ID);

    public static final DeferredHolder<LootPoolEntryType, LootPoolEntryType> TACZ_RANDOM_GUN =
            ENTRY_TYPES.register("random_tacz_gun", () -> new LootPoolEntryType(TaczRandomGunEntry.CODEC));
    public static final DeferredHolder<LootItemFunctionType<?>, LootItemFunctionType<LegacyVariantFunction>> LEGACY_VARIANT =
            FUNCTION_TYPES.register("legacy_variant", () -> new LootItemFunctionType<>(LegacyVariantFunction.CODEC));
    public static final DeferredHolder<LootItemConditionType, LootItemConditionType> TACZ_GUNS_AVAILABLE =
            CONDITION_TYPES.register("tacz_guns_available", () -> new LootItemConditionType(TaczGunsAvailableCondition.CODEC));

    private HbmLootTypes() {
    }

    public static void register(IEventBus modEventBus) {
        ENTRY_TYPES.register(modEventBus);
        FUNCTION_TYPES.register(modEventBus);
        CONDITION_TYPES.register(modEventBus);
    }
}
