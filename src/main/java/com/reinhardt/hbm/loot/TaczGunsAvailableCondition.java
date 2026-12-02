package com.reinhardt.hbm.loot;

import com.mojang.serialization.MapCodec;
import com.reinhardt.hbm.integration.tacz.TaczWeaponCrateCompat;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;

/**
 * Disables TaCZ gun entries when no firearm is available, so pool weights
 * renormalise across the remaining entries exactly like the legacy
 * {@code Entry.exists()} filtering did.
 */
public final class TaczGunsAvailableCondition implements LootItemCondition {
    public static final MapCodec<TaczGunsAvailableCondition> CODEC =
            MapCodec.unit(TaczGunsAvailableCondition::new);

    private TaczGunsAvailableCondition() {
    }

    @Override
    public boolean test(LootContext lootContext) {
        return TaczWeaponCrateCompat.hasRandomGuns();
    }

    @Override
    public LootItemConditionType getType() {
        return HbmLootTypes.TACZ_GUNS_AVAILABLE.get();
    }
}
