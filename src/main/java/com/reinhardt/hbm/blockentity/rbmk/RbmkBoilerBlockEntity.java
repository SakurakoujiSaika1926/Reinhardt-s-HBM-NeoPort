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

public final class RbmkBoilerBlockEntity extends RbmkComponentBlockEntity {
    private final HbmFluidTank water =
            new HbmFluidTank(HbmFluids.byName("water").orElse(HbmFluids.none()), WATER_CAPACITY);
    private final HbmFluidTank steam =
            new HbmFluidTank(HbmFluids.byName("steam").orElse(HbmFluids.none()), STEAM_CAPACITY);
    private int steamCompression;
    private int boilerConsumption;
    private int boilerOutput;

    public RbmkBoilerBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_BOILER.get(), pos, blockState);
    }

    @Override
    public HbmFluidTank waterTank() {
        return water;
    }

    @Override
    public HbmFluidTank steamTank() {
        return steam;
    }

    @Override
    public HbmFluidTank exposedOutputTank() {
        return steam;
    }

    @Override
    public int steamCompression() {
        return steamCompression;
    }

    @Override
    protected int boilerOutputAmount() {
        return boilerOutput;
    }

    @Override
    protected void setSteamCompressionValue(int value) {
        steamCompression = value;
    }

    private HbmFluidDefinition steamFluid() {
        return switch (steamCompression) {
            case 1 -> HbmFluids.byName("hotsteam").orElse(HbmFluids.none());
            case 2 -> HbmFluids.byName("superhotsteam").orElse(HbmFluids.none());
            case 3 -> HbmFluids.byName("ultrahotsteam").orElse(HbmFluids.none());
            default -> HbmFluids.byName("steam").orElse(HbmFluids.none());
        };
    }

    private double steamHeatCap() {
        return switch (steamCompression) {
            case 1 -> 300.0D;
            case 2 -> 450.0D;
            case 3 -> 600.0D;
            default -> 100.0D;
        };
    }

    private double steamFactor() {
        return switch (steamCompression) {
            case 1 -> 10;
            case 2 -> 100;
            case 3 -> 1000;
            default -> 1;
        };
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        boilWater(level, pos);
    }

    @Override
    protected void pushComponentFluid(Level level) {
        pushBoilerFluid(level);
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
        return tank == 0 ? water.getFluidInTank(0) : steam.getFluidInTank(0);
    }

    @Override
    protected int componentTankCapacity(int tank) {
        return tank == 0 ? water.capacity() : steam.capacity();
    }

    @Override
    protected boolean componentIsFluidValid(int tank, FluidStack stack) {
        return tank == 0 && water.isFluidValid(0, stack);
    }

    @Override
    protected int componentFill(FluidStack resource, IFluidHandler.FluidAction action) {
        return water.fill(resource, action);
    }

    @Override
    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return steam.drain(resource, action);
    }

    @Override
    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return steam.drain(maxDrain, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("steamCompression", steamCompression);
        tag.putInt("boilerConsumption", boilerConsumption);
        tag.putInt("boilerOutput", boilerOutput);
        tag.put("water", water.save());
        tag.put("steam", steam.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        steamCompression = Math.max(0, Math.min(3, tag.getInt("steamCompression")));
        boilerConsumption = tag.getInt("boilerConsumption");
        boilerOutput = tag.getInt("boilerOutput");
        water.load(tag.getCompound("water"));
        steam.load(tag.getCompound("steam"));
        super.loadAdditional(tag, registries);
    }

    private void boilWater(Level level, BlockPos pos) {
        boilerConsumption = 0;
        boilerOutput = 0;
        double heatCap = steamHeatCap();
        double heatProvided = heat - heatCap;
        if (heatProvided <= 0.0D || water.amount() <= 0) {
            return;
        }
        HbmFluidDefinition steamType = steamFluid();
        double factor = steamFactor();
        int waterUsed;
        int steamProduced;
        if (steamCompression == 3) {
            steamProduced = (int) Math.floor((heatProvided / boilerHeatConsumption()) * 100.0D / factor);
            waterUsed = (int) Math.floor(steamProduced / 100.0D * factor);
            if (water.amount() < waterUsed) {
                steamProduced = (int) Math.floor(water.amount() * 100.0D / factor);
                waterUsed = (int) Math.floor(steamProduced / 100.0D * factor);
            }
        } else {
            waterUsed = (int) Math.floor(heatProvided / boilerHeatConsumption());
            waterUsed = Math.min(waterUsed, water.amount());
            steamProduced = (int) Math.floor((waterUsed * 100.0D) / factor);
        }
        // The legacy boiler consumed the calculated water/heat before
        // clamping an over-capacity steam fill.  A full steam tank therefore
        // still consumes water and heat for that tick; do not scale
        // waterUsed back to the amount that happened to fit.
        if (waterUsed <= 0 || steamProduced <= 0 || steamType.isNone()) {
            return;
        }
        boilerConsumption = waterUsed;
        boilerOutput = steamProduced;
        water.drain(water.type(), waterUsed, false);
        // HbmFluidTank.fill naturally clamps to the 1.7.10 tank capacity,
        // matching FluidTank#setFill followed by its explicit cap.
        steam.fill(steamType, steamProduced, false);
        heat -= waterUsed * boilerHeatConsumption();
        setChangedAndSync();
    }

    private void pushBoilerFluid(Level level) {
        if (steam.amount() <= 0 || steam.type().isNone()) {
            return;
        }
        pushFluidThroughPorts(level, steam, boilerFluidOutputPorts(level));
    }

    private List<RbmkFluidOutput> boilerFluidOutputPorts(Level level) {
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
