package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.menu.ForcefieldMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityForceField}: a spherical entity
 * barrier. Two upgrade slots scale radius and shield health, and every entity
 * crossing the sphere is pushed back and damages the emitter.
 */
public final class ForcefieldMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_forcefield";
    public static final int SLOT_COUNT = 3;
    public static final int SLOT_BATTERY = 0;
    public static final int SLOT_RADIUS_UPGRADE = 1;
    public static final int SLOT_HEALTH_UPGRADE = 2;

    private int health = 100;
    private int maxHealth = 100;
    private int radius = 16;
    private int powerConsumption;
    private int color = 0x0000FF;
    private boolean on;
    private int cooldown;
    private int blink;
    private volatile ForcefieldRenderSnapshot renderSnapshot;
    private final List<Entity> outside = new ArrayList<>();
    private final List<Entity> inside = new ArrayList<>();

    public ForcefieldMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.FORCEFIELD_MACHINE.get(), pos, state, SLOT_COUNT);
        this.renderSnapshot = buildRenderSnapshot();
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ForcefieldMachineBlockEntity forcefield) {
        if (level.isClientSide) {
            return;
        }
        forcefield.tickServer(level);
    }

    /** Direct port of TileEntityForceField's server-side state machine. */
    private void tickServer(Level level) {
        int radiusUpgrades = upgradeCount("upgrade_radius", SLOT_RADIUS_UPGRADE);
        int healthUpgrades = upgradeCount("upgrade_health", SLOT_HEALTH_UPGRADE);
        this.radius = HbmConfig.FORCEFIELD_BASE_RADIUS.get()
                + radiusUpgrades * HbmConfig.FORCEFIELD_RADIUS_UPGRADE.get();
        this.maxHealth = 100 + healthUpgrades * HbmConfig.FORCEFIELD_SHIELD_UPGRADE.get();
        this.powerConsumption = HbmConfig.FORCEFIELD_BASE_CONSUMPTION.get()
                + radiusUpgrades * HbmConfig.FORCEFIELD_RADIUS_CONSUMPTION.get()
                + healthUpgrades * HbmConfig.FORCEFIELD_SHIELD_CONSUMPTION.get();
        this.energy = BatteryPackItem.dischargeIntoMachine(this.items.get(SLOT_BATTERY), this.energy,
                energyCapacity());

        if (this.health > this.maxHealth) {
            this.health = this.maxHealth;
        }
        if (this.blink > 0) {
            this.blink--;
            this.color = 0xFF0000;
        } else {
            this.color = 0x00FF00;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        } else if (this.health < this.maxHealth) {
            this.health += (int) ((this.maxHealth / 100)
                    * HbmConfig.FORCEFIELD_HEALTH_REGEN_MODIFIER.get());
            this.health = Math.min(this.maxHealth, this.health);
        }

        if (this.on && this.cooldown == 0 && this.health > 0 && this.energy >= this.powerConsumption) {
            applyForcefield(level, this.radius);
            this.energy -= this.powerConsumption;
        } else {
            this.outside.clear();
            this.inside.clear();
        }
        if (this.energy < this.powerConsumption) {
            this.energy = 0;
        }
        // TileEntityForceField sent its complete state every server tick. The
        // renderer and menu need the same authoritative radius/color/cooldown.
        setChangedAndSync();
    }

    private int upgradeCount(String id, int slot) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", id));
        ItemStack stack = this.items.get(slot);
        return stack.getItem() == item ? stack.getCount() : 0;
    }

    private void applyForcefield(Level level, int radius) {
        List<Entity> previousOutside = new ArrayList<>(this.outside);
        List<Entity> previousInside = new ArrayList<>(this.inside);
        this.outside.clear();
        this.inside.clear();
        Vec3 center = Vec3.atCenterOf(this.worldPosition);
        AABB scan = new AABB(
                center.x - radius - 25.0D, center.y - radius - 25.0D, center.z - radius - 25.0D,
                center.x + radius + 25.0D, center.y + radius + 25.0D, center.z + radius + 25.0D
        );
        for (Entity entity : level.getEntities((Entity) null, scan, candidate -> !(candidate instanceof Player))) {
            Vec3 position = entity.position();
            boolean outsideSphere = position.distanceToSqr(center) > (double) radius * radius;
            if (!previousOutside.contains(entity) && !previousInside.contains(entity)) {
                (outsideSphere ? this.outside : this.inside).add(entity);
                continue;
            }
            if (previousOutside.contains(entity) && !outsideSphere) {
                ejectEntity(level, entity, center, radius + 1.0D, true);
                damageForcefield(entity, forcefieldImpact(entity));
                this.outside.add(entity);
            } else if (previousInside.contains(entity) && outsideSphere) {
                ejectEntity(level, entity, center, Math.max(0.0D, radius - 1.0D), false);
                damageForcefield(entity, forcefieldImpact(entity));
                this.inside.add(entity);
            } else {
                (outsideSphere ? this.outside : this.inside).add(entity);
            }
        }
    }

    private void ejectEntity(Level level, Entity entity, Vec3 center, double distance, boolean crossingInwards) {
        // The old implementation builds a vector from the entity to the
        // emitter, places the entity on the permitted side of the sphere,
        // then nudges it by the reflected motion vector.
        Vec3 direction = center.subtract(entity.position());
        if (direction.lengthSqr() < 1.0E-6D) {
            direction = new Vec3(0.0D, 1.0D, 0.0D);
        }
        direction = direction.normalize();
        Vec3 target = center.subtract(direction.scale(distance));
        double speed = motionWithFallback(entity);
        Vec3 motion = direction.scale(crossingInwards ? -speed : speed);
        entity.setYRot(0.0F);
        entity.setXRot(0.0F);
        entity.setPos(target.x, target.y, target.z);
        entity.setDeltaMovement(motion);
        entity.setPos(entity.getX() - motion.x, entity.getY() - motion.y, entity.getZ() - motion.z);
        level.playSound(null, entity.blockPosition(), HbmSoundEvents.WEAPON_SPARK_SHOOT.get(),
                SoundSource.BLOCKS, 2.5F, 1.0F);
    }

    private int forcefieldImpact(Entity entity) {
        double mass = entity.getBbHeight() * entity.getBbWidth() * entity.getBbWidth();
        return (int) (mass * motionWithFallback(entity) * 50.0D);
    }

    private double motionWithFallback(Entity entity) {
        Vec3 current = entity.getDeltaMovement();
        // Keep the legacy fallback, including its original Y reference in the
        // X component, so zero-motion entities use the same impact estimate.
        Vec3 previous = new Vec3(entity.getX() - entity.yo, entity.getY() - entity.yo,
                entity.getZ() - entity.zo);
        double currentSpeed = current.length();
        double previousSpeed = previous.length();
        if (currentSpeed == 0.0D) {
            return previousSpeed;
        }
        if (previousSpeed == 0.0D) {
            return currentSpeed;
        }
        return Math.min(currentSpeed, previousSpeed);
    }

    private void damageForcefield(Entity entity, int amount) {
        if (amount <= 0) {
            return;
        }
        this.health -= amount;
        if (amount >= Math.max(1, this.maxHealth / 250)) {
            this.blink = 5;
        }
        if (this.health <= 0) {
            this.health = 0;
            this.cooldown = 100 + (int) (this.radius * HbmConfig.FORCEFIELD_COOLDOWN_MODIFIER.get());
        }
    }

    public void toggleForcefield() {
        this.on = !this.on;
        setChangedAndSync();
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public long energyCapacity() {
        return HbmConfig.FORCEFIELD_MAX_POWER.get();
    }

    @Override
    public int outputStart() {
        return SLOT_COUNT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_BATTERY ? BatteryPackItem.isBattery(stack) : slot == SLOT_RADIUS_UPGRADE || slot == SLOT_HEALTH_UPGRADE;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new ForcefieldMenu(containerId, inventory, this);
    }

    @Override
    protected int getMenuData(int index) {
        return switch (index) {
            case 1 -> this.health;
            case 2 -> this.maxHealth;
            case 3 -> this.radius;
            case 4 -> this.on ? 1 : 0;
            default -> super.getMenuData(index);
        };
    }

    @Override
    protected void setMenuData(int index, int value) {
        switch (index) {
            case 1 -> this.health = Math.max(0, value);
            case 2 -> this.maxHealth = Math.max(1, value);
            case 3 -> this.radius = Math.max(0, value);
            case 4 -> this.on = value != 0;
            default -> super.setMenuData(index, value);
        }
        publishRenderSnapshot(true);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        // TileEntityForceField explicitly excludes its top face.
        return List.of(
                this.worldPosition.north().immutable(),
                this.worldPosition.east().immutable(),
                this.worldPosition.south().immutable(),
                this.worldPosition.west().immutable(),
                this.worldPosition.below().immutable()
        );
    }

    // ------------------------------------------------------------------
    // Render snapshot
    // ------------------------------------------------------------------

    public boolean forcefieldRenderable() {
        return this.on && this.health > 0 && this.energy > 0L && this.cooldown == 0;
    }

    public ForcefieldRenderSnapshot renderSnapshot() {
        return this.renderSnapshot;
    }

    private void publishRenderSnapshot(boolean rebuildClientSection) {
        ForcefieldRenderSnapshot next = buildRenderSnapshot();
        ForcefieldRenderSnapshot previous = this.renderSnapshot;
        this.renderSnapshot = next;
        if (rebuildClientSection && previous != null && this.level != null && this.level.isClientSide
                && (previous.radius() != next.radius() || previous.renderable() != next.renderable())) {
            BlockState state = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private ForcefieldRenderSnapshot buildRenderSnapshot() {
        return new ForcefieldRenderSnapshot(this.radius, this.color, forcefieldRenderable());
    }

    public int forcefieldColor() {
        return this.color;
    }

    public int forcefieldRadius() {
        return this.radius;
    }

    public int forcefieldCooldown() {
        return this.cooldown;
    }

    public record ForcefieldRenderSnapshot(int radius, int color, boolean renderable) {
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("forcefield_health", this.health);
        tag.putInt("forcefield_max_health", this.maxHealth);
        tag.putInt("forcefield_radius", this.radius);
        tag.putInt("forcefield_power_consumption", this.powerConsumption);
        tag.putInt("forcefield_color", this.color);
        tag.putBoolean("forcefield_on", this.on);
        tag.putInt("forcefield_cooldown", this.cooldown);
        tag.putInt("forcefield_blink", this.blink);
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.health = Math.max(0, tag.getInt("forcefield_health"));
        this.maxHealth = Math.max(1, tag.getInt("forcefield_max_health"));
        this.radius = Math.max(0, tag.getInt("forcefield_radius"));
        this.powerConsumption = Math.max(0, tag.getInt("forcefield_power_consumption"));
        this.color = tag.contains("forcefield_color") ? tag.getInt("forcefield_color") : 0x00FF00;
        this.on = tag.getBoolean("forcefield_on");
        this.cooldown = Math.max(0, tag.getInt("forcefield_cooldown"));
        this.blink = Math.max(0, tag.getInt("forcefield_blink"));
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        publishRenderSnapshot(true);
    }
}
