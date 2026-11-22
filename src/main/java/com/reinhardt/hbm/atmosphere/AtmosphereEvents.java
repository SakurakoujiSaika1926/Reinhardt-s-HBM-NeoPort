package com.reinhardt.hbm.atmosphere;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Modern event wiring for the legacy ChunkAtmosphereManager lifecycle. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class AtmosphereEvents {
    private AtmosphereEvents() {
    }

    @SubscribeEvent
    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof Level level) {
            AtmosphereManager.onLevelLoad(level);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) {
            AtmosphereManager.onLevelUnload(level);
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level level && !event.isCanceled()) {
            // WorldProviderCelestial rejected water-bucket placement below
            // 0.19 atm.  EntityPlaceEvent also covers dispenser placement and
            // is therefore the closest modern equivalent without adding a
            // second, divergent bucket-only rule.
            if (!level.isClientSide
                    && event.getPlacedBlock().is(Blocks.WATER)
                    && !AtmosphereManager.hasLiquidPressure(AtmosphereManager.atmosphereAt(level, event.getPos()))) {
                event.setCanceled(true);
                return;
            }
            AtmosphereManager.onBlockPlaced(level, event.getPos());
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!event.isCanceled()) {
            AtmosphereManager.onBlockRemoved(event.getPlayer().level(), event.getPos());
        }
    }

    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!event.getLevel().isClientSide) {
            AtmosphereManager.onExplosion(event.getLevel(), event.getAffectedBlocks());
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        AtmosphereManager.tick(event.getLevel());
    }
}
