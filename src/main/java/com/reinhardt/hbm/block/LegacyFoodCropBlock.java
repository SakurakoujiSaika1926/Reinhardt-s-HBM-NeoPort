package com.reinhardt.hbm.block;

import com.reinhardt.hbm.atmosphere.AtmosphereComposition;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

import java.util.ArrayList;
import java.util.List;

/** Space-fork strawberry, mint, coffee and tea crops, ported from {@code BlockCrop}. */
public final class LegacyFoodCropBlock extends CropBlock {
    public enum Kind {
        STRAWBERRY,
        MINT,
        COFFEE,
        TEA
    }

    private final Kind kind;

    public LegacyFoodCropBlock(Properties properties, Kind kind) {
        super(properties.randomTicks());
        this.kind = kind;
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(Blocks.FARMLAND);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).is(Blocks.FARMLAND);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!hasLegacyBreathableAtmosphere(level, pos.above())) {
            return;
        }
        int age = getAge(state);
        if (age < getMaxAge()) {
            level.setBlock(pos, getStateForAge(age + 1), UPDATE_CLIENTS);
        }
    }

    @Override
    protected net.minecraft.world.level.ItemLike getBaseSeedId() {
        return switch (kind) {
            case STRAWBERRY -> HbmItems.STRAWBERRY.get();
            case MINT -> HbmItems.MINT_LEAVES.get();
            case COFFEE -> HbmItems.BEAN_RAW.get();
            case TEA -> HbmItems.TEASEEDS.get();
        };
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        int age = getAge(state);
        Item produce = switch (kind) {
            case STRAWBERRY -> HbmItems.STRAWBERRY.get();
            case MINT -> HbmItems.MINT_LEAVES.get();
            case COFFEE -> HbmItems.BEAN_RAW.get();
            case TEA -> age >= getMaxAge() ? HbmItems.TEA_LEAF.get() : HbmItems.TEASEEDS.get();
        };
        int count = age >= getMaxAge() ? 4 : age / 2;
        List<ItemStack> drops = new ArrayList<>();
        if (count > 0) {
            drops.add(new ItemStack(produce, count));
        }

        if (kind == Kind.TEA && age >= getMaxAge()) {
            ItemStack tool = params.getOptionalParameter(LootContextParams.TOOL);
            int fortune = tool == null || tool.isEmpty() ? 0 : EnchantmentHelper.getItemEnchantmentLevel(
                    params.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.FORTUNE), tool);
            RandomSource random = params.getLevel().getRandom();
            for (int i = 0; i < 3 + fortune; i++) {
                if (random.nextInt(15) <= age) {
                    drops.add(new ItemStack(HbmItems.TEASEEDS.get()));
                }
            }
        }
        return drops;
    }

    private static boolean hasLegacyBreathableAtmosphere(ServerLevel level, BlockPos pos) {
        AtmosphereComposition atmosphere = AtmosphereManager.atmosphereAt(level, pos);
        if (atmosphere == null) {
            return false;
        }
        for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
            String fluid = entry.fluid().name();
            if ((fluid.equals("earthair") || fluid.equals("oxygen")) && entry.pressure() >= 0.1D) {
                return true;
            }
        }
        return false;
    }
}
