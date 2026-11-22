package com.reinhardt.hbm.block;

import com.reinhardt.hbm.atmosphere.AtmosphereComposition;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;

/** The eight-stage paraffin crop grown exclusively on rubber farmland. */
public final class TektoCropBlock extends CropBlock {
    public TektoCropBlock(Properties properties) {
        super(properties.randomTicks());
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(HbmBlocks.RUBBER_FARMLAND.get());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(HbmBlocks.RUBBER_FARMLAND.get());
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!hasTektoBreathableAtmosphere(level, pos.above())) {
            return;
        }
        int age = getAge(state);
        if (age < getMaxAge()) {
            level.setBlock(pos, getStateForAge(age + 1), UPDATE_CLIENTS);
        }
    }

    @Override
    protected net.minecraft.world.level.ItemLike getBaseSeedId() {
        return HbmItems.PARAFFIN_SEEDS.get();
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        RandomSource random = params.getLevel().getRandom();
        int age = getAge(state);
        List<ItemStack> drops = new ArrayList<>();
        if (age >= getMaxAge()) {
            drops.add(new ItemStack(HbmItems.PARAFFIN_SEEDS.get(), 4));
            ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
            int fortune = tool == null || tool.isEmpty() ? 0 : EnchantmentHelper.getItemEnchantmentLevel(
                    params.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.FORTUNE), tool);
            for (int i = 0; i < 3 + fortune; i++) {
                if (random.nextInt(15) <= age) {
                    drops.add(new ItemStack(HbmItems.PARAFFIN_SEEDS.get()));
                    drops.add(new ItemStack(HbmItems.OIL_TAR_PARAFFIN.get()));
                }
            }
        } else if (age > 1) {
            drops.add(new ItemStack(HbmItems.PARAFFIN_SEEDS.get(), age / 2));
        }
        return drops;
    }

    private static boolean hasTektoBreathableAtmosphere(ServerLevel level, BlockPos pos) {
        AtmosphereComposition atmosphere = AtmosphereManager.atmosphereAt(level, pos);
        if (atmosphere == null) {
            return false;
        }
        for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
            String fluid = entry.fluid().name();
            if ((fluid.equals("tektoair") || fluid.equals("chlorine")) && entry.pressure() >= 0.1D) {
                return true;
            }
        }
        return false;
    }
}
