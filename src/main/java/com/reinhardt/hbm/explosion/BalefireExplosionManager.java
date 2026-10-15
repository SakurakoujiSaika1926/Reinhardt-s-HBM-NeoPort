package com.reinhardt.hbm.explosion;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Entry point for the persistent 1.7.10 Balefire terrain algorithm. */
public final class BalefireExplosionManager {
    private BalefireExplosionManager() {
    }

    public static void schedule(ServerLevel level, BlockPos center, int radius) {
        schedule(level, center, center.getCenter(), center.getCenter(), radius);
    }

    public static void schedule(ServerLevel level, Vec3 effectCenter, Vec3 torexCenter, int radius) {
        schedule(level, BlockPos.containing(effectCenter), effectCenter, torexCenter, radius);
    }

    private static void schedule(ServerLevel level, BlockPos terrainCenter, Vec3 effectCenter,
                                 Vec3 torexCenter, int radius) {
        int safeRadius = Math.max(1, radius);
        NukeExplosionManager.beginBalefireDetonation(level, effectCenter, torexCenter, safeRadius);
        LegacySpecialNukeExplosionData.schedule(
                level, terrainCenter, effectCenter, safeRadius, LegacySpecialNukeExplosionData.Mode.BALEFIRE);
    }
}
