package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.FusionMachineBlockEntity;
import com.reinhardt.hbm.recipe.FusionRecipe;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmMenus;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Inventory and recipe controls for the fusion reactor vessel only. */
public final class FusionTorusMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOT_COUNT = FusionMachineBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = 3;
    private static final int PLAYER_INVENTORY_END = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_END = PLAYER_INVENTORY_END + 9;

    private final Inventory playerInventory;
    private final Container container;
    private final ContainerData data;

    public FusionTorusMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, containerAt(inventory, buffer.readBlockPos()),
                new SimpleContainerData(FusionMachineBlockEntity.DATA_COUNT));
    }

    public FusionTorusMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(HbmMenus.FUSION_TORUS.get(), containerId);
        checkContainerSize(container, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, FusionMachineBlockEntity.DATA_COUNT);
        this.playerInventory = inventory;
        this.container = container;
        this.data = data;

        addSlot(new ValidatedSlot(container, FusionMachineBlockEntity.BATTERY_SLOT, 8, 82));
        addSlot(new ValidatedSlot(container, FusionMachineBlockEntity.BLUEPRINT_SLOT, 71, 81));
        addSlot(new OutputSlot(container, FusionMachineBlockEntity.OUTPUT_SLOT, 130, 36));
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(this.container instanceof FusionMachineBlockEntity fusion) || !stillValid(player)) {
            return false;
        }
        if (id == 0) {
            fusion.setSelectedFusionRecipe(null);
            return true;
        }
        List<RecipeHolder<FusionRecipe>> recipes = fusionRecipes();
        int recipeIndex = id - 1;
        if (recipeIndex < 0 || recipeIndex >= recipes.size()) {
            return false;
        }
        fusion.setSelectedFusionRecipe(recipes.get(recipeIndex).id());
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        if (index < 0 || index >= this.slots.size()) {
            return moved;
        }
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return moved;
        }

        ItemStack stack = slot.getItem();
        moved = stack.copy();
        if (index < PLAYER_INVENTORY_START) {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, HOTBAR_END, true)) {
                return ItemStack.EMPTY;
            }
            slot.onTake(player, stack);
        } else if (!moveItemStackTo(stack, 0, PLAYER_INVENTORY_START, false)) {
            if (index < PLAYER_INVENTORY_END) {
                if (!moveItemStackTo(stack, PLAYER_INVENTORY_END, HOTBAR_END, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, PLAYER_INVENTORY_END, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return moved;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.container.stillValid(player);
    }

    public BlockPos blockPos() {
        return this.container instanceof FusionMachineBlockEntity fusion ? fusion.getBlockPos() : BlockPos.ZERO;
    }

    public long power() { return Integer.toUnsignedLong(this.data.get(1)); }
    public long maxPower() { return Integer.toUnsignedLong(this.data.get(2)); }
    public long klystronEnergy() { return Integer.toUnsignedLong(this.data.get(7)); }
    public long plasmaEnergy() { return Integer.toUnsignedLong(this.data.get(8)); }
    public int progress() { return this.data.get(10); }
    public int fuelConsumption() { return this.data.get(11); }
    public int temperature() { return this.data.get(12); }
    public boolean didProcess() { return this.data.get(13) != 0; }
    public int selectedRecipeIndex() { return this.data.get(15); }

    public int tankFluidId(int tank) {
        return this.data.get(18 + tank * 3);
    }

    public int tankAmount(int tank) {
        return this.data.get(19 + tank * 3);
    }

    public int tankCapacity(int tank) {
        return Math.max(1, this.data.get(20 + tank * 3));
    }

    public int tankScaled(int tank, int pixels) {
        return Math.min(pixels, this.tankAmount(tank) * pixels / this.tankCapacity(tank));
    }

    public int powerScaled(int pixels) {
        return (int) Math.min(pixels, this.power() * pixels / Math.max(1L, this.maxPower()));
    }

    public int progressScaled(int pixels) {
        return Math.min(pixels, this.progress() * pixels / 10_000);
    }

    public ItemStack recipeIcon() {
        return selectedFusionRecipe()
                .map(holder -> holder.value().displayIcon())
                .orElseGet(() -> new ItemStack(HbmItems.TEMPLATE_FOLDER.get()));
    }

    public long selectedFusionIgnitionTemp() {
        return selectedFusionRecipe().map(holder -> holder.value().ignitionTemp()).orElse(0L);
    }

    public long selectedFusionOutputTemp() {
        return selectedFusionRecipe().map(holder -> holder.value().outputTemp()).orElse(0L);
    }

    public List<RecipeHolder<FusionRecipe>> fusionRecipes() {
        if (this.container instanceof FusionMachineBlockEntity fusion) {
            return fusion.availableFusionRecipes(this.playerInventory.player.level());
        }
        return this.playerInventory.player.level().getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.FUSION.get())
                .stream()
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .toList();
    }

    public Optional<ResourceLocation> selectedFusionRecipeId() {
        List<RecipeHolder<FusionRecipe>> recipes = fusionRecipes();
        int index = selectedRecipeIndex();
        if (index < 0 || index >= recipes.size()) {
            return Optional.empty();
        }
        return Optional.of(recipes.get(index).id());
    }

    public int buttonIdForFusionRecipe(ResourceLocation recipeId) {
        List<RecipeHolder<FusionRecipe>> recipes = fusionRecipes();
        for (int index = 0; index < recipes.size(); index++) {
            if (recipes.get(index).id().equals(recipeId)) {
                return index + 1;
            }
        }
        return 0;
    }

    private java.util.Optional<RecipeHolder<FusionRecipe>> selectedFusionRecipe() {
        List<RecipeHolder<FusionRecipe>> recipes = fusionRecipes();
        int index = selectedRecipeIndex();
        return index >= 0 && index < recipes.size() ? java.util.Optional.of(recipes.get(index)) : java.util.Optional.empty();
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 35 + column * 18, 162 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 35 + column * 18, 220));
        }
    }

    private static Container containerAt(Inventory inventory, BlockPos pos) {
        BlockEntity entity = inventory.player.level().getBlockEntity(pos);
        return entity instanceof FusionMachineBlockEntity fusion ? fusion : new SimpleContainer(MACHINE_SLOT_COUNT);
    }

    private static class ValidatedSlot extends Slot {
        private ValidatedSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(this.index, stack);
        }
    }

    private static final class OutputSlot extends LegacyAchievementOutputSlot {
        private OutputSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }
    }

}
