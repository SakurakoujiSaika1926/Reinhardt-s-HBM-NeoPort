package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmThermalConversions;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

public final class RbmkHeaterBlockEntity extends RbmkComponentBlockEntity {
    private final HbmFluidTank heaterInput =
            new HbmFluidTank(HbmFluids.byName("coolant").orElse(HbmFluids.none()), HEATER_TANK_CAPACITY);
    private final HbmFluidTank heaterOutput =
            new HbmFluidTank(HbmFluids.byName("coolant_hot").orElse(HbmFluids.none()), HEATER_TANK_CAPACITY);
    private int boilerConsumption;
    private int boilerOutput;

    public RbmkHeaterBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_HEATER.get(), pos, blockState);
    }

    @Override
    public HbmFluidTank heaterInputTank() {
        return heaterInput;
    }

    @Override
    public HbmFluidTank heaterOutputTank() {
        return heaterOutput;
    }

    @Override
    public HbmFluidTank exposedOutputTank() {
        return heaterOutput;
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        exchangeHeat(level, pos);
    }

    @Override
    protected void pushComponentFluid(Level level) {
        pushHeaterFluid(level);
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
        return tank == 0 ? heaterInput.getFluidInTank(0) : heaterOutput.getFluidInTank(0);
    }

    @Override
    protected int componentTankCapacity(int tank) {
        return tank == 0 ? heaterInput.capacity() : heaterOutput.capacity();
    }

    @Override
    protected boolean componentIsFluidValid(int tank, FluidStack stack) {
        return tank == 0 && HbmFluids.fromNeoFluid(stack.getFluid())
                .flatMap(HbmThermalConversions::firstHeatExchangerStep)
                .isPresent();
    }

    @Override
    protected int componentFill(FluidStack resource, IFluidHandler.FluidAction action) {
        HbmFluidDefinition incoming = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
        if (HbmThermalConversions.firstHeatExchangerStep(incoming).isEmpty()) {
            return 0;
        }
        if (heaterInput.amount() == 0 && heaterInput.type() != incoming) {
            if (action.simulate()) {
                return Math.min(resource.getAmount(), heaterInput.capacity());
            }
            heaterInput.setType(incoming);
        }
        return heaterInput.fill(resource, action);
    }

    @Override
    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return heaterOutput.drain(resource, action);
    }

    @Override
    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return heaterOutput.drain(maxDrain, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("boilerConsumption", boilerConsumption);
        tag.putInt("boilerOutput", boilerOutput);
        tag.put("heaterInput", heaterInput.save());
        tag.put("heaterOutput", heaterOutput.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        boilerConsumption = tag.getInt("boilerConsumption");
        boilerOutput = tag.getInt("boilerOutput");
        heaterInput.load(tag.getCompound("heaterInput"));
        heaterOutput.load(tag.getCompound("heaterOutput"));
        super.loadAdditional(tag, registries);
    }

    private void exchangeHeat(Level level, BlockPos pos) {
        boilerConsumption = 0;
        boilerOutput = 0;
        // TileEntityRBMKHeater called FluidTank#setType(0, slots) before
        // resolving its first heating step.  The legacy slotted base did not
        // expose this slot for insertion, but old saves (and manually
        // migrated inventories) can still contain a fluid identifier there.
        // Apply that identifier exactly once per server tick before the
        // exchanger examines the tank type.
        ItemStack identifier = inventoryItems().get(SLOT_FUEL);
        applyHeaterFluidIdentifier(identifier);
        HbmThermalConversions.firstHeatExchangerStep(heaterInput.type()).ifPresentOrElse(step -> {
            // The legacy heater changes its output tank type on every server
            // tick as soon as the input has a heat-exchanger step.  A type
            // change clears the old output tank, exactly as FluidTank#setTankType
            // did in 1.7.10.
            heaterOutput.setType(step.output());
            double tempRange = heat - step.output().temperatureCelsius();
            double efficiency = step.boilerEfficiency();
            if (efficiency <= 0.0D) {
                heaterInput.clear();
                heaterOutput.clear();
                setChangedAndSync();
                return;
            }
            if (tempRange <= 0.0D) {
                return;
            }
            double tuPerDegree = HEAT_EXCHANGER_TU_PER_DEGREE * efficiency;
            int inputOps = heaterInput.amount() / step.amountReq();
            int outputOps = (heaterOutput.capacity() - heaterOutput.amount()) / step.amountProduced();
            int tempOps = (int) Math.floor((tempRange * tuPerDegree) / step.heatReq());
            int ops = Math.min(inputOps, Math.min(outputOps, tempOps));
            if (ops <= 0) {
                return;
            }
            int inputUsed = step.amountReq() * ops;
            int outputMade = step.amountProduced() * ops;
            heaterInput.drain(step.input(), inputUsed, false);
            heaterOutput.fill(step.output(), outputMade, false);
            heat -= (step.heatReq() * ops / tuPerDegree) * efficiency;
            boilerConsumption = inputUsed;
            boilerOutput = outputMade;
            setChangedAndSync();
        }, () -> {
            // The old heater cleared both tank types for an invalid/non-
            // heatable input, even when the tank was already empty.
            heaterInput.clear();
            heaterOutput.clear();
            setChangedAndSync();
        });
    }

    private void pushHeaterFluid(Level level) {
        if (heaterOutput.amount() <= 0 || heaterOutput.type().isNone()) {
            return;
        }
        pushFluidThroughPorts(level, heaterOutput, heaterFluidOutputPorts(level));
    }

    private List<RbmkFluidOutput> heaterFluidOutputPorts(Level level) {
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
