package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Exact server-side production law of TileEntityMachineSolarPanel. */
public final class SolarPanelBlockEntity extends BlockEntity implements PowerEndpoint {
    private static final long MAX_POWER = 1_000L;
    private static final float KM_IN_AU = 13_599_840F;

    private long power;

    public SolarPanelBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.SOLAR_PANEL.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SolarPanelBlockEntity panel) {
        if (!level.isClientSide) {
            panel.tickServer(level);
        }
    }

    private void tickServer(Level level) {
        // 1.7.10: sky light - skylightSubtracted - 11.  A modern sky-light
        // query already contains the dimension's day/night subtraction.
        int sun = level.getBrightness(LightLayer.SKY, this.worldPosition) - 11;
        if (sun > 0 && level.canSeeSky(this.worldPosition.above())) {
            this.power = Math.min(MAX_POWER, this.power + outputFor(level, sun));
        }
        PowerNetworkManager.tickFromEndpoint(level, this);
        setChanged();
        if (level.getGameTime() % 10L == 0L) {
            sync(level);
        }
    }

    /** {@code ceil(sun * 25 * WorldProviderCelestial.getSunPower(...))}. */
    private static long outputFor(Level level, int sun) {
        return (long) Math.ceil(sun * 25.0D * sunPower(level));
    }

    private static float sunPower(Level level) {
        LegacySolarSystem.BodyProfile body = LegacySolarSystem.forLevel(level)
                .orElse(LegacySolarSystem.require("kerbin"));
        LegacySolarSystem.BodyProfile planet = body;
        while (planet.parentName() != null) {
            LegacySolarSystem.BodyProfile parent = LegacySolarSystem.byName(planet.parentName()).orElse(null);
            if (parent == null || parent.parentName() == null) {
                break;
            }
            planet = parent;
        }
        float distanceAu = planet.semiMajorAxisKm() / KM_IN_AU;
        return distanceAu <= 0.0F ? 0.0F : 1.0F / (distanceAu * distanceAu);
    }

    public long power() {
        return this.power;
    }

    @Override
    public BlockPos getPowerPos() {
        return this.worldPosition;
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return List.of(worldPosition.north(), worldPosition.south(), worldPosition.east(),
                worldPosition.west(), worldPosition.above(), worldPosition.below());
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return getPowerConnectorPositions(level).contains(connectorPos);
    }

    @Override
    public long getAvailableOutput() {
        return this.power;
    }

    @Override
    public long getRequestedInput() {
        return 0L;
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        this.power = Math.max(0L, this.power - usedOutput);
        setChanged();
    }

    @Override
    public Component getPowerStatus() {
        return Component.literal(String.format("%,d / %,d HE", this.power, MAX_POWER));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("power", this.power);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.power = Math.min(MAX_POWER, tag.getLong("power"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void sync(Level level) {
        level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
}
