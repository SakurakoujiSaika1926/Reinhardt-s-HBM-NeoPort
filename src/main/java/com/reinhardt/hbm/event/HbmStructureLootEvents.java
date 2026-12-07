package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.loot.HbmLootTables;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 在世界生成结束后、区块已完整加载时补齐 HBM 结构容器的战利品。 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class HbmStructureLootEvents {
    private HbmStructureLootEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        HbmLootTables.tickPendingFills(event.getServer());
    }
}
