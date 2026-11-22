package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.atmosphere.AtmosphereBlob;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** Exact functional port of 1.7.10 {@code TileEntityAirScrubber}. */
public final class AirScrubberBlockEntity extends BlockEntity implements PowerEndpoint {
    public static final int TANK_CAPACITY = 16_000;
    public static final long MAX_POWER = 10_000L;
    private static final long MIN_OPERATING_POWER = 200L;
    private static final long POWER_PER_MILLIBUCKET = 10L;
    private static final int PUMP_REFRESH_INTERVAL = 5;
    private static final int PUSH_PER_SIDE = 1_000;

    private final HbmFluidTank carbonDioxide = new HbmFluidTank(carbonDioxide(), TANK_CAPACITY);
    private final IFluidHandler outputHandler = new CarbonDioxideOutputHandler();
    private long power;
    private long lastInput;
    @Nullable
    private AirVentBlockEntity vent;
    private float rotation;
    private float previousRotation;
    private float rotationSpeed;

    public AirScrubberBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.AIR_SCRUBBER.get(), pos, state);
    }

    public static <T extends BlockEntity> void tick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (blockEntity instanceof AirScrubberBlockEntity scrubber) {
            if (level.isClientSide) {
                scrubber.tickClient();
            } else {
                scrubber.tickServer(level);
            }
        }
    }

    public HbmFluidTank carbonDioxideTank() {
        return carbonDioxide;
    }

    public long power() {
        return power;
    }

    public long lastInput() {
        return lastInput;
    }

    /** Old threshold is strictly greater than 200 HE. */
    public boolean canOperate() {
        return power > MIN_OPERATING_POWER;
    }

    public float rotation(float partialTick) {
        return previousRotation + (rotation - previousRotation) * partialTick;
    }

    /** Called by the linked air vent once it has waste carbon dioxide to recycle. */
    public int scrub(int amount) {
        if (!canOperate() || amount <= 0) {
            return 0;
        }
        int accepted = Math.min(carbonDioxide.capacity() - carbonDioxide.amount(), amount);
        if (accepted <= 0) {
            return 0;
        }
        carbonDioxide.fill(carbonDioxide(), accepted, false);
        power -= (long) accepted * POWER_PER_MILLIBUCKET;
        setChanged();
        return accepted;
    }

    /** The old adaptive output module exposed the CO₂ tank around every side. */
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return outputHandler;
    }

    @Override
    public BlockPos getPowerPos() {
        return worldPosition;
    }

    @Override
    public long getAvailableOutput() {
        return 0L;
    }

    @Override
    public long getRequestedInput() {
        return Math.max(0L, MAX_POWER - power);
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        power = Math.min(MAX_POWER, power + receivedInput);
        lastInput = receivedInput;
        setChanged();
    }

    @Override
    public Component getPowerStatus() {
        return Component.literal(String.format("%,d / %,d HE", power, MAX_POWER));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("power", power);
        tag.putLong("lastInput", lastInput);
        tag.put("tank", carbonDioxide.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        power = Mth.clamp(tag.getLong("power"), 0L, MAX_POWER);
        lastInput = Math.max(0L, tag.getLong("lastInput"));
        carbonDioxide.load(tag.getCompound("tank"));
        carbonDioxide.setCapacity(TANK_CAPACITY);
        if (carbonDioxide.type().isNone()) {
            carbonDioxide.setType(carbonDioxide());
        }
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

    private void tickServer(Level level) {
        boolean wasOperating = canOperate();
        PowerNetworkManager.tickFromEndpoint(level, this);
        if (canOperate() && level.getGameTime() % PUMP_REFRESH_INTERVAL == 0L) {
            refreshVent(level);
        }
        pushCarbonDioxide(level);
        setChanged();
        if (wasOperating != canOperate() || level.getGameTime() % 20L == 0L) {
            sync(level);
        }
    }

    private void tickClient() {
        final float maxSpeed = 30.0F;
        if (canOperate()) {
            rotationSpeed = Math.min(maxSpeed, rotationSpeed + 0.2F);
        } else {
            rotationSpeed = Math.max(0.0F, rotationSpeed - 0.1F);
        }
        previousRotation = rotation;
        rotation += rotationSpeed;
        if (rotation >= 360.0F) {
            rotation -= 360.0F;
            previousRotation -= 360.0F;
        }
    }

    private void refreshVent(Level level) {
        if (vent != null && vent.atmospherePressure() > 0.0D && vent.registerScrubber(this)) {
            return;
        }
        vent = null;
        for (AtmosphereBlob blob : AtmosphereManager.blobsWithinRadius(level, worldPosition, AtmosphereManager.MAX_BLOB_RADIUS)) {
            if (blob.provider() instanceof AirVentBlockEntity candidate && candidate.registerScrubber(this)) {
                vent = candidate;
                break;
            }
        }
    }

    private void pushCarbonDioxide(Level level) {
        if (carbonDioxide.amount() <= 0) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (carbonDioxide.amount() <= 0) {
                break;
            }
            int transfer = Math.min(PUSH_PER_SIDE, carbonDioxide.amount());
            int accepted = HbmFluidNetworks.fillInto(level, worldPosition.relative(side), side.getOpposite(),
                    HbmFluids.toNeoStack(carbonDioxide(), transfer), worldPosition, true);
            if (accepted > 0) {
                carbonDioxide.drain(carbonDioxide(), accepted, false);
            }
        }
    }

    private void sync(Level level) {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static HbmFluidDefinition carbonDioxide() {
        return HbmFluids.byName("carbondioxide").orElse(HbmFluids.none());
    }

    private final class CarbonDioxideOutputHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? carbonDioxide.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? carbonDioxide.capacity() : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return FluidStack.EMPTY;
            }
            HbmFluidDefinition requested = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            return requested == carbonDioxide() ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidStack drained = carbonDioxide.drain(carbonDioxide(), maxDrain, action.simulate());
            if (!drained.isEmpty() && !action.simulate()) {
                setChanged();
            }
            return drained.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(drained.type(), drained.amount());
        }
    }
}
