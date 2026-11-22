package com.reinhardt.hbm.dyson;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Advances the one star-level Dyson trait once, never once per planet. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class DysonSwarmEvents {
    private DysonSwarmEvents() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            DysonSwarmSavedData.get(level).attenuate();
        }
    }
}
