package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.item.BedrockOreBaseItem;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.CelestialBedrockOres;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Exact JEI representation of 1.7.10's fixed Ore Slopper process. */
public record OreSlopperJeiRecipe(
        HbmFluidDefinition water,
        ItemStack bedrockOreBase,
        List<ItemStack> oreOutputs,
        HbmFluidDefinition slop
) {
    private static final int FLUID_AMOUNT = 1_000;

    public static List<OreSlopperJeiRecipe> createAll() {
        return java.util.Arrays.stream(CelestialBedrockOres.Body.values())
                .map(OreSlopperJeiRecipe::create)
                .toList();
    }

    private static OreSlopperJeiRecipe create(CelestialBedrockOres.Body body) {
        List<ItemStack> oreOutputs = body == CelestialBedrockOres.Body.KERBIN
                ? java.util.Arrays.stream(BedrockOreItem.Type.values())
                        .map(type -> BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW,
                                BedrockOreItem.Grade.BASE, type))
                        .toList()
                : CelestialBedrockOres.definitions(body).stream()
                        .map(type -> BedrockOreItem.stackFor(HbmItems.BEDROCK_ORE_NEW,
                                BedrockOreItem.Grade.BASE, type))
                        .toList();
        return new OreSlopperJeiRecipe(
                HbmFluids.byName("water").orElse(HbmFluids.none()),
                // This item carries its extracted deposit composition in
                // CustomData. A naked stack remains a valid 1.7.10 input,
                // but its missing fraction values are all zero.
                BedrockOreBaseItem.previewStack(HbmItems.BEDROCK_ORE_BASE, body),
                oreOutputs,
                HbmFluids.byName("slop").orElse(HbmFluids.none())
        );
    }

    public int fluidAmount() {
        return FLUID_AMOUNT;
    }
}
