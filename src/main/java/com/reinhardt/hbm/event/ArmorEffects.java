package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.ArmorFSBItem;
import com.reinhardt.hbm.item.EuphemiumArmorItem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server-side player armor effects. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class ArmorEffects {
    private ArmorEffects() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        ArmorFSBItem.tickBlackjackChargeFailure(player);
        ArmorFSBItem.tickFullSet(player);
        EuphemiumArmorItem.tickFullSet(player);
    }
}
