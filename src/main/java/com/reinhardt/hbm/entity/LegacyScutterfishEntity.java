package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** Exact gameplay counterpart of 1.7.10 EntityScutterfish. */
public final class LegacyScutterfishEntity extends LegacyCelestialFishEntity {
    public LegacyScutterfishEntity(EntityType<? extends LegacyScutterfishEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected float watchDistance() {
        return 6.0F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        dropWaterMobItem(level, HbmItems.SCUTTERTAIL.get());
    }
}
