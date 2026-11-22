package com.reinhardt.hbm.integration.ae2;

import appeng.api.AECapabilities;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.GridFlags;
import appeng.api.networking.GridHelper;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.IManagedGridNode;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.IStorageMounts;
import appeng.api.storage.IStorageProvider;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.helpers.patternprovider.PatternProviderReturnInventory;
import appeng.menu.locator.MenuLocators;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.AssemblyMachineBlockEntity;
import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.MeAssemblyPatternProviderBlockEntity;
import com.reinhardt.hbm.blockentity.MeAssemblyPatternProviderBridge;
import com.reinhardt.hbm.recipe.AssemblyMachineRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/** AE2-only registration and bridge. No core HBM class has AE2 types in its signature. */
public final class Ae2MeAssemblyPatternIntegration {
    private Ae2MeAssemblyPatternIntegration() {
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(Ae2MeAssemblyPatternIntegration::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                HbmBlockEntities.ASSEMBLY_MACHINE.get(),
                (machine, side) -> machine.getBlockState().is(HbmBlocks.MACHINE_ASSEMBLY_MACHINE.get())
                        && side != null
                        && machine.isNetworkPatternPort(machine.getBlockPos().relative(side))
                        ? new AssemblyMachineCraftingAdapter(machine, machine.getBlockPos())
                        : null
        );
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                HbmBlockEntities.MACHINE_DUMMY.get(),
                (dummy, side) -> resolveDummyMachine(dummy)
        );
    }

    @Nullable
    private static AssemblyMachineCraftingAdapter resolveDummyMachine(MachineDummyBlockEntity dummy) {
        BlockEntity core = dummy.core();
        if (core instanceof AssemblyMachineBlockEntity machine
                && machine.getBlockState().is(HbmBlocks.MACHINE_ASSEMBLY_MACHINE.get())
                && machine.isNetworkPatternPort(dummy.getBlockPos())) {
            return new AssemblyMachineCraftingAdapter(machine, dummy.getBlockPos());
        }
        return null;
    }

    private static final class AssemblyMachineCraftingAdapter implements appeng.api.implementations.blockentities.ICraftingMachine {
        private final AssemblyMachineBlockEntity machine;
        private final BlockPos capabilityPos;

        private AssemblyMachineCraftingAdapter(AssemblyMachineBlockEntity machine, BlockPos capabilityPos) {
            this.machine = machine;
            this.capabilityPos = capabilityPos.immutable();
        }

        @Override
        public PatternContainerGroup getCraftingMachineInfo() {
            return new PatternContainerGroup(
                    AEItemKey.of(HbmBlocks.MACHINE_ASSEMBLY_MACHINE.get()),
                    Component.translatable("block.reinhardtshbm.machine_assembly_machine"),
                    List.of(Component.translatable("message.reinhardtshbm.me_assembly_pattern_provider.target"))
            );
        }

        @Override
        public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction side) {
            if (!this.machine.isNetworkPatternPort(this.capabilityPos) || this.machine.getLevel() == null) {
                return false;
            }

            Optional<ResourceLocation> recipeId = findRecipeId(this.machine, pattern);
            if (recipeId.isEmpty()) {
                return false;
            }

            List<ItemStack> suppliedInputs = readConcreteInputs(pattern, inputs);
            return suppliedInputs != null && this.machine.acceptNetworkPattern(recipeId.get(), suppliedInputs);
        }

        @Override
        public boolean acceptsPlans() {
            return this.machine.isNetworkPatternPort(this.capabilityPos) && this.machine.canAcceptNetworkPattern();
        }
    }

    private static Optional<ResourceLocation> findRecipeId(AssemblyMachineBlockEntity machine, IPatternDetails pattern) {
        GenericStack[] outputs = pattern.getOutputs().toArray(GenericStack[]::new);
        if (outputs.length != 1 || !(outputs[0].what() instanceof AEItemKey outputKey)) {
            return Optional.empty();
        }

        List<ResourceLocation> matches = new ArrayList<>(1);
        for (var holder : machine.networkPatternRecipes()) {
            AssemblyMachineRecipe recipe = holder.value();
            if (!recipe.inputFluids().isEmpty()
                    || !recipe.outputFluids().isEmpty()
                    || !recipe.outputs().isEmpty()
                    || !AEItemKey.of(recipe.result()).equals(outputKey)
                    || recipe.result().getCount() != outputs[0].amount()
                    || !patternInputsMatch(recipe, pattern.getInputs())) {
                continue;
            }
            matches.add(holder.id());
            if (matches.size() > 1) {
                return Optional.empty();
            }
        }
        return matches.stream().findFirst();
    }

    private static boolean patternInputsMatch(AssemblyMachineRecipe recipe, IPatternDetails.IInput[] patternInputs) {
        if (recipe.ingredients().isEmpty() || patternInputs.length != recipe.ingredients().size()) {
            return false;
        }

        for (int index = 0; index < patternInputs.length; index++) {
            IPatternDetails.IInput patternInput = patternInputs[index];
            GenericStack[] choices = patternInput.getPossibleInputs();
            AssemblyMachineRecipe.CountedIngredient ingredient = recipe.ingredients().get(index);
            if (choices.length == 0) {
                return false;
            }

            for (GenericStack choice : choices) {
                if (!(choice.what() instanceof AEItemKey itemKey)
                        || !ingredient.ingredient().test(itemKey.toStack())
                        || choice.amount() * patternInput.getMultiplier() != ingredient.count()) {
                    return false;
                }
            }
        }
        return true;
    }

    @Nullable
    private static List<ItemStack> readConcreteInputs(IPatternDetails pattern, KeyCounter[] counters) {
        IPatternDetails.IInput[] patternInputs = pattern.getInputs();
        if (counters.length != patternInputs.length) {
            return null;
        }

        List<ItemStack> items = new ArrayList<>(counters.length);
        for (int index = 0; index < counters.length; index++) {
            KeyCounter counter = counters[index];
            if (counter.size() != 1) {
                return null;
            }
            var entry = counter.getFirstEntry();
            if (entry == null || !(entry.getKey() instanceof AEItemKey itemKey)) {
                return null;
            }
            long amount = entry.getLongValue();
            if (amount <= 0 || amount > itemKey.getMaxStackSize()) {
                return null;
            }
            ItemStack stack = itemKey.toStack((int) amount);
            boolean allowedChoice = false;
            for (GenericStack choice : patternInputs[index].getPossibleInputs()) {
                if (choice.what().equals(itemKey)) {
                    allowedChoice = true;
                    break;
                }
            }
            if (!allowedChoice) {
                return null;
            }
            items.add(stack);
        }
        return items;
    }

    /**
     * Host for AE2's native pattern provider logic. Its pattern and return inventories are
     * persisted by AE2, while its public bridge exposes only the hopper-facing return slots to HBM.
     */
    public static final class Ae2MeAssemblyPatternProviderBridge
            implements MeAssemblyPatternProviderBridge,
            PatternProviderLogicHost,
            IGridNodeListener<Ae2MeAssemblyPatternProviderBridge>,
            IStorageProvider {
        private static final String LOGIC_TAG = "ProviderLogic";
        private static final String NODE_TAG = "ProviderNode";

        private final MeAssemblyPatternProviderBlockEntity host;
        private final IManagedGridNode node;
        private final PatternProviderLogic logic;
        private final IItemHandler returnItemHandler;
        private boolean nodeCreated;
        private boolean removed;

        public Ae2MeAssemblyPatternProviderBridge(MeAssemblyPatternProviderBlockEntity host) {
            this.host = host;
            this.node = GridHelper.createManagedNode(this, this)
                    .setFlags(GridFlags.REQUIRE_CHANNEL)
                    .setInWorldNode(true)
                    .setExposedOnSides(EnumSet.allOf(Direction.class))
                    .setVisualRepresentation(HbmBlocks.MACHINE_ME_ASSEMBLY_PATTERN_PROVIDER.get())
                    .setTagName("hbm_me_assembly_pattern_provider");
            this.logic = new PatternProviderLogic(this.node, this);
            this.returnItemHandler = new ReturnInventoryItemHandler();
            this.node.addService(ICraftingProvider.class, this.logic);
            this.node.addService(IStorageProvider.class, this);
        }

        @Override
        public void tick() {
            if (!this.removed && !this.nodeCreated && this.host.getLevel() != null && !this.host.getLevel().isClientSide) {
                this.node.create(this.host.getLevel(), this.host.getBlockPos());
                this.nodeCreated = true;
            }
        }

        @Override
        public void writeToTag(CompoundTag tag, HolderLookup.Provider registries) {
            this.logic.writeToNBT(tag, registries);
            this.node.saveToNBT(tag);
        }

        @Override
        public void readFromTag(CompoundTag tag, HolderLookup.Provider registries) {
            this.logic.readFromNBT(tag, registries);
            this.node.loadFromNBT(tag);
        }

        @Override
        public IItemHandler returnItemHandler() {
            return this.returnItemHandler;
        }

        @Override
        public boolean openMenu(Player player) {
            if (this.host.getLevel() == null || this.host.getLevel().isClientSide) {
                return false;
            }
            openMenu(player, MenuLocators.forBlockEntity(this.host));
            return true;
        }

        @Override
        public void appendDrops(List<ItemStack> drops, Level level, BlockPos pos) {
            this.logic.addDrops(drops);
        }

        @Override
        public void onChunkUnloaded() {
            this.node.destroy();
            this.nodeCreated = false;
        }

        @Override
        public void setRemoved() {
            this.removed = true;
            this.node.destroy();
            this.nodeCreated = false;
        }

        @Override
        public PatternProviderLogic getLogic() {
            return this.logic;
        }

        @Override
        public BlockEntity getBlockEntity() {
            return this.host;
        }

        @Override
        public EnumSet<Direction> getTargets() {
            return EnumSet.allOf(Direction.class);
        }

        @Override
        public void saveChanges() {
            this.host.setChanged();
        }

        @Override
        public AEItemKey getTerminalIcon() {
            return AEItemKey.of(HbmBlocks.MACHINE_ME_ASSEMBLY_PATTERN_PROVIDER.get());
        }

        @Override
        public appeng.api.util.IConfigManager getConfigManager() {
            return this.logic.getConfigManager();
        }

        @Override
        public PatternContainerGroup getTerminalGroup() {
            return new PatternContainerGroup(
                    getTerminalIcon(),
                    Component.translatable("block.reinhardtshbm.machine_me_assembly_pattern_provider"),
                    List.of(Component.translatable("message.reinhardtshbm.me_assembly_pattern_provider.description"))
            );
        }

        @Override
        public appeng.api.networking.IGrid getGrid() {
            return this.node.getGrid();
        }

        @Override
        public void mountInventories(IStorageMounts mounts) {
            mounts.mount(this.logic.getReturnInv());
        }

        @Override
        public void onSaveChanges(Ae2MeAssemblyPatternProviderBridge owner, IGridNode node) {
            saveChanges();
        }

        @Override
        public void onGridChanged(Ae2MeAssemblyPatternProviderBridge owner, IGridNode node) {
            this.logic.onMainNodeStateChanged();
        }

        @Override
        public void onStateChanged(
                Ae2MeAssemblyPatternProviderBridge owner,
                IGridNode node,
                IGridNodeListener.State state
        ) {
            this.logic.onMainNodeStateChanged();
        }

        @Override
        public ItemStack getMainMenuIcon() {
            return new ItemStack(HbmBlocks.MACHINE_ME_ASSEMBLY_PATTERN_PROVIDER.get());
        }

        private final class ReturnInventoryItemHandler implements IItemHandler {
            private final PatternProviderReturnInventory inventory = Ae2MeAssemblyPatternProviderBridge.this.logic.getReturnInv();

            @Override
            public int getSlots() {
                return this.inventory.size();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                if (slot < 0 || slot >= getSlots()) {
                    return ItemStack.EMPTY;
                }
                GenericStack stack = this.inventory.getStack(slot);
                if (stack == null || !(stack.what() instanceof AEItemKey itemKey)) {
                    return ItemStack.EMPTY;
                }
                return itemKey.toStack((int) Math.min(stack.amount(), itemKey.getMaxStackSize()));
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                if (slot < 0 || slot >= getSlots() || stack.isEmpty() || !this.inventory.canInsert()) {
                    return stack;
                }
                AEItemKey key = AEItemKey.of(stack);
                long inserted = this.inventory.insert(
                        slot,
                        key,
                        stack.getCount(),
                        simulate ? appeng.api.config.Actionable.SIMULATE : appeng.api.config.Actionable.MODULATE
                );
                if (inserted >= stack.getCount()) {
                    return ItemStack.EMPTY;
                }
                ItemStack remainder = stack.copy();
                remainder.shrink((int) inserted);
                return remainder;
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                // AE2 return slots are insert-only automation buffers; the network extracts them.
                return ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                if (slot < 0 || slot >= getSlots()) {
                    return 0;
                }
                GenericStack stack = this.inventory.getStack(slot);
                if (stack != null && stack.what() instanceof AEItemKey itemKey) {
                    return itemKey.getMaxStackSize();
                }
                return 64;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return slot >= 0
                        && slot < getSlots()
                        && !stack.isEmpty()
                        && this.inventory.canInsert()
                        && this.inventory.isAllowedIn(slot, AEItemKey.of(stack));
            }
        }
    }
}
