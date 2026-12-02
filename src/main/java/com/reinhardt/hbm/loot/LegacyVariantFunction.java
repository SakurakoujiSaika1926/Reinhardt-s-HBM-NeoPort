package com.reinhardt.hbm.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.functions.LootItemFunctionType;

import java.util.Optional;

/**
 * Applies the legacy item variant/data construction rules to a loot stack that
 * was selected by a vanilla item entry.
 */
public record LegacyVariantFunction(Optional<String> variant, int damage) implements LootItemFunction {
    public static final MapCodec<LegacyVariantFunction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.optionalFieldOf("variant").forGetter(LegacyVariantFunction::variant),
            Codec.INT.optionalFieldOf("damage", 0).forGetter(LegacyVariantFunction::damage)
    ).apply(instance, LegacyVariantFunction::new));

    @Override
    public LootItemFunctionType<? extends LootItemFunction> getType() {
        return HbmLootTypes.LEGACY_VARIANT.get();
    }

    @Override
    public ItemStack apply(ItemStack stack, LootContext lootContext) {
        return LegacyLootStacks.apply(stack, this.variant.orElse(null), this.damage);
    }
}
