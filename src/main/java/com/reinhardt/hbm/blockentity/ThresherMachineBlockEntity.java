package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.HempPlantBlock;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.MustardWillowPlantBlock;
import com.reinhardt.hbm.client.sound.ThresherClientSounds;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.ScrewdriverItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineThresher}.
 *
 * <p>The machine owns only a fuel tank and a swinging-arm animation; all cutting
 * work happens on the server and the resulting angle is synced to the client,
 * where three interpolation ticks reproduce the old packet smoothing.
 */
public final class ThresherMachineBlockEntity extends AbstractMachineBlockEntity
        implements MachineAudioState {
    public static final String MACHINE_ID = "machine_thresher";
    public static final int TANK_CAPACITY = 100;
    private static final float MAX_ANGLE = 82.5F;
    private static final float ANGLE_STEP = MAX_ANGLE / 60.0F;

    private final HbmFluidTank fuelTank;
    private boolean on;
    private boolean suspended;
    private int delay;
    private int state;
    private float angle;
    private float previousAngle;
    private float spin;
    private float previousSpin;
    private float syncAngle;
    private int turnProgress;

    public ThresherMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.THRESHER_MACHINE.get(), pos, state, 0, TANK_CAPACITY);
        this.fuelTank = this.tanks[0];
        this.fuelTank.setType(HbmFluids.byName("woodoil").orElse(HbmFluids.none()));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ThresherMachineBlockEntity thresher) {
        if (level.isClientSide) {
            thresher.tickClient();
            return;
        }
        thresher.tickServer(level);
    }

    // ------------------------------------------------------------------
    // Server simulation
    // ------------------------------------------------------------------

    private void tickServer(Level level) {
        boolean previousOn = this.on;
        float previousAngle = this.angle;
        HbmFluidDefinition previousTankType = this.fuelTank.type();
        int previousTankAmount = this.fuelTank.amount();
        if (level.getGameTime() % 20L == 0L && !this.suspended) {
            if (this.fuelTank.amount() > 0 && isFuel(this.fuelTank.type())) {
                this.fuelTank.drain(this.fuelTank.type(), 1, false);
                this.on = true;
            } else {
                this.on = false;
            }
        }
        if (!this.on || this.suspended) {
            this.syncAngle = this.angle;
            syncState(level, previousOn, previousAngle, previousTankType, previousTankAmount);
            return;
        }

        if (this.state == 0) {
            this.delay--;
            if (this.delay <= 0) {
                this.state = 1;
            }
        }

        this.previousAngle = this.angle;
        this.angle = switch (this.state) {
            case 1 -> Math.min(MAX_ANGLE, this.angle + ANGLE_STEP);
            case 2 -> Math.max(0.0F, this.angle - ANGLE_STEP);
            default -> this.angle;
        };

        if (this.state == 1 && this.angle >= MAX_ANGLE) {
            this.angle = MAX_ANGLE;
            this.state = 2;
        } else if (this.state == 2 && this.angle <= 0.0F) {
            this.angle = 0.0F;
            this.state = 0;
            this.delay = 200 + level.random.nextInt(100);
        }

        if (this.angle > 0.0F) {
            Vec3 end = armTip();
            damageEntities(level, end);
            Direction side = cutSide();
            for (int index = -3; index <= 3; index++) {
                BlockPos target = BlockPos.containing(end.x + side.getStepX() * index, this.worldPosition.getY(),
                        end.z + side.getStepZ() * index);
                BlockState targetState = level.getBlockState(target);
                if (targetState.isSolidRender(level, target) && !canCut(targetState)) {
                    this.state = 2;
                    break;
                }
                processTarget(level, target, targetState);
            }
        }

        this.syncAngle = this.angle;
        syncState(level, previousOn, previousAngle, previousTankType, previousTankAmount);
    }

    /** Mirrors {@code TileEntityLoadedBase#networkPackNT(100)}: on change, otherwise once per second. */
    private void syncState(Level level, boolean previousOn, float previousAngle,
                           @Nullable HbmFluidDefinition previousTankType, int previousTankAmount) {
        boolean changed = previousOn != this.on
                || Float.compare(previousAngle, this.angle) != 0
                || previousTankType != this.fuelTank.type()
                || previousTankAmount != this.fuelTank.amount();
        if (changed || level.getGameTime() % 20L == 0L) {
            setChangedAndSync();
        } else {
            setChanged();
        }
    }

    private Vec3 armTip() {
        Direction forward = facing();
        float armAngle = (float) Math.toRadians(MAX_ANGLE - this.angle);
        Vec3 upper = new Vec3(-forward.getStepX() * 4.0D, 0.0D, -forward.getStepZ() * 4.0D);
        Vec3 lower = upper;
        if (forward.getStepZ() != 0) {
            upper = upper.xRot(armAngle);
            lower = lower.xRot(-armAngle);
        }
        if (forward.getStepX() != 0) {
            upper = upper.zRot(armAngle);
            lower = lower.zRot(-armAngle);
        }
        Vec3 pivot = new Vec3(this.worldPosition.getX() + 0.5D - forward.getStepX(), this.worldPosition.getY() + 0.5D,
                this.worldPosition.getZ() + 0.5D - forward.getStepZ());
        Vec3 tip = new Vec3(-forward.getStepX() * 2.0D, 0.0D, -forward.getStepZ() * 2.0D);
        return pivot.add(upper).add(lower).add(tip);
    }

    private void processTarget(Level level, BlockPos pos, BlockState state) {
        if (state.is(Blocks.SUNFLOWER)) {
            if (level.random.nextInt(250) == 0) drop(level, new ItemStack(Blocks.SUNFLOWER), pos);
            return;
        }
        if (state.is(Blocks.TALL_GRASS)) {
            if (level.random.nextInt(100) == 0) drop(level, new ItemStack(Items.WHEAT_SEEDS), pos);
            return;
        }
        if (state.getBlock() instanceof HempPlantBlock || state.getBlock() instanceof MustardWillowPlantBlock) {
            cutTall(level, pos, state);
            return;
        }
        if (state.getBlock() == Blocks.SUGAR_CANE || state.getBlock() == Blocks.CACTUS) {
            cutCane(level, pos, state.getBlock());
            return;
        }
        // BlockStem represented both free and attached stems; both modern stem
        // classes must stay untouched so a mature plant keeps producing fruit.
        if (state.getBlock() instanceof StemBlock || state.getBlock() instanceof AttachedStemBlock) {
            return;
        }
        if (state.is(Blocks.NETHER_WART)) {
            if (state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE) {
                cutCrop(level, pos, state);
            }
            return;
        }
        if (state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)) {
            cutCrop(level, pos, state);
            return;
        }
        if (state.getBlock() instanceof BonemealableBlock growable
                && !growable.isValidBonemealTarget(level, pos, state)) {
            cutCrop(level, pos, state);
        }
    }

    private static boolean canCut(BlockState state) {
        Block block = state.getBlock();
        return block instanceof BonemealableBlock
                || state.is(Blocks.NETHER_WART)
                || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.MELON);
    }

    private void cutTall(Level level, BlockPos pos, BlockState state) {
        int matureAge;
        if (state.getBlock() instanceof HempPlantBlock) {
            matureAge = state.getValue(HempPlantBlock.AGE);
            if (matureAge != HempPlantBlock.MATURE) {
                return;
            }
        } else if (state.getBlock() instanceof MustardWillowPlantBlock) {
            matureAge = state.getValue(MustardWillowPlantBlock.AGE);
            if (matureAge != MustardWillowPlantBlock.CD4) {
                return;
            }
        } else {
            return;
        }
        BlockPos upper = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
                ? pos
                : pos.above();
        BlockState upperState = level.getBlockState(upper);
        if (upperState.getBlock() != state.getBlock()
                || upperState.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) != DoubleBlockHalf.UPPER
                || (upperState.getBlock() instanceof HempPlantBlock
                && upperState.getValue(HempPlantBlock.AGE) != matureAge)
                || (upperState.getBlock() instanceof MustardWillowPlantBlock
                && upperState.getValue(MustardWillowPlantBlock.AGE) != matureAge)) {
            return;
        }
        level.levelEvent(2001, upper, Block.getId(upperState));
        for (ItemStack drop : Block.getDrops(upperState, (ServerLevel) level, upper,
                level.getBlockEntity(upper), null, ItemStack.EMPTY)) {
            drop(level, drop, upper);
        }
        level.setBlock(upper, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    private void cutCane(Level level, BlockPos pos, Block target) {
        int offset = level.getBlockState(pos.below()).is(target) ? -1 : 0;
        for (int index = 2 + offset; index > 0 + offset; index--) {
            BlockPos part = pos.above(index);
            BlockState state = level.getBlockState(part);
            if (!state.is(target)) {
                continue;
            }
            level.levelEvent(2001, part, Block.getId(state));
            for (ItemStack drop : Block.getDrops(state, (ServerLevel) level, part,
                    level.getBlockEntity(part), null, ItemStack.EMPTY)) {
                drop(level, drop, part);
            }
            level.setBlock(part, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void cutCrop(Level level, BlockPos pos, BlockState state) {
        boolean replanted = false;
        BlockState replacement = Blocks.AIR.defaultBlockState();
        level.levelEvent(2001, pos, Block.getId(state));
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(state, (ServerLevel) level, pos,
                level.getBlockEntity(pos), null, ItemStack.EMPTY));
        for (ItemStack drop : drops) {
            if (!replanted && drop.getItem() instanceof net.minecraft.world.item.BlockItem blockItem) {
                BlockState candidate = blockItem.getBlock().defaultBlockState();
                if (candidate.canSurvive(level, pos)) {
                    replacement = candidate;
                    drop.shrink(1);
                    replanted = true;
                }
            }
            drop(level, drop, pos);
        }
        if (!replanted && state.is(Blocks.WHEAT)) {
            replacement = Blocks.WHEAT.defaultBlockState();
        }
        level.setBlock(pos, replacement, Block.UPDATE_ALL);
    }

    private void damageEntities(Level level, Vec3 end) {
        Direction forward = facing();
        Direction side = cutSide();
        AABB area = new AABB(end.x, this.worldPosition.getY() + 0.5D, end.z,
                end.x, this.worldPosition.getY() + 0.5D, end.z)
                .inflate(Math.abs(forward.getStepX() * 0.5D) + Math.abs(side.getStepX() * 4.5D), 0.5D,
                        Math.abs(forward.getStepZ() * 0.5D) + Math.abs(side.getStepZ() * 4.5D));
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, area)) {
            if (!entity.isAlive() || !entity.hurt(level.damageSources().source(HbmDamageTypes.TURBOFAN), 100.0F)) {
                continue;
            }
            if (entity instanceof net.minecraft.world.entity.monster.Monster && !entity.isAlive()) {
                drop(level, legacyItem("nitra_small", 1), entity.blockPosition());
            }
            level.playSound(null, entity.blockPosition(), SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR,
                    SoundSource.BLOCKS, 2.0F, 0.95F + level.random.nextFloat() * 0.2F);
            if (level instanceof ServerLevel serverLevel) {
                int count = Math.min((int) Math.ceil(entity.getMaxHealth() / 4.0F), 250) * 4;
                serverLevel.sendParticles(
                        new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()),
                        entity.getX(), entity.getY() + entity.getBbHeight() * 0.5D, entity.getZ(),
                        count, 0.0D, 0.0D, 0.0D, 0.1D);
            }
        }
    }

    private void drop(Level level, ItemStack stack, BlockPos pos) {
        if (stack.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // MachineThresher is not a BlockDummyable: its old block metadata is the
        // opposite of the modern placement-facing state, and dropItem uses that
        // raw metadata.
        Direction forward = dropDirection();
        ItemEntity item = new ItemEntity(serverLevel,
                this.worldPosition.getX() + 0.5D - forward.getStepX() * 0.75D,
                this.worldPosition.getY(),
                this.worldPosition.getZ() + 0.5D - forward.getStepZ() * 0.75D, stack.copy());
        item.setPickUpDelay(10);
        item.setDeltaMovement(-forward.getStepX() * 0.2D + 0.2D, 0.0D, -forward.getStepZ() * 0.2D);
        serverLevel.addFreshEntity(item);
    }

    private static boolean isFuel(HbmFluidDefinition fluid) {
        return fluid != null && switch (fluid.name()) {
            case "woodoil", "ethanol", "fishoil", "heavyoil", "coalcreosote" -> true;
            default -> false;
        };
    }

    private static ItemStack legacyItem(String path, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", path));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    // ------------------------------------------------------------------
    // Client animation
    // ------------------------------------------------------------------

    private void tickClient() {
        this.previousAngle = this.angle;
        this.previousSpin = this.spin;
        if (this.on && !this.suspended && this.angle > 0.0F) {
            this.spin += 15.0F;
        }
        if (this.spin >= 360.0F) {
            this.spin -= 360.0F;
            this.previousSpin -= 360.0F;
        }
        if (this.turnProgress > 0) {
            float delta = this.syncAngle - this.angle;
            if (Math.abs(delta) <= 0.05F) {
                this.angle = this.syncAngle;
                this.turnProgress = 0;
            } else {
                this.angle += delta / this.turnProgress--;
            }
        } else {
            this.angle = this.syncAngle;
        }
        if (this.on && !this.suspended && this.level != null) {
            // TileEntityMachineThresher emits one stationary smoke particle per client tick.
            Direction forward = facing();
            Direction side = leftSide();
            this.level.addParticle(ParticleTypes.SMOKE,
                    this.worldPosition.getX() + 0.5D + forward.getStepX() * 0.8125D + side.getStepX() * 0.375D,
                    this.worldPosition.getY() + 1.5625D,
                    this.worldPosition.getZ() + 0.5D + forward.getStepZ() * 0.8125D + side.getStepZ() * 0.375D,
                    0.0D, 0.0D, 0.0D);
        }
        ThresherClientSounds.tick(this);
    }

    public float thresherAngle(float partialTick) {
        return this.previousAngle + (this.angle - this.previousAngle) * partialTick;
    }

    public float thresherSpin(float partialTick) {
        return this.previousSpin + (this.spin - this.previousSpin) * partialTick;
    }

    /** Fuel tank exposed for the look overlay and automation. */
    public HbmFluidTank fuelTank() {
        return this.fuelTank;
    }

    public boolean thresherOn() {
        return this.on;
    }

    public boolean thresherSuspended() {
        return this.suspended;
    }

    @Override
    public boolean audioWorking() {
        return this.on;
    }

    @Override
    public boolean audioSuspended() {
        return this.suspended;
    }

    public boolean toggleSuspended() {
        this.suspended = !this.suspended;
        setChangedAndSync();
        return this.suspended;
    }

    /** True when the held stack is one of the two tools this machine reacts to. */
    public boolean canHandleItem(Player player, ItemStack stack) {
        if (!player.isCrouching() && stack.getItem() instanceof FluidIdentifierItem) {
            HbmFluidDefinition fuel = FluidIdentifierItem.primary(stack);
            if (isFuel(fuel)) {
                return true;
            }
        }
        return ScrewdriverItem.isScrewdriver(stack);
    }

    /** Applies the fluid identifier's fuel type; returns false when it does not apply. */
    public boolean handleFuelIdentifier(Player player, ItemStack stack) {
        if (player.isCrouching() || !(stack.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        HbmFluidDefinition fuel = FluidIdentifierItem.primary(stack);
        if (!isFuel(fuel)) {
            return false;
        }
        this.fuelTank.setType(fuel);
        setChangedAndSync();
        player.displayClientMessage(
                Component.literal("Changed type to ")
                        .withStyle(net.minecraft.ChatFormatting.YELLOW)
                        .append(Component.translatable(fuel.translationKey()))
                        .append("!"),
                false);
        return true;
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
        // TileEntityMachineThresher has no container and no empty-hand action.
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
        // TileEntityMachineThresher only subscribed at the two lateral faces.
        if (side != leftSide() && side != rightSide()) {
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
                    .filter(ThresherMachineBlockEntity::isFuel)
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
        tag.putBoolean("thresher_on", this.on);
        tag.putBoolean("thresher_suspended", this.suspended);
        tag.putInt("thresher_state", this.state);
        tag.putFloat("thresher_angle", this.angle);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.fuelTank.load(tag.getCompound("Fuel"));
        this.on = tag.getBoolean("thresher_on");
        this.suspended = tag.getBoolean("thresher_suspended");
        this.delay = 0;
        this.spin = 0.0F;
        this.previousSpin = 0.0F;
        this.state = Math.max(0, Math.min(2, tag.getInt("thresher_state")));
        float savedAngle = Math.max(0.0F, Math.min(MAX_ANGLE, tag.getFloat("thresher_angle")));
        if (this.level != null && this.level.isClientSide) {
            // TileEntityMachineThresher's packet interpolation is three ticks.
            this.syncAngle = savedAngle;
            this.turnProgress = 3;
        } else {
            this.angle = savedAngle;
            this.previousAngle = savedAngle;
            this.syncAngle = savedAngle;
            this.turnProgress = 0;
        }
    }

    // ------------------------------------------------------------------
    // Facing helpers
    // ------------------------------------------------------------------

    private Direction facing() {
        return this.getBlockState().hasProperty(LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }

    /** 1.7.10 {@code dir.getRotation(UP)}. */
    public Direction leftSide() {
        return switch (facing()) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            case EAST -> Direction.SOUTH;
            case UP, DOWN -> throw new IllegalStateException("Thresher requires a horizontal facing");
        };
    }

    /** The opposite intake face, expanded independently instead of deriving a generic rotation. */
    public Direction rightSide() {
        return switch (facing()) {
            case NORTH -> Direction.WEST;
            case SOUTH -> Direction.EAST;
            case WEST -> Direction.SOUTH;
            case EAST -> Direction.NORTH;
            case UP, DOWN -> throw new IllegalStateException("Thresher requires a horizontal facing");
        };
    }

    /** 1.7.10 {@code TileEntityMachineThresher}'s seven-block cutting axis. */
    private Direction cutSide() {
        return switch (facing()) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            case EAST -> Direction.SOUTH;
            case UP, DOWN -> throw new IllegalStateException("Thresher requires a horizontal facing");
        };
    }

    /** Raw 1.7.10 MachineThresher metadata direction used only by its item ejector. */
    private Direction dropDirection() {
        return switch (facing()) {
            case NORTH -> Direction.SOUTH;
            case SOUTH -> Direction.NORTH;
            case WEST -> Direction.EAST;
            case EAST -> Direction.WEST;
            case UP, DOWN -> throw new IllegalStateException("Thresher requires a horizontal facing");
        };
    }
}
