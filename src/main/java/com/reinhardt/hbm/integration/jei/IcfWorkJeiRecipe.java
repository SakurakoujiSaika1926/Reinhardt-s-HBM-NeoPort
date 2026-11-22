package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.item.IcfPelletItem;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Dynamic ICF core operation: any valid fuel pair is irradiated into a depleted pellet. */
public record IcfWorkJeiRecipe(List<ItemStack> fuelPellets, ItemStack depletedPellet) {
    public static IcfWorkJeiRecipe create() {
        List<ItemStack> variants = new ArrayList<>();
        IcfPelletItem.Fuel[] fuels = IcfPelletItem.Fuel.values();
        for (int first = 0; first < fuels.length; first++) {
            for (int second = first + 1; second < fuels.length; second++) {
                variants.add(IcfPelletItem.setup(fuels[first], fuels[second], false));
                variants.add(IcfPelletItem.setup(fuels[first], fuels[second], true));
            }
        }
        return new IcfWorkJeiRecipe(List.copyOf(variants), new ItemStack(HbmItems.ICF_PELLET_DEPLETED.get()));
    }
}
