package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkDisplayBlockEntity extends RbmkComponentBlockEntity {
    private final int[] displayKinds = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayHeat = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayMaxHeat = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayControl = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayColorGroups = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayCraneIndicators = new int[DISPLAY_COLUMN_COUNT];
    private final int[] displayFuelDepletion = new int[DISPLAY_COLUMN_COUNT];
    private int displayRotation;
    private BlockPos linkedReactor = BlockPos.ZERO;

    public RbmkDisplayBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_DISPLAY.get(), pos, blockState);
    }

    @Override
    public BlockPos consoleTarget() {
        return linkedReactor;
    }

    @Override
    public void setConsoleTarget(BlockPos target) {
        linkedReactor = target.immutable();
        setChangedAndSync();
    }

    @Override
    public void rotateDisplayScan() {
        displayRotation = (displayRotation + 1) & 3;
        setChangedAndSync();
    }

    @Override
    public int displayKind(int index) {
        return index >= 0 && index < displayKinds.length ? displayKinds[index] : -1;
    }

    @Override
    public int displayHeat(int index) {
        return index >= 0 && index < displayHeat.length ? displayHeat[index] : 0;
    }

    @Override
    public int displayMaxHeat(int index) {
        return index >= 0 && index < displayMaxHeat.length ? displayMaxHeat[index] : 1500;
    }

    @Override
    public int displayControl(int index) {
        return index >= 0 && index < displayControl.length ? displayControl[index] : 0;
    }

    @Override
    public int displayColorGroup(int index) {
        return index >= 0 && index < displayColorGroups.length ? displayColorGroups[index] : -1;
    }

    @Override
    public int displayCraneIndicator(int index) {
        return index >= 0 && index < displayCraneIndicators.length ? displayCraneIndicators[index] : 0;
    }

    @Override
    public int displayFuelDepletion(int index) {
        return index >= 0 && index < displayFuelDepletion.length ? displayFuelDepletion[index] : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("displayKinds", displayKinds);
        tag.putIntArray("displayHeat", displayHeat);
        tag.putIntArray("displayMaxHeat", displayMaxHeat);
        tag.putIntArray("displayControl", displayControl);
        tag.putIntArray("displayColorGroups", displayColorGroups);
        tag.putIntArray("displayCraneIndicators", displayCraneIndicators);
        tag.putIntArray("displayFuelDepletion", displayFuelDepletion);
        tag.putInt("displayRotation", displayRotation);
        tag.putLong("linkedReactor", linkedReactor.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadIntArray(tag, "displayKinds", displayKinds, -1);
        loadIntArray(tag, "displayHeat", displayHeat, 0);
        loadIntArray(tag, "displayMaxHeat", displayMaxHeat, 1500);
        loadIntArray(tag, "displayControl", displayControl, 0);
        loadIntArray(tag, "displayColorGroups", displayColorGroups, -1);
        loadIntArray(tag, "displayCraneIndicators", displayCraneIndicators, 0);
        loadIntArray(tag, "displayFuelDepletion", displayFuelDepletion, 0);
        displayRotation = tag.getInt("displayRotation") & 3;
        linkedReactor = tag.contains("linkedReactor") ? BlockPos.of(tag.getLong("linkedReactor")) : BlockPos.ZERO;
        super.loadAdditional(tag, registries);
    }

    private static void loadIntArray(CompoundTag tag, String key, int[] target, int fallback) {
        int[] source = tag.getIntArray(key);
        java.util.Arrays.fill(target, fallback);
        System.arraycopy(source, 0, target, 0, Math.min(source.length, target.length));
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickDisplay(level);
    }

    private void tickDisplay(Level level) {
        if (level.getGameTime() % 10L != 0L) {
            return;
        }
        scanDisplay(level);
        setChangedAndSync();
    }

    private void scanDisplay(Level level) {
        java.util.Arrays.fill(displayKinds, -1);
        java.util.Arrays.fill(displayHeat, 0);
        java.util.Arrays.fill(displayMaxHeat, 1500);
        java.util.Arrays.fill(displayControl, 0);
        java.util.Arrays.fill(displayColorGroups, -1);
        java.util.Arrays.fill(displayCraneIndicators, 0);
        java.util.Arrays.fill(displayFuelDepletion, 0);
        if (linkedReactor == null) {
            return;
        }
        for (int index = 0; index < DISPLAY_COLUMN_COUNT; index++) {
            BlockPos scanPos = displayIndexPos(index);
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, scanPos);
            if (rbmk == null) {
                continue;
            }
            displayKinds[index] = rbmk.kind().ordinal();
            displayHeat[index] = (int) Math.round(rbmk.heat());
            displayMaxHeat[index] = (int) Math.round(rbmk.maxConsoleHeat());
            displayControl[index] = (int) Math.round(rbmk.controlLevel() * 100.0D);
            displayColorGroups[index] = rbmk.isManualControlKind() ? rbmk.colorGroup() : -1;
            displayCraneIndicators[index] = rbmk.craneIndicator();
            if (rbmk.kind().acceptsFuel()) {
                ItemStack fuel = rbmk.fuelStack();
                if (fuel.getItem() instanceof RbmkFuelRodItem) {
                    displayFuelDepletion[index] = (int) Math.round(RbmkFuelRodItem.depletion(fuel) * 1000.0F);
                }
            }
        }
    }

    private BlockPos displayIndexPos(int index) {
        int baseX = index % DISPLAY_GRID_SIZE - DISPLAY_GRID_SIZE / 2;
        int baseZ = index / DISPLAY_GRID_SIZE - DISPLAY_GRID_SIZE / 2;
        int relX = switch (displayRotation & 3) {
            case 1 -> -baseZ;
            case 2 -> -baseX;
            case 3 -> baseZ;
            default -> baseX;
        };
        int relZ = switch (displayRotation & 3) {
            case 1 -> baseX;
            case 2 -> -baseZ;
            case 3 -> -baseX;
            default -> baseZ;
        };
        return linkedReactor == null ? worldPosition : linkedReactor.offset(relX, 0, relZ);
    }
}
