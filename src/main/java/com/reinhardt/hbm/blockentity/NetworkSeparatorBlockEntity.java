package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.NetworkSeparatorBlock;
import com.reinhardt.hbm.menu.NetworkSeparatorMenu;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerGraphNode;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.rtty.RttyInteractive;
import com.reinhardt.hbm.rtty.RttyValueProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class NetworkSeparatorBlockEntity extends BlockEntity
        implements PowerEndpoint, PowerGraphNode, MenuProvider, RttyValueProvider, RttyInteractive {
    public static final long MAX_LIMIT = 10_000_000_000L;
    public static final long DEFAULT_LIMIT = 1_000L;

    private long power;
    private long configuredLimit = DEFAULT_LIMIT;
    private long actualLimit = DEFAULT_LIMIT;
    private long deltaTracker;
    private long deltaSecond;
    private final long[] deltaTick = new long[20];
    private PowerEndpoint.ConnectionPriority priority = PowerEndpoint.ConnectionPriority.NORMAL;
    private boolean redstone;

    public NetworkSeparatorBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.NETWORK_SEPARATOR.get(), pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, NetworkSeparatorBlockEntity separator) {
        if (!level.isClientSide) {
            separator.tickServer(level, state);
        }
    }

    private void tickServer(Level level, BlockState state) {
        long previousLimit = this.actualLimit;
        boolean previousRedstone = this.redstone;

        this.actualLimit = this.configuredLimit;
        PowerNetworkManager.PowerDemandSurvey survey = PowerNetworkManager.surveyOutgoingDemand(
                level, this.worldPosition, this,
                receiver -> receiver instanceof NetworkSeparatorBlockEntity separator
                        ? separator.actualLimit()
                        : Math.max(0L, receiver.getRequestedInput())
        );
        if (survey.connected()) {
            this.actualLimit = Math.min(this.actualLimit, survey.demand());
        }
        this.actualLimit = Math.max(this.actualLimit, this.power);

        long total = this.deltaTick[0];
        for (int index = 1; index < this.deltaTick.length; index++) {
            total = saturatingAdd(total, this.deltaTick[index]);
            this.deltaTick[index - 1] = this.deltaTick[index];
        }
        this.deltaTick[this.deltaTick.length - 1] = this.deltaTracker;
        this.deltaTracker = 0L;
        this.deltaSecond = total;

        Direction output = NetworkSeparatorBlock.outputDirection(state);
        this.redstone = level.hasNeighborSignal(this.worldPosition)
                || level.hasNeighborSignal(this.worldPosition.relative(output))
                || level.hasNeighborSignal(this.worldPosition.relative(output.getOpposite()));

        PowerNetworkManager.tickFromEndpoint(level, this);
        if (previousLimit != this.actualLimit || previousRedstone != this.redstone
                || level.getGameTime() % 5L == 0L) {
            sync();
        }
    }

    public long power() {
        return this.power;
    }

    public long configuredLimit() {
        return this.configuredLimit;
    }

    public long actualLimit() {
        return this.actualLimit;
    }

    public long latestTransfer() {
        return this.deltaTick[this.deltaTick.length - 1];
    }

    public long deltaSecond() {
        return this.deltaSecond;
    }

    public PowerEndpoint.ConnectionPriority priority() {
        return this.priority;
    }

    public boolean redstoneDisabled() {
        return this.redstone;
    }

    public void setConfiguredLimit(long limit) {
        this.configuredLimit = Math.max(0L, Math.min(MAX_LIMIT, limit));
        changedAndDirty();
    }

    public void setPriorityOrdinal(int ordinal) {
        int bounded = Math.max(0, Math.min(PowerEndpoint.ConnectionPriority.VALUES.length - 1, ordinal));
        this.priority = PowerEndpoint.ConnectionPriority.VALUES[bounded];
        changedAndDirty();
    }

    @Override
    public BlockPos getPowerPos() {
        return this.worldPosition;
    }

    @Override
    public BlockPos getGraphPos() {
        return this.worldPosition;
    }

    private BlockPos connector(Direction direction) {
        return this.worldPosition.relative(direction, 2).immutable();
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        BlockState state = getBlockState();
        return List.of(
                connector(NetworkSeparatorBlock.inputDirection(state)),
                connector(NetworkSeparatorBlock.outputDirection(state))
        );
    }

    @Override
    public List<BlockPos> getPowerFlowPositions(LevelAccessor level) {
        return List.of(connector(NetworkSeparatorBlock.outputDirection(getBlockState())));
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return getPowerConnectorPositions(level).contains(connectorPos);
    }

    @Override
    public boolean canAcceptPowerFrom(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return connectorPos.equals(connector(NetworkSeparatorBlock.inputDirection(getBlockState())));
    }

    @Override
    public boolean requiresDirectedPowerRouting(LevelAccessor level) {
        return true;
    }

    @Override
    public long getPowerFlowLimit(LevelAccessor level) {
        return this.actualLimit;
    }

    @Override
    public List<BlockPos> getRemotePowerLinks(Level level) {
        return List.of();
    }

    @Override
    public long getAvailableOutput() {
        return this.redstone ? 0L : Math.min(this.power, this.actualLimit);
    }

    @Override
    public long getRequestedInput() {
        if (this.redstone || this.configuredLimit < this.actualLimit) {
            return 0L;
        }
        return Math.max(0L, this.actualLimit - this.power);
    }

    @Override
    public boolean isPowerBuffer() {
        return true;
    }

    @Override
    public PowerEndpoint.ConnectionPriority getPowerPriority() {
        return this.priority;
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        if (usedOutput > 0L) {
            long used = Math.min(this.power, usedOutput);
            this.power -= used;
            this.deltaTracker = saturatingAdd(this.deltaTracker, used);
        }
        if (receivedInput > 0L) {
            long accepted = Math.min(receivedInput, Math.max(0L, this.actualLimit - this.power));
            this.power = saturatingAdd(this.power, accepted);
        }
        if (usedOutput > 0L || receivedInput > 0L) {
            setChanged();
        }
    }

    @Override
    public Component getPowerStatus() {
        return Component.translatable("message.reinhardtshbm.power.network_separator", this.power,
                this.actualLimit, this.configuredLimit);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.reinhardtshbm.network_separator");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new NetworkSeparatorMenu(containerId, inventory, this.worldPosition,
                this.configuredLimit, this.priority.ordinal());
    }

    @Override
    public String[] rttyFunctionInfo() {
        return new String[]{"FUN:setpriority!priority (0-2)", "FUN:setlimit!limit"};
    }

    @Override
    public String provideRttyValue(String name) {
        return switch (name.toLowerCase(java.util.Locale.ROOT)) {
            case "deltatick" -> Long.toString(latestTransfer());
            case "deltasecond" -> Long.toString(this.deltaSecond);
            default -> null;
        };
    }

    @Override
    public String runRttyFunction(String name, String[] params) {
        if (name.equalsIgnoreCase("setpriority")) {
            if (params.length != 1) return "Exception: Invalid Parameter Count";
            int value = RttyInteractive.parseInt(params[0], 0, 2);
            setPriorityOrdinal(value + 1);
            return "Priority set to " + this.priority.name();
        }
        if (name.equalsIgnoreCase("setlimit")) {
            if (params.length != 1) return "Exception: Invalid Parameter Count";
            long value;
            try {
                value = Long.parseLong(params[0]);
            } catch (RuntimeException exception) {
                return EX_FORMAT;
            }
            setConfiguredLimit(value);
            return "Throughput set to " + this.configuredLimit;
        }
        return "Exception: Unknown Function";
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("Power", this.power);
        tag.putLong("ConfiguredLimit", this.configuredLimit);
        tag.putLong("ActualLimit", this.actualLimit);
        tag.putLong("DeltaSecond", this.deltaSecond);
        tag.putLongArray("DeltaTick", this.deltaTick);
        tag.putLong("DeltaTracker", this.deltaTracker);
        tag.putInt("Priority", this.priority.ordinal());
        tag.putBoolean("Redstone", this.redstone);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.power = Math.max(0L, tag.getLong("Power"));
        this.configuredLimit = Math.max(0L, Math.min(MAX_LIMIT,
                tag.contains("ConfiguredLimit") ? tag.getLong("ConfiguredLimit") : DEFAULT_LIMIT));
        this.actualLimit = Math.max(0L, Math.min(MAX_LIMIT,
                tag.contains("ActualLimit") ? tag.getLong("ActualLimit") : this.configuredLimit));
        this.deltaSecond = tag.getLong("DeltaSecond");
        long[] saved = tag.getLongArray("DeltaTick");
        System.arraycopy(saved, 0, this.deltaTick, 0, Math.min(saved.length, this.deltaTick.length));
        this.deltaTracker = tag.getLong("DeltaTracker");
        int ordinal = Math.max(0, Math.min(PowerEndpoint.ConnectionPriority.VALUES.length - 1,
                tag.getInt("Priority")));
        this.priority = PowerEndpoint.ConnectionPriority.VALUES[ordinal];
        this.redstone = tag.getBoolean("Redstone");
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

    public AABB getRenderBounds() {
        return new AABB(this.worldPosition).inflate(2.0D, 1.0D, 2.0D);
    }

    private void changedAndDirty() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
            PowerNetworkManager.markDirty(this.level);
        }
    }

    private void sync() {
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    private static long saturatingAdd(long left, long right) {
        if (right > 0L && left > Long.MAX_VALUE - right) return Long.MAX_VALUE;
        if (right < 0L && left < Long.MIN_VALUE - right) return Long.MIN_VALUE;
        return left + right;
    }
}
