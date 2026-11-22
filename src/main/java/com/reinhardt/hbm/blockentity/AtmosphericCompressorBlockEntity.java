package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.atmosphere.AtmosphereComposition;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import com.reinhardt.hbm.worldgen.dimension.CelestialEnvironmentSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityAtmosphericCompressor}.
 *
 * <p>It only works outdoors on a celestial body: it removes 200 mB/t from the
 * body's global partial-pressure composition, stores that gas, and spends
 * {@code maxPower / 50} HE.  It deliberately cannot collect inside an
 * {@link AtmosphereManager} sealed blob or in orbit.</p>
 */
public final class AtmosphericCompressorBlockEntity extends BlockEntity implements PowerEndpoint {
    public static final int TANK_CAPACITY = 50_000;
    public static final int GAS_PER_TICK = 200;
    public static final long MAX_POWER = 1_000_000L;
    public static final long POWER_PER_TICK = MAX_POWER / 50L;

    private final HbmFluidTank tank = new HbmFluidTank(earthAir(), TANK_CAPACITY);
    private final IFluidHandler outputHandler = new OutputHandler();
    private long power;
    private long lastInput;
    private boolean active;
    private float rotation;
    private float previousRotation;
    private float rotationSpeed;

    public AtmosphericCompressorBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ATMOSPHERIC_COMPRESSOR.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AtmosphericCompressorBlockEntity compressor) {
        if (level.isClientSide) {
            compressor.tickClient();
        } else {
            compressor.tickServer(level);
        }
    }

    public HbmFluidTank tank() {
        return tank;
    }

    public long power() {
        return power;
    }

    public boolean active() {
        return active;
    }

    public float rotation(float partialTick) {
        return previousRotation + (rotation - previousRotation) * partialTick;
    }

    /** The old screwdriver loop selected gases in descending partial-pressure order. */
    public void cycleGas() {
        Level level = getLevel();
        if (level == null || AtmosphereManager.hasAtmosphereBlob(level, worldPosition)) {
            return;
        }
        List<AtmosphereComposition.Entry> gases = sortedAtmosphere(level);
        for (int index = 0; index < gases.size(); index++) {
            if (gases.get(index).fluid() != tank.type()) {
                continue;
            }
            int next = index + 1;
            if (next >= gases.size()) {
                next = 0;
            }
            if (gases.get(next).pressure() <= 0.0001D) {
                next = 0;
            }
            tank.setType(gases.get(next).fluid());
            markAndSync();
            return;
        }
    }

    /** Old fluid identifiers only accepted a gas which exists in the current atmosphere. */
    public boolean selectGas(HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone() || fluid == tank.type()) {
            return false;
        }
        Level level = getLevel();
        if (level == null || AtmosphereManager.hasAtmosphereBlob(level, worldPosition)) {
            return false;
        }
        for (AtmosphereComposition.Entry entry : CelestialEnvironmentSavedData.atmosphere(level).entries()) {
            if (entry.fluid() == fluid) {
                tank.setType(fluid);
                markAndSync();
                return true;
            }
        }
        return false;
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        return allowsPort(queriedPos, side) ? outputHandler : null;
    }

    public List<Port> ports() {
        return ports(worldPosition, getBlockState());
    }

    public static List<Port> ports(BlockPos corePos, BlockState state) {
        Direction facing = state.hasProperty(LargeMachineBlock.FACING)
                ? state.getValue(LargeMachineBlock.FACING)
                : Direction.SOUTH;
        // ForgeDirection#getRotation(DOWN), retained as an explicit horizontal map.
        Direction rot = facing.getClockWise();
        return List.of(
                new Port(corePos.relative(facing, -1), facing.getOpposite()),
                new Port(corePos.relative(facing, -1).relative(rot), facing.getOpposite()),
                new Port(corePos, facing),
                new Port(corePos.relative(rot), facing),
                new Port(corePos, rot.getOpposite()),
                new Port(corePos.relative(facing, -1), rot.getOpposite()),
                new Port(corePos.relative(rot), rot),
                new Port(corePos.relative(facing, -1).relative(rot), rot)
        );
    }

    @Override
    public BlockPos getPowerPos() {
        return worldPosition;
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return ports().stream().map(Port::connectorPos).toList();
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return ports().stream().anyMatch(port -> port.connectorPos().equals(connectorPos) && port.face() == machineSide);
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
        tag.putBoolean("active", active);
        tag.putFloat("rotation", rotation);
        tag.putFloat("previousRotation", previousRotation);
        tag.putFloat("rotationSpeed", rotationSpeed);
        tag.put("tank", tank.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        power = Math.min(tag.getLong("power"), MAX_POWER);
        lastInput = tag.getLong("lastInput");
        active = tag.getBoolean("active");
        rotation = tag.getFloat("rotation");
        previousRotation = tag.getFloat("previousRotation");
        rotationSpeed = tag.getFloat("rotationSpeed");
        tank.load(tag.getCompound("tank"));
        tank.setCapacity(TANK_CAPACITY);
        if (tank.type().isNone()) {
            tank.setType(HbmFluids.none());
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
        PowerNetworkManager.tickFromEndpoint(level, this);
        boolean wasActive = active;
        active = false;

        AtmosphereComposition atmosphere = canCollectFrom(level)
                ? CelestialEnvironmentSavedData.atmosphere(level)
                : null;
        if (atmosphere != null && atmosphere.pressure() > 0.0D) {
            if (!atmosphere.hasFluid(tank.type(), 0.0D)) {
                atmosphere.entries().stream()
                        .max(Comparator.comparingDouble(AtmosphereComposition.Entry::pressure))
                        .ifPresent(entry -> tank.setType(entry.fluid()));
            }
        } else {
            tank.setType(HbmFluids.none());
        }

        if (power >= POWER_PER_TICK
                && !tank.type().isNone()
                && tank.amount() + GAS_PER_TICK <= tank.capacity()) {
            tank.fill(tank.type(), GAS_PER_TICK, false);
            power -= POWER_PER_TICK;
            active = true;
            if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                CelestialEnvironmentSavedData.consumeGas(serverLevel, tank.type(), GAS_PER_TICK);
            }
        }

        setChanged();
        if (wasActive != active || level.getGameTime() % 10L == 0L) {
            sync(level);
        }
    }

    private void tickClient() {
        float maxSpeed = 30.0F;
        // The old client animation followed the charged power buffer, rather
        // than the extraction result.  A full tank or vacuum therefore lets
        // the fan coast exactly as it did in 1.7.10.
        if (power >= POWER_PER_TICK) {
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

    private boolean canCollectFrom(Level level) {
        boolean orbit = CelestialDimensionEnvironment.forLevel(level)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT)
                .orElse(false);
        return !orbit && !AtmosphereManager.hasAtmosphereBlob(level, worldPosition);
    }

    private List<AtmosphereComposition.Entry> sortedAtmosphere(Level level) {
        return CelestialEnvironmentSavedData.atmosphere(level).entries().stream()
                .sorted(Comparator.comparingDouble(AtmosphereComposition.Entry::pressure).reversed())
                .toList();
    }

    private boolean allowsPort(BlockPos queriedPos, @Nullable Direction side) {
        return ports().stream().anyMatch(port -> port.pos().equals(queriedPos)
                && (side == null || side == port.face()));
    }

    private void markAndSync() {
        setChanged();
        Level level = getLevel();
        if (level != null && !level.isClientSide) {
            sync(level);
        }
    }

    private void sync(Level level) {
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static HbmFluidDefinition earthAir() {
        return HbmFluids.byName("earthair").orElse(HbmFluids.none());
    }

    public record Port(BlockPos pos, Direction face) {
        public BlockPos connectorPos() {
            return pos.relative(face).immutable();
        }
    }

    private final class OutputHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int slot) {
            return slot == 0 ? tank.getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int slot) {
            return slot == 0 ? tank.capacity() : 0;
        }

        @Override
        public boolean isFluidValid(int slot, FluidStack stack) {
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
            if (requested != tank.type()) {
                return FluidStack.EMPTY;
            }
            HbmFluidStack drained = tank.drain(requested, resource.getAmount(), action.simulate());
            return drained.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(drained.type(), drained.amount());
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidStack drained = tank.drain(tank.type(), maxDrain, action.simulate());
            return drained.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(drained.type(), drained.amount());
        }
    }
}
