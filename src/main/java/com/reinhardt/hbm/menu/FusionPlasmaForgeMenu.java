package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.FusionMachineBlockEntity;
import com.reinhardt.hbm.recipe.PlasmaForgeRecipe;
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

/** Inventory and recipe controls for the plasma forge only. */
public final class FusionPlasmaForgeMenu extends AbstractContainerMenu {
    private static final int MACHINE_SLOT_COUNT = FusionMachineBlockEntity.SLOT_COUNT;
    private static final int PLAYER_INVENTORY_START = 16;
    private static final int PLAYER_INVENTORY_END = PLAYER_INVENTORY_START + 27;
    private static final int HOTBAR_END = PLAYER_INVENTORY_END + 9;

    private final Inventory playerInventory;
    private final Container container;
    private final ContainerData data;

    public FusionPlasmaForgeMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, containerAt(inventory, buffer.readBlockPos()),
                new SimpleContainerData(FusionMachineBlockEntity.DATA_COUNT));
    }

    public FusionPlasmaForgeMenu(int containerId, Inventory inventory, Container container, ContainerData data) {
        super(HbmMenus.FUSION_PLASMA_FORGE.get(), containerId);
        checkContainerSize(container, MACHINE_SLOT_COUNT);
        checkContainerDataCount(data, FusionMachineBlockEntity.DATA_COUNT);
        this.playerInventory = inventory;
        this.container = container;
        this.data = data;

        addSlot(new ValidatedSlot(container, FusionMachineBlockEntity.BATTERY_SLOT, 152, 82));
        addSlot(new ValidatedSlot(container, FusionMachineBlockEntity.BLUEPRINT_SLOT, 35, 81));
        addSlot(new ValidatedSlot(container, FusionMachineBlockEntity.PLASMA_BOOSTER_SLOT, 98, 116));
        int slot = FusionMachineBlockEntity.PLASMA_INPUT_START;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 4; column++) {
                addSlot(new ValidatedSlot(container, slot++, 8 + column * 18, 18 + row * 18));
            }
        }
        addSlot(new OutputSlot(container, FusionMachineBlockEntity.PLASMA_OUTPUT_SLOT, 116, 36));
        addPlayerInventory(inventory);
        addDataSlots(data);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(this.container instanceof FusionMachineBlockEntity fusion) || !stillValid(player)) {
            return false;
        }
        if (id <= 0) {
            fusion.setSelectedPlasmaForgeRecipe(null);
            return true;
        }
        List<RecipeHolder<PlasmaForgeRecipe>> recipes = plasmaForgeRecipes();
        int recipeIndex = id - 1;
        if (recipeIndex < 0 || recipeIndex >= recipes.size()) {
            return false;
        }
        fusion.setSelectedPlasmaForgeRecipe(recipes.get(recipeIndex).id());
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
    public long plasmaEnergy() { return Integer.toUnsignedLong(this.data.get(8)); }
    public int progress() { return this.data.get(10); }
    public boolean didProcess() { return this.data.get(13) != 0; }
    public int selectedRecipeIndex() { return this.data.get(15); }
    public int booster() { return this.data.get(16); }
    public int maxBooster() { return Math.max(1, this.data.get(17)); }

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
        return selectedPlasmaForgeRecipe()
                .map(holder -> holder.value().displayIcon())
                .orElseGet(() -> new ItemStack(HbmItems.TEMPLATE_FOLDER.get()));
    }

    public long selectedPlasmaForgeIgnitionTemp() {
        return selectedPlasmaForgeRecipe()
                .map(holder -> holder.value().ignitionTemp())
                .orElse(0L);
    }

    public Optional<RecipeHolder<PlasmaForgeRecipe>> selectedPlasmaForgeRecipe() {
        List<RecipeHolder<PlasmaForgeRecipe>> recipes = plasmaForgeRecipes();
        int index = selectedRecipeIndex();
        return index >= 0 && index < recipes.size() ? Optional.of(recipes.get(index)) : Optional.empty();
    }

    public Optional<ResourceLocation> selectedPlasmaForgeRecipeId() {
        return selectedPlasmaForgeRecipe().map(RecipeHolder::id);
    }

    public List<RecipeHolder<PlasmaForgeRecipe>> plasmaForgeRecipes() {
        if (this.container instanceof FusionMachineBlockEntity fusion) {
            return fusion.availablePlasmaForgeRecipes(this.playerInventory.player.level());
        }
        return this.playerInventory.player.level().getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.PLASMA_FORGE.get())
                .stream()
                .filter(holder -> holder.value().isVisibleForPool(Optional.empty()))
                .sorted(Comparator.comparing(holder -> holder.id().toString()))
                .toList();
    }

    public int buttonIdForPlasmaForgeRecipe(ResourceLocation recipeId) {
        List<RecipeHolder<PlasmaForgeRecipe>> recipes = plasmaForgeRecipes();
        for (int index = 0; index < recipes.size(); index++) {
            if (recipes.get(index).id().equals(recipeId)) {
                return index + 1;
            }
        }
        return 0;
    }

    private void addPlayerInventory(Inventory inventory) {
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9, 8 + column * 18, 162 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 220));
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
