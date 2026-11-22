package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidRelease;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmFluidTrait;
import com.reinhardt.hbm.pollution.HbmPollution;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Direct port of 1.7.10 {@code TileEntityAtmosphericEmitter}. */
public final class AtmosphericEmitterBlockEntity extends BlockEntity implements PowerEndpoint {
    public static final int TANK_CAPACITY = 50_000;
    public static final long MAX_POWER = 250_000L;

    private final HbmFluidTank tank = new HbmFluidTank(HbmFluids.none(), TANK_CAPACITY);
    private final IFluidHandler inputHandler = new InputHandler();
    private long power;
    private long lastInput;
    private float fan;
    private float previousFan;

    public AtmosphericEmitterBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ATMOSPHERIC_EMITTER.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AtmosphericEmitterBlockEntity emitter) {
        if (level.isClientSide) {
            emitter.tickClient();
            com.reinhardt.hbm.client.sound.AtmosphericEmitterClientEffects.tick(emitter);
        } else {
            emitter.tickServer(level);
        }
    }

    public HbmFluidTank tank() {
        return tank;
    }

    public long power() {
        return power;
    }

    public boolean hasOperatingPower() {
        return power >= Math.max(tank.amount() / 2, 1) * 10L;
    }

    public float fan(float partialTick) {
        return previousFan + (fan - previousFan) * partialTick;
    }

    /** The old identifier accepted only gaseous or artificial-gaseous fluids. */
    public boolean setGas(HbmFluidDefinition fluid) {
        if (!isAtmosphericGas(fluid)) {
            return false;
        }
        tank.setType(fluid);
        markAndSync();
        return true;
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        return allowsPort(queriedPos, side) ? inputHandler : null;
    }

    public List<Port> ports() {
        return ports(worldPosition, getBlockState());
    }

    public static List<Port> ports(BlockPos corePos, BlockState state) {
        Direction facing = state.hasProperty(LargeMachineBlock.FACING)
                ? state.getValue(LargeMachineBlock.FACING)
                : Direction.SOUTH;
        // ForgeDirection#getRotation(UP), retained as an explicit horizontal map.
        Direction rot = facing.getCounterClockWise();
        return List.of(
                new Port(corePos, facing),
                new Port(corePos.relative(rot), facing),
                new Port(corePos.relative(facing, -1), facing.getOpposite()),
                new Port(corePos.relative(facing, -1).relative(rot), facing.getOpposite()),
                new Port(corePos.relative(rot), rot),
                new Port(corePos.relative(rot).relative(facing, -1), rot),
                new Port(corePos, rot.getOpposite()),
                new Port(corePos.relative(facing, -1), rot.getOpposite())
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
        tag.putFloat("fan", fan);
        tag.putFloat("previousFan", previousFan);
        tag.put("tank", tank.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        power = Math.min(tag.getLong("power"), MAX_POWER);
        lastInput = tag.getLong("lastInput");
        fan = tag.getFloat("fan");
        previousFan = tag.getFloat("previousFan");
        tank.load(tag.getCompound("tank"));
        tank.setCapacity(TANK_CAPACITY);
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
        if (tank.amount() > 0) {
            int toSpill = Math.max(tank.amount() / 2, 1);
            long requiredPower = toSpill * 10L;
            if (power >= requiredPower) {
                if (tank.type().hasTrait(HbmFluidTrait.ANTIMATTER)) {
                    level.explode(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D,
                            worldPosition.getZ() + 0.5D, 10.0F, true, Level.ExplosionInteraction.BLOCK);
                    return;
                }
                HbmFluidDefinition fluid = tank.type();
                tank.drain(fluid, toSpill, false);
                HbmFluidRelease.onRelease(level, worldPosition, fluid, HbmPollution.ReleaseType.SPILL, toSpill);
                power -= requiredPower;
            }
        }
        setChanged();
        if (level.getGameTime() % 10L == 0L) {
            sync(level);
        }
    }

    private void tickClient() {
        previousFan = fan;
        if (hasOperatingPower()) {
            fan += 45.0F;
            if (fan >= 360.0F) {
                fan -= 360.0F;
                previousFan -= 360.0F;
            }
        }
    }

    private boolean allowsPort(BlockPos queriedPos, @Nullable Direction side) {
        return ports().stream().anyMatch(port -> port.pos().equals(queriedPos)
                && (side == null || side == port.face()));
    }

    private static boolean isAtmosphericGas(HbmFluidDefinition fluid) {
        return fluid != null && !fluid.isNone()
                && (fluid.hasTrait(HbmFluidTrait.GASEOUS) || fluid.hasTrait(HbmFluidTrait.EVAPORATES));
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

    public record Port(BlockPos pos, Direction face) {
        public BlockPos connectorPos() {
            return pos.relative(face).immutable();
        }
    }

    private final class InputHandler implements IFluidHandler {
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
            return slot == 0 && HbmFluids.fromNeoFluid(stack.getFluid()).map(AtmosphericEmitterBlockEntity::isAtmosphericGas).orElse(false);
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
            return tank.fill(fluid, resource.getAmount(), action.simulate());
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
}
