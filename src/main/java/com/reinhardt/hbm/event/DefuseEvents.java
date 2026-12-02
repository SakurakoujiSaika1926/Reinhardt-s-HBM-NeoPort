package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.menu.DefuseMenu;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** 驱动拆弹终端的服务端倒计时。 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class DefuseEvents {
    private DefuseEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.containerMenu instanceof DefuseMenu menu) {
                menu.tick(player);
            }
        }
    }
}
