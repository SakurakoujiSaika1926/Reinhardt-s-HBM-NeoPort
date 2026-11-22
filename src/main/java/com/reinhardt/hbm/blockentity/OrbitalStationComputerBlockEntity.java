package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.menu.OrbitalStationComputerMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationTravelController;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/** Exact one-slot state and station-control behavior of TileEntityOrbitalStationComputer. */
public final class OrbitalStationComputerBlockEntity extends BlockEntity implements MenuProvider {
    private ItemStack drive = ItemStack.EMPTY;
    private String stationName = "";
    private boolean gravityEnabled = true;
    private OrbitalStationSavedData.StationState stationState = OrbitalStationSavedData.StationState.ORBIT;
    private boolean hasEngines;

    public OrbitalStationComputerBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ORBITAL_STATION_COMPUTER.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OrbitalStationComputerBlockEntity computer) {
        if (!(level instanceof ServerLevel serverLevel)
                || !OrbitalStationPortBlockEntity.isInOrbit(level)) return;
        OrbitalStationSavedData.Station station = OrbitalStationSavedData.get(serverLevel).stationAt(pos.getX(), pos.getZ());
        if (station == null) return;
        boolean engines = OrbitalStationTravelController.hasEngines(serverLevel, station);
        if (!computer.stationName.equals(station.name())
                || computer.gravityEnabled != (station.gravityMultiplier() > 0.0F)
                || computer.stationState != station.state()
                || computer.hasEngines != engines) {
            computer.stationName = station.name();
            computer.gravityEnabled = station.gravityMultiplier() > 0.0F;
            computer.stationState = station.state();
            computer.hasEngines = engines;
            computer.sync();
        }
    }

    public boolean hasDrive() { return !drive.isEmpty(); }
    public ItemStack drive() { return drive.copy(); }
    public String stationName() { return stationName; }
    public boolean gravityEnabled() { return gravityEnabled; }
    public OrbitalStationSavedData.StationState stationState() { return stationState; }
    public boolean hasEngines() { return hasEngines; }

    /** Source TileEntityOrbitalStationComputer#travelTo. */
    public OrbitalStationTravelController.TravelResult travelTo(
            OrbitalStationSavedData.CelestialBodyId target, ItemStack insertedDrive) {
        if (!(level instanceof ServerLevel serverLevel)) return OrbitalStationTravelController.TravelResult.ALREADY_TRAVELLING;
        OrbitalStationSavedData data = OrbitalStationSavedData.get(serverLevel);
        OrbitalStationSavedData.Station station = data.stationAt(worldPosition.getX(), worldPosition.getZ());
        if (station == null || station.orbiting() == target) return OrbitalStationTravelController.TravelResult.SAME_BODY;
        OrbitalStationTravelController.TravelResult result = OrbitalStationTravelController.beginTravel(serverLevel, station, target);
        if (result == OrbitalStationTravelController.TravelResult.STARTED) {
            this.drive = insertedDrive.copyWithCount(1);
            this.stationName = station.name();
            this.gravityEnabled = station.gravityMultiplier() > 0.0F;
            this.stationState = station.state();
            this.hasEngines = true;
            sync();
        }
        return result;
    }

    public boolean isTravelling() {
        if (!(level instanceof ServerLevel serverLevel)) return stationState != OrbitalStationSavedData.StationState.ORBIT;
        OrbitalStationSavedData.Station station = OrbitalStationSavedData.get(serverLevel)
                .stationAt(worldPosition.getX(), worldPosition.getZ());
        return station != null && station.state() != OrbitalStationSavedData.StationState.ORBIT;
    }

    /** Old IControlReceiver "name" branch. */
    public void setStationName(String name) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        OrbitalStationSavedData.Station station = OrbitalStationSavedData.get(serverLevel)
                .stationAt(worldPosition.getX(), worldPosition.getZ());
        if (station == null) return;
        station.setName(name);
        stationName = station.name();
        OrbitalStationSavedData.get(serverLevel).setDirty();
        sync();
    }

    /** Old IControlReceiver "gravity" branch: this is intentionally binary, 1 or 0. */
    public void setGravityEnabled(boolean enabled) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        OrbitalStationSavedData.Station station = OrbitalStationSavedData.get(serverLevel)
                .stationAt(worldPosition.getX(), worldPosition.getZ());
        if (station == null) return;
        station.setGravityMultiplier(enabled ? 1.0F : 0.0F);
        gravityEnabled = enabled;
        OrbitalStationSavedData.get(serverLevel).setDirty();
        sync();
    }

    public ItemStack removeDrive() {
        ItemStack result = drive;
        drive = ItemStack.EMPTY;
        sync();
        return result;
    }

    public ItemStack takeDriveForBreak() {
        ItemStack result = drive;
        drive = ItemStack.EMPTY;
        return result;
    }

    @Override public Component getDisplayName() { return Component.translatable("container.orbitalStationComputer"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new OrbitalStationComputerMenu(id, inventory, this);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Drive", drive.saveOptional(registries));
        tag.putString("stationName", stationName);
        tag.putBoolean("gravity", gravityEnabled);
        tag.putInt("stationState", stationState.ordinal());
        tag.putBoolean("hasEngines", hasEngines);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        drive = ItemStack.parseOptional(registries, tag.getCompound("Drive"));
        stationName = tag.getString("stationName");
        gravityEnabled = !tag.contains("gravity") || tag.getBoolean("gravity");
        int rawState = tag.getInt("stationState");
        stationState = rawState >= 0 && rawState < OrbitalStationSavedData.StationState.values().length
                ? OrbitalStationSavedData.StationState.values()[rawState]
                : OrbitalStationSavedData.StationState.ORBIT;
        hasEngines = tag.getBoolean("hasEngines");
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }
}
