package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

public final class RbmkCoolerBlockEntity extends RbmkComponentBlockEntity {
    private final HbmFluidTank coolerInput =
            new HbmFluidTank(HbmFluids.byName("perfluoromethyl_cold").orElse(HbmFluids.none()), COOLER_TANK_CAPACITY);
    private final HbmFluidTank coolerOutput =
            new HbmFluidTank(HbmFluids.byName("perfluoromethyl").orElse(HbmFluids.none()), COOLER_TANK_CAPACITY);
    private int coolerTimer;
    private final RbmkComponentBlockEntity[] coolerNeighbors = new RbmkComponentBlockEntity[25];

    public RbmkCoolerBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_COOLER.get(), pos, blockState);
    }

    @Override
    public HbmFluidTank coolerInputTank() {
        return coolerInput;
    }

    @Override
    public HbmFluidTank coolerOutputTank() {
        return coolerOutput;
    }

    @Override
    public HbmFluidTank exposedOutputTank() {
        return coolerOutput;
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickCooler(level, pos);
    }

    @Override
    protected void pushComponentFluid(Level level) {
        pushCoolerFluid(level);
    }

    @Override
    public IFluidHandler fluidHandler(BlockPos exposedPos, Direction side) {
        return canExposeFluidPort(exposedPos, side) ? new RbmkFluidHandler(exposedPos.immutable(), side) : null;
    }

    private boolean canExposeFluidPort(BlockPos exposedPos, Direction side) {
        if (side == null) {
            return true;
        }
        if (exposedPos.equals(worldPosition) && side == Direction.DOWN) {
            return true;
        }
        if (exposedPos.equals(worldPosition.above(RbmkComponentBlock.columnHeight(level)))
                && side == Direction.DOWN) {
            return true;
        }
        return isLoaderOutputPort(exposedPos, side);
    }

    private boolean isColdStack(FluidStack stack) {
        return !stack.isEmpty()
                && HbmFluids.fromNeoFluid(stack.getFluid())
                .map(definition -> definition == HbmFluids.byName("perfluoromethyl_cold").orElse(HbmFluids.none()))
                .orElse(false);
    }

    @Override
    protected int componentTankCount() {
        return 2;
    }

    @Override
    protected boolean componentCanFill(BlockPos exposedPos, Direction side) {
        return isBottomFillPort(exposedPos, side);
    }

    @Override
    protected boolean componentCanDrain(BlockPos exposedPos, Direction side) {
        return isColumnDrainPort(exposedPos, side);
    }

    @Override
    protected FluidStack componentFluidInTank(int tank) {
        return tank == 0 ? coolerInput.getFluidInTank(0) : coolerOutput.getFluidInTank(0);
    }

    @Override
    protected int componentTankCapacity(int tank) {
        return tank == 0 ? coolerInput.capacity() : coolerOutput.capacity();
    }

    @Override
    protected boolean componentIsFluidValid(int tank, FluidStack stack) {
        return tank == 0 && isColdStack(stack);
    }

    @Override
    protected int componentFill(FluidStack resource, IFluidHandler.FluidAction action) {
        return isColdStack(resource) ? coolerInput.fill(resource, action) : 0;
    }

    @Override
    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return coolerOutput.drain(resource, action);
    }

    @Override
    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return coolerOutput.drain(maxDrain, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("coolerInput", coolerInput.save());
        tag.put("coolerOutput", coolerOutput.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        coolerInput.load(tag.getCompound("coolerInput"));
        coolerOutput.load(tag.getCompound("coolerOutput"));
        coolerTimer = 0;
        super.loadAdditional(tag, registries);
    }

    /**
     * The 1.7.10 RBMK cooler is a 4,000 mB cold-perfluoromethyl tank feeding a
     * 4,000 mB warm tank.  Every 60 ticks it caches the 5x5 horizontal area;
     * each 50 mB conversion removes exactly 200°C from every cached RBMK base
     * tile (including the cooler itself), with a floor of 20°C.  This is kept
     * as a dedicated path instead of the generic column cooling code because
     * the old implementation explicitly used this area effect.
     */
    private void tickCooler(Level level, BlockPos pos) {
        if (coolerTimer <= 0) {
            coolerTimer = 60;
            int index = 0;
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    coolerNeighbors[index++] = rbmkColumnAt(level, pos.offset(dx, 0, dz));
                }
            }
        } else {
            coolerTimer--;
        }

        if (coolerInput.amount() < 50 || coolerOutput.capacity() - coolerOutput.amount() < 50) {
            return;
        }
        HbmFluidDefinition cold = HbmFluids.byName("perfluoromethyl_cold").orElse(HbmFluids.none());
        HbmFluidDefinition warm = HbmFluids.byName("perfluoromethyl").orElse(HbmFluids.none());
        if (coolerInput.type() != cold || coolerOutput.type() != warm && coolerOutput.amount() > 0) {
            return;
        }
        coolerInput.drain(cold, 50, false);
        coolerOutput.fill(warm, 50, false);
        for (RbmkComponentBlockEntity neighbor : coolerNeighbors) {
            if (neighbor != null) {
                neighbor.setHeat(Math.max(20.0D, neighbor.heat() - 200.0D));
            }
        }
    }

    private void pushCoolerFluid(Level level) {
        if (coolerOutput.amount() <= 0 || coolerOutput.type().isNone()) {
            return;
        }
        pushFluidThroughPorts(level, coolerOutput, coolerFluidOutputPorts(level));
    }

    private List<RbmkFluidOutput> coolerFluidOutputPorts(Level level) {
        List<RbmkFluidOutput> outputs = new ArrayList<>();
        outputs.add(new RbmkFluidOutput(
                worldPosition.above(RbmkComponentBlock.columnHeight(level)), Direction.DOWN));
        BlockPos loader = null;
        if (level.getBlockState(worldPosition.below()).is(HbmBlocks.RBMK_LOADER.get())) {
            loader = worldPosition.below();
        } else if (level.getBlockState(worldPosition.below(2)).is(HbmBlocks.RBMK_LOADER.get())) {
            loader = worldPosition.below(2);
        }
        if (loader != null) {
            outputs.add(new RbmkFluidOutput(loader.east(), Direction.WEST));
            outputs.add(new RbmkFluidOutput(loader.west(), Direction.EAST));
            outputs.add(new RbmkFluidOutput(loader.south(), Direction.NORTH));
            outputs.add(new RbmkFluidOutput(loader.north(), Direction.SOUTH));
            outputs.add(new RbmkFluidOutput(loader.below(), Direction.UP));
        }
        return outputs;
    }
}
