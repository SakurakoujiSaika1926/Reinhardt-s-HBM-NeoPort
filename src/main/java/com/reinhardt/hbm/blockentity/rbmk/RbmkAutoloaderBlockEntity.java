package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.client.sound.RbmkAutoloaderClientSounds;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkAutoloaderBlockEntity extends RbmkComponentBlockEntity {
    private double autoloaderPiston;
    private double autoloaderLastPiston;
    private int autoloaderDelay;
    private int autoloaderCycle = 50;
    private boolean autoloaderRetracting = true;

    public RbmkAutoloaderBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_AUTOLOADER.get(), pos, blockState);
    }

    @Override
    protected double autoloaderPistonForData() {
        return autoloaderPiston;
    }

    @Override
    protected double autoloaderPistonPreviousValue() {
        return autoloaderLastPiston;
    }

    @Override
    public int autoloaderCycle() {
        return autoloaderCycle;
    }

    @Override
    protected boolean autoloaderRetracting() {
        return autoloaderRetracting;
    }

    @Override
    protected void setAutoloaderCycleFromData(int value) {
        autoloaderCycle = Math.max(5, Math.min(95, value));
    }

    @Override
    public double autoloaderPiston(float partialTick) {
        return autoloaderLastPiston + (autoloaderPiston - autoloaderLastPiston) * partialTick;
    }

    @Override
    protected void clientTickComponent(Level level, BlockPos pos) {
        autoloaderLastPiston = autoloaderPiston;
        boolean isMoving = autoloaderPiston > 0.01D && autoloaderPiston < 0.99D;
        RbmkAutoloaderClientSounds.tick(this, isMoving);
        if (autoloaderPiston > 0.99D) {
            for (int i = 0; i < 3; i++) {
                level.addParticle(
                        ParticleTypes.CLOUD,
                        pos.getX() + 0.5D + (level.random.nextGaussian() * 0.125D),
                        pos.getY() + 0.25D,
                        pos.getZ() + 0.5D + (level.random.nextGaussian() * 0.125D),
                        (level.random.nextDouble() - 0.5D) * 0.05D,
                        0.08D + level.random.nextDouble() * 0.04D,
                        (level.random.nextDouble() - 0.5D) * 0.05D
                );
            }
        }
        publishRenderSnapshot(false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("autoloaderPiston", autoloaderPiston);
        tag.putInt("autoloaderDelay", autoloaderDelay);
        tag.putInt("autoloaderCycle", autoloaderCycle);
        tag.putBoolean("autoloaderRetracting", autoloaderRetracting);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        autoloaderPiston = tag.getDouble("autoloaderPiston");
        autoloaderDelay = tag.getInt("autoloaderDelay");
        autoloaderCycle = Math.max(5, Math.min(95, tag.contains("autoloaderCycle") ? tag.getInt("autoloaderCycle") : 50));
        autoloaderRetracting = !tag.contains("autoloaderRetracting") || tag.getBoolean("autoloaderRetracting");
        super.loadAdditional(tag, registries);
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickAutoloader(level, pos);
    }

    private void tickAutoloader(Level level, BlockPos pos) {
        autoloaderLastPiston = autoloaderPiston;
        if (autoloaderCycle < 5 || autoloaderCycle > 95) {
            autoloaderCycle = Math.max(5, Math.min(95, autoloaderCycle == 0 ? 50 : autoloaderCycle));
        }
        if (autoloaderDelay > 0) {
            autoloaderDelay--;
        }
        if (autoloaderDelay <= 0 && autoloaderRetracting && autoloaderPiston > 0.0D) {
            autoloaderPiston -= 0.005D;
            if (autoloaderPiston <= 0.0D) {
                autoloaderPiston = 0.0D;
                autoloaderDelay = 40;
            }
            setChangedAndSync();
        }
        if (autoloaderRetracting
                && level.getGameTime() % 20L == 0L
                && hasAutoloaderFuel()
                && hasAutoloaderSpace()
                && canServiceRodBelow(level, pos)) {
            autoloaderRetracting = false;
            setChangedAndSync();
        }
        if (autoloaderDelay <= 0 && !autoloaderRetracting && autoloaderPiston < 1.0D) {
            autoloaderPiston += 0.005D;
            if (autoloaderPiston >= 1.0D) {
                autoloaderPiston = 1.0D;
                autoloaderDelay = 40;
            }
            setChangedAndSync();
        }
        if (!autoloaderRetracting && autoloaderPiston >= 1.0D) {
            serviceRodBelow(level, pos);
            autoloaderRetracting = true;
            autoloaderDelay = 40;
            setChangedAndSync();
        }
    }

    private boolean canServiceRodBelow(Level level, BlockPos pos) {
        RbmkComponentBlockEntity rod = rodBelow(level, pos);
        if (rod == null || !coldEnoughForAutoloader(rod.getItem(SLOT_FUEL))) {
            return false;
        }
        ItemStack installed = rod.getItem(SLOT_FUEL);
        // The legacy autoloader only replaced an empty slot or an installed
        // *fuel rod* below its cycle threshold.  A non-rod item made
        // coldEnoughForAutoloader() true, but did not satisfy the old
        // instanceof/remaining-fuel branch and therefore was left in place.
        return installed.isEmpty()
                || (installed.getItem() instanceof RbmkFuelRodItem
                && remainingFuelPercent(installed) < autoloaderCycle);
    }

    private void serviceRodBelow(Level level, BlockPos pos) {
        RbmkComponentBlockEntity rod = rodBelow(level, pos);
        if (rod == null || !coldEnoughForAutoloader(rod.getItem(SLOT_FUEL))) {
            return;
        }
        ItemStack installed = rod.getItem(SLOT_FUEL);
        if (!installed.isEmpty() && hasAutoloaderSpace()) {
            for (int slot = AUTOLOADER_OUTPUT_START; slot < AUTOLOADER_OUTPUT_END; slot++) {
                if (inventoryItems().get(slot).isEmpty()) {
                    inventoryItems().set(slot, installed.copy());
                    rod.setItem(SLOT_FUEL, ItemStack.EMPTY);
                    break;
                }
            }
        }
        if (rod.getItem(SLOT_FUEL).isEmpty()) {
            for (int slot = AUTOLOADER_INPUT_START; slot < AUTOLOADER_INPUT_END; slot++) {
                ItemStack candidate = inventoryItems().get(slot);
                if (!candidate.isEmpty()
                        && candidate.getItem() instanceof RbmkFuelRodItem
                        && remainingFuelPercent(candidate) >= autoloaderCycle) {
                    rod.setItem(SLOT_FUEL, candidate.copyWithCount(1));
                    candidate.shrink(1);
                    if (candidate.isEmpty()) {
                        inventoryItems().set(slot, ItemStack.EMPTY);
                    }
                    break;
                }
            }
        }
    }

    private boolean hasAutoloaderFuel() {
        for (int slot = AUTOLOADER_INPUT_START; slot < AUTOLOADER_INPUT_END; slot++) {
            ItemStack stack = inventoryItems().get(slot);
            if (!stack.isEmpty()
                    && stack.getItem() instanceof RbmkFuelRodItem
                    && remainingFuelPercent(stack) >= autoloaderCycle) {
                return true;
            }
        }
        return false;
    }

    private boolean hasAutoloaderSpace() {
        for (int slot = AUTOLOADER_OUTPUT_START; slot < AUTOLOADER_OUTPUT_END; slot++) {
            if (inventoryItems().get(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
