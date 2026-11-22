package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.worldgen.dimension.CelestialEnvironmentSavedData;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Runs the old body-wide weather trait after each server-level tick. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class CelestialEnvironmentEvents {
    private CelestialEnvironmentEvents() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            CelestialEnvironmentSavedData.tickWeather(level, level.getServer().getTickCount());
        }
    }
}
