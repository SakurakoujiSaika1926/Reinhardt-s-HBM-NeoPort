package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.foundry.FoundryMaterial;
import com.reinhardt.hbm.foundry.FoundryMaterialStack;
import com.reinhardt.hbm.item.CokeBlockItem;
import com.reinhardt.hbm.item.LegacyVariantItem;
import com.reinhardt.hbm.item.ScrapsItem;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** JEI view of the legacy crucible's automatic single-material smelting routes. */
public record FoundrySmeltingJeiRecipe(ItemStack input, ItemStack output) {
    private static final List<String> LEGACY_INPUT_IDS = List.of(
            "powder_coal",
            "powder_coal_tiny",
            "lignite",
            "powder_lignite",
            "powder_lignite_tiny",
            "ingot_graphite",
            "block_graphite",
            "powder_diamond",
            "bedrock_ore_fragment_diamond"
    );

    public static List<FoundrySmeltingJeiRecipe> moltenCarbonRoutes() {
        Map<String, ItemStack> inputs = new LinkedHashMap<>();
        add(inputs, new ItemStack(Items.COAL));
        add(inputs, new ItemStack(Items.CHARCOAL));
        for (String path : LEGACY_INPUT_IDS) {
            Item item = BuiltInRegistries.ITEM.get(ReinhardtsHBM.id(path));
            if (item != Items.AIR) {
                add(inputs, new ItemStack(item));
            }
        }

        for (Item item : HbmItems.COKE_ITEMS.values().stream().map(holder -> holder.get()).toList()) {
            add(inputs, new ItemStack(item));
        }

        Item powderCoke = BuiltInRegistries.ITEM.get(ReinhardtsHBM.id("powder_coke"));
        if (powderCoke instanceof LegacyVariantItem variantItem) {
            for (String variant : List.of("coal", "lignite", "petroleum")) {
                add(inputs, LegacyVariantItem.stackFor(variantItem, variant));
            }
        }

        Item cokeBlock = HbmBlocks.BLOCK_COKE.get().asItem();
        if (cokeBlock instanceof CokeBlockItem blockItem) {
            for (CokeBlockItem.CokeType variant : CokeBlockItem.CokeType.values()) {
                add(inputs, CokeBlockItem.stackFor(blockItem, variant));
            }
        }

        List<FoundrySmeltingJeiRecipe> recipes = new ArrayList<>();
        FoundryMaterial carbon = FoundryMaterial.get("carbon");
        for (ItemStack input : inputs.values()) {
            List<FoundryMaterialStack> products = FoundryMaterial.smeltingMaterialsFromItem(input);
            if (products.size() != 1 || products.getFirst().material() != carbon) {
                continue;
            }
            recipes.add(new FoundrySmeltingJeiRecipe(
                    input.copy(),
                    ScrapsItem.create(products.getFirst(), true)
            ));
        }
        return List.copyOf(recipes);
    }

    private static void add(Map<String, ItemStack> inputs, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        String key = BuiltInRegistries.ITEM.getKey(stack.getItem()) + "|" + stack.getComponents();
        inputs.putIfAbsent(key, stack.copy());
    }
}
