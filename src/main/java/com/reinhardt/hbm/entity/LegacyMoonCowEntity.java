package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

/**
 * Direct port of 1.7.10's {@code EntityMoonCow}.
 *
 * <p>The sealed helmet is rendered client-side; the entity itself keeps the
 * source mob's deliberately quiet sound level and its leather-and-cheese
 * death table.  Radiation immunity is recorded by {@code RadiationEvents},
 * as that is where the old marker interface is represented in the modern
 * port.</p>
 */
public final class LegacyMoonCowEntity extends Cow {
    public LegacyMoonCowEntity(EntityType<? extends Cow> type, Level level) {
        super(type, level);
        // EntityMoonCow replaces EntityCow's helper with EntityMoonWalkHelper.
        this.moveControl = new MoonWalkControl(this);
    }

    @Override
    public Cow getBreedOffspring(ServerLevel level, net.minecraft.world.entity.AgeableMob partner) {
        return HbmEntityTypes.MOON_COW.get().create(level);
    }

    @Override
    public float getSoundVolume() {
        // EntityMoonCow#getSoundVolume: muffled by its glass helmet.
        return 0.1F;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        int looting = 0;
        if (getLastHurtByMob() != null && !getLastHurtByMob().getMainHandItem().isEmpty()) {
            looting = EnchantmentHelper.getItemEnchantmentLevel(
                    level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(Enchantments.LOOTING),
                    getLastHurtByMob().getMainHandItem());
        }

        // The source intentionally does not call EntityCow's drop method:
        // Moon cows never drop beef, only leather and HBM cheese.
        int leather = random.nextInt(3) + random.nextInt(1 + looting);
        for (int index = 0; index < leather; index++) {
            spawnAtLocation(Items.LEATHER);
        }
        int cheese = random.nextInt(3) + 1 + random.nextInt(1 + looting);
        for (int index = 0; index < cheese; index++) {
            spawnAtLocation(new ItemStack(HbmItems.CHEESE.get()));
        }
    }

    /** Literal modern control conversion of {@code EntityMoonWalkHelper}. */
    private static final class MoonWalkControl extends MoveControl {
        private MoonWalkControl(Mob mob) {
            super(mob);
        }

        @Override
        public void tick() {
            // Source helper always cleared movement before it considered a
            // new MOVE_TO target; it did not delegate strafe/jumping to the
            // normal cow control.
            mob.setZza(0.0F);
            if (operation != Operation.MOVE_TO) {
                return;
            }

            operation = Operation.WAIT;
            int roundedFeet = (int) Math.floor(mob.getBoundingBox().minY + 0.5D);
            double deltaX = wantedX - mob.getX();
            double deltaZ = wantedZ - mob.getZ();
            double deltaY = wantedY - roundedFeet;
            double distanceSquared = deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ;
            if (distanceSquared < 2.500000277905201E-7D) {
                return;
            }

            float yaw = (float) (Math.atan2(deltaZ, deltaX) * 180.0D / Math.PI) + 90.0F;
            mob.setYRot(rotlerp(mob.getYRot(), yaw, 30.0F));
            float speed = (float) (speedModifier * mob.getAttributeValue(Attributes.MOVEMENT_SPEED));
            mob.setSpeed(speed);
            // The negative forward component is the characteristic source
            // moon-walk: the cow faces its destination while backing into it.
            mob.setZza(-speed);
            if (deltaY > 0.0D && deltaX * deltaX + deltaZ * deltaZ < 1.0D) {
                mob.getJumpControl().jump();
            }
        }
    }
}
