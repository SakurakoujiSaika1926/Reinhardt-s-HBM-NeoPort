package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTrait;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialEnvironmentSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Direct state port of 1.7.10 {@code BlockAtmosphereEditor.TileEntityAtmosphereEditor}.
 *
 * <p>The editor deliberately has no energy requirement or GUI.  Its settings
 * are controlled by the legacy tools and it changes a celestial body's global
 * atmosphere every five ticks.  The very large default throughput is not a
 * typo: {@code 10^10 mB} is the old default and one atmosphere is
 * {@code 10^12 mB}.</p>
 */
public final class AtmosphereEditorBlockEntity extends BlockEntity {
    private static final String ON_TAG = "isOn";
    private static final String THROUGHPUT_TAG = "throughput";
    private static final String FLUID_TAG = "fluid";
    private static final String EMIT_TAG = "emit";

    private boolean on;
    private int throughputFactor = 10;
    private HbmFluidDefinition fluid = earthAir();
    private boolean emitting = true;

    public AtmosphereEditorBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ATMOSPHERE_EDITOR.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AtmosphereEditorBlockEntity editor) {
        if (level instanceof ServerLevel serverLevel) {
            editor.tickServer(serverLevel);
        }
    }

    public boolean isOn() {
        return on;
    }

    public int throughputFactor() {
        return throughputFactor;
    }

    public HbmFluidDefinition fluid() {
        return fluid;
    }

    public boolean isEmitting() {
        return emitting;
    }

    public void toggleOn() {
        this.on = !this.on;
        markAndSync();
    }

    /** Exact signed hand-drill adjustment; legacy code intentionally did not clamp it. */
    public void adjustThroughput(boolean decrement) {
        this.throughputFactor += decrement ? -1 : 1;
        markAndSync();
    }

    public void toggleEmission() {
        this.emitting = !this.emitting;
        markAndSync();
    }

    /** The legacy identifier accepted every fluid; non-gases simply had no effect when run. */
    public void setFluid(HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone()) {
            return;
        }
        this.fluid = fluid;
        markAndSync();
    }

    private void tickServer(ServerLevel level) {
        if (!on || level.getGameTime() % 5L != 0L || !isAtmosphericGas(fluid)) {
            return;
        }
        // Do not replace the old Math.pow call with a player-friendly clamp:
        // its raw exponent was observable and persisted in 1.7.10.
        double amount = Math.pow(10.0D, throughputFactor);
        if (emitting) {
            CelestialEnvironmentSavedData.emitGas(level, fluid, amount);
        } else {
            CelestialEnvironmentSavedData.consumeGas(level, fluid, amount);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean(ON_TAG, on);
        tag.putInt(THROUGHPUT_TAG, throughputFactor);
        tag.putString(FLUID_TAG, fluid.name());
        tag.putBoolean(EMIT_TAG, emitting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        on = tag.getBoolean(ON_TAG);
        throughputFactor = tag.contains(THROUGHPUT_TAG) ? tag.getInt(THROUGHPUT_TAG) : 10;
        fluid = HbmFluids.byName(tag.getString(FLUID_TAG)).orElseGet(AtmosphereEditorBlockEntity::earthAir);
        emitting = !tag.contains(EMIT_TAG) || tag.getBoolean(EMIT_TAG);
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

    private void markAndSync() {
        setChanged();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static HbmFluidDefinition earthAir() {
        return HbmFluids.byName("earthair").orElse(HbmFluids.none());
    }

    private static boolean isAtmosphericGas(HbmFluidDefinition fluid) {
        return fluid.hasTrait(HbmFluidTrait.GASEOUS) || fluid.hasTrait(HbmFluidTrait.EVAPORATES);
    }
}
