package com.reinhardt.hbm.client.sound;

import com.reinhardt.hbm.blockentity.DysonReceiverBlockEntity;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.util.MachineMuffler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.HashMap;
import java.util.Map;

/** Client-owned loop used while a Dyson receiver projects its collection beam. */
public final class DysonReceiverClientSounds {
    private static final double START_DISTANCE = 64.0D;
    private static final double AUDIBLE_DISTANCE = 20.0D;
    private static final int KEEP_ALIVE_TICKS = 20;
    private static final Map<BlockPos, BeamSound> ACTIVE = new HashMap<>();

    private DysonReceiverClientSounds() {
    }

    public static void tick(DysonReceiverBlockEntity receiver) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockPos pos = receiver.getBlockPos().immutable();
        if (minecraft.level == null || minecraft.player == null || !receiver.receiving()
                || minecraft.player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D)
                >= START_DISTANCE * START_DISTANCE) {
            stop(pos);
            return;
        }
        BeamSound sound = ACTIVE.get(pos);
        if (sound == null || sound.isStopped() || !minecraft.getSoundManager().isActive(sound)) {
            sound = new BeamSound(pos);
            ACTIVE.put(pos, sound);
            minecraft.getSoundManager().play(sound);
        }
        sound.keepAlive();
    }

    private static void stop(BlockPos pos) {
        BeamSound sound = ACTIVE.remove(pos.immutable());
        if (sound != null) {
            sound.requestStop();
        }
    }

    private static final class BeamSound extends AbstractTickableSoundInstance {
        private final BlockPos pos;
        private int keepAliveTicks = KEEP_ALIVE_TICKS;

        private BeamSound(BlockPos pos) {
            super(HbmSoundEvents.DYSON_BEAM.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.pos = pos.immutable();
            this.x = pos.getX() + 0.5D;
            this.y = pos.getY() + 1.0D;
            this.z = pos.getZ() + 0.5D;
            this.looping = true;
            this.delay = 0;
            this.pitch = 0.85F;
            this.volume = 0.0F;
            this.attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.level == null || minecraft.player == null) {
                requestStop();
                return;
            }
            BlockEntity blockEntity = minecraft.level.getBlockEntity(this.pos);
            if (!(blockEntity instanceof DysonReceiverBlockEntity receiver) || !receiver.receiving()
                    || this.keepAliveTicks-- <= 0) {
                requestStop();
                return;
            }
            double distance = Math.sqrt(minecraft.player.distanceToSqr(this.x, this.y, this.z));
            this.volume = distance >= AUDIBLE_DISTANCE ? 0.0F
                    : (float) (0.75D * (1.0D - distance / AUDIBLE_DISTANCE));
            this.volume = MachineMuffler.attenuate(blockEntity, this.volume);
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
            ACTIVE.remove(this.pos, this);
        }
    }
}
