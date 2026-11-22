package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.MachineDummyBlock;
import com.reinhardt.hbm.block.LegacyMachineBlock;
import com.reinhardt.hbm.item.CustomRocketItem;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.item.VotvDriveItem;
import com.reinhardt.hbm.menu.RocketAssemblyMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineRocketAssembly}: capsule slot,
 * five (fuselage / fins / thruster) stage triples, a result slot and the
 * generated launch-support scaffolding.
 */
public final class RocketAssemblyMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_rocket_assembly";
    public static final int SLOT_COUNT = 27;
    public static final int SLOT_CAPSULE = 0;
    public static final int SLOT_RESULT = 16;
    public static final int SLOT_VOTV_FIRST = 17;
    public static final int SLOT_VOTV_LAST = 26;

    private final Set<BlockPos> scaffolding = new HashSet<>();
    private boolean scaffoldingKnown;
    private boolean platformFailed;

    public RocketAssemblyMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ROCKET_ASSEMBLY_MACHINE.get(), pos, state, SLOT_COUNT);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RocketAssemblyMachineBlockEntity machine) {
        if (level.isClientSide) {
            return;
        }
        machine.tickServer();
    }

    /**
     * Exact inventory order: capsule, five (fuselage/legs/thruster) triples,
     * result, then ten VOTV drive slots. The drives are intentionally never
     * consumed here.
     */
    private void tickServer() {
        boolean shifted = false;
        for (int slot = 1; slot < 1 + RideableRocketData.MAX_STAGES * 3; slot += 3) {
            if (!this.items.get(slot).isEmpty() || !this.items.get(slot + 1).isEmpty()
                    || !this.items.get(slot + 2).isEmpty()) {
                continue;
            }
            int next = slot + 3;
            if (next >= 1 + RideableRocketData.MAX_STAGES * 3
                    || (this.items.get(next).isEmpty() && this.items.get(next + 1).isEmpty()
                    && this.items.get(next + 2).isEmpty())) {
                break;
            }
            this.items.set(slot, this.items.get(next));
            this.items.set(slot + 1, this.items.get(next + 1));
            this.items.set(slot + 2, this.items.get(next + 2));
            this.items.set(next, ItemStack.EMPTY);
            this.items.set(next + 1, ItemStack.EMPTY);
            this.items.set(next + 2, ItemStack.EMPTY);
            shifted = true;
        }
        if (shifted) {
            setChangedAndSync();
        }
        syncScaffolding();
    }

    // ------------------------------------------------------------------
    // Scaffolding
    // ------------------------------------------------------------------

    private void syncScaffolding() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        if (!this.scaffoldingKnown) {
            discoverScaffolding();
            this.scaffoldingKnown = true;
        }

        RideableRocketData rocket = rocketData();
        if (!hasHeadroom(rocket)) {
            this.platformFailed = true;
            reconcileScaffolding(Set.of());
            return;
        }

        this.platformFailed = false;
        reconcileScaffolding(desiredScaffolding(rocket));
    }

    /** Same ceiling check as the source VAB: it probes the centerline only. */
    private boolean hasHeadroom(RideableRocketData rocket) {
        if (this.level == null) {
            return false;
        }
        int maxHeight = 256;
        for (int height = 1; height < 256 && this.worldPosition.getY() + height < this.level.getMaxBuildHeight();
             height++) {
            BlockPos pos = this.worldPosition.above(height);
            if (!this.level.getBlockState(pos).canBeReplaced() && !isScaffoldingDummy(pos)) {
                maxHeight = height;
                break;
            }
        }
        double checkHeight = rocket.height() - RideableRocketData.partHeight(rocket.capsule());
        if (!rocket.stages().isEmpty()) {
            checkHeight -= RideableRocketData.partHeight(rocket.stages().getFirst().thruster());
        }
        return checkHeight < maxHeight;
    }

    private Set<BlockPos> desiredScaffolding(RideableRocketData rocket) {
        if (!(this.getBlockState().getBlock() instanceof LegacyMachineBlock machine)) {
            return Set.of();
        }
        Direction facing = this.getBlockState().getValue(LargeMachineBlock.FACING);
        Set<BlockPos> positions = new HashSet<>();
        int top = Math.min(rocket.assemblySupportHeight(), 255 - this.worldPosition.getY());

        // Source addPlatform: 9x9 level excluding its center and four corners.
        for (int platformY : rocket.assemblyPlatformHeights()) {
            if (platformY <= 0 || platformY > top) {
                continue;
            }
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    if ((x == 0 && z == 0) || (Math.abs(x) == 4 && Math.abs(z) == 4)) {
                        continue;
                    }
                    positions.add(mapOffset(machine, facing, new BlockPos(x, platformY, z)));
                }
            }
        }

        // Source updateEntity: central and four corner spires run from 1 through targetHeight.
        for (int y = 1; y <= top; y++) {
            positions.add(mapOffset(machine, facing, new BlockPos(0, y, 0)));
            positions.add(mapOffset(machine, facing, new BlockPos(-4, y, -4)));
            positions.add(mapOffset(machine, facing, new BlockPos(4, y, -4)));
            positions.add(mapOffset(machine, facing, new BlockPos(-4, y, 4)));
            positions.add(mapOffset(machine, facing, new BlockPos(4, y, 4)));
        }
        return positions;
    }

    private BlockPos mapOffset(LegacyMachineBlock machine, Direction facing, BlockPos authoredOffset) {
        return this.worldPosition.offset(machine.machineOffset(facing, authoredOffset)).immutable();
    }

    private void discoverScaffolding() {
        if (this.level == null) {
            return;
        }
        int maxY = Math.min(255 - this.worldPosition.getY(),
                this.level.getMaxBuildHeight() - this.worldPosition.getY() - 1);
        for (int y = 1; y <= maxY; y++) {
            for (int x = -4; x <= 4; x++) {
                for (int z = -4; z <= 4; z++) {
                    BlockPos pos = this.worldPosition.offset(x, y, z);
                    if (isScaffoldingDummy(pos)) {
                        this.scaffolding.add(pos.immutable());
                    }
                }
            }
        }
    }

    private boolean isScaffoldingDummy(BlockPos pos) {
        return this.level != null && this.level.getBlockState(pos).is(HbmBlocks.MACHINE_DUMMY.get())
                && this.level.getBlockEntity(pos) instanceof MachineDummyBlockEntity dummy
                && dummy.getCorePos().equals(this.worldPosition);
    }

    private void reconcileScaffolding(Set<BlockPos> desired) {
        if (this.level == null || desired.equals(this.scaffolding)) {
            return;
        }
        MachineDummyBlock.runWithoutCoreDestroy(() -> {
            for (BlockPos stale : this.scaffolding) {
                if (!desired.contains(stale) && isScaffoldingDummy(stale)) {
                    this.level.removeBlock(stale, false);
                }
            }
            for (BlockPos added : desired) {
                if (this.level.getBlockState(added).is(HbmBlocks.MACHINE_DUMMY.get())
                        && this.level.getBlockEntity(added) instanceof MachineDummyBlockEntity dummy
                        && dummy.getCorePos().equals(this.worldPosition)) {
                    continue;
                }
                this.level.setBlock(added, HbmBlocks.MACHINE_DUMMY.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                if (this.level.getBlockEntity(added) instanceof MachineDummyBlockEntity dummy) {
                    dummy.setCorePos(this.worldPosition);
                }
            }
        });
        this.scaffolding.clear();
        this.scaffolding.addAll(desired);
        setChanged();
    }

    /** Removes the non-static VAB blocks before the root is destroyed. */
    public void clearScaffolding() {
        if (this.level == null || this.level.isClientSide) {
            return;
        }
        if (!this.scaffoldingKnown) {
            discoverScaffolding();
        }
        MachineDummyBlock.runWithoutCoreDestroy(() -> {
            for (BlockPos pos : this.scaffolding) {
                if (isScaffoldingDummy(pos)) {
                    this.level.removeBlock(pos, false);
                }
            }
        });
        this.scaffolding.clear();
    }

    public boolean platformFailed() {
        return this.platformFailed;
    }

    // ------------------------------------------------------------------
    // Assembly
    // ------------------------------------------------------------------

    public RideableRocketData rocketData() {
        RideableRocketData rocket = new RideableRocketData(this.items.get(SLOT_CAPSULE));
        for (int slot = 1; slot < 1 + RideableRocketData.MAX_STAGES * 3; slot += 3) {
            ItemStack fuselage = this.items.get(slot);
            ItemStack fins = this.items.get(slot + 1);
            ItemStack thruster = this.items.get(slot + 2);
            if (fuselage.isEmpty() && fins.isEmpty() && thruster.isEmpty()) {
                break;
            }
            rocket = rocket.addStage(fuselage, fins, thruster, fuselage.getCount(), thruster.getCount());
        }
        return rocket;
    }

    public boolean canConstructRocket() {
        return this.items.get(SLOT_RESULT).isEmpty() && rocketData().validate();
    }

    /** Direct port of TileEntityMachineRocketAssembly#construct. */
    public void constructRocket() {
        if (!canConstructRocket()) {
            return;
        }
        this.items.set(SLOT_RESULT, CustomRocketItem.build(rocketData()));
        for (int slot = 0; slot < SLOT_RESULT; slot++) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        if (this.level != null) {
            this.level.playSound(null, this.worldPosition, HbmSoundEvents.MISSILE_ASSEMBLY.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        setChangedAndSync();
    }

    public boolean canDeconstructRocket() {
        if (!(this.items.get(SLOT_RESULT).getItem() instanceof CustomRocketItem)
                || RideableRocketData.read(this.items.get(SLOT_RESULT)) == null) {
            return false;
        }
        for (int slot = 0; slot < SLOT_RESULT; slot++) {
            if (!this.items.get(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Direct port of TileEntityMachineRocketAssembly#deconstruct. */
    public void deconstructRocket() {
        if (!canDeconstructRocket()) {
            return;
        }
        RideableRocketData rocket = RideableRocketData.read(this.items.get(SLOT_RESULT));
        if (rocket == null) {
            return;
        }
        this.items.set(SLOT_CAPSULE, rocket.capsule());
        List<RideableRocketData.Stage> stages = rocket.stages();
        for (int index = 0; index < stages.size(); index++) {
            RideableRocketData.Stage stage = stages.get(stages.size() - 1 - index);
            int slot = 1 + index * 3;
            this.items.set(slot, stage.fuselage().copyWithCount(stage.fuselageCount()));
            this.items.set(slot + 1, stage.fins());
            this.items.set(slot + 2, stage.thruster().copyWithCount(stage.thrusterCount()));
        }
        this.items.set(SLOT_RESULT, ItemStack.EMPTY);
        setChangedAndSync();
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public int outputStart() {
        return SLOT_RESULT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_CAPSULE) {
            if (stack.getItem() instanceof SatelliteChipItem) {
                return com.reinhardt.hbm.satellite.SatelliteSavedData.SatelliteKind.fromItem(stack) != null;
            }
            MissilePartItem.Definition definition = MissilePartItem.definition(stack);
            return definition != null && definition.type() == MissilePartItem.Type.WARHEAD
                    && (definition.warhead() == MissilePartItem.Warhead.APOLLO
                    || definition.warhead() == MissilePartItem.Warhead.SATELLITE);
        }
        if (slot >= 1 && slot < 16) {
            MissilePartItem.Definition definition = MissilePartItem.definition(stack);
            if (definition == null) {
                return false;
            }
            return switch ((slot - 1) % 3) {
                case 0 -> definition.type() == MissilePartItem.Type.FUSELAGE;
                case 1 -> definition.type() == MissilePartItem.Type.FINS;
                case 2 -> definition.type() == MissilePartItem.Type.THRUSTER;
                default -> false;
            };
        }
        // Slot 16 is result-only; ten subsequent slots are the old pair of VOTV
        // drives for each of the five stages.
        return slot >= SLOT_VOTV_FIRST && slot <= SLOT_VOTV_LAST && stack.getItem() instanceof VotvDriveItem;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[0];
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        // The old slot container manually handled the navigation drives; no
        // face was exposed as a generic item bus.
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= SLOT_RESULT;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new RocketAssemblyMenu(containerId, inventory, this);
    }

    @Override
    protected int getMenuData(int index) {
        return switch (index) {
            case 14 -> canConstructRocket() ? 1 : 0;
            case 15 -> canDeconstructRocket() ? 1 : 0;
            default -> super.getMenuData(index);
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                tag.put("Slot" + slot, stack.save(registries));
            }
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }
}
