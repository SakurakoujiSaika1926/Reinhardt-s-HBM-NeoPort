package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class RbmkSteamPortBlockEntity extends RbmkComponentBlockEntity {
    private final HbmFluidTank reasimInletWater =
            new HbmFluidTank(HbmFluids.byName("water").orElse(HbmFluids.none()), REASIM_PORT_CAPACITY);
    private final HbmFluidTank reasimOutletSteam =
            new HbmFluidTank(HbmFluids.byName("superhotsteam").orElse(HbmFluids.none()), REASIM_PORT_CAPACITY);

    public RbmkSteamPortBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_STEAM_PORT.get(), pos, blockState);
    }

    @Override
    public HbmFluidTank steamInletTank() {
        return reasimInletWater;
    }

    @Override
    public HbmFluidTank steamOutletTank() {
        return reasimOutletSteam;
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        if (kind() == RbmkComponentBlock.Kind.STEAM_INLET) {
            tickReasimInlet(level, pos);
        } else {
            tickReasimOutlet(level, pos);
        }
    }

    @Override
    protected void pushComponentFluid(Level level) {
        if (kind() == RbmkComponentBlock.Kind.STEAM_OUTLET) {
            pushReasimOutlet(level);
        }
    }

    @Override
    public IFluidHandler fluidHandler(BlockPos exposedPos, Direction side) {
        return new RbmkFluidHandler(exposedPos.immutable(), side);
    }

    private boolean isInlet() {
        return kind() == RbmkComponentBlock.Kind.STEAM_INLET;
    }

    @Override
    protected int componentTankCount() {
        return 1;
    }

    @Override
    protected boolean componentCanFill(BlockPos exposedPos, Direction side) {
        return isInlet();
    }

    @Override
    protected boolean componentCanDrain(BlockPos exposedPos, Direction side) {
        return !isInlet();
    }

    @Override
    protected FluidStack componentFluidInTank(int tank) {
        HbmFluidTank target = isInlet() ? reasimInletWater : reasimOutletSteam;
        return target.getFluidInTank(tank);
    }

    @Override
    protected int componentTankCapacity(int tank) {
        HbmFluidTank target = isInlet() ? reasimInletWater : reasimOutletSteam;
        return target.getTankCapacity(tank);
    }

    @Override
    protected boolean componentIsFluidValid(int tank, FluidStack stack) {
        return isInlet() && tank == 0 && !stack.isEmpty()
                && HbmFluids.fromNeoFluid(stack.getFluid())
                .map(definition -> definition == HbmFluids.byName("water").orElse(HbmFluids.none()))
                .orElse(false);
    }

    @Override
    protected int componentFill(FluidStack resource, IFluidHandler.FluidAction action) {
        return isInlet() ? reasimInletWater.fill(resource, action) : 0;
    }

    @Override
    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return isInlet() ? FluidStack.EMPTY : reasimOutletSteam.drain(resource, action);
    }

    @Override
    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return isInlet() ? FluidStack.EMPTY : reasimOutletSteam.drain(maxDrain, action);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("reasimInletWater", reasimInletWater.save());
        tag.put("reasimOutletSteam", reasimOutletSteam.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        reasimInletWater.load(tag.getCompound("reasimInletWater"));
        reasimOutletSteam.load(tag.getCompound("reasimOutletSteam"));
        super.loadAdditional(tag, registries);
    }

    private void tickReasimInlet(Level level, BlockPos pos) {
        if (!com.reinhardt.hbm.config.HbmConfig.reasimBoilers() || reasimInletWater.amount() <= 0) {
            return;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, pos.relative(direction));
            if (rbmk != null) {
                int moved = Math.min(REASIM_INTERNAL_CAPACITY - rbmk.reasimWater(), reasimInletWater.amount());
                if (moved > 0) {
                    rbmk.addReasimWater(moved);
                    reasimInletWater.drain(reasimInletWater.type(), moved, false);
                    rbmk.setChangedAndSync();
                    setChangedAndSync();
                }
                if (reasimInletWater.amount() <= 0) {
                    return;
                }
            }
        }
    }

    private void tickReasimOutlet(Level level, BlockPos pos) {
        if (!com.reinhardt.hbm.config.HbmConfig.reasimBoilers()
                || reasimOutletSteam.amount() >= reasimOutletSteam.capacity()) {
            return;
        }
        HbmFluidDefinition superhotSteam = HbmFluids.byName("superhotsteam").orElse(HbmFluids.none());
        if (superhotSteam.isNone()) {
            return;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, pos.relative(direction));
            if (rbmk != null) {
                int moved = Math.min(reasimOutletSteam.capacity() - reasimOutletSteam.amount(), rbmk.reasimSteam());
                if (moved > 0) {
                    rbmk.addReasimSteam(-moved);
                    reasimOutletSteam.fill(superhotSteam, moved, false);
                    rbmk.setChangedAndSync();
                    setChangedAndSync();
                }
                if (reasimOutletSteam.amount() >= reasimOutletSteam.capacity()) {
                    return;
                }
            }
        }
    }

    private void pushReasimOutlet(Level level) {
        if (reasimOutletSteam.amount() <= 0 || reasimOutletSteam.type().isNone()) {
            return;
        }
        for (Direction direction : Direction.values()) {
            if (reasimOutletSteam.amount() <= 0) {
                break;
            }
            FluidStack offered = HbmFluids.toNeoStack(reasimOutletSteam.type(), reasimOutletSteam.amount());
            int accepted = HbmFluidNetworks.fillInto(
                    level,
                    worldPosition.relative(direction),
                    direction.getOpposite(),
                    offered,
                    worldPosition,
                    true
            );
            if (accepted > 0) {
                reasimOutletSteam.drain(reasimOutletSteam.type(), accepted, false);
                setChanged();
            }
        }
    }
}
