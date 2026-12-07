package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.NeutronFluxProvider;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.recipe.RbmkOutgasserRecipe;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayList;
import java.util.List;

public final class RbmkOutgasserBlockEntity extends RbmkComponentBlockEntity {
    private final HbmFluidTank outgasserGas =
            new HbmFluidTank(HbmFluids.byName("tritium").orElse(HbmFluids.none()), OUTGASSER_GAS_CAPACITY);
    private double outgasserProgress;

    public RbmkOutgasserBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_OUTGASSER.get(), pos, blockState);
    }

    @Override
    public HbmFluidTank outgasserGasTank() {
        return outgasserGas;
    }

    @Override
    public double outgasserProgress() {
        return outgasserProgress;
    }

    @Override
    public HbmFluidTank exposedOutputTank() {
        return outgasserGas;
    }

    @Override
    protected boolean canAbsorbNeutronStream(Level level) {
        RecipeHolder<RbmkOutgasserRecipe> holder = outgasserRecipe(level, inventoryItems().get(SLOT_FUEL));
        return holder != null && canProcessOutgasser(holder.value());
    }

    private boolean canProcessOutgasser(RbmkOutgasserRecipe recipe) {
        if (recipe.fusionOnly()) {
            return false;
        }
        if (recipe.hasFluidOutput()) {
            if (outgasserGas.amount() == 0 && outgasserGas.type() != recipe.fluidOutput().fluid()) {
                outgasserGas.setType(recipe.fluidOutput().fluid());
            } else if (outgasserGas.amount() > 0 && outgasserGas.type() != recipe.fluidOutput().fluid()) {
                return false;
            }
            if (outgasserGas.amount() + recipe.fluidOutput().amount() > outgasserGas.capacity()) {
                return false;
            }
        }
        if (recipe.hasItemOutput()) {
            ItemStack existing = inventoryItems().get(SLOT_BUFFER);
            if (!existing.isEmpty() && (existing.getItem() != recipe.itemOutput().getItem()
                    || existing.getDamageValue() != recipe.itemOutput().getDamageValue()
                    || existing.getCount() + recipe.itemOutput().getCount() > existing.getMaxStackSize())) {
                return false;
            }
        }
        return true;
    }

    private void processOutgasser(RbmkOutgasserRecipe recipe) {
        inventoryItems().get(SLOT_FUEL).shrink(1);
        if (inventoryItems().get(SLOT_FUEL).isEmpty()) {
            inventoryItems().set(SLOT_FUEL, ItemStack.EMPTY);
        }
        outgasserProgress = 0.0D;
        if (recipe.hasFluidOutput()) {
            if (outgasserGas.amount() == 0) {
                outgasserGas.setType(recipe.fluidOutput().fluid());
            }
            outgasserGas.fill(recipe.fluidOutput().fluid(), recipe.fluidOutput().amount(), false);
        }
        if (recipe.hasItemOutput()) {
            ItemStack existing = inventoryItems().get(SLOT_BUFFER);
            if (existing.isEmpty()) {
                inventoryItems().set(SLOT_BUFFER, recipe.itemOutput().copy());
            } else {
                existing.grow(recipe.itemOutput().getCount());
            }
        }
        setChangedAndSync();
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickOutgasser(level, pos);
    }

    @Override
    protected void pushComponentFluid(Level level) {
        pushOutgasserFluid(level);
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
        if (!hasLoaderBelow() && exposedPos.equals(worldPosition.below()) && side == Direction.UP) {
            return true;
        }
        return isLoaderOutputPort(exposedPos, side);
    }

    private boolean hasLoaderBelow() {
        return level != null && (level.getBlockState(worldPosition.below()).is(HbmBlocks.RBMK_LOADER.get())
                || level.getBlockState(worldPosition.below(2)).is(HbmBlocks.RBMK_LOADER.get()));
    }

    @Override
    protected int componentTankCount() {
        return 1;
    }

    @Override
    protected boolean componentCanDrain(BlockPos exposedPos, Direction side) {
        if (side == null) {
            return true;
        }
        if (exposedPos.equals(worldPosition.above(RbmkComponentBlock.columnHeight(level)))
                && side == Direction.DOWN) {
            return true;
        }
        if (!hasLoaderBelow() && exposedPos.equals(worldPosition.below()) && side == Direction.UP) {
            return true;
        }
        return isLoaderOutputPort(exposedPos, side);
    }

    @Override
    protected FluidStack componentFluidInTank(int tank) {
        return tank == 0 ? outgasserGas.getFluidInTank(0) : FluidStack.EMPTY;
    }

    @Override
    protected int componentTankCapacity(int tank) {
        return tank == 0 ? outgasserGas.capacity() : 0;
    }

    @Override
    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return outgasserGas.drain(resource, action);
    }

    @Override
    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return outgasserGas.drain(maxDrain, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("outgasserProgress", outgasserProgress);
        tag.put("outgasserGas", outgasserGas.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        outgasserProgress = tag.getDouble("outgasserProgress");
        outgasserGas.load(tag.getCompound("outgasserGas"));
        super.loadAdditional(tag, registries);
    }

    private void tickOutgasser(Level level, BlockPos pos) {
        RecipeHolder<RbmkOutgasserRecipe> holder = outgasserRecipe(level, inventoryItems().get(SLOT_FUEL));
        if (holder == null || !canProcessOutgasser(holder.value())) {
            if (outgasserProgress != 0.0D) {
                outgasserProgress = 0.0D;
                setChangedAndSync();
            }
            return;
        }
        NeutronFluxProvider.NeutronFlux flux = rbmkIncomingSpectrum(level, pos);
        lastFlux = flux.total();
        lastFluxFastRatio = flux.fastRatio();
        if (flux.total() <= 0.0D) {
            return;
        }
        double efficiency = Math.min(1.0D - flux.fastRatio() * 0.8D, 1.0D);
        outgasserProgress += flux.total() * efficiency * outgasserSpeedMod();
        // TileEntityRBMKOutgasser.receiveFlux() used a strict `> duration`
        // check; exactly 10,000 accumulated flux remains pending until the
        // next neutron tick.
        if (outgasserProgress > OUTGASSER_DURATION) {
            processOutgasser(holder.value());
        }
        setChangedAndSync();
    }

    private void pushOutgasserFluid(Level level) {
        if (outgasserGas.amount() <= 0 || outgasserGas.type().isNone()) {
            return;
        }
        pushFluidThroughPorts(level, outgasserGas, outgasserFluidOutputPorts(level));
    }

    private List<RbmkFluidOutput> outgasserFluidOutputPorts(Level level) {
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
