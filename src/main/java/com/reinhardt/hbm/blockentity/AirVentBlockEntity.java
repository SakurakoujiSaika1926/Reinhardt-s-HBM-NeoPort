package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.atmosphere.AtmosphereBlob;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
import com.reinhardt.hbm.atmosphere.AtmosphereProvider;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmFluidTrait;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Exact-state port of 1.7.10 {@code TileEntityAirPump}.
 *
 * <p>The old tile has no power requirement: every block of room volume costs
 * one millibucket to fill, it fills at 20 mB/t, and a completed 0.2-atmosphere
 * bubble consumes one random mB/t while producing waste gas.</p>
 */
public class AirVentBlockEntity extends BlockEntity implements AtmosphereProvider {
    public static final int TANK_CAPACITY = 16_000;
    private static final int MAX_FILL_PER_TICK = 20;
    private static final int REGISTRATION_WAIT = 10;

    private final HbmFluidTank tank = new HbmFluidTank(oxygen(), TANK_CAPACITY);
    private final IFluidHandler inputHandler = new GasInputHandler();

    private int onTicks;
    private boolean registered;
    private int recovering;
    private int registerWait = REGISTRATION_WAIT;
    @Nullable
    private AtmosphereBlob currentBlob;
    /** The one active scrubber accepted by the legacy air-pump registration. */
    @Nullable
    private AirScrubberBlockEntity scrubber;
    private int airFill;
    private int wasteFill;
    private int bonusFill;

    public AirVentBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.AIR_VENT.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AirVentBlockEntity vent) {
        if (level.isClientSide) {
            vent.tickClient();
        } else {
            vent.tickServer(level);
        }
    }

    public HbmFluidTank tank() {
        return tank;
    }

    public boolean hasSeal() {
        return airFill > 1;
    }

    public boolean isRecycling() {
        return bonusFill > 0;
    }

    public int airFill() {
        return airFill;
    }

    public int wasteFill() {
        return wasteFill;
    }

    public int bonusFill() {
        return bonusFill;
    }

    public void setAtmosphereFluid(HbmFluidDefinition fluid) {
        if (isAtmosphericGas(fluid)) {
            tank.setType(fluid);
            markAndSync();
        }
    }

    /** The legacy adaptive port manager exposed the one gas input tank on every side. */
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return inputHandler;
    }

    @Override
    public Level level() {
        return getLevel();
    }

    @Override
    public int maxBlobRadius() {
        return AtmosphereManager.MAX_BLOB_RADIUS;
    }

    @Override
    public BlockPos rootPosition() {
        return worldPosition;
    }

    @Override
    public HbmFluidDefinition atmosphereFluid() {
        return tank.type();
    }

    @Override
    public double atmospherePressure() {
        if (currentBlob == null || currentBlob.size() == 0) {
            return 0.0D;
        }
        return (double) airFill / (double) currentBlob.size() * 0.2D;
    }

    @Override
    public void consumeAtmosphere(int amount) {
        airFill -= amount;
        wasteFill += amount;
        if (airFill < 1) {
            airFill = 1;
        }
        markAndSync();
    }

    @Override
    public void produceAtmosphere(int amount) {
        int produced = Mth.clamp(amount, 0, wasteFill);
        bonusFill += produced;
        wasteFill -= produced;
        markAndSync();
    }

    @Override
    public void onAtmosphereBlobCreated(AtmosphereBlob blob) {
        currentBlob = blob;
    }

    @Override
    public void setRemoved() {
        if (registered && getLevel() != null) {
            AtmosphereManager.unregister(this);
        }
        registered = false;
        currentBlob = null;
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("at", tank.save());
        tag.putInt("fill", airFill);
        tag.putInt("waste", wasteFill);
        tag.putInt("bonus", bonusFill);
        tag.putInt("onTicks", onTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.load(tag.getCompound("at"));
        airFill = tag.getInt("fill");
        wasteFill = tag.getInt("waste");
        bonusFill = tag.getInt("bonus");
        onTicks = tag.getInt("onTicks");
        tank.setCapacity(TANK_CAPACITY);
        if (tank.type().isNone()) {
            tank.setType(oxygen());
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
        if (onTicks > 0) {
            onTicks--;
        }
        if (registerWait > 0) {
            registerWait--;
        }

        if (tank.amount() + bonusFill >= MAX_FILL_PER_TICK) {
            onTicks = 20;
            if (registerWait > 0) {
                // Let neighbouring chunks reach the loaded state before BFS,
                // exactly as the original ten-tick construction delay did.
            } else if (!registered) {
                AtmosphereManager.register(this);
                registered = true;
                if (airFill > 1) {
                    recovering = 100;
                }
            } else if (recovering > 0) {
                recovering--;
                if (currentBlob != null) {
                    recovering = 0;
                }
            } else if (currentBlob != null) {
                int size = currentBlob.size();
                if (size != 0) {
                    airFill = Math.min(airFill, size);
                    wasteFill = Math.min(wasteFill, size);
                    int toFill = Math.min(size - airFill, MAX_FILL_PER_TICK);
                    airFill += toFill;
                    if (toFill > 0) {
                        consumeFromTank(toFill);
                    } else if (level.random.nextBoolean()) {
                        consumeFromTank(1);
                        wasteFill++;
                    }
                    if (scrubber != null && !scrubber.isRemoved() && scrubber.getLevel() == level) {
                        wasteFill -= scrubber.scrub(Mth.clamp(wasteFill, 0, MAX_FILL_PER_TICK));
                    }
                } else {
                    currentBlob = null;
                }

                if (currentBlob == null) {
                    consumeFromTank(MAX_FILL_PER_TICK);
                    airFill = 0;
                    wasteFill = 0;
                }
            } else {
                // Venting into vacuum is intentional old behaviour.
                consumeFromTank(MAX_FILL_PER_TICK);
                airFill = 0;
                wasteFill = 0;
            }
        } else if (registered) {
            AtmosphereManager.unregister(this);
            registered = false;
            currentBlob = null;
            airFill = 0;
            wasteFill = 0;
        }

        setChanged();
        if (level.getGameTime() % 5L == 0L) {
            sync(level);
        }
    }

    private void tickClient() {
        if (registerWait > 0) {
            registerWait--;
        }
        if (tank.amount() + bonusFill >= MAX_FILL_PER_TICK && registerWait == 0 && !registered) {
            AtmosphereManager.register(this);
            registered = true;
        } else if (tank.amount() + bonusFill < MAX_FILL_PER_TICK && registered) {
            AtmosphereManager.unregister(this);
            registered = false;
            currentBlob = null;
        }
    }

    /**
     * Exact ownership rule of {@code TileEntityAirPump#registerScrubber}: one
     * healthy scrubber is retained; an invalid or unpowered one may be
     * replaced by the next nearby scrubber.
     */
    public boolean registerScrubber(AirScrubberBlockEntity candidate) {
        Level level = getLevel();
        if (level == null || isRemoved() || !level.hasChunkAt(worldPosition) || tank.type() != oxygen()) {
            return false;
        }
        if (scrubber == candidate) {
            return true;
        }
        if (scrubber != null && !scrubber.isRemoved() && scrubber.canOperate()) {
            return false;
        }
        scrubber = candidate;
        return true;
    }

    private void consumeFromTank(int amount) {
        int bonusConsumption = Mth.clamp(amount, 0, bonusFill);
        bonusFill -= bonusConsumption;
        amount -= bonusConsumption;
        if (amount > 0) {
            tank.drain(tank.type(), amount, false);
        }
    }

    private void markAndSync() {
        setChanged();
        if (getLevel() != null && !getLevel().isClientSide) {
            sync(getLevel());
        }
    }

    private void sync(Level level) {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static HbmFluidDefinition oxygen() {
        return HbmFluids.byName("oxygen").orElse(HbmFluids.none());
    }

    private final class GasInputHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tankIndex) {
            return tank.getFluidInTank(tankIndex);
        }

        @Override
        public int getTankCapacity(int tankIndex) {
            return tank.getTankCapacity(tankIndex);
        }

        @Override
        public boolean isFluidValid(int tankIndex, FluidStack stack) {
            return tankIndex == 0 && HbmFluids.fromNeoFluid(stack.getFluid())
                    .map(AirVentBlockEntity::isAtmosphericGas)
                    .orElse(false);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (!isAtmosphericGas(fluid)) {
                return 0;
            }
            int accepted = tank.fill(fluid, resource.getAmount(), action.simulate());
            if (accepted > 0 && !action.simulate()) {
                markAndSync();
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    private static boolean isAtmosphericGas(HbmFluidDefinition fluid) {
        return fluid != null && (fluid.hasTrait(HbmFluidTrait.GASEOUS)
                || fluid.hasTrait(HbmFluidTrait.EVAPORATES));
    }
}
