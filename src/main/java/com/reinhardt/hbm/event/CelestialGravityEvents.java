package com.reinhardt.hbm.event;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.atmosphere.AtmosphereManager;
import com.reinhardt.hbm.network.OrbitalStationClientGravity;
import com.reinhardt.hbm.network.OrbitalStationGravityPayload;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The 1.7.10 celestial gravity rules, moved from ModEventHandler's
 * LivingUpdate/LivingFall hooks without changing their numerical constants.
 *
 * <p>EntityTickEvent.Post is the modern equivalent of that update point: the
 * entity has already applied vanilla gravity and drag, so the old correction
 * first divides out that drag, applies its intended gravity, and reapplies it.
 * The handler runs on both logical sides, as the old handler did.</p>
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID)
public final class CelestialGravityEvents {
    private static final Map<UUID, OrbitGravitySnapshot> LAST_SENT_ORBIT_GRAVITY = new HashMap<>();

    private CelestialGravityEvents() {
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity living)
                || isFlying(living)
                || living instanceof FlyingMob) {
            return;
        }

        if (living instanceof ServerPlayer player) {
            syncOrbitGravity(player);
        }
        float gravity = gravityFor(living);
        Vec3 motion = living.getDeltaMovement();
        double vertical = motion.y;

        // Literal 1.7.10 ModEventHandler#onLivingUpdate branches.
        if (gravity == 0.0F) {
            vertical /= 0.98F;
            vertical += LegacySolarSystem.STANDARD_GRAVITY / 20.0F;

            if (living instanceof Player player) {
                if (player.isShiftKeyDown()) {
                    vertical -= 0.01F;
                }
                // Modern dedicated servers do not retain Player#isJumping as
                // a public field.  A positive post-travel velocity is the
                // synchronized result of exactly that input; it also keeps
                // the legacy client/server zero-g impulse symmetric.
                if (motion.y > 0.0D) {
                    vertical += 0.01F;
                }
            } else if (living instanceof Chicken) {
                vertical = 0.0D;
            }

            vertical *= 0.91F;
        } else if (!living.isInWater()
                && living.tickCount > 20
                && (gravity < 1.5F || gravity > 1.7F)) {
            // Like the old code, gravity under 0.2 is only clamped for this
            // non-zero branch; true orbit vacuum remains true zero-G.
            if (gravity < 0.2F) {
                gravity = 0.2F;
            }

            if ((gravity < 1.5F || vertical < 0.0D) && !(living instanceof Chicken)) {
                vertical /= 0.98F;
                vertical += LegacySolarSystem.STANDARD_GRAVITY / 20.0F;
                vertical -= gravity / 20.0F;
                vertical *= 0.98F;
            }
        }

        living.setDeltaMovement(motion.x, vertical, motion.z);
    }

    /** Must run before the old FSB landing implementation consumes the distance. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLivingFall(LivingFallEvent event) {
        float gravity = gravityFor(event.getEntity());
        if (gravity < 0.3F) {
            event.setDistance(0.0F);
        } else if (gravity < 1.5F) {
            event.setDistance(event.getDistance() * gravity / LegacySolarSystem.STANDARD_GRAVITY);
        }
    }

    /**
     * Exact CelestialBody#getGravity policy for the currently landable bodies.
     * In the orbital dimension the old {@code HbmLivingProps#gravity} returned
     * normal gravity precisely when {@code getAtmosphere(...)} found a sealed
     * bubble.  Outside that bubble it remained true zero-G.
     */
    public static float gravityFor(LivingEntity entity) {
        if (entity instanceof WaterAnimal) {
            return LegacySolarSystem.STANDARD_GRAVITY;
        }

        if (CelestialDimensionEnvironment.forLevel(entity.level())
                .filter(environment -> environment == CelestialDimensionEnvironment.ORBIT)
                .isPresent()) {
            BlockPos position = BlockPos.containing(entity.getX(), entity.getEyeY(), entity.getZ());
            if (entity.level() instanceof ServerLevel serverLevel) {
                return orbitGravity(serverLevel, position).gravity();
            }
            // The old orbital-station sync carried gravityMultiplier.  Do not
            // infer normal gravity solely from a local pressurized room: an
            // active station can deliberately disable artificial gravity.
            return entity instanceof Player ? OrbitalStationClientGravity.gravityAt(position) : 0.0F;
        }

        return LegacySolarSystem.forLevel(entity.level())
                .map(LegacySolarSystem.BodyProfile::entityGravity)
                .orElse(LegacySolarSystem.STANDARD_GRAVITY);
    }

    private static boolean isFlying(LivingEntity entity) {
        return entity instanceof Player player && player.getAbilities().flying;
    }

    private static OrbitGravitySnapshot orbitGravity(ServerLevel level, BlockPos pos) {
        OrbitalStationSavedData.StationKey key = OrbitalStationSavedData.StationKey
                .fromBlockPosition(pos.getX(), pos.getZ());
        OrbitalStationSavedData.Station station = OrbitalStationSavedData.get(level).stationAt(pos.getX(), pos.getZ());
        float configuredGravity = station == null
                ? 0.0F
                : LegacySolarSystem.STANDARD_GRAVITY * station.gravityMultiplier();
        boolean active = station != null
                && station.hasStation()
                && AtmosphereManager.hasAtmosphereBlob(level, pos)
                // CelestialBody#getGravity tests the final acceleration, not
                // the multiplier itself.  The current console is binary, but
                // legacy saves may still contain a fractional multiplier.
                && configuredGravity >= 0.2F;
        float gravity = active ? configuredGravity : 0.0F;
        return new OrbitGravitySnapshot(key.gridX(), key.gridZ(), active, gravity, station == null ? 0.0F : station.gravityMultiplier());
    }

    private static void syncOrbitGravity(ServerPlayer player) {
        if (CelestialDimensionEnvironment.forLevel(player.level())
                .filter(environment -> environment == CelestialDimensionEnvironment.ORBIT)
                .isEmpty()) {
            LAST_SENT_ORBIT_GRAVITY.remove(player.getUUID());
            return;
        }
        OrbitGravitySnapshot next = orbitGravity(player.serverLevel(),
                BlockPos.containing(player.getX(), player.getEyeY(), player.getZ()));
        OrbitGravitySnapshot previous = LAST_SENT_ORBIT_GRAVITY.put(player.getUUID(), next);
        if (!next.equals(previous)) {
            PacketDistributor.sendToPlayer(player, new OrbitalStationGravityPayload(
                    next.gridX, next.gridZ, next.active, next.gravityMultiplier));
        }
    }

    private record OrbitGravitySnapshot(int gridX, int gridZ, boolean active, float gravity, float gravityMultiplier) {
    }
}
