package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.client.sound.AutosawClientSounds;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.ScrewdriverItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineAutosaw}: fuel is consumed once
 * a second, the detector sweeps one degree per tick, and the arm only starts
 * moving after its five-degree cut cone finds a valid target.
 *
 * <p>The tree feller keeps the old 18-connectivity flood fill and assigns every
 * found block to its trunk column, so only the column that was actually hit is
 * harvested.
 */
public final class AutosawMachineBlockEntity extends AbstractMachineBlockEntity
        implements MachineAudioState {
    public static final String MACHINE_ID = "machine_autosaw";
    public static final int TANK_CAPACITY = 100;

    private static final int[][] EIGHTEEN_DIRECTIONS = {
            {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1},
            {1, 1, 0}, {1, -1, 0}, {-1, 1, 0}, {-1, -1, 0},
            {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1},
            {0, 1, 1}, {0, 1, -1}, {0, -1, 1}, {0, -1, -1}
    };

    private final HbmFluidTank fuelTank;
    private boolean on;
    private boolean suspended;
    private float yaw;
    private float pitch;
    private float previousYaw;
    private float previousPitch;
    private float syncYaw;
    private float syncPitch;
    private int turnProgress;
    private int state;
    private int forceSkip;
    private float spin;
    private float previousSpin;

    public AutosawMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.AUTOSAW_MACHINE.get(), pos, state, 0, TANK_CAPACITY);
        this.fuelTank = this.tanks[0];
        this.fuelTank.setType(HbmFluids.byName("woodoil").orElse(HbmFluids.none()));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AutosawMachineBlockEntity autosaw) {
        if (level.isClientSide) {
            autosaw.tickClient();
            return;
        }
        autosaw.tickServer(level);
    }

    // ------------------------------------------------------------------
    // Server simulation
    // ------------------------------------------------------------------

    private void tickServer(Level level) {
        boolean changed = false;
        if (level.getGameTime() % 20L == 0L) {
            boolean wasOn = this.on;
            this.on = false;
            if (!this.suspended && this.fuelTank.amount() > 0) {
                HbmFluidDefinition fuel = this.fuelTank.type();
                if (isFuel(fuel)) {
                    this.fuelTank.drain(fuel, 1, false);
                    this.on = true;
                }
            }
            changed = wasOn != this.on;
        }
        if (!this.on || this.suspended) {
            if (changed) {
                setChangedAndSync();
            }
            return;
        }

        Vec3 armTip = armTip();
        damageEntities(level, armTip);

        if (this.state == 0) {
            this.yaw = (this.yaw + 1.0F) % 360.0F;
            if (this.forceSkip > 0) {
                this.forceSkip--;
            } else if (findTarget(level) != null) {
                this.state = 1;
            }
        }

        cutTip(level, armTip);
        if (this.state == 1) {
            this.pitch = Math.min(80.0F, this.pitch + 2.0F);
            if (this.pitch >= 80.0F) {
                this.state = 2;
            }
        } else if (this.state == 2) {
            this.pitch = Math.max(0.0F, this.pitch - 2.0F);
            if (this.pitch <= 0.0F) {
                this.state = 0;
            }
        }
        // TileEntityMachineAutosaw sends its active pose every server tick; the
        // client mirrors the old three-tick yaw/pitch interpolation.
        setChangedAndSync();
    }

    private Vec3 armTip() {
        double angle = Math.toRadians(80.0F - this.pitch);
        double rotation = -Math.toRadians(this.yaw);
        Vec3 upper = new Vec3(0.0D, 0.0D, -4.0D).xRot((float) angle).yRot((float) rotation);
        Vec3 lower = new Vec3(0.0D, 0.0D, -4.0D).xRot((float) -angle).yRot((float) rotation);
        Vec3 tip = new Vec3(0.0D, 0.0D, -2.0D).yRot((float) rotation);
        return new Vec3(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.75D,
                this.worldPosition.getZ() + 0.5D).add(upper).add(lower).add(tip);
    }

    private void damageEntities(Level level, Vec3 armTip) {
        AABB area = new AABB(armTip.x - 1.0D, armTip.y - 0.25D, armTip.z - 1.0D,
                armTip.x + 1.0D, armTip.y + 0.25D, armTip.z + 1.0D);
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (entity.isAlive() && entity.hurt(level.damageSources().generic(), 100.0F)) {
                level.playSound(null, entity.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR,
                        SoundSource.BLOCKS, 2.0F, 0.95F + level.random.nextFloat() * 0.2F);
            }
        }
    }

    private void cutTip(Level level, Vec3 armTip) {
        int y = (int) Math.floor(armTip.y);
        int minX = (int) Math.floor(armTip.x - 0.5D);
        int maxX = (int) Math.floor(armTip.x + 0.5D);
        int minZ = (int) Math.floor(armTip.z - 0.5D);
        int maxZ = (int) Math.floor(armTip.z + 0.5D);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockPos pos = new BlockPos(x, y, z);
                BlockState state = level.getBlockState(pos);
                if (isCrop(state)) {
                    level.destroyBlock(pos, true);
                } else if (state.is(BlockTags.LOGS)) {
                    fellTree(level, pos);
                    if (this.state == 1) {
                        this.state = 2;
                    }
                }
                if (this.state == 1 && level.getBlockState(pos).isCollisionShapeFullBlock(level, pos)) {
                    this.state = 2;
                    this.forceSkip = 5;
                }
            }
        }
    }

    private static boolean isFuel(HbmFluidDefinition fluid) {
        return fluid != null && switch (fluid.name()) {
            case "woodoil", "ethanol", "fishoil", "heavyoil", "coalcreosote" -> true;
            default -> false;
        };
    }

    private BlockPos findTarget(Level level) {
        double scanAngle = Math.toRadians((this.yaw + 270.0D) % 360.0D);
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                int distanceSquared = dx * dx + dz * dz;
                if (distanceSquared <= 4 || distanceSquared > 81) {
                    continue;
                }
                double angle = Math.atan2(dz, dx);
                double relative = Math.abs((angle - scanAngle + Math.PI) % (Math.PI * 2.0D) - Math.PI);
                if (relative > Math.toRadians(5.0D)) {
                    continue;
                }
                BlockPos pos = this.worldPosition.offset(dx, 1, dz);
                if (isCuttable(level.getBlockState(pos))) {
                    return pos;
                }
            }
        }
        return null;
    }

    private static boolean isCuttable(BlockState state) {
        return state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.FLOWERS);
    }

    private static boolean isCrop(BlockState state) {
        return state.is(BlockTags.LEAVES) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.FLOWERS);
    }

    /** The old machine uses 18-connectivity and assigns nearby trees to their trunk column. */
    private void fellTree(Level level, BlockPos hit) {
        int minY = Math.max(level.getMinBuildHeight(), this.worldPosition.getY() + 1 - 16);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, this.worldPosition.getY() + 1 + 32);
        int maxRadius = 19;
        Map<BlockPos, BlockPos> trunks = new HashMap<>();
        for (int dx = -9; dx <= 9; dx++) {
            for (int dz = -9; dz <= 9; dz++) {
                if (dx * dx + dz * dz > 81) {
                    continue;
                }
                BlockPos probe = this.worldPosition.offset(dx, 1, dz);
                if (!level.getBlockState(probe).is(BlockTags.LOGS)) {
                    continue;
                }
                BlockPos base = probe;
                while (base.getY() > minY && level.getBlockState(base.below()).is(BlockTags.LOGS)) {
                    base = base.below();
                }
                if (canSupportSapling(level, base.below())) {
                    trunks.put(new BlockPos(probe.getX(), -1, probe.getZ()), base);
                }
            }
        }
        BlockPos hitColumn = new BlockPos(hit.getX(), -1, hit.getZ());
        trunks.putIfAbsent(hitColumn, findTrunkBase(level, hit, minY));

        Map<BlockPos, BlockPos> owner = new HashMap<>();
        ArrayDeque<SearchNode> queue = new ArrayDeque<>();
        for (Map.Entry<BlockPos, BlockPos> trunk : trunks.entrySet()) {
            queue.addFirst(new SearchNode(trunk.getValue(), trunk.getKey()));
        }
        while (!queue.isEmpty()) {
            SearchNode node = queue.removeFirst();
            if (owner.putIfAbsent(node.position(), node.column()) != null) {
                continue;
            }
            for (int[] direction : EIGHTEEN_DIRECTIONS) {
                BlockPos next = node.position().offset(direction[0], direction[1], direction[2]);
                int dx = next.getX() - this.worldPosition.getX();
                int dz = next.getZ() - this.worldPosition.getZ();
                if (next.getY() < minY || next.getY() > maxY || dx * dx + dz * dz > maxRadius * maxRadius
                        || owner.containsKey(next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (!state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES)) {
                    continue;
                }
                SearchNode nextNode = new SearchNode(next, node.column());
                if (direction[0] == 0 && direction[2] == 0) {
                    queue.addFirst(nextNode);
                } else {
                    queue.addLast(nextNode);
                }
            }
        }

        for (Map.Entry<BlockPos, BlockPos> entry : owner.entrySet()) {
            if (!hitColumn.equals(entry.getValue())) {
                continue;
            }
            BlockPos pos = entry.getKey();
            BlockState state = level.getBlockState(pos);
            if (state.is(BlockTags.LOGS) && isWithinWorkingArea(pos) && canSupportSapling(level, pos.below())) {
                level.destroyBlock(pos, true);
                level.setBlock(pos, saplingForLog(state), Block.UPDATE_ALL);
            } else {
                level.destroyBlock(pos, true);
            }
        }
    }

    private BlockPos findTrunkBase(Level level, BlockPos hit, int minY) {
        BlockPos base = hit;
        while (base.getY() > minY && level.getBlockState(base.below()).is(BlockTags.LOGS)) {
            base = base.below();
        }
        return base;
    }

    private boolean isWithinWorkingArea(BlockPos pos) {
        int dx = pos.getX() - this.worldPosition.getX();
        int dz = pos.getZ() - this.worldPosition.getZ();
        int distanceSquared = dx * dx + dz * dz;
        return distanceSquared > 4 && distanceSquared <= 81;
    }

    private static boolean canSupportSapling(Level level, BlockPos pos) {
        return level.getBlockState(pos)
                .canSustainPlant(level, pos, Direction.UP, Blocks.OAK_SAPLING.defaultBlockState()).isTrue();
    }

    private static BlockState saplingForLog(BlockState log) {
        Block block = log.getBlock();
        if (block == Blocks.SPRUCE_LOG) return Blocks.SPRUCE_SAPLING.defaultBlockState();
        if (block == Blocks.BIRCH_LOG) return Blocks.BIRCH_SAPLING.defaultBlockState();
        if (block == Blocks.JUNGLE_LOG) return Blocks.JUNGLE_SAPLING.defaultBlockState();
        if (block == Blocks.ACACIA_LOG) return Blocks.ACACIA_SAPLING.defaultBlockState();
        if (block == Blocks.DARK_OAK_LOG) return Blocks.DARK_OAK_SAPLING.defaultBlockState();
        if (block == Blocks.CHERRY_LOG) return Blocks.CHERRY_SAPLING.defaultBlockState();
        return Blocks.OAK_SAPLING.defaultBlockState();
    }

    private record SearchNode(BlockPos position, BlockPos column) {
    }

    // ------------------------------------------------------------------
    // Client animation
    // ------------------------------------------------------------------

    private void tickClient() {
        this.previousYaw = this.yaw;
        this.previousPitch = this.pitch;
        this.previousSpin = this.spin;
        if (this.on && !this.suspended) {
            this.spin += 15.0F;
        }
        if (this.spin >= 360.0F) {
            this.spin -= 360.0F;
            this.previousSpin -= 360.0F;
        }
        if (this.turnProgress > 0) {
            this.yaw += Mth.wrapDegrees(this.syncYaw - this.yaw) / this.turnProgress;
            this.pitch += Mth.wrapDegrees(this.syncPitch - this.pitch) / this.turnProgress;
            this.turnProgress--;
        } else {
            this.yaw = this.syncYaw;
            this.pitch = this.syncPitch;
        }
        AutosawClientSounds.tick(this);
    }

    public float autosawYaw(float partialTick) {
        return this.previousYaw + (this.yaw - this.previousYaw) * partialTick;
    }

    public float autosawPitch(float partialTick) {
        return this.previousPitch + (this.pitch - this.previousPitch) * partialTick;
    }

    public float autosawSpin(float partialTick) {
        return this.previousSpin + (this.spin - this.previousSpin) * partialTick;
    }

    @Override
    public boolean audioWorking() {
        return this.on;
    }

    @Override
    public boolean audioSuspended() {
        return this.suspended;
    }

    public boolean autosawSuspended() {
        return this.suspended;
    }

    public boolean toggleSuspended() {
        this.suspended = !this.suspended;
        setChangedAndSync();
        return this.suspended;
    }

    public boolean canHandleItem(ItemStack stack) {
        return isFuelIdentifier(stack) || ScrewdriverItem.isScrewdriver(stack);
    }

    public boolean handleFuelIdentifier(ItemStack stack) {
        if (!(stack.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        HbmFluidDefinition fuel = FluidIdentifierItem.primary(stack);
        if (!isFuel(fuel)) {
            return false;
        }
        this.fuelTank.setType(fuel);
        setChangedAndSync();
        return true;
    }

    private static boolean isFuelIdentifier(ItemStack stack) {
        if (!(stack.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        return isFuel(FluidIdentifierItem.primary(stack));
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public boolean hasMenu() {
        return false;
    }

    @Override
    public long energyCapacity() {
        return 0L;
    }

    @Override
    public int outputStart() {
        return 0;
    }

    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        // TileEntityMachineAutosaw subscribed from every direction except UP.
        if (side == Direction.UP) {
            return null;
        }
        return new FuelHandler();
    }

    /** Insert-only tank exposure: the old handler advertised no drain faces. */
    private final class FuelHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return fuelTank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return fuelTank.capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return !stack.isEmpty() && HbmFluids.fromNeoFluid(stack.getFluid())
                    .filter(AutosawMachineBlockEntity::isFuel)
                    .isPresent();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (!isFuel(fluid)) {
                return 0;
            }
            int filled = fuelTank.fill(fluid, resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChanged();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return FluidStack.EMPTY;
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Fuel", this.fuelTank.save());
        tag.putBoolean("autosaw_on", this.on);
        tag.putBoolean("autosaw_suspended", this.suspended);
        tag.putFloat("autosaw_yaw", this.yaw);
        tag.putFloat("autosaw_pitch", this.pitch);
        tag.putInt("autosaw_state", this.state);
        tag.putInt("autosaw_force_skip", this.forceSkip);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.fuelTank.load(tag.getCompound("Fuel"));
        this.on = tag.getBoolean("autosaw_on");
        this.suspended = tag.getBoolean("autosaw_suspended");
        float savedYaw = tag.getFloat("autosaw_yaw");
        float savedPitch = tag.getFloat("autosaw_pitch");
        this.state = Math.max(0, Math.min(2, tag.getInt("autosaw_state")));
        this.forceSkip = Math.max(0, tag.getInt("autosaw_force_skip"));
        if (this.level != null && this.level.isClientSide) {
            // TileEntityMachineAutosaw#deserialize assigns a three-tick turn window.
            this.syncYaw = savedYaw;
            this.syncPitch = savedPitch;
            this.turnProgress = 3;
        } else {
            this.yaw = savedYaw;
            this.pitch = savedPitch;
            this.previousYaw = savedYaw;
            this.previousPitch = savedPitch;
            this.syncYaw = savedYaw;
            this.syncPitch = savedPitch;
            this.turnProgress = 0;
        }
    }

    /** Fuel tank exposed for the look overlay and automation. */
    public HbmFluidTank fuelTank() {
        return this.fuelTank;
    }
}
