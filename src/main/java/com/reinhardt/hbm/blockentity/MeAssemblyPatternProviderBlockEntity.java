package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

import javax.annotation.Nullable;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.List;

public final class MeAssemblyPatternProviderBlockEntity extends BlockEntity {
    private static final String OPTIONAL_BRIDGE_CLASS =
            "com.reinhardt.hbm.integration.ae2.Ae2MeAssemblyPatternIntegration$Ae2MeAssemblyPatternProviderBridge";
    private static final String BRIDGE_TAG = "Ae2AssemblyPatternProvider";

    private static volatile boolean warnedAboutOptionalBridge;
    @Nullable
    private MeAssemblyPatternProviderBridge bridge;
    @Nullable
    private CompoundTag pendingBridgeData;
    private boolean bridgeCreationAttempted;

    public MeAssemblyPatternProviderBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ME_ASSEMBLY_PATTERN_PROVIDER.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MeAssemblyPatternProviderBlockEntity blockEntity) {
        blockEntity.serverTick();
    }

    public void serverTick() {
        ensureBridge();
        if (this.bridge != null) {
            this.bridge.tick();
        }
    }

    @Nullable
    public IItemHandler returnItemHandler() {
        ensureBridge();
        return this.bridge == null ? null : this.bridge.returnItemHandler();
    }

    public boolean openMenu(Player player) {
        ensureBridge();
        return this.bridge != null && this.bridge.openMenu(player);
    }

    public void appendDrops(List<ItemStack> drops, Level level, BlockPos pos) {
        ensureBridge();
        if (this.bridge != null) {
            this.bridge.appendDrops(drops, level, pos);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        ensureBridge();
    }

    @Override
    public void onChunkUnloaded() {
        if (this.bridge != null) {
            this.bridge.onChunkUnloaded();
        }
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        if (this.bridge != null) {
            this.bridge.setRemoved();
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (this.bridge != null) {
            CompoundTag bridgeTag = new CompoundTag();
            this.bridge.writeToTag(bridgeTag, registries);
            tag.put(BRIDGE_TAG, bridgeTag);
        } else if (this.pendingBridgeData != null) {
            tag.put(BRIDGE_TAG, this.pendingBridgeData.copy());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.pendingBridgeData = tag.contains(BRIDGE_TAG, CompoundTag.TAG_COMPOUND)
                ? tag.getCompound(BRIDGE_TAG).copy()
                : null;
        if (this.bridge != null && this.pendingBridgeData != null) {
            this.bridge.readFromTag(this.pendingBridgeData, registries);
            this.pendingBridgeData = null;
        }
    }

    private void ensureBridge() {
        if (this.bridge != null || this.bridgeCreationAttempted || this.level == null || this.level.isClientSide) {
            return;
        }
        this.bridgeCreationAttempted = true;
        if (!ModList.get().isLoaded("ae2")) {
            return;
        }

        try {
            Class<?> bridgeClass = Class.forName(OPTIONAL_BRIDGE_CLASS, true, getClass().getClassLoader());
            Constructor<?> constructor = bridgeClass.getConstructor(MeAssemblyPatternProviderBlockEntity.class);
            this.bridge = (MeAssemblyPatternProviderBridge) constructor.newInstance(this);
            if (this.pendingBridgeData != null) {
                this.bridge.readFromTag(this.pendingBridgeData, this.level.registryAccess());
                this.pendingBridgeData = null;
            }
        } catch (ReflectiveOperationException | LinkageError exception) {
            if (!warnedAboutOptionalBridge) {
                warnedAboutOptionalBridge = true;
                ReinhardtsHBM.LOGGER.warn("AE2 is installed, but its optional ME Assembly Pattern Provider integration could not be loaded; the HBM block remains available without network integration.", exception);
            }
        }
    }
}
