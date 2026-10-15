package com.reinhardt.hbm.item;

import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * The latest 1.7.10 gas-shale mapping: one block is a consumable petroleum
 * container holding 250 mB normally, or 50 mB in 528 mode.
 */
public final class GasShaleBlockItem extends BlockItem {
    public static final int NORMAL_AMOUNT = 250;
    public static final int MODE_528_AMOUNT = 50;

    public GasShaleBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public IFluidHandlerItem createFluidHandler(ItemStack stack) {
        return new Handler(stack);
    }

    public static int amountForCurrentMode() {
        return HbmConfig.ENABLE_528_MODE.get() ? MODE_528_AMOUNT : NORMAL_AMOUNT;
    }

    private static HbmFluidDefinition petroleum() {
        return HbmFluids.byName("petroleum").orElse(HbmFluids.none());
    }

    private static final class Handler implements IFluidHandlerItem {
        private ItemStack container;

        private Handler(ItemStack container) {
            this.container = container;
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            HbmFluidDefinition fluid = petroleum();
            if (tank != 0 || this.container.isEmpty() || fluid.isNone()) {
                return FluidStack.EMPTY;
            }
            return HbmFluids.toNeoStack(fluid, amountForCurrentMode());
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? amountForCurrentMode() : 0;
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
            int amount = amountForCurrentMode();
            if (resource.isEmpty() || resource.getAmount() < amount) {
                return FluidStack.EMPTY;
            }
            FluidStack stored = getFluidInTank(0);
            if (stored.isEmpty() || !FluidStack.isSameFluidSameComponents(stored, resource)) {
                return FluidStack.EMPTY;
            }
            return drain(amount, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int amount = amountForCurrentMode();
            if (maxDrain < amount) {
                return FluidStack.EMPTY;
            }
            FluidStack stored = getFluidInTank(0);
            if (stored.isEmpty()) {
                return FluidStack.EMPTY;
            }
            if (action.execute()) {
                this.container.shrink(1);
            }
            return stored;
        }

        @Override
        public ItemStack getContainer() {
            return this.container;
        }
    }
}
