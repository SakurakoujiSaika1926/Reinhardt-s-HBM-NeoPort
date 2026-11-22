package com.reinhardt.hbm.block;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.List;

/** Exact drop counts and fortune arithmetic from the old {@code BlockDepthOre}. */
public final class DepthOreBlock extends DepthRockBlock {
    private final String dropItemId;
    private final int minimumDrops;
    private final int randomExclusive;
    private final boolean capAtTwo;

    public DepthOreBlock(Properties properties, String dropItemId, int minimumDrops, int randomExclusive, boolean capAtTwo) {
        super(properties);
        this.dropItemId = dropItemId;
        this.minimumDrops = minimumDrops;
        this.randomExclusive = randomExclusive;
        this.capAtTwo = capAtTwo;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        Item item = BuiltInRegistries.ITEM.get(ReinhardtsHBM.id(dropItemId));
        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            return List.of();
        }
        ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
        int fortune = tool == null || tool.isEmpty() ? 0 : EnchantmentHelper.getItemEnchantmentLevel(
                params.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.FORTUNE), tool);
        int count = minimumDrops + (randomExclusive <= 1 ? 0 : params.getLevel().random.nextInt(randomExclusive));
        count *= Math.max(params.getLevel().random.nextInt(fortune + 2) - 1, 0) + 1;
        if (capAtTwo) {
            count = Math.min(count, 2);
        }
        return List.of(new ItemStack(item, count));
    }
}
