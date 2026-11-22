package com.reinhardt.hbm.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;

/** Direct legacy creeper-base port for EntityCreeperFlesh. */
public final class LegacyFleshCreeperEntity extends LegacyCreeperEntity {
    public LegacyFleshCreeperEntity(EntityType<? extends LegacyFleshCreeperEntity> type, Level level) {
        super(type, level, Kind.FLESH);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createAttributes(20.0D, 0.25D);
    }
}
