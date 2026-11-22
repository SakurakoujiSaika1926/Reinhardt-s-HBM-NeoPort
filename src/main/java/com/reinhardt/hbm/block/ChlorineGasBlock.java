package com.reinhardt.hbm.block;

import com.reinhardt.hbm.pollution.HbmArmorProtection;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

public class ChlorineGasBlock extends HbmGasBlock {
    private static final int CHAMBER_TICK_INTERVAL = 10;
    private static final int CHAMBER_HORIZONTAL_REACH = 10;
    private static final int CHAMBER_VERTICAL_REACH = 5;

    public ChlorineGasBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected Direction firstDirection(Level level, BlockPos pos, RandomSource random) {
        return random.nextInt(5) == 0 ? Direction.UP : Direction.DOWN;
    }

    @Override
    protected Direction secondDirection(Level level, BlockPos pos, RandomSource random) {
        return randomHorizontal(random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(10) == 0) {
            level.removeBlock(pos, false);
            return;
        }
        if (Math.floorMod(level.getGameTime(), CHAMBER_TICK_INTERVAL) == 0) {
            applyChamberExposure(level, pos);
        }
        super.tick(state, level, pos, random);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, net.minecraft.world.entity.Entity entity) {
        // Room-wide exposure is applied by the scheduled cloud scan, so a gas
        // block overlapping an entity does not stack a second, stronger hit.
    }

    private static void applyChamberExposure(ServerLevel level, BlockPos pos) {
        Set<BlockPos> reachable = GasChamberExposure.collectReachableCells(
                level, pos, HbmBlocks.CHLORINE_GAS.get(), CHAMBER_HORIZONTAL_REACH, CHAMBER_VERTICAL_REACH
        );
        GasChamberExposure.applyToExposedLivingEntities(
                level, pos, reachable, CHAMBER_HORIZONTAL_REACH, CHAMBER_VERTICAL_REACH,
                living -> applyChlorineEffects(level, living)
        );
    }

    private static void applyChlorineEffects(ServerLevel level, LivingEntity living) {
        if (HbmArmorProtection.hasHeadProtection(living, HbmArmorProtection.HazardClass.GAS_LUNG, 1)) {
            return;
        }
        // Weaker than mustard gas: one fifth of its per-scan direct damage,
        // no wither, and short-lived low-amplifier effects.
        living.hurt(level.damageSources().source(HbmDamageTypes.CLOUD), 2.0F);
        living.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
        living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
        living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 0));
        living.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100, 0));
    }
}
