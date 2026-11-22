package com.reinhardt.hbm.client.sound;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;

/** Keeps the legacy RBMK autoloader lift sound alive for one piston stroke. */
public final class RbmkAutoloaderClientSounds {
    private static final int KEEP_ALIVE_TICKS = 20;
    private static final double AUDIBLE_DISTANCE = 25.0D;
    private static final float BASE_VOLUME = 0.75F;
    private static final Map<BlockPos, LiftSound> SOUNDS = new HashMap<>();

    private RbmkAutoloaderClientSounds() {
    }

    public static void tick(RbmkComponentBlockEntity autoloader, boolean moving) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = autoloader.getBlockPos().immutable();
        if (minecraft.level == null || minecraft.player == null) {
            stop(pos, false);
            return;
        }

        double distanceSqr = minecraft.player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D);
        if (distanceSqr >= AUDIBLE_DISTANCE * AUDIBLE_DISTANCE) {
            stop(pos, false);
            return;
        }
        if (!moving) {
            stop(pos, true);
            return;
        }

        LiftSound sound = SOUNDS.get(pos);
        if (sound == null || sound.isStopped() || !minecraft.getSoundManager().isActive(sound)) {
            if (sound != null) {
                sound.requestStop();
            }
            sound = new LiftSound(pos);
            SOUNDS.put(pos, sound);
            minecraft.getSoundManager().play(sound);
        }
        sound.keepAlive();
    }

    private static void stop(BlockPos pos, boolean playEndSound) {
        LiftSound sound = SOUNDS.remove(pos);
        if (sound == null) {
            return;
        }
        sound.requestStop();
        Minecraft minecraft = Minecraft.getInstance();
        if (playEndSound && minecraft.level != null) {
            minecraft.level.playLocalSound(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    HbmSoundEvents.WGH_STOP.get(), SoundSource.BLOCKS, 2.0F, 1.0F, false);
        }
    }

    private static final class LiftSound extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private int keepAliveTicks = KEEP_ALIVE_TICKS;

        private LiftSound(BlockPos pos) {
            super(HbmSoundEvents.WGH_START.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.pos = pos.immutable();
            this.x = pos.getX() + 0.5D;
            this.y = pos.getY() + 0.5D;
            this.z = pos.getZ() + 0.5D;
            this.looping = true;
            this.delay = 0;
            this.pitch = 1.0F;
            this.volume = 0.0F;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public void tick() {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null || keepAliveTicks-- <= 0) {
                requestStop();
                return;
            }
            BlockEntity blockEntity = minecraft.level.getBlockEntity(pos);
            if (!(blockEntity instanceof RbmkComponentBlockEntity)) {
                requestStop();
                return;
            }
            double distance = Math.sqrt(minecraft.player.distanceToSqr(this.x, this.y, this.z));
            this.volume = distance >= AUDIBLE_DISTANCE
                    ? 0.0F
                    : BASE_VOLUME * (float) (1.0D - distance / AUDIBLE_DISTANCE);
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        private void keepAlive() {
            keepAliveTicks = KEEP_ALIVE_TICKS;
        }

        private void requestStop() {
            stop();
            SOUNDS.remove(pos, this);
        }
    }
}
