package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public final class RbmkLoaderBlockEntity extends RbmkComponentBlockEntity {
    public RbmkLoaderBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_LOADER.get(), pos, blockState);
    }

    @Override
    public IFluidHandler fluidHandler(BlockPos exposedPos, Direction side) {
        return new LoaderHandler(exposedPos.immutable(), side);
    }

    @Nullable
    private RbmkComponentBlockEntity loaderSource() {
        if (level == null) {
            return null;
        }
        BlockEntity above = level.getBlockEntity(worldPosition.above());
        if (above instanceof RbmkComponentBlockEntity source && source.exposedOutputTank() != null) {
            return source;
        }
        BlockEntity aboveTwo = level.getBlockEntity(worldPosition.above(2));
        if (aboveTwo instanceof RbmkComponentBlockEntity source && source.exposedOutputTank() != null) {
            return source;
        }
        return null;
    }

    private final class LoaderHandler implements IFluidHandler {
        @Nullable
        private final Direction side;

        private LoaderHandler(BlockPos exposedPos, @Nullable Direction side) {
            this.side = side;
        }

        @Override
        public int getTanks() {
            return loaderSource() == null ? 0 : 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            RbmkComponentBlockEntity source = loaderSource();
            HbmFluidTank output = source == null ? null : source.exposedOutputTank();
            return output == null ? FluidStack.EMPTY : output.getFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            RbmkComponentBlockEntity source = loaderSource();
            HbmFluidTank output = source == null ? null : source.exposedOutputTank();
            return output == null ? 0 : output.getTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            HbmFluidTank output = outputForDrain();
            return output == null ? FluidStack.EMPTY : output.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidTank output = outputForDrain();
            return output == null ? FluidStack.EMPTY : output.drain(maxDrain, action);
        }

        @Nullable
        private HbmFluidTank outputForDrain() {
            RbmkComponentBlockEntity source = loaderSource();
            if (source == null) {
                return null;
            }
            HbmFluidTank output = source.exposedOutputTank();
            if (output == null || !loaderPortAllows(output.type())) {
                return null;
            }
            return output;
        }

        /** Exact 1.7.10 RBMKLoader.canConnect direction/type rule. */
        private boolean loaderPortAllows(@Nullable HbmFluidDefinition type) {
            if (type == null || type.isNone() || side == null) {
                return side == null;
            }
            if (side == Direction.UP) {
                return isLegacyHeatable(type);
            }
            return isLegacyCoolable(type);
        }

        private boolean isLegacyHeatable(HbmFluidDefinition type) {
            return switch (type.name()) {
                case "air", "water", "oil", "oil_ds", "crackoil", "crackoil_ds",
                        "coolant", "perfluoromethyl_cold", "perfluoromethyl", "mug", "blood",
                        "heavywater", "sodium", "lead", "thorium_salt" -> true;
                default -> false;
            };
        }

        private boolean isLegacyCoolable(HbmFluidDefinition type) {
            return type.name().equals("perfluoromethyl") || switch (type.name()) {
                case "steam", "hotsteam", "superhotsteam", "ultrahotsteam",
                        "hotoil", "hotoil_ds", "hotcrackoil", "hotcrackoil_ds",
                        "coolant_hot", "perfluoromethyl_hot", "mug_hot", "blood_hot",
                        "heavywater_hot", "sodium_hot", "lead_hot", "thorium_salt_hot" -> true;
                default -> false;
            };
        }
    }
}
