package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Optional;

/** Shared ray and impact path for source beam attacks performed by hitscan bullets. */
final class LegacyEntityBeamAttack {
    private LegacyEntityBeamAttack() {
    }

    static void fire(ServerLevel level, Entity owner, Vec3 origin, Vec3 destination,
                     double range, float damage, boolean incendiary) {
        Vec3 delta = destination.subtract(origin);
        if (delta.lengthSqr() < 1.0E-8D) return;
        Vec3 end = origin.add(delta.normalize().scale(range));
        HitResult block = level.clip(new ClipContext(origin, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        Vec3 impact = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        Vec3 entityClipEnd = impact;
        AABB bounds = new AABB(origin, impact).inflate(1.0D);
        Optional<Hit> entityHit = level.getEntities(owner, bounds, Entity::isAlive).stream()
                .filter(Entity::isPickable)
                .map(entity -> entity.getBoundingBox().inflate(0.3D).clip(origin, entityClipEnd)
                        .map(point -> new Hit(entity, point)))
                .flatMap(Optional::stream)
                .min(Comparator.comparingDouble(hit -> origin.distanceToSqr(hit.point())));
        if (entityHit.isPresent()) {
            Entity target = entityHit.get().entity();
            if (target.hurt(level.damageSources().indirectMagic(owner, owner), damage) && incendiary) {
                target.setRemainingFireTicks(100);
            }
            impact = entityHit.get().point();
        }

        int particles = Math.max(1, (int) (origin.distanceTo(impact) / 2.0D));
        for (int index = 0; index <= particles; index++) {
            Vec3 point = origin.lerp(impact, index / (double) particles);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, point.x, point.y, point.z,
                    1, 0.02D, 0.02D, 0.02D, 0.0D);
        }
        if (owner instanceof LivingEntity living) {
            living.playSound(HbmSoundEvents.ENTITY_UFO_BEAM.get(), 2.0F, 1.0F);
        } else {
            level.playSound(null, origin.x, origin.y, origin.z, HbmSoundEvents.ENTITY_UFO_BEAM.get(),
                    SoundSource.HOSTILE, 2.0F, 1.0F);
        }
    }

    private record Hit(Entity entity, Vec3 point) {
    }
}
