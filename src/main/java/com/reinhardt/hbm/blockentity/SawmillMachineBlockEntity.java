package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.entity.SawbladeEntity;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmDamageTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntitySawmill}: it pulls heat from the block
 * below, spins a blade proportional to the received heat, cuts logs/planks/sticks
 * and ejects the blade after 300 ticks of overspeed.
 *
 * <p>The machine has no GUI; the old right-click and empty-hand paths are kept
 * because they are how the blade is inserted and the outputs are collected.
 */
public final class SawmillMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_sawmill";
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT = 1;
    public static final int SLOT_SAWDUST = 2;
    public static final int SLOT_COUNT = 3;
    /** Legacy {@code MachineSawmill} work time. */
    public static final int PROCESS_TIME = 600;

    private boolean hasBlade = true;
    private int heat;
    private float rotation;
    private float rotationSpeed;
    private int warnCooldown;
    private int overspeed;

    public SawmillMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.SAWMILL_MACHINE.get(), pos, state, SLOT_COUNT);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, SawmillMachineBlockEntity sawmill) {
        if (level.isClientSide) {
            // The blade and gears interpolate from the synced rotation fields.
            return;
        }
        sawmill.tickServer(level);
    }

    private void tickServer(Level level) {
        if (!this.hasBlade) {
            this.progress = 0;
            this.heat = 0;
            this.rotationSpeed = 0.0F;
            this.warnCooldown = 0;
            this.overspeed = 0;
            return;
        }

        BlockEntity below = level.getBlockEntity(this.worldPosition.below());
        if (below instanceof HeatSourceBlockEntity source) {
            int pulled = (int) (source.getHeatStored() * 0.1D);
            if (pulled > 0) {
                source.useHeat(pulled);
                this.heat += pulled;
            } else {
                this.heat = Math.max(this.heat - Math.max(this.heat / 1000, 1), 0);
            }
        } else {
            this.heat = Math.max(this.heat - Math.max(this.heat / 1000, 1), 0);
        }

        int receivedHeat = this.heat;
        this.rotationSpeed = receivedHeat * 25.0F / 300.0F;
        this.rotation = (this.rotation + this.rotationSpeed) % 360.0F;
        boolean changed = false;
        if (this.heat >= 100) {
            ItemStack result = sawmillOutput(level, this.items.get(SLOT_INPUT));
            if (!result.isEmpty()) {
                this.progress += this.heat / 10;
                if (this.progress >= PROCESS_TIME) {
                    this.progress = 0;
                    // TileEntitySawmill clears the singleton input and overwrites
                    // both output slots at completion, including automation cases.
                    this.items.set(SLOT_INPUT, ItemStack.EMPTY);
                    this.items.set(SLOT_OUTPUT, result.copy());
                    if (!isSawdust(result)) {
                        float chance = result.is(Items.STICK) ? 0.1F : 0.5F;
                        if (level.random.nextFloat() < chance) {
                            ItemStack sawdust = legacyItem("powder_sawdust", 1);
                            if (!sawdust.isEmpty()) {
                                this.items.set(SLOT_SAWDUST, sawdust);
                            }
                        }
                    }
                    this.completed++;
                    changed = true;
                }
            } else if (this.progress != 0) {
                this.progress = 0;
                changed = true;
            }
            damageEntities(level);
        } else if (this.progress != 0) {
            this.progress = 0;
            changed = true;
        }

        if (this.warnCooldown > 0) {
            this.warnCooldown--;
        }
        if (this.heat > 300) {
            this.overspeed++;
            if (this.overspeed > 60 && this.warnCooldown == 0) {
                this.warnCooldown = 100;
                level.playSound(null, this.worldPosition, HbmSoundEvents.WARN_OVERSPEED.get(),
                        SoundSource.BLOCKS, 2.0F, 1.0F);
            }
            if (this.overspeed > 300) {
                ejectBlade(level);
                changed = true;
            }
        } else {
            this.overspeed = 0;
        }

        // The old tile clears received heat at the end of every server tick.
        this.heat = 0;
        // 1.7.10 sent the received heat to the client so the blade and both gears
        // could continue their local interpolation. Synchronize the same state at
        // a bounded cadence instead of forcing a block update for every tick.
        if (changed || level.getGameTime() % 5L == 0L) {
            setChangedAndSync();
        }
    }

    private void damageEntities(Level level) {
        // TileEntitySawmill uses a 0.125-block blade strip, rotated with
        // ForgeDirection#getRotation(UP) rather than the machine render yaw.
        Direction forward = facing();
        Direction bladeSide = bladeSide();
        double centerX = this.worldPosition.getX() + 0.5D + bladeSide.getStepX() * 0.9375D;
        double centerZ = this.worldPosition.getZ() + 0.5D + bladeSide.getStepZ() * 0.9375D;
        double halfX = Math.abs(forward.getStepX()) + Math.abs(bladeSide.getStepX()) * 0.0625D;
        double halfZ = Math.abs(forward.getStepZ()) + Math.abs(bladeSide.getStepZ()) * 0.0625D;
        AABB cutter = new AABB(centerX - halfX, this.worldPosition.getY() + 0.375D, centerZ - halfZ,
                centerX + halfX, this.worldPosition.getY() + 2.375D, centerZ + halfZ);

        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, cutter)) {
            if (!entity.isAlive() || !entity.hurt(level.damageSources().source(HbmDamageTypes.TURBOFAN), 100.0F)) {
                continue;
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

    private void ejectBlade(Level level) {
        this.hasBlade = false;
        level.explode(null, this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.0D,
                this.worldPosition.getZ() + 0.5D, 5.0F, Level.ExplosionInteraction.NONE);
        Direction forward = facing();
        Direction flight = bladeFlight();
        SawbladeEntity blade = new SawbladeEntity(level,
                this.worldPosition.getX() + 0.5D + forward.getStepX(),
                this.worldPosition.getY() + 1.0D,
                this.worldPosition.getZ() + 0.5D + forward.getStepZ())
                .setOrientation(forward.ordinal());
        blade.setDeltaMovement(flight.getStepX(), 1.0D + (this.heat - 100) * 0.0001D, flight.getStepZ());
        level.addFreshEntity(blade);
        this.overspeed = 0;
        this.warnCooldown = 0;
    }

    private ItemStack sawmillOutput(Level level, ItemStack input) {
        if (input.isEmpty()) {
            return ItemStack.EMPTY;
        }
        if (input.is(ItemTags.LOGS)) {
            CraftingInput craftInput = CraftingInput.of(1, 1, List.of(input.copyWithCount(1)));
            for (RecipeHolder<CraftingRecipe> holder
                    : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
                if (!holder.value().matches(craftInput, level)) {
                    continue;
                }
                ItemStack result = holder.value().assemble(craftInput, level.registryAccess());
                if (!result.isEmpty()) {
                    result.setCount(Math.max(1, result.getCount() * 6 / 4));
                    return result;
                }
            }
            return ItemStack.EMPTY;
        }
        if (input.is(ItemTags.PLANKS)) {
            return new ItemStack(Items.STICK, 6);
        }
        if (input.is(Items.STICK)) {
            return legacyItem("powder_sawdust", 1);
        }
        if (input.is(ItemTags.SAPLINGS)) {
            return new ItemStack(Items.STICK);
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack legacyItem(String path, int count) {
        Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", path));
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    private static boolean isSawdust(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("powder_sawdust");
    }

    // ------------------------------------------------------------------
    // Interactions (no GUI in 1.7.10)
    // ------------------------------------------------------------------

    /** Implements MachineSawmill's old empty-hand output collection. */
    public boolean handleEmptyHandInteraction(Player player) {
        if (this.level == null || this.level.isClientSide) {
            return true;
        }
        return collectOutputs(player);
    }

    /** Implements MachineSawmill's old right-click path for held items. */
    public boolean handleItemInteraction(Player player, ItemStack heldStack) {
        if (this.level == null || this.level.isClientSide) {
            return true;
        }
        if (!this.hasBlade && isLegacyItem(heldStack, "sawblade")) {
            heldStack.shrink(1);
            this.hasBlade = true;
            setChangedAndSync();
            this.level.playSound(null, this.worldPosition, HbmSoundEvents.UPGRADE_PLUG.get(),
                    SoundSource.BLOCKS, 1.5F, 0.75F);
            return true;
        }
        if (!this.items.get(SLOT_OUTPUT).isEmpty() || !this.items.get(SLOT_SAWDUST).isEmpty()) {
            return collectOutputs(player);
        }
        if (this.items.get(SLOT_INPUT).isEmpty() && !heldStack.isEmpty()
                && !sawmillOutput(this.level, heldStack).isEmpty()) {
            this.items.set(SLOT_INPUT, heldStack.copyWithCount(1));
            heldStack.shrink(1);
            setChanged();
            return true;
        }
        return false;
    }

    private boolean collectOutputs(Player player) {
        boolean collected = false;
        for (int slot = SLOT_OUTPUT; slot <= SLOT_SAWDUST; slot++) {
            ItemStack output = this.items.get(slot);
            if (output.isEmpty()) {
                continue;
            }
            player.getInventory().placeItemBackInInventory(output.copy());
            this.items.set(slot, ItemStack.EMPTY);
            collected = true;
        }
        if (collected) {
            setChanged();
        }
        return collected;
    }

    private static boolean isLegacyItem(ItemStack stack, String id) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem())
                .equals(ResourceLocation.fromNamespaceAndPath("reinhardtshbm", id));
    }

    public void setHasBlade(boolean hasBlade) {
        this.hasBlade = hasBlade;
        this.warnCooldown = 0;
        this.overspeed = 0;
        setChangedAndSync();
    }

    public boolean hasBlade() {
        return this.hasBlade;
    }

    public float rotation() {
        return this.rotation;
    }

    public float rotationSpeed() {
        return this.rotationSpeed;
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
        // Operated directly on the block: blade insertion and output collection.
        return false;
    }

    @Override
    public long energyCapacity() {
        return 0L;
    }

    @Override
    public int outputStart() {
        return SLOT_OUTPUT;
    }

    @Override
    public int processTime() {
        return PROCESS_TIME;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_INPUT
                && this.items.get(SLOT_INPUT).isEmpty()
                && this.items.get(SLOT_OUTPUT).isEmpty()
                && this.items.get(SLOT_SAWDUST).isEmpty()
                && stack.getCount() == 1
                && this.level != null
                && !sawmillOutput(this.level, stack).isEmpty();
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_OUTPUT || slot == SLOT_SAWDUST;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putBoolean("sawmill_has_blade", this.hasBlade);
        tag.putInt("sawmill_heat", this.heat);
        tag.putFloat("sawmill_rotation", this.rotation);
        tag.putFloat("sawmill_rotation_speed", this.rotationSpeed);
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
        this.hasBlade = !tag.contains("sawmill_has_blade") || tag.getBoolean("sawmill_has_blade");
        this.heat = Math.max(0, tag.getInt("sawmill_heat"));
        this.rotation = tag.getFloat("sawmill_rotation");
        this.rotationSpeed = Math.max(0.0F, tag.getFloat("sawmill_rotation_speed"));
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }

    // ------------------------------------------------------------------
    // Facing helpers
    // ------------------------------------------------------------------

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }

    /** 1.7.10 TileEntitySawmill's blade-strip rotation. */
    private Direction bladeSide() {
        return switch (facing()) {
            case NORTH -> Direction.EAST;
            case SOUTH -> Direction.WEST;
            case WEST -> Direction.NORTH;
            case EAST -> Direction.SOUTH;
            case UP, DOWN -> throw new IllegalStateException("Sawmill requires a horizontal facing");
        };
    }

    /** 1.7.10 TileEntitySawmill's ejected blade velocity. */
    private Direction bladeFlight() {
        return switch (facing()) {
            case NORTH -> Direction.SOUTH;
            case SOUTH -> Direction.NORTH;
            case WEST -> Direction.EAST;
            case EAST -> Direction.WEST;
            case UP, DOWN -> throw new IllegalStateException("Sawmill requires a horizontal facing");
        };
    }
}
