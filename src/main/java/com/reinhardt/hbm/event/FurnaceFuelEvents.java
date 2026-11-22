package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.util.FurnaceFuelValues;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.furnace.FurnaceFuelBurnTimeEvent;

/** Registers HBM's furnace fuel table with NeoForge's fuel lookup. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class FurnaceFuelEvents {
    private FurnaceFuelEvents() {
    }

    @SubscribeEvent
    public static void onFurnaceFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
        int burnTime = FurnaceFuelValues.burnTime(event.getItemStack());
        if (burnTime > 0) {
            event.setBurnTime(burnTime);
        }
    }
}
