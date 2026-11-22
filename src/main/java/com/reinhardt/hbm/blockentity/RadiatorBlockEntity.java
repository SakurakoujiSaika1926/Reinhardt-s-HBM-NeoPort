package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.util.FluidCopiable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Direct port of TileEntityRadiator: 500 mB spent-steam input, 500 mB water
 * output, vacuum optimised, and exactly four diagonal upper/lower ports.
 */
public final class RadiatorBlockEntity extends BlockEntity implements FluidCopiable {
    public static final int TANK_CAPACITY = 500;
    private final HbmFluidTank inputTank = new HbmFluidTank(spentSteam(), TANK_CAPACITY);
    private final HbmFluidTank outputTank = new HbmFluidTank(water(), TANK_CAPACITY);
    private int waterTimer;
    private int throughput;

    public RadiatorBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.RADIATOR.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RadiatorBlockEntity radiator) {
        if (!level.isClientSide) {
            radiator.tickServer(level);
        }
    }

    public HbmFluidTank inputTank() { return inputTank; }
    public HbmFluidTank outputTank() { return outputTank; }
    public int waterTimer() { return waterTimer; }
    public int throughput() { return throughput; }

    public List<Port> ports() {
        return portsFor(this.worldPosition, this.getBlockState());
    }

    public static List<Port> portsFor(BlockPos core, BlockState state) {
        Direction facing = state.hasProperty(LargeMachineBlock.FACING)
                ? state.getValue(LargeMachineBlock.FACING) : Direction.SOUTH;
        Direction side = radiatorSide(facing);
        Direction face = facing.getOpposite();
        return List.of(
                new Port(core.relative(side).above(), face),
                new Port(core.relative(side).below(), face),
                new Port(core.relative(side.getOpposite()).above(), face),
                new Port(core.relative(side.getOpposite()).below(), face)
        );
    }

    private void tickServer(Level level) {
        setupTanks();
        pullInput(level);
        if (waterTimer > 0) waterTimer--;
        int convert = Math.min(inputTank.amount(), outputTank.capacity() - outputTank.amount());
        throughput = convert;
        if (convert > 0) {
            inputTank.drain(spentSteam(), convert, false);
            outputTank.fill(water(), convert, false);
            waterTimer = 20;
        }
        pushOutput(level);
        setChanged();
        if (level.getGameTime() % 10L == 0L) sync(level);
    }

    private void pullInput(Level level) {
        for (Port port : ports()) {
            int space = inputTank.capacity() - inputTank.amount();
            if (space <= 0) break;
            FluidStack drained = HbmFluidNetworks.drainFrom(level, port.connectorPos(), port.face().getOpposite(),
                    spentSteam(), space, worldPosition, true);
            if (!drained.isEmpty()) inputTank.fill(spentSteam(), drained.getAmount(), false);
        }
    }

    private void pushOutput(Level level) {
        for (Port port : ports()) {
            if (outputTank.amount() <= 0) break;
            int amount = Math.min(outputTank.amount(), 16_000);
            int accepted = HbmFluidNetworks.fillInto(level, port.connectorPos(), port.face().getOpposite(),
                    HbmFluids.toNeoStack(water(), amount), worldPosition, true);
            if (accepted > 0) outputTank.drain(water(), accepted, false);
        }
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        for (Port port : ports()) {
            if (port.pos().equals(queriedPos) && (side == null || side == port.face())) return new Handler();
        }
        return null;
    }

    @Override
    public int[] getFluidIdsToCopy() {
        return new int[] { inputTank.type().oldId(), outputTank.type().oldId() };
    }

    /**
     * The legacy radiator inherited the condenser's fluid-copy interface, even
     * though its two fluids are fixed to spent steam and water.  Preserve that
     * interface without allowing a copied setting to turn it into a generic
     * condenser.
     */
    @Override
    public void pasteFluidSetting(HbmFluidDefinition fluid, Level level, Player player, BlockPos pos) {
        if (fluid == spentSteam() && inputTank.amount() == 0) {
            inputTank.setType(fluid);
            setChanged();
        }
    }

    private void setupTanks() {
        if (inputTank.amount() == 0 && inputTank.type() != spentSteam()) inputTank.setType(spentSteam());
        if (outputTank.amount() == 0 && outputTank.type() != water()) outputTank.setType(water());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("spentSteam", inputTank.save());
        tag.put("water", outputTank.save());
        tag.putInt("waterTimer", waterTimer);
        tag.putInt("throughput", throughput);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inputTank.load(tag.getCompound("spentSteam"));
        outputTank.load(tag.getCompound("water"));
        waterTimer = tag.getInt("waterTimer");
        throughput = tag.getInt("throughput");
        setupTanks();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void sync(Level level) {
        for (Port port : ports()) level.invalidateCapabilities(port.pos());
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private static Direction radiatorSide(Direction facing) {
        return switch (facing) {
            case NORTH -> Direction.WEST;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
            case UP, DOWN -> throw new IllegalArgumentException("Radiator requires a horizontal facing: " + facing);
        };
    }

    private static HbmFluidDefinition spentSteam() { return HbmFluids.byName("spentsteam").orElse(HbmFluids.none()); }
    private static HbmFluidDefinition water() { return HbmFluids.byName("water").orElse(HbmFluids.none()); }

    public record Port(BlockPos pos, Direction face) {
        public BlockPos connectorPos() { return pos.relative(face); }
    }

    private final class Handler implements IFluidHandler {
        @Override public int getTanks() { return 2; }
        @Override public FluidStack getFluidInTank(int tank) { return tank == 0 ? inputTank.getFluidInTank(0) : tank == 1 ? outputTank.getFluidInTank(0) : FluidStack.EMPTY; }
        @Override public int getTankCapacity(int tank) { return tank == 0 || tank == 1 ? TANK_CAPACITY : 0; }
        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && !stack.isEmpty() && HbmFluids.fromNeoFluid(stack.getFluid()).orElse(HbmFluids.none()) == spentSteam();
        }
        @Override public int fill(FluidStack resource, FluidAction action) {
            if (!isFluidValid(0, resource)) return 0;
            int filled = inputTank.fill(spentSteam(), resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute() && level != null) sync(level);
            return filled;
        }
        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none()) != water()) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }
        @Override public FluidStack drain(int amount, FluidAction action) {
            HbmFluidStack result = outputTank.drain(water(), amount, action.simulate());
            if (!result.isEmpty() && action.execute() && level != null) sync(level);
            return result.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(result.type(), result.amount());
        }
    }
}
