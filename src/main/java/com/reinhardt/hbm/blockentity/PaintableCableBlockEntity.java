package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.util.SettingsCopiable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Saved paint and port-display state for the original paintable red-copper cable. */
public final class PaintableCableBlockEntity extends BlockEntity implements SettingsCopiable {
    private static final String PAINT_BLOCK = "PaintBlock";
    private static final String PAINT_STATE = "PaintState";
    private static final String PORT_VISIBLE = "PortVisible";

    @Nullable
    private BlockState paintState;
    private boolean portVisible = true;

    public PaintableCableBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.PAINTABLE_CABLE.get(), pos, state);
    }

    @Nullable
    public BlockState paintState() {
        return this.paintState;
    }

    public boolean portVisible() {
        return this.portVisible;
    }

    public void setPaintState(@Nullable BlockState state) {
        this.paintState = state;
        sync();
    }

    public void togglePortVisible() {
        this.portVisible = !this.portVisible;
        sync();
    }

    @Override
    public CompoundTag getSettings(Level level, BlockPos pos) {
        CompoundTag tag = new CompoundTag();
        if (this.paintState != null) {
            tag.put(PAINT_STATE, NbtUtils.writeBlockState(this.paintState));
        }
        tag.putBoolean(PORT_VISIBLE, this.portVisible);
        return tag;
    }

    @Override
    public void pasteSettings(CompoundTag settings, int index, Level level, Player player, BlockPos pos) {
        this.paintState = readPaintState(settings, level.registryAccess());
        this.portVisible = !settings.contains(PORT_VISIBLE) || settings.getBoolean(PORT_VISIBLE);
        sync();
    }

    @Override
    public List<net.minecraft.network.chat.Component> settingsInfo(Level level, BlockPos pos, CompoundTag settings) {
        BlockState state = readPaintState(settings, level.registryAccess());
        return state == null ? List.of() : List.of(state.getBlock().getName());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.paintState != null) {
            tag.put(PAINT_STATE, NbtUtils.writeBlockState(this.paintState));
        }
        tag.putBoolean(PORT_VISIBLE, this.portVisible);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.paintState = readPaintState(tag, registries);
        this.portVisible = !tag.contains(PORT_VISIBLE) || tag.getBoolean(PORT_VISIBLE);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void sync() {
        setChanged();
        if (this.level != null) {
            com.reinhardt.hbm.block.EnergyCableBlock.refreshConnections(this.level, this.worldPosition);
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    private static BlockState readPaintState(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains(PAINT_STATE)) {
            return NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), tag.getCompound(PAINT_STATE));
        }
        if (tag.contains(PAINT_BLOCK)) {
            ResourceLocation id = ResourceLocation.tryParse(tag.getString(PAINT_BLOCK));
            Block block = id == null ? null : BuiltInRegistries.BLOCK.getOptional(id).orElse(null);
            return block == null ? null : block.defaultBlockState();
        }
        return null;
    }
}
