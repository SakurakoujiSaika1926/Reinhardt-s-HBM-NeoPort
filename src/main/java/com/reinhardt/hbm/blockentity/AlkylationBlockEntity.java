package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.recipe.AlkylationRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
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
import java.util.Optional;

/** Four-tank, fluid-only process block, matching the original Alkylation Unit contract. */
public final class AlkylationBlockEntity extends BlockEntity implements PowerEndpoint {
    public static final int INPUT_CAPACITY = 8_000;
    public static final int REAGENT_CAPACITY = 4_000;
    public static final int OUTPUT_CAPACITY = 8_000;
    public static final long MAX_POWER = 1_000_000L;
    private static final int PUSH_PER_PORT = 8_000;

    private final HbmFluidTank[] tanks = {
            new HbmFluidTank(fluid("chloromethane"), INPUT_CAPACITY),
            new HbmFluidTank(REAGENT_CAPACITY),
            new HbmFluidTank(fluid("unsaturateds"), OUTPUT_CAPACITY),
            new HbmFluidTank(fluid("chlorine"), OUTPUT_CAPACITY)
    };
    private long power;
    private long lastInput;

    public AlkylationBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ALKYLATION.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AlkylationBlockEntity machine) {
        if (level.isClientSide) {
            return;
        }
        machine.setupTanks();
        if ((level.getGameTime() & 1L) == 0L) {
            machine.process();
        }
        machine.pushOutputs(level);
    }

    public HbmFluidTank tank(int index) {
        return index >= 0 && index < tanks.length ? tanks[index] : tanks[0];
    }

    public long power() {
        return power;
    }

    public boolean applyFluidIdentifier(HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone() || currentRecipe(fluid).isEmpty()) {
            return false;
        }
        tanks[0].setType(fluid);
        setupTanks();
        sync();
        return true;
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        return allowsPort(queriedPos, side) ? new AlkylationFluidHandler(queriedPos.immutable(), side) : null;
    }

    public List<Port> ports(LevelAccessor level) {
        Direction facing = getBlockState().hasProperty(LargeMachineBlock.FACING)
                ? getBlockState().getValue(LargeMachineBlock.FACING) : Direction.NORTH;
        return portsFor(worldPosition, facing);
    }

    /** Port coordinates are the original ten fluid/power connections around the core. */
    public static List<Port> portsFor(BlockPos core, Direction facing) {
        Direction right = facing.getClockWise();
        Direction left = right.getOpposite();
        Direction back = facing.getOpposite();
        return List.of(
                port(core, right, right),
                port(core, right, facing, 2),
                port(core, right, back, 2),
                port(core, right, facing, 2, facing),
                port(core, left, facing, 2, facing),
                port(core, left, left),
                port(core, left, facing, 2, left),
                port(core, left, back, 2, left),
                port(core, right, back, 2, back),
                port(core, left, back, 2, back)
        );
    }

    private static Port port(BlockPos core, Direction first, Direction face) {
        return new Port(core.relative(first), face);
    }

    private static Port port(BlockPos core, Direction first, Direction second, int distance) {
        return new Port(core.relative(first).relative(second, distance), first);
    }

    private static Port port(BlockPos core, Direction first, Direction second, int distance, Direction face) {
        return new Port(core.relative(first).relative(second, distance), face);
    }

    private boolean allowsPort(BlockPos queriedPos, @Nullable Direction side) {
        if (level == null) {
            return false;
        }
        for (Port port : ports(level)) {
            if (port.pos().equals(queriedPos) && (side == null || side == port.face())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public BlockPos getPowerPos() {
        return worldPosition;
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return ports(level).stream().map(Port::connectorPos).toList();
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return ports(level).stream().anyMatch(port -> port.connectorPos().equals(connectorPos)
                && port.face() == machineSide);
    }

    @Override
    public long getAvailableOutput() {
        return 0;
    }

    @Override
    public long getRequestedInput() {
        return Math.max(0, MAX_POWER - power);
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        power = Math.max(0, Math.min(MAX_POWER, power + receivedInput));
        lastInput = receivedInput;
        if (receivedInput > 0) {
            sync();
        } else {
            setChanged();
        }
    }

    @Override
    public Component getPowerStatus() {
        return Component.literal(String.format("%,d / %,d HE", power, MAX_POWER));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Power", power);
        tag.putLong("LastInput", lastInput);
        for (int index = 0; index < tanks.length; index++) {
            tag.put("Tank" + index, tanks[index].save());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        power = Math.max(0, Math.min(MAX_POWER, tag.getLong("Power")));
        lastInput = Math.max(0, tag.getLong("LastInput"));
        for (int index = 0; index < tanks.length; index++) {
            if (tag.contains("Tank" + index)) {
                tanks[index].load(tag.getCompound("Tank" + index));
            }
        }
        setupTanks();
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    private void setupTanks() {
        Optional<AlkylationRecipe> recipe = currentRecipe();
        if (recipe.isEmpty()) {
            tanks[2].setType(HbmFluids.none());
            tanks[3].setType(HbmFluids.none());
            syncClientIfChanged();
            return;
        }
        AlkylationRecipe value = recipe.get();
        tanks[1].setType(value.reagent().amount() == 0 ? HbmFluids.none() : value.reagent().fluid());
        tanks[2].setType(value.output1().fluid());
        tanks[3].setType(value.output2().fluid());
    }

    private void process() {
        Optional<AlkylationRecipe> optional = currentRecipe();
        if (optional.isEmpty()) {
            return;
        }
        AlkylationRecipe recipe = optional.get();
        if (power < recipe.power() || tanks[0].amount() < recipe.input().amount()
                || (recipe.reagent().amount() > 0 && tanks[1].amount() < recipe.reagent().amount())
                || !hasSpace(tanks[2], recipe.output1()) || !hasSpace(tanks[3], recipe.output2())) {
            return;
        }
        power -= recipe.power();
        tanks[0].drain(recipe.input().fluid(), recipe.input().amount(), false);
        if (recipe.reagent().amount() > 0) {
            tanks[1].drain(recipe.reagent().fluid(), recipe.reagent().amount(), false);
        }
        tanks[2].fill(recipe.output1().fluid(), recipe.output1().amount(), false);
        tanks[3].fill(recipe.output2().fluid(), recipe.output2().amount(), false);
        sync();
    }

    private static boolean hasSpace(HbmFluidTank tank, AlkylationRecipe.FluidAmount output) {
        return output.amount() == 0 || (tank.type() == output.fluid()
                && tank.amount() + output.amount() <= tank.capacity());
    }

    private Optional<AlkylationRecipe> currentRecipe() {
        return level == null ? Optional.empty() : currentRecipe(tanks[0].type());
    }

    private Optional<AlkylationRecipe> currentRecipe(HbmFluidDefinition primary) {
        if (level == null || primary == null || primary.isNone()) {
            return Optional.empty();
        }
        return level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ALKYLATION.get()).stream()
                .filter(holder -> holder.value().input().fluid() == primary)
                .map(holder -> holder.value())
                .findFirst();
    }

    private void pushOutputs(Level level) {
        for (int index = 2; index < 4; index++) {
            HbmFluidTank tank = tanks[index];
            if (tank.amount() <= 0 || tank.type().isNone()) {
                continue;
            }
            for (Port port : ports(level)) {
                if (tank.amount() <= 0) {
                    break;
                }
                FluidStack offered = HbmFluids.toNeoStack(tank.type(), Math.min(PUSH_PER_PORT, tank.amount()));
                int accepted = HbmFluidNetworks.fillInto(level, port.connectorPos(), port.face().getOpposite(),
                        offered, worldPosition, true);
                if (accepted > 0) {
                    tank.drain(tank.type(), accepted, false);
                    sync();
                }
            }
        }
    }

    private void syncClientIfChanged() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void sync() {
        setChanged();
        if (level == null) {
            return;
        }
        level.invalidateCapabilities(worldPosition);
        if (!level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            for (Port port : ports(level)) {
                level.invalidateCapabilities(port.pos());
                level.invalidateCapabilities(port.connectorPos());
            }
        }
    }

    private static HbmFluidDefinition fluid(String name) {
        return HbmFluids.byName(name).orElse(HbmFluids.none());
    }

    public record Port(BlockPos pos, Direction face) {
        public BlockPos connectorPos() {
            return pos.relative(face).immutable();
        }
    }

    private final class AlkylationFluidHandler implements IFluidHandler {
        private final BlockPos queriedPos;
        @Nullable private final Direction side;

        private AlkylationFluidHandler(BlockPos queriedPos, @Nullable Direction side) {
            this.queriedPos = queriedPos;
            this.side = side;
        }

        @Override public int getTanks() { return tanks.length; }

        @Override public FluidStack getFluidInTank(int tank) {
            return tank >= 0 && tank < tanks.length ? tanks[tank].getFluidInTank(0) : FluidStack.EMPTY;
        }

        @Override public int getTankCapacity(int tank) {
            return tank >= 0 && tank < tanks.length ? tanks[tank].capacity() : 0;
        }

        @Override public boolean isFluidValid(int tank, FluidStack stack) {
            if (stack.isEmpty() || !allowsPort(queriedPos, side)) return false;
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(stack.getFluid()).orElse(HbmFluids.none());
            if (tank == 0) return fluid == tanks[0].type() && currentRecipe(fluid).isPresent();
            if (tank == 1) {
                Optional<AlkylationRecipe> recipe = currentRecipe();
                return recipe.isPresent() && recipe.get().reagent().amount() > 0
                        && fluid == recipe.get().reagent().fluid();
            }
            return false;
        }

        @Override public int fill(FluidStack stack, FluidAction action) {
            if (stack.isEmpty() || !allowsPort(queriedPos, side)) return 0;
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(stack.getFluid()).orElse(HbmFluids.none());
            int target = isFluidValid(0, stack) ? 0 : isFluidValid(1, stack) ? 1 : -1;
            if (target < 0) return 0;
            int accepted = tanks[target].fill(fluid, stack.getAmount(), action.simulate());
            if (accepted > 0 && action.execute()) {
                setupTanks();
                sync();
            }
            return accepted;
        }

        @Override public FluidStack drain(FluidStack stack, FluidAction action) {
            if (stack.isEmpty() || !allowsPort(queriedPos, side)) return FluidStack.EMPTY;
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(stack.getFluid()).orElse(HbmFluids.none());
            for (int index = 2; index < 4; index++) {
                if (tanks[index].type() != fluid) continue;
                HbmFluidStack drained = tanks[index].drain(fluid, stack.getAmount(), action.simulate());
                if (!drained.isEmpty()) {
                    if (action.execute()) sync();
                    return HbmFluids.toNeoStack(drained.type(), drained.amount());
                }
            }
            return FluidStack.EMPTY;
        }

        @Override public FluidStack drain(int amount, FluidAction action) {
            if (amount <= 0 || !allowsPort(queriedPos, side)) return FluidStack.EMPTY;
            for (int index = 2; index < 4; index++) {
                HbmFluidTank tank = tanks[index];
                if (tank.amount() <= 0 || tank.type().isNone()) continue;
                HbmFluidStack drained = tank.drain(tank.type(), amount, action.simulate());
                if (!drained.isEmpty()) {
                    if (action.execute()) sync();
                    return HbmFluids.toNeoStack(drained.type(), drained.amount());
                }
            }
            return FluidStack.EMPTY;
        }
    }
}
