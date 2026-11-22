package com.reinhardt.hbm.client.sound;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.AtmosphericEmitterBlockEntity;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Client-only sound and coloured plume payload from TileEntityAtmosphericEmitter. */
public final class AtmosphericEmitterClientEffects {
    private static final double AUDIBLE_DISTANCE = 10.0D;
    private static final double PARTICLE_DISTANCE = 100.0D;
    private static final int KEEP_ALIVE_TICKS = 20;
    private static final Map<BlockPos, WorkingSound> WORKING_SOUNDS = new HashMap<>();

    private AtmosphericEmitterClientEffects() {
    }

    public static void tick(AtmosphericEmitterBlockEntity emitter) {
        Minecraft client = Minecraft.getInstance();
        if (client.level != emitter.getLevel() || client.player == null || !emitter.hasOperatingPower()) {
            stop(emitter.getBlockPos());
            return;
        }

        BlockPos pos = emitter.getBlockPos().immutable();
        double distanceSqr = client.player.distanceToSqr(pos.getX(), pos.getY(), pos.getZ());
        if (distanceSqr >= AUDIBLE_DISTANCE * AUDIBLE_DISTANCE) {
            stop(pos);
        } else {
            WorkingSound sound = WORKING_SOUNDS.get(pos);
            if (sound == null || sound.isStopped() || !client.getSoundManager().isActive(sound)) {
                sound = new WorkingSound(pos);
                WORKING_SOUNDS.put(pos, sound);
                client.getSoundManager().play(sound);
            }
            sound.keepAlive();
        }

        if (emitter.tank().amount() > 0 && distanceSqr < PARTICLE_DISTANCE * PARTICLE_DISTANCE) {
            BlockState state = emitter.getBlockState();
            Direction facing = state.hasProperty(LargeMachineBlock.FACING)
                    ? state.getValue(LargeMachineBlock.FACING) : Direction.SOUTH;
            Direction rot = facing.getCounterClockWise();
            int color = emitter.tank().type().color();
            client.level.addParticle(HbmParticleTypes.ATMOSPHERIC_EMITTER_TOWER.get(),
                    pos.getX() + 0.5D - facing.getStepX() * 0.5D + rot.getStepX() * 0.5D,
                    pos.getY() + 2.5D,
                    pos.getZ() + 0.5D - facing.getStepZ() * 0.5D + rot.getStepZ() * 0.5D,
                    ((color >>> 16) & 0xFF) / 255.0D,
                    ((color >>> 8) & 0xFF) / 255.0D,
                    (color & 0xFF) / 255.0D);
        }
    }

    private static void stop(BlockPos pos) {
        WorkingSound sound = WORKING_SOUNDS.remove(pos.immutable());
        if (sound != null) {
            sound.requestStop();
        }
    }

    private static void forget(BlockPos pos, WorkingSound sound) {
        WORKING_SOUNDS.remove(pos, sound);
    }

    private static final class WorkingSound extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private int keepAliveTicks = KEEP_ALIVE_TICKS;

        private WorkingSound(BlockPos pos) {
            super(HbmSoundEvents.ASSEMBLER_MOTOR.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.pos = pos.immutable();
            this.x = pos.getX() + 0.5D;
            this.y = pos.getY() + 0.5D;
            this.z = pos.getZ() + 0.5D;
            this.looping = true;
            this.delay = 0;
            this.pitch = 1.0F;
            this.volume = 0.0F;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public void tick() {
            Minecraft client = Minecraft.getInstance();
            if (client.level == null || client.player == null) {
                requestStop();
                return;
            }
            BlockEntity blockEntity = client.level.getBlockEntity(this.pos);
            if (!(blockEntity instanceof AtmosphericEmitterBlockEntity emitter) || !emitter.hasOperatingPower()) {
                requestStop();
                return;
            }
            if (this.keepAliveTicks-- <= 0) {
                requestStop();
                return;
            }
            double distance = Math.sqrt(client.player.distanceToSqr(this.x, this.y, this.z));
            this.volume = distance >= AUDIBLE_DISTANCE ? 0.0F
                    : (float) (0.25D * (1.0D - distance / AUDIBLE_DISTANCE));
            this.volume = com.reinhardt.hbm.util.MachineMuffler.attenuate(blockEntity, this.volume);
            this.pitch = 1.0F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        private void keepAlive() {
            this.keepAliveTicks = KEEP_ALIVE_TICKS;
        }

        private void requestStop() {
            stop();
            forget(this.pos, this);
        }
    }
}
