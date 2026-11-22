package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.HbmHeavyDoorBlock;
import com.reinhardt.hbm.block.HbmHeavyDoorPartBlock;
import com.reinhardt.hbm.client.sound.HbmDoorClientSounds;
import com.reinhardt.hbm.door.HbmDoorDecl;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.Map;

public class HbmHeavyDoorBlockEntity extends BlockEntity {
    public static final byte STATE_CLOSED = 0;
    public static final byte STATE_OPEN = 1;
    public static final byte STATE_CLOSING = 2;
    public static final byte STATE_OPENING = 3;

    private byte state = STATE_CLOSED;
    private int openTicks;
    private byte skinIndex;
    /** Client-only wall-clock origin matching the legacy Collada door renderer. */
    private byte clientAnimationState = STATE_CLOSED;
    private long clientAnimationStartMillis = -1L;
    /** Equivalent to legacy redstonePower > 0: at least one door part is powered. */
    private boolean redstonePowered;
    /** Equivalent to the legacy one-tick redstonePower == -1 falling-edge state. */
    private boolean redstoneReleasePending;
    private HbmDoorDecl cachedFootprintDecl;
    private Direction cachedFootprintFacing;
    private Map<BlockPos, BlockPos> cachedFootprint = Map.of();

    public HbmHeavyDoorBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.HEAVY_DOOR.get(), pos, blockState);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, HbmHeavyDoorBlockEntity door) {
        if (!(state.getBlock() instanceof HbmHeavyDoorBlock doorBlock)) {
            return;
        }
        HbmDoorDecl decl = doorBlock.decl();
        if (level.isClientSide) {
            door.updateClientAnimationClock(decl.timeToOpen());
            HbmDoorClientSounds.tick(door);
            // The server only synchronizes animation endpoints. Advance the
            // visual clock locally between them so per-tick block-entity
            // packets cannot quantize/reset the rendered motion.
            if (door.state == STATE_OPENING) {
                door.openTicks = Math.min(decl.timeToOpen(), door.openTicks + 1);
            } else if (door.state == STATE_CLOSING) {
                door.openTicks = Math.max(0, door.openTicks - 1);
            }
            return;
        }

        boolean changed = false;
        if (door.state == STATE_OPENING) {
            door.playVaultAnimationSound(decl, door.openTicks);
            door.openTicks = Math.min(decl.timeToOpen(), door.openTicks + 1);
            door.applyOpenRangeBlocks(level, decl, true);
            if (door.openTicks >= decl.timeToOpen()) {
                door.state = STATE_OPEN;
                changed = true;
            }
            // Persist authoritative progress without broadcasting the entire
            // block entity to clients every tick.
            door.setChanged();
        } else if (door.state == STATE_CLOSING) {
            door.playVaultAnimationSound(decl, door.openTicks);
            door.openTicks = Math.max(0, door.openTicks - 1);
            door.applyOpenRangeBlocks(level, decl, false);
            if (door.openTicks <= 0) {
                door.state = STATE_CLOSED;
                changed = true;
            }
            door.setChanged();
        }

        // TileEntityDoorGeneric maintained a persistent positive power latch
        // plus a one-tick -1 state when its final signal vanished.  Do the
        // same in explicit fields: this avoids treating ordinary unpowered
        // manual doors as a continuous close command.
        if (door.updateRedstoneState(level, pos, doorBlock,
                state.getValue(HbmHeavyDoorBlock.FACING))) {
            changed = true;
        }
        if (door.applyRedstoneLatch()) {
            changed = true;
        }

        if (changed) {
            door.sync();
        }
    }

    public boolean toggle() {
        // Legacy tryToggle treats an energized closed door as a redstone lock.
        if (this.state == STATE_CLOSED && this.redstonePowered) {
            return false;
        }
        if (this.state == STATE_CLOSED) {
            this.state = STATE_OPENING;
            sync();
            return true;
        }
        if (this.state == STATE_OPEN) {
            this.state = STATE_CLOSING;
            sync();
            return true;
        }
        return false;
    }

    public void checkRedstoneNow() {
        if (this.level == null || this.level.isClientSide || !(this.getBlockState().getBlock() instanceof HbmHeavyDoorBlock doorBlock)) {
            return;
        }
        if (this.updateRedstoneState(this.level, this.worldPosition, doorBlock,
                this.getBlockState().getValue(HbmHeavyDoorBlock.FACING))) {
            sync();
        }
    }

    private boolean updateRedstoneState(Level level, BlockPos pos, HbmHeavyDoorBlock doorBlock, Direction facing) {
        boolean powered = HbmHeavyDoorBlock.hasNeighborSignalAnywhere(level, pos, doorBlock, facing);
        if (powered == this.redstonePowered) {
            return false;
        }
        this.redstonePowered = powered;
        if (powered) {
            // A new signal after a falling edge cancels old redstonePower == -1.
            this.redstoneReleasePending = false;
        } else {
            this.redstoneReleasePending = true;
        }
        return true;
    }

    private boolean applyRedstoneLatch() {
        boolean changed = false;
        if (this.redstoneReleasePending) {
            if (this.state == STATE_OPEN) {
                this.state = STATE_CLOSING;
                changed = true;
            }
            // TileEntityDoorGeneric reset redstonePower from -1 to 0 after
            // evaluating it once, including while a door was still moving.
            this.redstoneReleasePending = false;
            return true;
        }
        if (this.redstonePowered && this.state == STATE_CLOSED) {
            this.state = STATE_OPENING;
            changed = true;
        }
        return changed;
    }

    public byte state() {
        return this.state;
    }

    public int openTicks() {
        return this.openTicks;
    }

    /**
     * Elapsed client wall-clock time for the animated transition-seal model.
     * The 1.7.10 renderer drove this Collada track from System.currentTimeMillis
     * instead of the per-tick openTicks used by the ordinary doors.
     */
    public long clientAnimationElapsedMillis(int durationTicks) {
        updateClientAnimationClock(durationTicks);
        if (this.clientAnimationStartMillis < 0L) {
            return 0L;
        }
        return Math.max(0L, System.currentTimeMillis() - this.clientAnimationStartMillis);
    }

    private void updateClientAnimationClock(int durationTicks) {
        if (this.level == null || !this.level.isClientSide) {
            return;
        }
        if (this.state != STATE_OPENING && this.state != STATE_CLOSING) {
            this.clientAnimationState = this.state;
            this.clientAnimationStartMillis = -1L;
            return;
        }
        if (this.clientAnimationStartMillis >= 0L && this.clientAnimationState == this.state) {
            return;
        }

        long elapsedTicks = this.state == STATE_OPENING
                ? this.openTicks
                : Math.max(0, durationTicks - this.openTicks);
        this.clientAnimationStartMillis = System.currentTimeMillis() - elapsedTicks * 50L;
        this.clientAnimationState = this.state;
    }

    public byte skinIndex() {
        return this.skinIndex;
    }

    public boolean isOpenForCollision() {
        return this.state != STATE_CLOSED;
    }

    /**
     * Resolves a part position against the actual declared footprint. Keeping
     * this map on the controller avoids rebuilding a large door footprint for
     * every collision query and every part tick.
     */
    public BlockPos expectedPartLocalOffset(BlockPos partPos) {
        BlockState state = getBlockState();
        if (!(state.getBlock() instanceof HbmHeavyDoorBlock doorBlock)) {
            return null;
        }
        Direction facing = state.getValue(HbmHeavyDoorBlock.FACING);
        HbmDoorDecl decl = doorBlock.decl();
        if (this.cachedFootprintDecl != decl || this.cachedFootprintFacing != facing) {
            this.cachedFootprint = HbmHeavyDoorBlock.worldOffsets(decl, facing, this.worldPosition);
            this.cachedFootprintDecl = decl;
            this.cachedFootprintFacing = facing;
        }
        return this.cachedFootprint.get(partPos);
    }

    public void cycleSkin(HbmDoorDecl decl) {
        if (decl.skinCount() <= 0) {
            return;
        }
        this.skinIndex = (byte) ((this.skinIndex + 1) % decl.skinCount());
        sync();
    }

    private void applyOpenRangeBlocks(Level level, HbmDoorDecl decl, boolean opening) {
        Direction facing = this.getBlockState().getValue(HbmHeavyDoorBlock.FACING);
        for (int i = 0; i < decl.openRanges().length; i++) {
            int[] range = decl.openRanges()[i];
            float time = decl.rangeOpenProgress(this.openTicks, i);
            int length = Math.abs(range[3]);
            int legacyDenominator = Math.abs(range[3] - 1);
            if (length == 0) {
                continue;
            }
            if (opening) {
                for (int j = 0; j < length; j++) {
                    if ((float) j / legacyDenominator > time) {
                        break;
                    }
                    setRangeColumn(level, decl, facing, range, j, true);
                }
            } else {
                for (int j = length - 1; j >= 0; j--) {
                    if ((float) j / legacyDenominator < time) {
                        break;
                    }
                    setRangeColumn(level, decl, facing, range, j, false);
                }
            }
        }
    }

    private void setRangeColumn(Level level, HbmDoorDecl decl, Direction facing, int[] range, int j, boolean extra) {
        int sign = Integer.signum(range[3]);
        for (int k = 0; k < range[4]; k++) {
            BlockPos local = switch (range[5]) {
                case 0 -> new BlockPos(0, k, sign * j);
                case 1 -> new BlockPos(k, sign * j, 0);
                case 2 -> new BlockPos(sign * j, k, 0);
                default -> BlockPos.ZERO;
            };
            BlockPos rangeStart = new BlockPos(range[0], range[1], range[2]);
            BlockPos unrotated = rangeStart.offset(local);
            BlockPos rotated = switch (decl) {
                case FIRE_DOOR -> HbmHeavyDoorBlock.fireDoorOpeningOffset(unrotated, facing);
                case TRANSITION_SEAL -> HbmHeavyDoorBlock.transitionSealOpeningOffset(unrotated, facing);
                case SLIDING_BLAST_DOOR -> HbmHeavyDoorBlock.slidingBlastDoorOpeningOffset(unrotated, facing);
                case SLIDING_BLAST_DOOR_2 -> HbmHeavyDoorBlock.slidingBlastDoor2OpeningOffset(unrotated, facing);
                case SLIDING_GATE_DOOR -> HbmHeavyDoorBlock.slidingGateDoorOpeningOffset(unrotated, facing);
                case QE_SLIDING_DOOR -> HbmHeavyDoorBlock.qeSlidingDoorOpeningOffset(unrotated, facing);
                case QE_CONTAINMENT -> HbmHeavyDoorBlock.qeContainmentOpeningOffset(unrotated, facing);
                case SLIDING_SEAL_DOOR -> HbmHeavyDoorBlock.slidingSealDoorOpeningOffset(unrotated, facing);
                case SECURE_ACCESS_DOOR -> HbmHeavyDoorBlock.secureAccessDoorOpeningOffset(unrotated, facing);
                case ROUND_AIRLOCK_DOOR -> HbmHeavyDoorBlock.roundAirlockDoorOpeningOffset(unrotated, facing);
                case LARGE_VEHICLE_DOOR -> HbmHeavyDoorBlock.largeVehicleDoorOpeningOffset(unrotated, facing);
                case VAULT_DOOR -> HbmHeavyDoorBlock.vaultDoorOpeningOffset(unrotated, facing);
                case WATER_DOOR -> HbmHeavyDoorBlock.waterDoorOpeningOffset(unrotated, facing);
                case CARGO_DOOR -> HbmHeavyDoorBlock.cargoDoorOpeningOffset(unrotated, facing);
                case SILO_HATCH -> HbmHeavyDoorBlock.siloHatchOpeningOffset(unrotated, facing);
                case SILO_HATCH_LARGE -> HbmHeavyDoorBlock.siloHatchLargeOpeningOffset(unrotated, facing);
            };
            BlockPos finalPos = this.worldPosition.offset(rotated);
            if (finalPos.equals(this.worldPosition)) {
                continue;
            }
            if (level.getBlockState(finalPos).is(HbmBlocks.HEAVY_DOOR_PART.get())
                    && level.getBlockEntity(finalPos) instanceof HbmHeavyDoorPartBlockEntity part
                    && part.corePos().equals(this.worldPosition)) {
                level.setBlock(finalPos, level.getBlockState(finalPos).setValue(HbmHeavyDoorPartBlock.EXTRA, extra), Block.UPDATE_ALL);
            }
        }
    }

    private void playVaultAnimationSound(HbmDoorDecl decl, int ticks) {
        if (decl != HbmDoorDecl.VAULT_DOOR || this.level == null || this.level.isClientSide) {
            return;
        }
        if ((this.state == STATE_OPENING && ticks == 0) || (this.state == STATE_CLOSING && ticks == 30)) {
            this.level.playSound(null, this.worldPosition, HbmSoundEvents.VAULT_SCRAPE_NEW.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        if (ticks >= 45 && ticks <= 115 && (ticks - 45) % 10 == 0) {
            this.level.playSound(null, this.worldPosition, HbmSoundEvents.VAULT_THUD_NEW.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
            // Door-part states are synchronized by setRangeColumn when their
            // EXTRA bit actually changes. Re-sending every part here on every
            // animation tick forces needless client chunk rebuilds.
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putByte("State", this.state);
        tag.putInt("OpenTicks", this.openTicks);
        tag.putByte("Skin", this.skinIndex);
        tag.putBoolean("RedstonePowered", this.redstonePowered);
        tag.putBoolean("RedstoneReleasePending", this.redstoneReleasePending);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.state = tag.getByte("State");
        this.openTicks = tag.getInt("OpenTicks");
        this.skinIndex = tag.getByte("Skin");
        this.redstonePowered = tag.getBoolean("RedstonePowered");
        this.redstoneReleasePending = tag.getBoolean("RedstoneReleasePending");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        loadAdditional(packet.getTag(), registries);
        if (this.level != null && this.level.isClientSide
                && this.getBlockState().getBlock() instanceof HbmHeavyDoorBlock doorBlock) {
            // Legacy handleNewState started the Collada clock as soon as the
            // client received a transition-state update. Preserve that origin.
            updateClientAnimationClock(doorBlock.decl().timeToOpen());
        }
    }
}
