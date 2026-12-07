package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.power.PowerNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class RbmkControlRodBlockEntity extends RbmkComponentBlockEntity {
    private double controlLevel;
    private double lastControlLevel;
    private double targetControlLevel;
    private double startingControlLevel;
    private long controlPower;
    private boolean controlHasPower;
    private double autoLevelLower;
    private double autoLevelUpper;
    private double autoHeatLower;
    private double autoHeatUpper;
    private AutoControlFunction autoControlFunction = AutoControlFunction.LINEAR;
    private int colorGroup = -1;

    public RbmkControlRodBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_CONTROL_ROD.get(), pos, blockState);
    }

    private boolean isReasimControlKind() {
        return kind() == com.reinhardt.hbm.block.RbmkComponentBlock.Kind.CONTROL_REASIM
                || kind() == com.reinhardt.hbm.block.RbmkComponentBlock.Kind.CONTROL_REASIM_AUTO;
    }

    @Override
    public double controlLevel() {
        return controlLevel;
    }

    @Override
    public double controlLevel(float partialTick) {
        return lastControlLevel + (controlLevel - lastControlLevel) * partialTick;
    }

    @Override
    public double lastControlLevel() {
        return lastControlLevel;
    }

    @Override
    public double targetControlLevel() {
        return targetControlLevel;
    }

    @Override
    public int colorGroup() {
        return colorGroup;
    }

    @Override
    public void setControlColorGroup(int value) {
        colorGroup = value < 0 ? -1 : Math.min(4, value);
    }

    @Override
    protected double autoLevelUpperValue() {
        return autoLevelUpper;
    }

    @Override
    protected double autoLevelLowerValue() {
        return autoLevelLower;
    }

    @Override
    protected double autoHeatUpperValue() {
        return autoHeatUpper;
    }

    @Override
    protected double autoHeatLowerValue() {
        return autoHeatLower;
    }

    @Override
    protected int autoControlFunctionOrdinal() {
        return autoControlFunction.ordinal();
    }

    @Override
    protected double startingControlLevelValue() {
        return startingControlLevel;
    }

    @Override
    protected double controlMultiplier() {
        if (!isManualControlKind()) {
            return Math.max(0.0D, Math.min(1.0D, controlLevel));
        }
        double surge = 0.0D;
        if (targetControlLevel < startingControlLevel && Math.abs(controlLevel - targetControlLevel) > 0.01D) {
            surge = Math.sin(Math.pow(1.0D - controlLevel, 15.0D) * Math.PI)
                    * (startingControlLevel - targetControlLevel)
                    * surgeMod();
        }
        return controlLevel + surge;
    }

    @Override
    protected void setTargetControlLevel(double target) {
        double clamped = Math.max(0.0D, Math.min(1.0D, target));
        if (isManualControlKind()) {
            startingControlLevel = controlLevel;
        }
        targetControlLevel = clamped;
    }

    @Override
    protected void setControlLevelFromData(double level) {
        controlLevel = Math.max(0.0D, Math.min(1.0D, level));
    }

    @Override
    protected void setAutoControlFromData(int index, int value) {
        switch (index) {
            case 15 -> autoLevelUpper = Math.max(0.0D, Math.min(100.0D, value));
            case 16 -> autoLevelLower = Math.max(0.0D, Math.min(100.0D, value));
            case 17 -> autoHeatUpper = Math.max(0.0D, Math.min(9999.0D, value));
            case 18 -> autoHeatLower = Math.max(0.0D, Math.min(9999.0D, value));
            case 19 -> autoControlFunction = AutoControlFunction.byOrdinal(value);
            default -> {
            }
        }
    }

    @Override
    public void applyAutoControl(int function, int levelUpper, int levelLower, int heatUpper, int heatLower,
                                 boolean updateParameters) {
        if (!kind().isAutomaticControl()) {
            return;
        }
        if (updateParameters) {
            autoLevelUpper = Math.max(0.0D, Math.min(100.0D, levelUpper));
            autoLevelLower = Math.max(0.0D, Math.min(100.0D, levelLower));
            autoHeatUpper = Math.max(0.0D, Math.min(9999.0D, heatUpper));
            autoHeatLower = Math.max(0.0D, Math.min(9999.0D, heatLower));
        } else {
            autoControlFunction = AutoControlFunction.byOrdinal(function);
        }
        setChangedAndSync();
    }

    @Override
    public void applyManualControlLevel(int percent) {
        if (!isManualControlKind()) {
            return;
        }
        setTargetControlLevel(Math.max(0, Math.min(100, percent)) / 100.0D);
        setChangedAndSync();
    }

    @Override
    public void applyManualControlColor(int color) {
        if (!isManualControlKind()) {
            return;
        }
        int clamped = Math.max(0, Math.min(4, color));
        colorGroup = colorGroup == clamped ? -1 : clamped;
        setChangedAndSync();
    }

    @Override
    protected void applyClientControlValues(double level, int group) {
        lastControlLevel = controlLevel;
        controlLevel = Math.max(0.0D, Math.min(1.0D, level));
        colorGroup = group < 0 ? -1 : Math.min(4, group);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return isReasimControlKind() ? List.of(worldPosition.below().immutable()) : List.of();
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return isReasimControlKind() && machineSide == Direction.DOWN && worldPosition.below().equals(connectorPos);
    }

    @Override
    public long getRequestedInput() {
        return isReasimControlKind()
                ? Math.max(0L, REASIM_CONTROL_MAX_POWER - controlPower)
                : 0L;
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        if (!isReasimControlKind() || receivedInput <= 0L) {
            return;
        }
        controlPower = Math.min(REASIM_CONTROL_MAX_POWER, controlPower + receivedInput);
        setChanged();
    }

    @Override
    public Component getPowerStatus() {
        return Component.literal(controlPower + " / " + REASIM_CONTROL_MAX_POWER + " HE");
    }

    @Override
    protected void clientTickComponent(Level level, BlockPos pos) {
        lastControlLevel = controlLevel;
        publishRenderSnapshot(false);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("controlLevel", controlLevel);
        tag.putDouble("targetControlLevel", targetControlLevel);
        tag.putDouble("startingControlLevel", startingControlLevel);
        tag.putLong("controlPower", controlPower);
        tag.putBoolean("controlHasPower", controlHasPower);
        tag.putDouble("autoLevelLower", autoLevelLower);
        tag.putDouble("autoLevelUpper", autoLevelUpper);
        tag.putDouble("autoHeatLower", autoHeatLower);
        tag.putDouble("autoHeatUpper", autoHeatUpper);
        tag.putString("autoControlFunction", autoControlFunction.name());
        tag.putInt("colorGroup", colorGroup);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        controlLevel = tag.getDouble("controlLevel");
        targetControlLevel = tag.getDouble("targetControlLevel");
        startingControlLevel = tag.getDouble("startingControlLevel");
        controlPower = Math.max(0L, Math.min(REASIM_CONTROL_MAX_POWER, tag.getLong("controlPower")));
        controlHasPower = tag.getBoolean("controlHasPower");
        autoLevelLower = tag.getDouble("autoLevelLower");
        autoLevelUpper = tag.getDouble("autoLevelUpper");
        autoHeatLower = tag.getDouble("autoHeatLower");
        autoHeatUpper = tag.getDouble("autoHeatUpper");
        autoControlFunction = AutoControlFunction.byName(tag.getString("autoControlFunction"));
        colorGroup = tag.getInt("colorGroup");
        colorGroup = colorGroup < 0 ? -1 : Math.min(4, colorGroup);
        super.loadAdditional(tag, registries);
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickControl(level);
    }

    private void tickControl(Level level) {
        long previousPower = controlPower;
        boolean previousHasPower = controlHasPower;
        double previousTarget = targetControlLevel;

        // TileEntityRBMKControlAuto calculated its target before entering
        // TileEntityRBMKControl.updateEntity().  Preserve that order so the
        // target is based on this tick's current heat, even while a ReaSim
        // control is waiting for power.
        if (kind().isAutomaticControl()) {
            updateAutomaticControlTarget();
        }

        // TileEntityRBMKControl subscribed to the network before checking its
        // 5,000 HE movement cost.  Normal rods are always powered; only the
        // two ReaSim variants participate in the modern power graph.
        controlHasPower = true;
        if (isReasimControlKind()) {
            PowerNetworkManager.tickFromEndpoint(level, this);
            controlHasPower = controlPower >= REASIM_CONTROL_CONSUMPTION;
        }

        lastControlLevel = controlLevel;
        if (controlHasPower) {
            if (controlLevel < targetControlLevel) {
                controlLevel = Math.min(targetControlLevel, controlLevel + controlSpeed());
            } else if (controlLevel > targetControlLevel) {
                controlLevel = Math.max(targetControlLevel, controlLevel - controlSpeed());
            }

            // The old tile charged only for a tick in which the rod actually
            // moved, never merely for having a target or being powered.
            if (isReasimControlKind() && controlLevel != lastControlLevel) {
                controlPower = Math.max(0L, controlPower - REASIM_CONTROL_CONSUMPTION);
            }
        }

        // The legacy TileEntityRBMKBase network-packed every server tick.
        // In particular, an automatic rod's target can change while its
        // physical level is stationary (for example while a ReaSim rod is
        // unpowered); that target still must reach the client.
        if (previousPower != controlPower || previousHasPower != controlHasPower
                || controlLevel != lastControlLevel || targetControlLevel != previousTarget) {
            setChangedAndSync();
        } else {
            setChanged();
        }
    }

    private void updateAutomaticControlTarget() {
        double lowerBound = Math.min(autoHeatLower, autoHeatUpper);
        double upperBound = Math.max(autoHeatLower, autoHeatUpper);
        double fauxLevel;
        if (heat < lowerBound) {
            fauxLevel = autoLevelLower;
        } else if (heat > upperBound) {
            fauxLevel = autoLevelUpper;
        } else {
            // Keep the legacy interpolation exactly.  The 1.7.10 code did
            // not special-case equal heat bounds; an equal-bound setup is
            // therefore allowed to produce the same IEEE-754 result rather
            // than being silently replaced by a fallback level.
            fauxLevel = switch (autoControlFunction) {
                case LINEAR -> (heat - autoHeatLower) * ((autoLevelUpper - autoLevelLower) / (autoHeatUpper - autoHeatLower)) + autoLevelLower;
                case QUAD_UP -> Math.pow((heat - autoHeatLower) / (autoHeatUpper - autoHeatLower), 2.0D) * (autoLevelUpper - autoLevelLower) + autoLevelLower;
                case QUAD_DOWN -> Math.pow((heat - autoHeatUpper) / (autoHeatLower - autoHeatUpper), 2.0D) * (autoLevelLower - autoLevelUpper) + autoLevelUpper;
            };
        }
        targetControlLevel = Math.max(0.0D, Math.min(1.0D, fauxLevel * 0.01D));
    }
}
