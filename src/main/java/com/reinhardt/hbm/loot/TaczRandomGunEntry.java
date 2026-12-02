package com.reinhardt.hbm.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.integration.tacz.TaczWeaponCrateCompat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

import java.util.List;
import java.util.function.Consumer;

/**
 * Loot entry that builds a random TaCZ firearm (including guns from third-party
 * gun packs) through the same runtime index used by the legacy weapon crates.
 */
public class TaczRandomGunEntry extends LootPoolSingletonContainer {
    public static final MapCodec<TaczRandomGunEntry> CODEC =
            RecordCodecBuilder.mapCodec(instance -> singletonFields(instance).apply(instance, TaczRandomGunEntry::new));

    private TaczRandomGunEntry(int weight, int quality,
                               List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> stackConsumer, LootContext lootContext) {
        ItemStack stack = TaczWeaponCrateCompat.randomGunDrop(
                lootContext.getLevel().registryAccess(), lootContext.getRandom());
        if (!stack.isEmpty()) {
            stackConsumer.accept(stack);
        }
    }

    @Override
    public LootPoolEntryType getType() {
        return HbmLootTypes.TACZ_RANDOM_GUN.get();
    }
}
