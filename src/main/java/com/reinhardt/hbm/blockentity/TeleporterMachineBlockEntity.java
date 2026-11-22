package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.RelativeMovement;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Set;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineTeleporter}: a charged pad that
 * sends every entity standing on it to a linked target, spending 1,000,000 HE
 * per teleport and asking the network for the whole remaining buffer.
 */
public final class TeleporterMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_teleporter";
    public static final long MAX_ENERGY = 1_500_000L;
    public static final long TELEPORT_COST = 1_000_000L;
    private static final String DEFAULT_DIMENSION = "minecraft:overworld";
    private static final DustParticleOptions CHARGED_PAD_PARTICLE =
            new DustParticleOptions(new Vector3f(0.4F, 0.8F, 1.0F), 1.0F);

    private int targetX = -1;
    private int targetY = -1;
    private int targetZ = -1;
    private String targetDimension = DEFAULT_DIMENSION;

    public TeleporterMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.TELEPORTER_MACHINE.get(), pos, state, 0);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TeleporterMachineBlockEntity teleporter) {
        if (level.isClientSide) {
            teleporter.tickClient();
            return;
        }
        teleporter.tickServer(level);
    }

    private void tickServer(Level level) {
        // TileEntityMachineTeleporter sent its complete target/power state every 15 ticks.
        if (level.getGameTime() % 15L == 0L) {
            setChangedAndSync();
        }
        if (this.targetY < 0 || this.energy < TELEPORT_COST) {
            return;
        }
        AABB pad = new AABB(this.worldPosition.getX() + 0.25D, this.worldPosition.getY(),
                this.worldPosition.getZ() + 0.25D,
                this.worldPosition.getX() + 0.75D, this.worldPosition.getY() + 2.0D,
                this.worldPosition.getZ() + 0.75D);
        for (Entity entity : level.getEntities((Entity) null, pad, Entity::isAlive)) {
            teleportEntity(level, entity);
        }
    }

    /** Direct port of TileEntityMachineTeleporter's charged-pad red-dust effect. */
    private void tickClient() {
        if (this.targetY == -1 || this.energy < TELEPORT_COST || this.level == null) {
            return;
        }
        double x = this.worldPosition.getX() + 0.5D + this.level.random.nextGaussian() * 0.25D;
        double y = this.worldPosition.getY() + 1.0D + this.level.random.nextDouble() * 2.0D;
        double z = this.worldPosition.getZ() + 0.5D + this.level.random.nextGaussian() * 0.25D;
        this.level.addParticle(CHARGED_PAD_PARTICLE, x, y, z, 0.0D, 0.0D, 0.0D);
    }

    private void teleportEntity(Level source, Entity entity) {
        if (this.energy < TELEPORT_COST) {
            return;
        }
        ServerLevel destination = targetLevel(source);
        if (destination == null) {
            return;
        }
        source.playSound(null, this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.5D,
                this.worldPosition.getZ() + 0.5D, SoundEvents.ENDERMAN_TELEPORT, SoundSource.BLOCKS, 1.0F, 1.0F);
        double x = this.targetX + 0.5D;
        double y = this.targetY + 1.5D + entity.getBbHeight() * 0.5D;
        double z = this.targetZ + 0.5D;
        if (entity instanceof ServerPlayer player) {
            player.teleportTo(destination, x, y, z, player.getYRot(), player.getXRot());
        } else if (destination == source) {
            entity.teleportTo(x, y, z);
        } else {
            entity.teleportTo(destination, x, y, z, Set.<RelativeMovement>of(), entity.getYRot(), entity.getXRot());
        }
        source.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.BLOCKS, 1.0F, 1.0F);
        this.energy -= TELEPORT_COST;
        setChanged();
    }

    @Nullable
    private ServerLevel targetLevel(Level source) {
        if (!(source instanceof ServerLevel serverLevel)) {
            return null;
        }
        ResourceLocation id = ResourceLocation.tryParse(this.targetDimension);
        if (id == null) {
            return null;
        }
        return serverLevel.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, id));
    }

    public void setTeleporterTarget(BlockPos target, ResourceKey<Level> dimension) {
        this.targetX = target.getX();
        this.targetY = target.getY();
        this.targetZ = target.getZ();
        this.targetDimension = dimension.location().toString();
        setChangedAndSync();
    }

    public boolean hasTeleporterTarget() {
        return this.targetY >= 0;
    }

    public int teleporterTargetX() {
        return this.targetX;
    }

    public int teleporterTargetY() {
        return this.targetY;
    }

    public int teleporterTargetZ() {
        return this.targetZ;
    }

    public int teleporterLegacyDimensionId() {
        return switch (this.targetDimension) {
            case "minecraft:the_nether" -> -1;
            case "minecraft:the_end" -> 1;
            default -> 0;
        };
    }

    private void setTeleporterDimensionId(int dimensionId) {
        this.targetDimension = switch (dimensionId) {
            case -1 -> "minecraft:the_nether";
            case 1 -> "minecraft:the_end";
            default -> DEFAULT_DIMENSION;
        };
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public boolean hasMenu() {
        // TileEntityMachineTeleporter has no GUI and no inventory.
        return false;
    }

    @Override
    public long energyCapacity() {
        return MAX_ENERGY;
    }

    @Override
    public int outputStart() {
        return 0;
    }

    @Override
    public long getRequestedInput() {
        // The old tile asks the network for its whole remaining buffer.
        long capacity = energyCapacity();
        return this.energy >= capacity ? 0L : capacity - this.energy;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("energy", this.energy);
        tag.putInt("teleporter_target_x", this.targetX);
        tag.putInt("teleporter_target_y", this.targetY);
        tag.putInt("teleporter_target_z", this.targetZ);
        tag.putString("teleporter_target_dimension", this.targetDimension);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.energy = Math.max(0L, tag.getLong("energy"));
        this.targetX = tag.contains("teleporter_target_x") ? tag.getInt("teleporter_target_x") : -1;
        this.targetY = tag.contains("teleporter_target_y") ? tag.getInt("teleporter_target_y") : -1;
        this.targetZ = tag.contains("teleporter_target_z") ? tag.getInt("teleporter_target_z") : -1;
        this.targetDimension = tag.contains("teleporter_target_dimension")
                ? tag.getString("teleporter_target_dimension") : DEFAULT_DIMENSION;
    }
}
