package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.LegacyVariantItem;
import com.reinhardt.hbm.menu.AutocrafterMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineAutocrafter}: nine template
 * filter slots, a 3x3 preview, nine ingredient slots and a single output slot.
 *
 * <p>Each filter slot carries a matching mode ("exact", "wildcard", "bedrock"
 * or one item tag). The template grid also selects which crafting recipe the
 * machine will run, and the preview slot shows its result.
 */
public final class AutocrafterMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_autocrafter";
    public static final int SLOT_COUNT = 21;
    public static final int FILTER_SLOTS = 9;
    public static final int PREVIEW_SLOT = 9;
    public static final int INPUT_START = 10;
    public static final int INPUT_END = 18;
    public static final int OUTPUT_SLOT = 19;
    public static final int BATTERY_SLOT = 20;
    public static final long MAX_ENERGY = 10_000L;
    public static final int ENERGY_PER_TICK = 100;
    /** Direct 1.7.10 work time. */
    public static final int PROCESS_TIME = 1;

    private int recipeIndex;
    private int recipeCount;
    private final String[] modes = new String[FILTER_SLOTS];

    public AutocrafterMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.AUTOCRAFTER_MACHINE.get(), pos, state, SLOT_COUNT);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AutocrafterMachineBlockEntity autocrafter) {
        if (level.isClientSide) {
            return;
        }
        autocrafter.tickServer(level);
    }

    private void tickServer(Level level) {
        this.energy = BatteryPackItem.dischargeIntoMachine(this.items.get(BATTERY_SLOT), this.energy, MAX_ENERGY);
        List<RecipeHolder<CraftingRecipe>> recipes = recipes(level);
        this.recipeCount = recipes.size();
        if (recipes.isEmpty()) {
            if (!this.items.get(PREVIEW_SLOT).isEmpty()) {
                this.items.set(PREVIEW_SLOT, ItemStack.EMPTY);
                setChanged();
            }
            resetProgress();
            return;
        }
        if (this.recipeIndex >= recipes.size()) {
            this.recipeIndex = 0;
        }
        RecipeHolder<CraftingRecipe> selected = recipes.get(this.recipeIndex);
        ItemStack preview = selected.value().assemble(templateGrid(), level.registryAccess());
        if (!ItemStack.isSameItemSameComponents(this.items.get(PREVIEW_SLOT), preview)) {
            this.items.set(PREVIEW_SLOT, preview.copy());
            setChanged();
        }
        if (this.energy < ENERGY_PER_TICK) {
            resetProgress();
            return;
        }
        CraftingInput input = inputGrid();
        if (!selected.value().matches(input, level)) {
            resetProgress();
            return;
        }
        ItemStack result = selected.value().assemble(input, level.registryAccess());
        if (result.isEmpty() || !hasExactOutputSpace(result, OUTPUT_SLOT)) {
            resetProgress();
            return;
        }
        this.energy -= ENERGY_PER_TICK;
        this.progress++;
        if (this.progress >= PROCESS_TIME) {
            for (int slot = INPUT_START; slot <= INPUT_END; slot++) {
                ItemStack stack = this.items.get(slot);
                if (!stack.isEmpty()) {
                    ItemStack ingredient = stack.copyWithCount(1);
                    stack.shrink(1);
                    if (stack.isEmpty()) {
                        this.items.set(slot, ItemStack.EMPTY);
                        restoreContainer(slot, ingredient);
                    }
                }
            }
            insertExactOutput(result, OUTPUT_SLOT);
            this.progress = 0;
            this.completed++;
        }
        setChanged();
    }

    private void resetProgress() {
        if (this.progress != 0) {
            this.progress = 0;
            setChanged();
        }
    }

    private CraftingInput templateGrid() {
        return CraftingInput.of(3, 3, this.items.subList(0, 9));
    }

    private CraftingInput inputGrid() {
        return CraftingInput.of(3, 3, this.items.subList(INPUT_START, INPUT_END + 1));
    }

    private List<RecipeHolder<CraftingRecipe>> recipes(Level level) {
        CraftingInput template = templateGrid();
        return level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(recipe -> recipe.value().matches(template, level))
                .toList();
    }

    private boolean hasExactOutputSpace(ItemStack output, int slot) {
        ItemStack existing = this.items.get(slot);
        return existing.isEmpty() || (ItemStack.isSameItemSameComponents(existing, output)
                && existing.getCount() + output.getCount() <= existing.getMaxStackSize());
    }

    private void insertExactOutput(ItemStack output, int slot) {
        ItemStack existing = this.items.get(slot);
        if (existing.isEmpty()) {
            this.items.set(slot, output.copy());
        } else if (ItemStack.isSameItemSameComponents(existing, output)) {
            existing.grow(output.getCount());
        }
    }

    // ------------------------------------------------------------------
    // Template controls (called by the menu)
    // ------------------------------------------------------------------

    public void setAutocrafterTemplate(int slot, ItemStack source) {
        if (slot < 0 || slot >= FILTER_SLOTS) {
            return;
        }
        this.items.set(slot, source.isEmpty() ? ItemStack.EMPTY : source.copyWithCount(1));
        this.modes[slot] = smartMode(this.items.get(slot));
        refreshTemplate();
    }

    public void cycleAutocrafterMode(int slot) {
        if (slot < 0 || slot >= FILTER_SLOTS) {
            return;
        }
        ItemStack pattern = this.items.get(slot);
        if (pattern.isEmpty()) {
            this.modes[slot] = "";
        } else {
            List<String> tags = itemTags(pattern);
            String current = this.modes[slot];
            if (current == null || current.isEmpty()) {
                this.modes[slot] = "exact";
            } else if (current.equals("exact")) {
                this.modes[slot] = pattern.getItem() instanceof BedrockOreItem ? "bedrock" : "wildcard";
            } else if (current.equals("bedrock")) {
                this.modes[slot] = "wildcard";
            } else if (current.equals("wildcard")) {
                this.modes[slot] = tags.isEmpty() ? "exact" : tags.getFirst();
            } else {
                int index = tags.indexOf(current);
                this.modes[slot] = index < 0 || index + 1 >= tags.size() ? "exact" : tags.get(index + 1);
            }
        }
        setChangedAndSync();
    }

    public void nextAutocrafterRecipe() {
        if (this.level == null) {
            return;
        }
        List<RecipeHolder<CraftingRecipe>> recipes = recipes(this.level);
        this.recipeCount = recipes.size();
        this.recipeIndex = recipes.isEmpty() ? 0 : (this.recipeIndex + 1) % recipes.size();
        updatePreview(recipes);
        setChangedAndSync();
    }

    public String autocrafterMode(int slot) {
        return slot >= 0 && slot < this.modes.length && this.modes[slot] != null ? this.modes[slot] : "";
    }

    public int autocrafterRecipeIndex() {
        return this.recipeIndex;
    }

    public int autocrafterRecipeCount() {
        return this.recipeCount;
    }

    private void refreshTemplate() {
        if (this.level == null) {
            this.recipeIndex = 0;
            this.recipeCount = 0;
            this.items.set(PREVIEW_SLOT, ItemStack.EMPTY);
            setChangedAndSync();
            return;
        }
        List<RecipeHolder<CraftingRecipe>> recipes = recipes(this.level);
        this.recipeCount = recipes.size();
        this.recipeIndex = 0;
        updatePreview(recipes);
        setChangedAndSync();
    }

    private void updatePreview(List<RecipeHolder<CraftingRecipe>> recipes) {
        if (recipes.isEmpty()) {
            this.items.set(PREVIEW_SLOT, ItemStack.EMPTY);
            return;
        }
        this.recipeIndex = Math.min(this.recipeIndex, recipes.size() - 1);
        this.items.set(PREVIEW_SLOT, recipes.get(this.recipeIndex).value()
                .assemble(templateGrid(), this.level.registryAccess()).copy());
    }

    // ------------------------------------------------------------------
    // Matching rules
    // ------------------------------------------------------------------

    private static String smartMode(ItemStack stack) {
        if (stack.isEmpty()) {
            return "";
        }
        List<String> tags = itemTags(stack);
        for (String prefix : List.of("ingot", "block", "dust", "nugget", "plate")) {
            for (String tag : tags) {
                if (tagPathMatches(tag, prefix)) {
                    return tag;
                }
            }
        }
        if (stack.getItem() instanceof BedrockOreItem) {
            return "bedrock";
        }
        return hasLegacySubtype(stack) ? "exact" : "wildcard";
    }

    private static boolean filterMatches(ItemStack filter, String mode, ItemStack input) {
        if (filter.isEmpty() || input.isEmpty() || mode == null || mode.isEmpty()) {
            return false;
        }
        return switch (mode) {
            case "exact" -> exactMatches(input, filter);
            case "wildcard" -> input.is(filter.getItem());
            case "bedrock" -> input.getItem() instanceof BedrockOreItem
                    && input.is(filter.getItem())
                    && bedrockGrade(input).equals(bedrockGrade(filter));
            default -> itemTags(input).contains(mode);
        };
    }

    private static String bedrockGrade(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString("grade");
    }

    /**
     * 1.7.10's ItemStack#isItemEqual compared the item and metadata only.  The
     * migration stores former metadata in these explicit variant components; but
     * machine state, durability and arbitrary custom data must not affect a
     * template match.
     */
    private static boolean exactMatches(ItemStack input, ItemStack filter) {
        return input.is(filter.getItem())
                && legacySubtypeKey(input).equals(legacySubtypeKey(filter));
    }

    private static boolean hasLegacySubtype(ItemStack stack) {
        if (stack.getItem() instanceof LegacyVariantItem) {
            return true;
        }
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.contains("variant") || data.contains("material_id") || data.contains("material")
                || stack.get(DataComponents.CUSTOM_MODEL_DATA) != null;
    }

    private static String legacySubtypeKey(ItemStack stack) {
        if (stack.getItem() instanceof LegacyVariantItem variantItem) {
            return "variant:" + variantItem.variant(stack).id();
        }
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (String key : List.of("variant", "material_id", "material")) {
            if (data.contains(key, Tag.TAG_STRING)) {
                return key + ":string:" + data.getString(key);
            }
            if (data.contains(key, Tag.TAG_INT)) {
                return key + ":int:" + data.getInt(key);
            }
        }
        CustomModelData modelData = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        return modelData == null ? "default" : "model:" + modelData.value();
    }

    private void restoreContainer(int slot, ItemStack ingredient) {
        Item item = ingredient.getItem();
        if (!item.hasCraftingRemainingItem(ingredient)) {
            return;
        }
        ItemStack container = item.getCraftingRemainingItem(ingredient);
        if (container.isEmpty()) {
            return;
        }
        if (container.isDamageableItem() && container.getDamageValue() > container.getMaxDamage()) {
            return;
        }
        this.items.set(slot, container);
    }

    private static List<String> itemTags(ItemStack stack) {
        return BuiltInRegistries.ITEM.getTags()
                .filter(entry -> stack.is(entry.getFirst()))
                .map(entry -> entry.getFirst().location().toString())
                .sorted()
                .toList();
    }

    private static boolean tagPathMatches(String tag, String prefix) {
        ResourceLocation location = ResourceLocation.tryParse(tag);
        return location != null && location.getPath().toLowerCase(java.util.Locale.ROOT).startsWith(prefix);
    }

    private boolean canPlaceInput(int slot, ItemStack stack) {
        if (slot < INPUT_START || slot > INPUT_END || stack.isEmpty()
                || (stack.getCount() > 1 && stack.hasCraftingRemainingItem())) {
            return false;
        }
        int filterIndex = slot - INPUT_START;
        ItemStack filter = this.items.get(filterIndex);
        if (filter.isEmpty() || this.modes[filterIndex] == null || this.modes[filterIndex].isEmpty()) {
            return false;
        }
        ItemStack existing = this.items.get(slot);
        if (existing.getCount() + stack.getCount() > 4 || stack.getCount() > 4) {
            return false;
        }
        List<Integer> validSlots = new ArrayList<>();
        for (int index = 0; index < FILTER_SLOTS; index++) {
            ItemStack candidate = this.items.get(index);
            String mode = this.modes[index];
            if (!candidate.isEmpty() && mode != null && !mode.isEmpty() && filterMatches(candidate, mode, stack)) {
                validSlots.add(index + INPUT_START);
                if (index + INPUT_START == slot && this.items.get(slot).isEmpty()) {
                    return true;
                }
            }
        }
        if (!validSlots.contains(slot) || existing.isEmpty()) {
            return false;
        }
        int size = existing.getCount();
        for (int validSlot : validSlots) {
            ItemStack candidate = this.items.get(validSlot);
            if (candidate.isEmpty()) {
                return false;
            }
            if (!ItemStack.isSameItemSameComponents(candidate, stack)) {
                continue;
            }
            if (candidate.getCount() < size) {
                return false;
            }
        }
        return !stack.hasCraftingRemainingItem();
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public long energyCapacity() {
        return MAX_ENERGY;
    }

    @Override
    public long energyDemandPerTick() {
        return ENERGY_PER_TICK;
    }

    @Override
    public int outputStart() {
        return OUTPUT_SLOT;
    }

    @Override
    public int processTime() {
        return PROCESS_TIME;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == BATTERY_SLOT) {
            return BatteryPackItem.isBattery(stack);
        }
        if (slot <= FILTER_SLOTS - 1) {
            return true;
        }
        return canPlaceInput(slot, stack);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{10, 11, 12, 13, 14, 15, 16, 17, 18, 19};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        if (slot == OUTPUT_SLOT) {
            return true;
        }
        if (slot >= INPUT_START && slot <= INPUT_END) {
            ItemStack filter = this.items.get(slot - INPUT_START);
            String mode = this.modes[slot - INPUT_START];
            return filter.isEmpty() || mode == null || mode.isEmpty()
                    || !filterMatches(filter, mode, stack);
        }
        return false;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new AutocrafterMenu(containerId, inventory, this);
    }

    @Override
    protected int getMenuData(int index) {
        return switch (index) {
            case 9 -> this.recipeIndex;
            case 10 -> this.recipeCount;
            default -> super.getMenuData(index);
        };
    }

    @Override
    protected void setMenuData(int index, int value) {
        // The recipe selector is server-authoritative; the menu only reads it.
        if (index != 9 && index != 10) {
            super.setMenuData(index, value);
        }
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        // 1.7.10 never spilled the nine template filters.
        for (int slot = INPUT_START; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                net.minecraft.world.level.block.Block.popResource(level, pos, stack);
            }
        }
        this.items.clear();
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("autocrafter_recipe_index", this.recipeIndex);
        tag.putInt("autocrafter_recipe_count", this.recipeCount);
        for (int slot = 0; slot < this.modes.length; slot++) {
            if (this.modes[slot] != null && !this.modes[slot].isEmpty()) {
                tag.putString("autocrafter_mode_" + slot, this.modes[slot]);
            }
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.recipeIndex = Math.max(0, tag.getInt("autocrafter_recipe_index"));
        this.recipeCount = Math.max(0, tag.getInt("autocrafter_recipe_count"));
        for (int slot = 0; slot < this.modes.length; slot++) {
            this.modes[slot] = tag.contains("autocrafter_mode_" + slot)
                    ? tag.getString("autocrafter_mode_" + slot) : "";
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }
}
