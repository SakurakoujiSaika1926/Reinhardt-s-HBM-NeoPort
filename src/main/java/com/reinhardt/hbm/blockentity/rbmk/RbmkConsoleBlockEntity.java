package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class RbmkConsoleBlockEntity extends RbmkComponentBlockEntity {
    private final int[] consoleKinds = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleHeat = new int[CONSOLE_COLUMN_COUNT];
    private final double[] consoleHeatRaw = new double[CONSOLE_COLUMN_COUNT];
    private final double[] consoleControlRaw = new double[CONSOLE_COLUMN_COUNT];
    private final int[] consoleMaxHeat = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFlux = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleControl = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleColorGroups = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleCraneIndicators = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFuelCoreHeat = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFuelHullHeat = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFuelDepletion = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFuelXenon = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFuelMaxHeat = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleWater = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleMaxWater = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleSteam = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleMaxSteam = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleSteamType = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleHeaterInput = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleHeaterOutput = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleHeaterMax = new int[CONSOLE_COLUMN_COUNT];
    private final int[] consoleFluxBuffer = new int[60];
    private final int[] consoleScreenTypes = new int[6];
    private final int[] consoleScreenDisplays = new int[6];
    private final int[][] consoleScreenColumns = new int[6][0];
    private int consoleTotalFlux;
    private int consoleRotation;
    private BlockPos linkedReactor = BlockPos.ZERO;

    public RbmkConsoleBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_CONSOLE.get(), pos, blockState);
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
    public int consoleKind(int index) {
        return index >= 0 && index < consoleKinds.length ? consoleKinds[index] : -1;
    }

    @Override
    public int consoleHeat(int index) {
        return index >= 0 && index < consoleHeat.length ? consoleHeat[index] : 0;
    }

    @Override
    public int consoleMaxHeat(int index) {
        return index >= 0 && index < consoleMaxHeat.length ? consoleMaxHeat[index] : 1500;
    }

    @Override
    public int consoleFlux(int index) {
        return index >= 0 && index < consoleFlux.length ? consoleFlux[index] : 0;
    }

    @Override
    public int consoleControl(int index) {
        return index >= 0 && index < consoleControl.length ? consoleControl[index] : 0;
    }

    @Override
    public int consoleColorGroup(int index) {
        return index >= 0 && index < consoleColorGroups.length ? consoleColorGroups[index] : -1;
    }

    @Override
    public int consoleCraneIndicator(int index) {
        return index >= 0 && index < consoleCraneIndicators.length ? consoleCraneIndicators[index] : 0;
    }

    @Override
    public int consoleFuelCoreHeat(int index) {
        return index >= 0 && index < consoleFuelCoreHeat.length ? consoleFuelCoreHeat[index] : 0;
    }

    @Override
    public int consoleFuelHullHeat(int index) {
        return index >= 0 && index < consoleFuelHullHeat.length ? consoleFuelHullHeat[index] : 0;
    }

    @Override
    public int consoleFuelDepletion(int index) {
        return index >= 0 && index < consoleFuelDepletion.length ? consoleFuelDepletion[index] : 0;
    }

    @Override
    public int consoleFuelXenon(int index) {
        return index >= 0 && index < consoleFuelXenon.length ? consoleFuelXenon[index] : 0;
    }

    @Override
    public int consoleFuelMaxHeat(int index) {
        return index >= 0 && index < consoleFuelMaxHeat.length ? consoleFuelMaxHeat[index] : 0;
    }

    @Override
    public int consoleWater(int index) {
        return index >= 0 && index < consoleWater.length ? consoleWater[index] : 0;
    }

    @Override
    public int consoleMaxWater(int index) {
        return index >= 0 && index < consoleMaxWater.length ? consoleMaxWater[index] : 0;
    }

    @Override
    public int consoleSteam(int index) {
        return index >= 0 && index < consoleSteam.length ? consoleSteam[index] : 0;
    }

    @Override
    public int consoleMaxSteam(int index) {
        return index >= 0 && index < consoleMaxSteam.length ? consoleMaxSteam[index] : 0;
    }

    @Override
    public int consoleSteamType(int index) {
        return index >= 0 && index < consoleSteamType.length ? consoleSteamType[index] : 0;
    }

    @Override
    public int consoleHeaterInput(int index) {
        return index >= 0 && index < consoleHeaterInput.length ? consoleHeaterInput[index] : 0;
    }

    @Override
    public int consoleHeaterOutput(int index) {
        return index >= 0 && index < consoleHeaterOutput.length ? consoleHeaterOutput[index] : 0;
    }

    @Override
    public int consoleHeaterMax(int index) {
        return index >= 0 && index < consoleHeaterMax.length ? consoleHeaterMax[index] : 0;
    }

    @Override
    public int consoleTotalFlux() {
        return consoleTotalFlux;
    }

    @Override
    public int consoleFluxHistory(int index) {
        return index >= 0 && index < consoleFluxBuffer.length ? consoleFluxBuffer[index] : 0;
    }

    @Override
    public int consoleFluxHistorySize() {
        return consoleFluxBuffer.length;
    }

    @Override
    public int consoleScreenType(int index) {
        return index >= 0 && index < consoleScreenTypes.length ? consoleScreenTypes[index] : 0;
    }

    @Override
    public int consoleScreenDisplay(int index) {
        return index >= 0 && index < consoleScreenDisplays.length ? consoleScreenDisplays[index] : 0;
    }

    @Override
    public void applyConsoleControl(int action, int value, int[] selected) {
        if (level == null || level.isClientSide) {
            return;
        }
        if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_AZ5) {
            level.playSound(null, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D,
                    HbmSoundEvents.RBMK_SHUTDOWN.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            applyConsoleToControls(-1, 0);
            return;
        }
        if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_TOGGLE_SCREEN) {
            int slot = Math.floorMod(value, consoleScreenTypes.length);
            consoleScreenTypes[slot] = (consoleScreenTypes[slot] + 1) % ConsoleScreenType.values().length;
            setChangedAndSync();
            return;
        }
        if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_ASSIGN_SCREEN) {
            int slot = Math.floorMod(value, consoleScreenTypes.length);
            consoleScreenColumns[slot] = validConsoleIndices(selected);
            setChangedAndSync();
            return;
        }
        for (int index : selected) {
            if (index < 0 || index >= CONSOLE_COLUMN_COUNT || linkedReactor == null) {
                continue;
            }
            BlockPos target = consoleIndexPos(index);
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, target);
            if (rbmk == null) {
                continue;
            }
            if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_SET_CONTROL && rbmk.isManualControlKind()) {
                rbmk.applyManualControlLevel(value);
            } else if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_CYCLE_COMPRESSOR && rbmk.kind() == RbmkComponentBlock.Kind.BOILER) {
                rbmk.cycleSteamCompression();
            } else if (action == com.reinhardt.hbm.network.RbmkConsoleControlPayload.ACTION_ASSIGN_COLOR && rbmk.isManualControlKind()) {
                rbmk.setControlColorGroup(Math.max(0, Math.min(4, value)));
            }
        }
        setChangedAndSync();
    }

    @Override
    public void rotateConsoleScan() {
        consoleRotation = (consoleRotation + 1) & 3;
        setChangedAndSync();
    }

    private void applyConsoleToControls(int selectedIndex, int levelPercent) {
        if (level == null || linkedReactor == null) {
            return;
        }
        for (int index = 0; index < CONSOLE_COLUMN_COUNT; index++) {
            if (selectedIndex >= 0 && selectedIndex != index) {
                continue;
            }
            BlockPos target = consoleIndexPos(index);
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, target);
            if (rbmk != null && rbmk.isManualControlKind()) {
                rbmk.applyManualControlLevel(levelPercent);
            }
        }
        setChangedAndSync();
    }

    private BlockPos consoleIndexPos(int index) {
        int baseX = index % CONSOLE_GRID_SIZE - CONSOLE_GRID_SIZE / 2;
        int baseZ = index / CONSOLE_GRID_SIZE - CONSOLE_GRID_SIZE / 2;
        int relX = switch (consoleRotation & 3) {
            case 1 -> -baseZ;
            case 2 -> -baseX;
            case 3 -> baseZ;
            default -> baseX;
        };
        int relZ = switch (consoleRotation & 3) {
            case 1 -> baseX;
            case 2 -> -baseZ;
            case 3 -> -baseX;
            default -> baseZ;
        };
        return linkedReactor == null ? worldPosition : linkedReactor.offset(relX, 0, relZ);
    }

    private static int[] validConsoleIndices(int[] selected) {
        return java.util.Arrays.stream(selected)
                .filter(index -> index >= 0 && index < CONSOLE_COLUMN_COUNT)
                .distinct()
                .toArray();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putIntArray("consoleKinds", consoleKinds);
        tag.putIntArray("consoleHeat", consoleHeat);
        tag.putIntArray("consoleMaxHeat", consoleMaxHeat);
        tag.putIntArray("consoleFlux", consoleFlux);
        tag.putIntArray("consoleControl", consoleControl);
        tag.putIntArray("consoleColorGroups", consoleColorGroups);
        tag.putIntArray("consoleCraneIndicators", consoleCraneIndicators);
        tag.putIntArray("consoleFuelCoreHeat", consoleFuelCoreHeat);
        tag.putIntArray("consoleFuelHullHeat", consoleFuelHullHeat);
        tag.putIntArray("consoleFuelDepletion", consoleFuelDepletion);
        tag.putIntArray("consoleFuelXenon", consoleFuelXenon);
        tag.putIntArray("consoleFuelMaxHeat", consoleFuelMaxHeat);
        tag.putIntArray("consoleWater", consoleWater);
        tag.putIntArray("consoleMaxWater", consoleMaxWater);
        tag.putIntArray("consoleSteam", consoleSteam);
        tag.putIntArray("consoleMaxSteam", consoleMaxSteam);
        tag.putIntArray("consoleSteamType", consoleSteamType);
        tag.putIntArray("consoleHeaterInput", consoleHeaterInput);
        tag.putIntArray("consoleHeaterOutput", consoleHeaterOutput);
        tag.putIntArray("consoleHeaterMax", consoleHeaterMax);
        tag.putIntArray("consoleFluxBuffer", consoleFluxBuffer);
        tag.putIntArray("consoleScreenTypes", consoleScreenTypes);
        tag.putIntArray("consoleScreenDisplays", consoleScreenDisplays);
        for (int index = 0; index < consoleScreenColumns.length; index++) {
            tag.putIntArray("consoleScreenColumns" + index, consoleScreenColumns[index]);
        }
        tag.putInt("consoleTotalFlux", consoleTotalFlux);
        tag.putInt("consoleRotation", consoleRotation);
        tag.putLong("linkedReactor", linkedReactor.asLong());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        loadIntArray(tag, "consoleKinds", consoleKinds, -1);
        loadIntArray(tag, "consoleHeat", consoleHeat, 0);
        loadIntArray(tag, "consoleMaxHeat", consoleMaxHeat, 1500);
        loadIntArray(tag, "consoleFlux", consoleFlux, 0);
        loadIntArray(tag, "consoleControl", consoleControl, 0);
        loadIntArray(tag, "consoleColorGroups", consoleColorGroups, -1);
        loadIntArray(tag, "consoleCraneIndicators", consoleCraneIndicators, 0);
        loadIntArray(tag, "consoleFuelCoreHeat", consoleFuelCoreHeat, 0);
        loadIntArray(tag, "consoleFuelHullHeat", consoleFuelHullHeat, 0);
        loadIntArray(tag, "consoleFuelDepletion", consoleFuelDepletion, 0);
        loadIntArray(tag, "consoleFuelXenon", consoleFuelXenon, 0);
        loadIntArray(tag, "consoleFuelMaxHeat", consoleFuelMaxHeat, 0);
        loadIntArray(tag, "consoleWater", consoleWater, 0);
        loadIntArray(tag, "consoleMaxWater", consoleMaxWater, 0);
        loadIntArray(tag, "consoleSteam", consoleSteam, 0);
        loadIntArray(tag, "consoleMaxSteam", consoleMaxSteam, 0);
        loadIntArray(tag, "consoleSteamType", consoleSteamType, 0);
        loadIntArray(tag, "consoleHeaterInput", consoleHeaterInput, 0);
        loadIntArray(tag, "consoleHeaterOutput", consoleHeaterOutput, 0);
        loadIntArray(tag, "consoleHeaterMax", consoleHeaterMax, 0);
        loadIntArray(tag, "consoleFluxBuffer", consoleFluxBuffer, 0);
        loadIntArray(tag, "consoleScreenTypes", consoleScreenTypes, 0);
        loadIntArray(tag, "consoleScreenDisplays", consoleScreenDisplays, 0);
        for (int index = 0; index < consoleScreenColumns.length; index++) {
            consoleScreenColumns[index] = validConsoleIndices(tag.getIntArray("consoleScreenColumns" + index));
        }
        consoleTotalFlux = tag.getInt("consoleTotalFlux");
        consoleRotation = tag.getInt("consoleRotation") & 3;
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
        tickConsole(level, pos);
    }

    private void tickConsole(Level level, BlockPos pos) {
        if (level.getGameTime() % 10L == 0L) {
            scanConsole(level);
            prepareConsoleScreens();
        }
        // TileEntityRBMKConsole.networkPackNT() ran every server tick; the
        // expensive 15x15 rescan was the part throttled to every ten ticks.
        // Keep the two cadences separate so live flux/control state does not
        // wait for the next rescan before reaching the client.
        setChangedAndSync();
    }

    private void scanConsole(Level level) {
        java.util.Arrays.fill(consoleKinds, -1);
        java.util.Arrays.fill(consoleHeat, 0);
        java.util.Arrays.fill(consoleHeatRaw, 0.0D);
        java.util.Arrays.fill(consoleControlRaw, 0.0D);
        java.util.Arrays.fill(consoleMaxHeat, 1500);
        java.util.Arrays.fill(consoleFlux, 0);
        java.util.Arrays.fill(consoleControl, 0);
        java.util.Arrays.fill(consoleColorGroups, -1);
        java.util.Arrays.fill(consoleCraneIndicators, 0);
        java.util.Arrays.fill(consoleFuelCoreHeat, 0);
        java.util.Arrays.fill(consoleFuelHullHeat, 0);
        java.util.Arrays.fill(consoleFuelDepletion, 0);
        java.util.Arrays.fill(consoleFuelXenon, 0);
        java.util.Arrays.fill(consoleFuelMaxHeat, 0);
        java.util.Arrays.fill(consoleWater, 0);
        java.util.Arrays.fill(consoleMaxWater, 0);
        java.util.Arrays.fill(consoleSteam, 0);
        java.util.Arrays.fill(consoleMaxSteam, 0);
        java.util.Arrays.fill(consoleSteamType, 0);
        java.util.Arrays.fill(consoleHeaterInput, 0);
        java.util.Arrays.fill(consoleHeaterOutput, 0);
        java.util.Arrays.fill(consoleHeaterMax, 0);
        consoleTotalFlux = 0;
        double rawTotalFlux = 0.0D;
        if (linkedReactor == null) {
            return;
        }
        for (int index = 0; index < CONSOLE_COLUMN_COUNT; index++) {
            BlockPos scanPos = consoleIndexPos(index);
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, scanPos);
            if (rbmk == null) {
                continue;
            }
            consoleKinds[index] = rbmk.kind().ordinal();
            consoleHeatRaw[index] = rbmk.heat();
            consoleControlRaw[index] = rbmk.controlLevel() * 100.0D;
            consoleHeat[index] = (int) Math.round(rbmk.heat());
            consoleMaxHeat[index] = (int) Math.round(rbmk.maxConsoleHeat());
            consoleFlux[index] = (int) Math.round(rbmk.lastFlux());
            consoleControl[index] = (int) Math.round(rbmk.controlLevel() * 100.0D);
            consoleColorGroups[index] = rbmk.isManualControlKind() ? rbmk.colorGroup() : -1;
            consoleCraneIndicators[index] = rbmk.craneIndicator();
            if (rbmk.kind().acceptsFuel()) {
                // The old console accumulated each rod's raw double
                // lastFluxQuantity and truncated only after the complete
                // scan (its field was an int).  Summing already-rounded cells
                // can differ by one or more units for fractional flux.
                rawTotalFlux += rbmk.lastFlux();
                ItemStack fuel = rbmk.fuelStack();
                if (fuel.getItem() instanceof RbmkFuelRodItem rod) {
                    consoleFuelCoreHeat[index] = (int) Math.round(RbmkFuelRodItem.coreHeat(fuel));
                    consoleFuelHullHeat[index] = (int) Math.round(RbmkFuelRodItem.hullHeat(fuel));
                    consoleFuelDepletion[index] = (int) Math.round(RbmkFuelRodItem.depletion(fuel) * 1000.0F);
                    consoleFuelXenon[index] = (int) Math.round(RbmkFuelRodItem.xenon(fuel) * 1000.0F);
                    consoleFuelMaxHeat[index] = (int) Math.round(rod.meltingPoint(fuel));
                }
            } else if (rbmk.kind() == RbmkComponentBlock.Kind.BOILER) {
                consoleWater[index] = rbmk.waterTank().amount();
                consoleMaxWater[index] = rbmk.waterTank().capacity();
                consoleSteam[index] = rbmk.steamTank().amount();
                consoleMaxSteam[index] = rbmk.steamTank().capacity();
                consoleSteamType[index] = rbmk.steamCompression();
            } else if (rbmk.kind() == RbmkComponentBlock.Kind.HEATER) {
                consoleHeaterInput[index] = rbmk.heaterInputTank().amount();
                consoleHeaterOutput[index] = rbmk.heaterOutputTank().amount();
                consoleHeaterMax[index] = rbmk.heaterInputTank().capacity();
            }
        }
        consoleTotalFlux = (int) rawTotalFlux;
        for (int index = 0; index < consoleFluxBuffer.length - 1; index++) {
            consoleFluxBuffer[index] = consoleFluxBuffer[index + 1];
        }
        consoleFluxBuffer[consoleFluxBuffer.length - 1] = consoleTotalFlux;
    }

    private void prepareConsoleScreens() {
        for (int slot = 0; slot < consoleScreenTypes.length; slot++) {
            ConsoleScreenType type = ConsoleScreenType.byOrdinal(consoleScreenTypes[slot]);
            if (type == ConsoleScreenType.NONE) {
                consoleScreenDisplays[slot] = 0;
                continue;
            }
            double value = 0.0D;
            int count = 0;
            for (int index : consoleScreenColumns[slot]) {
                if (index < 0 || index >= CONSOLE_COLUMN_COUNT
                        || consoleKinds[index] < 0
                        || consoleKinds[index] >= RbmkComponentBlock.Kind.values().length) {
                    continue;
                }
                RbmkComponentBlock.Kind columnKind = RbmkComponentBlock.Kind.values()[consoleKinds[index]];
                switch (type) {
                    case COL_TEMP -> {
                        value += consoleHeatRaw[index];
                        count++;
                    }
                    case ROD_EXTRACTION -> {
                        if (columnKind.isControl()) {
                            value += consoleControlRaw[index];
                            count++;
                        }
                    }
                    case FUEL_DEPLETION -> {
                        ItemStack rod = consoleFuelStack(index);
                        if (!rod.isEmpty()) {
                            value += RbmkFuelRodItem.depletion(rod) * 100.0D;
                            count++;
                        }
                    }
                    case FUEL_POISON -> {
                        ItemStack rod = consoleFuelStack(index);
                        if (!rod.isEmpty()) {
                            // 1.7.10's getNBTForConsole stores xenon as a
                            // percentage (getPoison(), 0..100), while the
                            // modern item helper exposes the normalized
                            // 0..1 value.  Keep the console's old percent
                            // arithmetic before converting to tenths below.
                            value += RbmkFuelRodItem.xenon(rod) * 100.0D;
                            count++;
                        }
                    }
                    case FUEL_TEMP -> {
                        ItemStack rod = consoleFuelStack(index);
                        if (!rod.isEmpty()) {
                            // 1.7.10's FUEL_TEMP screen reads c_heat, which
                            // getNBTForConsole fills with the rod hull/skin
                            // temperature (c_coreHeat is a separate field).
                            value += RbmkFuelRodItem.hullHeat(rod);
                            count++;
                        }
                    }
                    default -> {
                    }
                }
            }
            // Legacy prepareScreenInfo used an integer cast (truncate toward
            // zero), not round(), before formatting one decimal place.
            consoleScreenDisplays[slot] = count <= 0 ? 0 : (int) (value / count * 10.0D);
        }
    }

    private ItemStack consoleFuelStack(int index) {
        if (level == null) {
            return ItemStack.EMPTY;
        }
        BlockPos target = consoleIndexPos(index);
        RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, target);
        if (rbmk != null && rbmk.kind().acceptsFuel()) {
            return rbmk.fuelStack();
        }
        return ItemStack.EMPTY;
    }
}
