package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * The independent 1.7.10 STARDAR core.  Its no-drive idle dish target is
 * preserved here; spacecraft-drive processing is intentionally kept separate
 * from the physical station so the structure never degrades to a placeholder.
 */
public final class StardarBlockEntity extends BlockEntity {
    private long nextPointAt;
    private float targetYaw;
    private float targetPitch;
    private float dishYaw;
    private float dishPitch;
    private float previousDishYaw;
    private float previousDishPitch;

    public StardarBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.STARDAR.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, StardarBlockEntity stardar) {
        if (level.isClientSide) {
            stardar.tickClient();
        } else {
            stardar.tickServer(level);
        }
    }

    private void tickServer(Level level) {
        if (level.getGameTime() < nextPointAt) return;
        RandomSource random = level.random;
        nextPointAt = level.getGameTime() + random.nextInt(300) + 300;
        targetYaw = Mth.wrapDegrees(random.nextFloat() * 360.0F);
        targetPitch = random.nextFloat() * 80.0F;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void tickClient() {
        float yawOffset = Mth.wrapDegrees(targetYaw - dishYaw);
        float yawMove = Mth.clamp(yawOffset, -0.5F, 0.5F);
        float pitchOffset = targetPitch - dishPitch;
        float pitchMove = yawOffset == 0.0F ? Mth.clamp(pitchOffset, -0.5F, 0.5F)
                : Mth.clamp((yawMove / yawOffset) * Math.abs(pitchOffset), -Math.abs(pitchOffset), Math.abs(pitchOffset));
        previousDishYaw = dishYaw;
        previousDishPitch = dishPitch;
        dishYaw += yawMove;
        dishPitch += pitchMove;
    }

    public float dishYaw(float partialTick) { return Mth.lerp(partialTick, previousDishYaw, dishYaw); }
    public float dishPitch(float partialTick) { return Mth.lerp(partialTick, previousDishPitch, dishPitch); }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("pointAt", nextPointAt);
        tag.putFloat("yaw", targetYaw);
        tag.putFloat("pitch", targetPitch);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        nextPointAt = tag.getLong("pointAt");
        targetYaw = tag.getFloat("yaw");
        targetPitch = tag.getFloat("pitch");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
