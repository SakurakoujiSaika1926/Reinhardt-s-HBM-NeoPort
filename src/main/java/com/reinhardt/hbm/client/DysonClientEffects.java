package com.reinhardt.hbm.client;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.DysonAnatmogenesisBlockEntity;
import com.reinhardt.hbm.blockentity.DysonHeConverterBlockEntity;
import com.reinhardt.hbm.blockentity.DysonReceiverBlockEntity;
import com.reinhardt.hbm.client.sound.DysonReceiverClientSounds;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/** Small client-only effects retained from the legacy Dyson machinery. */
public final class DysonClientEffects {
    private DysonClientEffects() {
    }

    public static void tickReceiver(DysonReceiverBlockEntity receiver) {
        DysonReceiverClientSounds.tick(receiver);
        Level level = receiver.getLevel();
        if (level == null || !receiver.receiving() || level.random.nextInt(10) != 0) {
            return;
        }
        level.addParticle(ParticleTypes.END_ROD,
                receiver.getBlockPos().getX() - 4.5D + level.random.nextDouble() * 10.0D,
                receiver.getBlockPos().getY() + 11.0D,
                receiver.getBlockPos().getZ() - 4.5D + level.random.nextDouble() * 10.0D,
                0.0D, 0.1D + level.random.nextFloat() * 0.1D, 0.0D);
    }

    public static void tickHeConverter(DysonHeConverterBlockEntity converter) {
        Level level = converter.getLevel();
        if (level == null || !converter.converting() || level.getGameTime() % 2L != 0L) {
            return;
        }
        Direction forward = converter.getBlockState().getValue(LargeMachineBlock.FACING);
        Direction side = forward.getClockWise();
        double baseX = converter.getBlockPos().getX() + 0.5D;
        double baseZ = converter.getBlockPos().getZ() + 0.5D;
        spark(level, baseX, converter.getBlockPos().getY() + 2.25D, baseZ, forward, side, 4);
        spark(level, baseX, converter.getBlockPos().getY() + 2.75D, baseZ, forward, side, 3);
    }

    private static void spark(Level level, double x, double y, double z, Direction forward, Direction side, int forwardDistance) {
        for (int sign : new int[] {-1, 1}) {
            double particleX = x + forward.getStepX() * forwardDistance + side.getStepX() * sign;
            double particleZ = z + forward.getStepZ() * forwardDistance + side.getStepZ() * sign;
            level.addParticle(level.getGameTime() % 10L == 0L ? ParticleTypes.END_ROD : ParticleTypes.ELECTRIC_SPARK,
                    particleX, y, particleZ, 0.0D, 0.02D, 0.0D);
        }
    }

    public static void tickAnatmogenesis(DysonAnatmogenesisBlockEntity converter) {
        Level level = converter.getLevel();
        if (level == null || !converter.converting()) {
            return;
        }
        int color = converter.fluid().color();
        Vector3f rgb = new Vector3f(
                ((color >>> 16) & 0xFF) / 255.0F,
                ((color >>> 8) & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F
        );
        level.addParticle(new DustParticleOptions(rgb, 1.2F),
                converter.getBlockPos().getX() + 0.5D,
                converter.getBlockPos().getY() + 3.25D,
                converter.getBlockPos().getZ() + 0.5D,
                level.random.nextDouble() - 0.5D,
                level.random.nextDouble() * 0.1D + 0.08D,
                level.random.nextDouble() - 0.5D);
    }
}
