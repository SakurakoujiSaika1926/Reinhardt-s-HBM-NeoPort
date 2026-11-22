package com.reinhardt.hbm.item;

import com.reinhardt.hbm.foundry.FoundryMaterial;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;
import java.util.Set;

/** The legacy autogen nugget, for the exact source materials with NUGGET forms. */
public final class RawMaterialNuggetItem extends LegacyVariantItem {
    private static final Set<String> DEDICATED_NUGGET_VARIANTS = Set.of("nickel", "zinc", "gallium");
    private static final List<String> MATERIAL_IDS = List.of(
            "titanium", "copper", "tungsten", "aluminium", "boron", "sodium",
            "strontium", "lithium", "nickel", "gallium", "zinc", "gaas"
    );

    public RawMaterialNuggetItem(Properties properties) {
        super(properties, "nugget_raw", variants(MATERIAL_IDS.toArray(String[]::new)), false);
    }

    @Override
    public Component getName(ItemStack stack) {
        FoundryMaterial material = FoundryMaterial.byName(variant(stack).id()).orElse(null);
        Component materialName = material == null
                ? Component.literal(variant(stack).id())
                : Component.translatable(material.translationKey());
        return Component.translatable("item.reinhardtshbm.nugget_raw", materialName);
    }

    @Override
    public void addCreativeVariants(CreativeModeTab.Output output) {
        // Retain the legacy variants for old stacks, but expose only the
        // dedicated material items in the creative tab for these three metals.
        for (Variant variant : variants()) {
            if (!DEDICATED_NUGGET_VARIANTS.contains(variant.id())) {
                output.accept(stackFor(this, variant.id()));
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // The legacy ItemAutogen nugget had no generic base-item tooltip. The
        // material name is already part of the displayed stack name.
    }

    public String hazardPath(ItemStack stack) {
        return "nugget_" + variant(stack).id();
    }

    public static int tint(ItemStack stack, int tintIndex) {
        if (tintIndex != 0 || !(stack.getItem() instanceof RawMaterialNuggetItem item)) {
            return 0xFFFFFFFF;
        }
        return FoundryMaterial.byName(item.variant(stack).id())
                .map(material -> 0xFF000000 | material.moltenColor())
                .orElse(0xFFFFFFFF);
    }
}
