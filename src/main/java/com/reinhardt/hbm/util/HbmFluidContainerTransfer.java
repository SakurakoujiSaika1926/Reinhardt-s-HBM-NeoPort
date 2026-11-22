package com.reinhardt.hbm.util;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.InfiniteFluidContainerItem;
import com.reinhardt.hbm.item.LegacyMercuryContainerHandler;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class HbmFluidContainerTransfer {
    private HbmFluidContainerTransfer() {
    }

    public static boolean canInsertIntoInputSlot(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<HbmFluidDefinition> acceptsFluid,
            Predicate<ItemStack> canPlaceOutput
    ) {
        return !input.isEmpty() && (isInfiniteFluidContainer(input)
                || canDrainIntoTank(input, tank, acceptsFluid, canPlaceOutput));
    }

    /** Legacy barrel slot admission checks the registered content and total capacity only. */
    public static boolean canInsertIntoTankSlot(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<HbmFluidDefinition> acceptsFluid
    ) {
        if (input.isEmpty() || tank.type().isNone() || input.getItem() instanceof InfiniteFluidContainerItem) {
            return false;
        }
        LegacyContainer mapping = legacyContainer(input);
        if (mapping != null) {
            HbmFluidDefinition fluid = HbmFluids.byName(mapping.fluidName()).orElse(HbmFluids.none());
            return fluid == tank.type() && acceptsFluid.test(fluid) && mapping.amount() <= tank.capacity();
        }
        Optional<IFluidHandlerItem> handler = FluidUtil.getFluidHandler(input.copyWithCount(1));
        if (handler.isEmpty()) {
            return false;
        }
        FluidStack stored = handler.get().drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        HbmFluidDefinition fluid = stored.isEmpty() ? HbmFluids.none()
                : HbmFluids.fromNeoFluid(stored.getFluid()).orElse(HbmFluids.none());
        return fluid == tank.type() && acceptsFluid.test(fluid) && stored.getAmount() <= tank.capacity();
    }

    public static boolean isInfiniteFluidContainer(ItemStack input) {
        return !input.isEmpty() && input.getItem() instanceof InfiniteFluidContainerItem;
    }

    public static boolean canDrainIntoTank(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<HbmFluidDefinition> acceptsFluid,
            Predicate<ItemStack> canPlaceOutput
    ) {
        if (input.isEmpty()) {
            return false;
        }
        if (input.getItem() instanceof InfiniteFluidContainerItem infinite) {
            HbmFluidDefinition fluid = infinite.sourceFor(tank);
            return !tank.type().isNone()
                    && fluid == tank.type()
                    && infinite.allowsPressure(tank.pressure())
                    && !fluid.isNone()
                    && acceptsFluid.test(fluid)
                    && tank.fill(fluid, infinite.amountPerTick(), infinite.isUniversal() ? tank.pressure() : 0, true) > 0;
        }
        if (tank.pressure() != 0 || tank.type().isNone()) {
            return false;
        }
        ContainerMove move = simulateDrain(input, tank, acceptsFluid);
        return move != null && (move.output().isEmpty() || canPlaceOutput.test(move.output()));
    }

    public static boolean drainIntoTank(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<HbmFluidDefinition> acceptsFluid,
            Predicate<ItemStack> canPlaceOutput,
            Consumer<ItemStack> placeOutput
    ) {
        if (input.isEmpty()) {
            return false;
        }
        if (input.getItem() instanceof InfiniteFluidContainerItem infinite) {
            HbmFluidDefinition fluid = infinite.sourceFor(tank);
            return !tank.type().isNone()
                    && fluid == tank.type()
                    && infinite.allowsPressure(tank.pressure())
                    && !fluid.isNone()
                    && acceptsFluid.test(fluid)
                    && tank.fill(fluid, infinite.amountPerTick(), infinite.isUniversal() ? tank.pressure() : 0, false) > 0;
        }
        if (tank.pressure() != 0 || tank.type().isNone()) {
            return false;
        }

        ContainerMove move = simulateDrain(input, tank, acceptsFluid);
        if (move == null || (!move.output().isEmpty() && !canPlaceOutput.test(move.output()))) {
            return false;
        }

        tank.fill(move.fluid(), move.amount(), false);
        input.shrink(1);
        placeOutput.accept(move.output());
        return true;
    }

    public static boolean canFillFromTank(ItemStack input, HbmFluidTank tank) {
        if (input.isEmpty() || tank.type().isNone()) {
            return false;
        }
        return canFillContainerForFluid(input, tank.type(), tank.capacity());
    }

    private static boolean canFillContainerForFluid(ItemStack input, HbmFluidDefinition fluid, int availableCapacity) {
        return !fluid.isNone() && simulateFillForSlot(input, fluid, availableCapacity) != null;
    }

    public static boolean fillFromTank(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<ItemStack> canPlaceOutput,
            Consumer<ItemStack> placeOutput
    ) {
        if (!input.isEmpty() && input.getItem() instanceof InfiniteFluidContainerItem infinite) {
            HbmFluidDefinition fluid = infinite.sourceFor(tank);
            if (tank.type().isNone() || fluid != tank.type() || fluid.isNone()
                    || !infinite.allowsPressure(tank.pressure())) {
                return false;
            }
            return !tank.drain(fluid, infinite.amountPerTick(), false).isEmpty();
        }

        ContainerMove move = simulateFill(input, tank);
        if (move == null || (!move.output().isEmpty() && !canPlaceOutput.test(move.output()))) {
            return false;
        }

        tank.drain(move.fluid(), move.amount(), false);
        input.shrink(1);
        placeOutput.accept(move.output());
        return true;
    }

    @Nullable
    private static ContainerMove simulateDrain(
            ItemStack input,
            HbmFluidTank tank,
            Predicate<HbmFluidDefinition> acceptsFluid
    ) {
        LegacyContainer mapping = legacyContainer(input);
        if (mapping != null) {
            HbmFluidDefinition fluid = HbmFluids.byName(mapping.fluidName()).orElse(HbmFluids.none());
            if (fluid.isNone() || fluid != tank.type() || !acceptsFluid.test(fluid)
                    || tank.fill(fluid, mapping.amount(), true) != mapping.amount()) {
                return null;
            }
            return new ContainerMove(fluid, mapping.amount(), mapping.emptyItemId() == null
                    ? ItemStack.EMPTY : stack(mapping.emptyItemId()));
        }

        ItemStack single = input.copyWithCount(1);
        Optional<IFluidHandlerItem> optionalHandler = FluidUtil.getFluidHandler(single);
        if (optionalHandler.isEmpty()) {
            return null;
        }
        IFluidHandlerItem handler = optionalHandler.get();
        FluidStack drainable = handler.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.SIMULATE);
        if (drainable.isEmpty()) {
            return null;
        }
        HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(drainable.getFluid()).orElse(HbmFluids.none());
        if (fluid.isNone() || fluid != tank.type() || !acceptsFluid.test(fluid)) {
            return null;
        }

        int accepted = tank.fill(fluid, drainable.getAmount(), true);
        if (accepted <= 0 || accepted != drainable.getAmount()) {
            return null;
        }
        FluidStack request = drainable.copy();
        request.setAmount(accepted);
        FluidStack drained = handler.drain(request, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty() || drained.getAmount() != accepted) {
            return null;
        }
        HbmFluidDefinition drainedFluid = HbmFluids.fromNeoFluid(drained.getFluid()).orElse(HbmFluids.none());
        if (drainedFluid != fluid || tank.fill(fluid, drained.getAmount(), true) != drained.getAmount()) {
            return null;
        }
        return new ContainerMove(fluid, drained.getAmount(), singleOutput(handler.getContainer()));
    }

    @Nullable
    private static ContainerMove simulateFill(ItemStack input, HbmFluidTank tank) {
        if (input.isEmpty() || tank.type().isNone() || tank.amount() <= 0 || tank.pressure() != 0) {
            return null;
        }

        if (input.is(Items.GLASS_BOTTLE) && tank.type() == mercury()) {
            int amount = LegacyMercuryContainerHandler.BOTTLE_AMOUNT_MB;
            Item bottle = BuiltInRegistries.ITEM.get(ReinhardtsHBM.id("bottle_mercury"));
            if (bottle != Items.AIR && tank.drain(tank.type(), amount, true).amount() == amount) {
                return new ContainerMove(tank.type(), amount, new ItemStack(bottle));
            }
            return null;
        }

        LegacyContainer mapping = legacyEmptyContainer(input, tank.type());
        if (mapping != null && tank.amount() >= mapping.amount()) {
            return new ContainerMove(tank.type(), mapping.amount(), stack(mapping.fullItemId()));
        }

        ItemStack single = input.copyWithCount(1);
        Optional<IFluidHandlerItem> optionalHandler = FluidUtil.getFluidHandler(single);
        if (optionalHandler.isEmpty()) {
            return null;
        }
        IFluidHandlerItem handler = optionalHandler.get();
        HbmFluidDefinition fluid = tank.type();
        int capacity = itemCapacity(handler);
        if (capacity <= 0 || tank.amount() < capacity) {
            return null;
        }
        int accepted = handler.fill(HbmFluids.toNeoStack(fluid, capacity), IFluidHandler.FluidAction.SIMULATE);
        if (accepted != capacity || tank.drain(fluid, accepted, true).amount() != accepted) {
            return null;
        }
        int filled = handler.fill(HbmFluids.toNeoStack(fluid, accepted), IFluidHandler.FluidAction.EXECUTE);
        if (filled != accepted || tank.drain(fluid, filled, true).amount() != filled) {
            return null;
        }
        return new ContainerMove(fluid, filled, singleOutput(handler.getContainer()));
    }

    @Nullable
    private static ContainerMove simulateFillForSlot(ItemStack input, HbmFluidDefinition fluid, int availableCapacity) {
        if (input.isEmpty() || fluid == null || fluid.isNone()) {
            return null;
        }

        if (input.is(Items.GLASS_BOTTLE) && fluid == mercury()) {
            Item bottle = BuiltInRegistries.ITEM.get(ReinhardtsHBM.id("bottle_mercury"));
            return bottle == Items.AIR || availableCapacity < LegacyMercuryContainerHandler.BOTTLE_AMOUNT_MB ? null : new ContainerMove(fluid,
                    LegacyMercuryContainerHandler.BOTTLE_AMOUNT_MB, new ItemStack(bottle));
        }

        LegacyContainer mapping = legacyEmptyContainer(input, fluid);
        if (mapping != null) {
            return mapping.amount() <= availableCapacity
                    ? new ContainerMove(fluid, mapping.amount(), stack(mapping.fullItemId())) : null;
        }

        ItemStack single = input.copyWithCount(1);
        Optional<IFluidHandlerItem> optionalHandler = FluidUtil.getFluidHandler(single);
        if (optionalHandler.isEmpty()) {
            return null;
        }
        IFluidHandlerItem handler = optionalHandler.get();
        int offered = itemCapacity(handler);
        if (offered <= 0 || offered > Math.max(0, availableCapacity)) {
            return null;
        }

        FluidStack resource = HbmFluids.toNeoStack(fluid, offered);
        if (handler.fill(resource, IFluidHandler.FluidAction.SIMULATE) != offered) {
            return null;
        }
        int filled = handler.fill(resource, IFluidHandler.FluidAction.EXECUTE);
        return filled != offered ? null : new ContainerMove(fluid, filled, singleOutput(handler.getContainer()));
    }

    private static int itemCapacity(IFluidHandler handler) {
        int capacity = 0;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            capacity = Math.max(capacity, handler.getTankCapacity(tank));
        }
        return capacity;
    }

    @Nullable
    private static LegacyContainer legacyContainer(ItemStack stack) {
        for (LegacyContainer mapping : LEGACY_CONTAINERS) {
            if (matches(stack, mapping.fullItemId())
                    && (!mapping.fullItemId().equals("minecraft:potion") || isWaterPotion(stack))) {
                return mapping;
            }
        }
        return null;
    }

    @Nullable
    private static LegacyContainer legacyEmptyContainer(ItemStack stack, HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone()) {
            return null;
        }
        for (LegacyContainer mapping : LEGACY_CONTAINERS) {
            if (mapping.emptyItemId() != null
                    && mapping.fluidName().equals(fluid.name())
                    && matches(stack, mapping.emptyItemId())) {
                return mapping;
            }
        }
        return null;
    }

    private static boolean isWaterPotion(ItemStack stack) {
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        PotionContents defaultContents = new ItemStack(Items.POTION).get(DataComponents.POTION_CONTENTS);
        return java.util.Objects.equals(contents, defaultContents);
    }

    private static boolean matches(ItemStack stack, String itemId) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return expectedId(itemId).equals(id);
    }

    private static ItemStack stack(String itemId) {
        Item item = BuiltInRegistries.ITEM.get(expectedId(itemId));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static ResourceLocation expectedId(String id) {
        return id.contains(":") ? ResourceLocation.parse(id)
                : ReinhardtsHBM.id(id);
    }

    /** Fixed entries from the old FluidContainerRegistry that are not all FluidHandler items. */
    private static final java.util.List<LegacyContainer> LEGACY_CONTAINERS = java.util.List.of(
            new LegacyContainer("minecraft:water_bucket", "minecraft:bucket", "water", 1_000),
            new LegacyContainer("minecraft:potion", "minecraft:glass_bottle", "water", 250),
            new LegacyContainer("minecraft:lava_bucket", "minecraft:bucket", "lava", 1_000),
            // The old tank registry treats this bucket as WATZ; its placed fluid is mud_fluid.
            new LegacyContainer("bucket_mud", "minecraft:bucket", "watz", 1_000),
            new LegacyContainer("bucket_schrabidic_acid", "minecraft:bucket", "schrabidic", 1_000),
            new LegacyContainer("bucket_sulfuric_acid", "minecraft:bucket", "sulfuric_acid", 1_000),
            new LegacyContainer("ore_oil", null, "oil", 250),
            new LegacyContainer("particle_hydrogen", "particle_empty", "hydrogen", 1_000),
            new LegacyContainer("particle_amat", "particle_empty", "amat", 1_000),
            new LegacyContainer("particle_aschrab", "particle_empty", "aschrab", 1_000),
            new LegacyContainer("iv_blood", "iv_empty", "blood", 100),
            new LegacyContainer("minecraft:experience_bottle", "minecraft:glass_bottle", "xpjuice", 100),
            new LegacyContainer("can_mug", "can_empty", "mug", 100)
    );

    private static ItemStack singleOutput(ItemStack output) {
        if (output.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack copy = output.copy();
        copy.setCount(1);
        return copy;
    }

    private static HbmFluidDefinition mercury() {
        return HbmFluids.byName("mercury").orElse(HbmFluids.none());
    }

    private record ContainerMove(HbmFluidDefinition fluid, int amount, ItemStack output) {
    }

    private record LegacyContainer(String fullItemId, @Nullable String emptyItemId, String fluidName, int amount) {
    }
}
