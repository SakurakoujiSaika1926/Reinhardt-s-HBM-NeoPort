package com.reinhardt.hbm.blockentity.rbmk;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.RbmkComponentBlockEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public final class RbmkCraneConsoleBlockEntity extends RbmkComponentBlockEntity {
    private BlockPos linkedReactor;
    private BlockPos craneCenter;
    private int craneSpanF;
    private int craneSpanB;
    private int craneSpanL;
    private int craneSpanR;
    private int craneHeight;
    private int craneRotationOffset;
    private double craneLastTiltFront;
    private double craneLastTiltLeft;
    private double craneTiltFront;
    private double craneTiltLeft;
    private double craneLastPosFront;
    private double craneLastPosLeft;
    private double cranePosFront;
    private double cranePosLeft;
    private double craneLastProgress = 1.0D;
    private double craneProgress = 1.0D;
    private boolean craneGoesDown;
    private ItemStack craneLoadedItem = ItemStack.EMPTY;
    private double craneLoadedHeat;
    private double craneLoadedEnrichment;
    private boolean craneInputUp;
    private boolean craneInputDown;
    private boolean craneInputLeft;
    private boolean craneInputRight;
    private boolean craneInputLoad;
    @Nullable
    private UUID craneInputPlayer;

    public RbmkCraneConsoleBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.RBMK_CRANE_CONSOLE.get(), pos, blockState);
    }

    @Override
    public BlockPos consoleTarget() {
        return linkedReactor;
    }

    @Override
    public void setConsoleTarget(BlockPos target) {
        linkedReactor = target.immutable();
        if (level != null && !level.isClientSide) {
            setupCrane(target);
        }
        setChangedAndSync();
    }

    @Override
    public boolean craneIsSetUp() {
        return craneCenter != null;
    }

    @Override
    public BlockPos craneCenter() {
        return craneCenter;
    }

    @Override
    public int craneSpanF() {
        return craneSpanF;
    }

    @Override
    public int craneSpanB() {
        return craneSpanB;
    }

    @Override
    public int craneSpanL() {
        return craneSpanL;
    }

    @Override
    public int craneSpanR() {
        return craneSpanR;
    }

    @Override
    public int craneHeight() {
        return craneHeight;
    }

    @Override
    public int craneRotationOffset() {
        return craneRotationOffset;
    }

    @Override
    protected double craneLastTiltFront() {
        return craneLastTiltFront;
    }

    @Override
    protected double craneTiltFront() {
        return craneTiltFront;
    }

    @Override
    protected double craneLastTiltLeft() {
        return craneLastTiltLeft;
    }

    @Override
    protected double craneTiltLeft() {
        return craneTiltLeft;
    }

    @Override
    protected double craneLastPosFront() {
        return craneLastPosFront;
    }

    @Override
    protected double cranePosFront() {
        return cranePosFront;
    }

    @Override
    protected double craneLastPosLeft() {
        return craneLastPosLeft;
    }

    @Override
    protected double cranePosLeft() {
        return cranePosLeft;
    }

    @Override
    protected double craneLastProgress() {
        return craneLastProgress;
    }

    @Override
    protected double craneProgress() {
        return craneProgress;
    }

    @Override
    public boolean craneHasLoadedItem() {
        return !craneLoadedItem.isEmpty();
    }

    @Override
    public boolean craneIsLoading() {
        return craneProgress != 1.0D;
    }

    @Override
    public double craneLoadedHeat() {
        return craneLoadedHeat;
    }

    @Override
    public double craneLoadedEnrichment() {
        return craneLoadedEnrichment;
    }

    @Override
    public boolean craneAboveValidTarget() {
        if (level == null) {
            return false;
        }
        return isCraneLoadableTarget(craneTargetColumn(level));
    }

    @Override
    public boolean isPlayerInCraneOperationArea(Player player) {
        return player.getBoundingBox().intersects(craneOperationArea());
    }

    @Override
    public void cycleCraneRotation() {
        craneRotationOffset = (craneRotationOffset + 90) % 360;
        setChangedAndSync();
    }

    @Override
    public void applyCraneInput(Player player, boolean up, boolean down, boolean left, boolean right, boolean load) {
        if (level == null || level.isClientSide) {
            clearCraneInput();
            return;
        }
        Player first = firstCraneOperator();
        if (first == null) {
            clearCraneInput();
            return;
        }
        if (!first.getUUID().equals(player.getUUID())) {
            return;
        }
        craneInputPlayer = first.getUUID();
        craneInputUp = up;
        craneInputDown = down;
        craneInputLeft = left;
        craneInputRight = right;
        craneInputLoad = load;
    }

    @Override
    public void applyClientCraneVisualInput(boolean up, boolean down, boolean left, boolean right) {
        if (level == null || !level.isClientSide || craneIsLoading()) {
            return;
        }
        if (up && !down) {
            craneTiltFront = 30.0D;
        } else if (!up && down) {
            craneTiltFront = -30.0D;
        }
        if (left && !right) {
            craneTiltLeft = 30.0D;
        } else if (!left && right) {
            craneTiltLeft = -30.0D;
        }
        publishRenderSnapshot(false);
    }

    @Override
    protected void clientTickComponent(Level level, BlockPos pos) {
        craneLastTiltFront = craneTiltFront;
        craneLastTiltLeft = craneTiltLeft;
        craneTiltFront = 0.0D;
        craneTiltLeft = 0.0D;
        publishRenderSnapshot(false);
    }

    private void setupCrane(BlockPos target) {
        if (level == null) {
            return;
        }
        craneCenter = target.immutable().above(RbmkComponentBlock.columnHeight(level));
        int girderY = craneCenter.getY() + 6;
        Direction dir = getBlockState().getValue(RbmkComponentBlock.FACING).getOpposite();
        craneSpanF = findCraneRoomExtent(target.getX(), girderY, target.getZ(), dir, 16);
        dir = dir.getClockWise();
        craneSpanR = findCraneRoomExtent(target.getX(), girderY, target.getZ(), dir, 16);
        dir = dir.getClockWise();
        craneSpanB = findCraneRoomExtent(target.getX(), girderY, target.getZ(), dir, 16);
        dir = dir.getClockWise();
        craneSpanL = findCraneRoomExtent(target.getX(), girderY, target.getZ(), dir, 16);
        craneHeight = 7;
    }

    private int findCraneRoomExtent(int x, int y, int z, Direction direction, int max) {
        if (level == null) {
            return 0;
        }
        for (int i = 1; i < max; i++) {
            BlockPos pos = new BlockPos(x + direction.getStepX() * i, y, z + direction.getStepZ() * i);
            if (!level.getBlockState(pos).isAir()) {
                return i - 1;
            }
        }
        return max;
    }

    @Nullable
    private RbmkComponentBlockEntity craneTargetColumn(Level level) {
        if (craneCenter == null) {
            return null;
        }
        Direction dir = getBlockState().getValue(RbmkComponentBlock.FACING);
        Direction left = dir.getCounterClockWise();
        int x = (int) Math.floor(craneCenter.getX() - dir.getStepX() * cranePosFront - left.getStepX() * cranePosLeft + 0.5D);
        int y = craneCenter.getY() - 1;
        int z = (int) Math.floor(craneCenter.getZ() - dir.getStepZ() * cranePosFront - left.getStepZ() * cranePosLeft + 0.5D);
        BlockPos targetPos = new BlockPos(x, y, z);
        BlockEntity blockEntity = level.getBlockEntity(targetPos);
        if (blockEntity instanceof MachineDummyBlockEntity dummy) {
            blockEntity = level.getBlockEntity(dummy.getCorePos());
        }
        return blockEntity instanceof RbmkComponentBlockEntity rbmk && rbmk.kind().isColumn() ? rbmk : null;
    }

    private static boolean isCraneLoadableTarget(@Nullable RbmkComponentBlockEntity target) {
        return target != null
                && (target.kind().acceptsFuel() || target.kind() == RbmkComponentBlock.Kind.STORAGE);
    }

    private AABB craneOperationArea() {
        Direction dir = getBlockState().getValue(RbmkComponentBlock.FACING);
        Direction side = dir.getClockWise();
        double minX = worldPosition.getX() + 0.5D - side.getStepX() * 1.5D;
        double maxX = worldPosition.getX() + 0.5D + side.getStepX() * 1.5D + dir.getStepX() * 2.0D;
        double minZ = worldPosition.getZ() + 0.5D - side.getStepZ() * 1.5D;
        double maxZ = worldPosition.getZ() + 0.5D + side.getStepZ() * 1.5D + dir.getStepZ() * 2.0D;
        return new AABB(
                Math.min(minX, maxX),
                worldPosition.getY(),
                Math.min(minZ, maxZ),
                Math.max(minX, maxX),
                worldPosition.getY() + 2.0D,
                Math.max(minZ, maxZ)
        );
    }

    @Nullable
    private Player firstCraneOperator() {
        if (level == null) {
            return null;
        }
        List<Player> players = level.getEntitiesOfClass(Player.class, craneOperationArea());
        return players.isEmpty() ? null : players.get(0);
    }

    private void clearCraneInput() {
        craneInputPlayer = null;
        craneInputUp = false;
        craneInputDown = false;
        craneInputLeft = false;
        craneInputRight = false;
        craneInputLoad = false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("crane", craneCenter != null);
        if (craneCenter != null) {
            tag.putLong("craneCenter", craneCenter.asLong());
        }
        tag.putInt("craneRotationOffset", craneRotationOffset);
        tag.putInt("craneSpanF", craneSpanF);
        tag.putInt("craneSpanB", craneSpanB);
        tag.putInt("craneSpanL", craneSpanL);
        tag.putInt("craneSpanR", craneSpanR);
        tag.putInt("craneHeight", craneHeight);
        tag.putDouble("cranePosFront", cranePosFront);
        tag.putDouble("cranePosLeft", cranePosLeft);
        if (!craneLoadedItem.isEmpty()) {
            tag.put("craneLoadedItem", craneLoadedItem.saveOptional(registries));
        }
        if (linkedReactor != null) {
            tag.putLong("linkedReactor", linkedReactor.asLong());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        boolean clientUpdate = level != null && level.isClientSide && tag.getBoolean("craneRenderSync");
        double previousTiltFront = craneTiltFront;
        double previousTiltLeft = craneTiltLeft;
        double previousPosFront = cranePosFront;
        double previousPosLeft = cranePosLeft;
        double previousProgress = craneProgress;
        craneCenter = tag.getBoolean("crane") ? BlockPos.of(tag.getLong("craneCenter")) : null;
        craneRotationOffset = tag.getInt("craneRotationOffset");
        craneSpanF = tag.getInt("craneSpanF");
        craneSpanB = tag.getInt("craneSpanB");
        craneSpanL = tag.getInt("craneSpanL");
        craneSpanR = tag.getInt("craneSpanR");
        craneHeight = tag.getInt("craneHeight");
        craneTiltFront = clientUpdate ? tag.getDouble("craneTiltFront") : 0.0D;
        craneLastTiltFront = clientUpdate ? previousTiltFront : craneTiltFront;
        craneTiltLeft = clientUpdate ? tag.getDouble("craneTiltLeft") : 0.0D;
        craneLastTiltLeft = clientUpdate ? previousTiltLeft : craneTiltLeft;
        cranePosFront = tag.getDouble("cranePosFront");
        craneLastPosFront = clientUpdate ? previousPosFront : cranePosFront;
        cranePosLeft = tag.getDouble("cranePosLeft");
        craneLastPosLeft = clientUpdate ? previousPosLeft : cranePosLeft;
        craneProgress = clientUpdate && tag.contains("craneProgress") ? tag.getDouble("craneProgress") : 1.0D;
        craneLastProgress = clientUpdate ? previousProgress : craneProgress;
        craneGoesDown = clientUpdate && tag.getBoolean("craneGoesDown");
        craneLoadedHeat = clientUpdate ? tag.getDouble("craneLoadedHeat") : 0.0D;
        craneLoadedEnrichment = clientUpdate ? tag.getDouble("craneLoadedEnrichment") : 0.0D;
        craneLoadedItem = ItemStack.parseOptional(registries, tag.getCompound("craneLoadedItem"));
        linkedReactor = tag.contains("linkedReactor") ? BlockPos.of(tag.getLong("linkedReactor")) : null;
        super.loadAdditional(tag, registries);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putBoolean("craneRenderSync", true);
        tag.putDouble("craneTiltFront", craneTiltFront);
        tag.putDouble("craneTiltLeft", craneTiltLeft);
        tag.putDouble("craneProgress", craneProgress);
        tag.putBoolean("craneGoesDown", craneGoesDown);
        tag.putDouble("craneLoadedHeat", craneLoadedHeat);
        tag.putDouble("craneLoadedEnrichment", craneLoadedEnrichment);
        return tag;
    }

    @Override
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
        tickCraneConsole(level);
    }

    private void tickCraneConsole(Level level) {
        craneLastTiltFront = craneTiltFront;
        craneLastTiltLeft = craneTiltLeft;
        craneLastPosFront = cranePosFront;
        craneLastPosLeft = cranePosLeft;
        craneLastProgress = craneProgress;

        RbmkComponentBlockEntity aboveColumn = craneTargetColumn(level);
        if (aboveColumn != null) {
            aboveColumn.setCraneIndicator(10);
        }

        if (craneGoesDown) {
            if (craneProgress > 0.0D) {
                craneProgress -= 0.04D;
            } else {
                craneProgress = 0.0D;
                craneGoesDown = false;
                craneInteractWithTarget(aboveColumn);
            }
        } else if (craneProgress != 1.0D) {
            craneProgress = Math.min(1.0D, craneProgress + 0.04D);
        }

        craneTiltFront = 0.0D;
        craneTiltLeft = 0.0D;
        // The legacy tick read only the first player returned by its AABB
        // query. Keep that ordering and discard stale input when the first
        // player changes or leaves the area.
        Player operator = firstCraneOperator();
        boolean operatorOwnsInput = operator != null
                && operator.getUUID().equals(craneInputPlayer);
        if (!operatorOwnsInput) {
            clearCraneInput();
        }
        if (!craneIsLoading() && operatorOwnsInput) {
            if (craneInputUp && !craneInputDown) {
                craneTiltFront = 30.0D;
                cranePosFront += 0.05D;
            }
            if (!craneInputUp && craneInputDown) {
                craneTiltFront = -30.0D;
                cranePosFront -= 0.05D;
            }
            if (craneInputLeft && !craneInputRight) {
                craneTiltLeft = 30.0D;
                cranePosLeft += 0.05D;
            }
            if (!craneInputLeft && craneInputRight) {
                craneTiltLeft = -30.0D;
                cranePosLeft -= 0.05D;
            }
            if (craneInputLoad) {
                craneGoesDown = true;
            }
        }

        cranePosFront = Mth.clamp(cranePosFront, -craneSpanB, craneSpanF);
        cranePosLeft = Mth.clamp(cranePosLeft, -craneSpanR, craneSpanL);

        if (craneLoadedItem.getItem() instanceof RbmkFuelRodItem) {
            craneLoadedHeat = RbmkFuelRodItem.hullHeat(craneLoadedItem);
            craneLoadedEnrichment = Math.max(0.0D, 1.0D - RbmkFuelRodItem.depletion(craneLoadedItem));
        } else {
            craneLoadedHeat = 0.0D;
            craneLoadedEnrichment = 0.0D;
        }
        setChangedAndSync();
    }

    private boolean craneCanTargetInteract(@Nullable RbmkComponentBlockEntity target) {
        if (!isCraneLoadableTarget(target)) {
            return false;
        }
        if (!craneLoadedItem.isEmpty()) {
            return craneCanLoad(target, craneLoadedItem);
        }
        return craneCanUnload(target);
    }

    private void craneInteractWithTarget(@Nullable RbmkComponentBlockEntity target) {
        if (!craneCanTargetInteract(target)) {
            return;
        }
        if (!craneLoadedItem.isEmpty()) {
            // TileEntityRBMKRod/TileEntityRBMKStorage.load() copied the whole
            // supplied stack; do not silently truncate a legacy stack here.
            target.setItemAt(craneLoadSlot(target), craneLoadedItem.copy());
            craneLoadedItem = ItemStack.EMPTY;
            target.setChangedAndSync();
        } else {
            int slot = craneUnloadSlot(target);
            craneLoadedItem = target.itemAt(slot).copy();
            target.setItemAt(slot, ItemStack.EMPTY);
            target.setChangedAndSync();
        }
        setChangedAndSync();
    }

    private boolean craneCanLoad(RbmkComponentBlockEntity target, ItemStack stack) {
        if (!isCraneLoadableTarget(target) || stack.isEmpty()) {
            return false;
        }
        if (target.kind().acceptsFuel()) {
            return target.itemAt(SLOT_FUEL).isEmpty();
        }
        return target.kind() == RbmkComponentBlock.Kind.STORAGE && target.itemAt(11).isEmpty();
    }

    private boolean craneCanUnload(RbmkComponentBlockEntity target) {
        if (!isCraneLoadableTarget(target)) {
            return false;
        }
        if (target.kind().acceptsFuel()) {
            return !target.itemAt(SLOT_FUEL).isEmpty();
        }
        return target.kind() == RbmkComponentBlock.Kind.STORAGE && !target.itemAt(0).isEmpty();
    }

    private int craneLoadSlot(RbmkComponentBlockEntity target) {
        return target.kind() == RbmkComponentBlock.Kind.STORAGE ? 11 : SLOT_FUEL;
    }

    private int craneUnloadSlot(RbmkComponentBlockEntity target) {
        return target.kind() == RbmkComponentBlock.Kind.STORAGE ? 0 : SLOT_FUEL;
    }
}
