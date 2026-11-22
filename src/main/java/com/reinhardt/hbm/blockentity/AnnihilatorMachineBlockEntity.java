package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidRelease;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.machine.AnnihilatorRecipes;
import com.reinhardt.hbm.machine.AnnihilatorSavedData;
import com.reinhardt.hbm.menu.AnnihilatorMenu;
import com.reinhardt.hbm.pollution.HbmPollution;
import com.reinhardt.hbm.radiation.ChunkRadiationData;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.radiation.HbmHazardSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.math.BigInteger;
import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineAnnihilator}: destroys items
 * and fluid for a per-pool "recycling" ledger, with a monitor slot and a
 * request slot that pays out from the accumulated counts.
 */
public final class AnnihilatorMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_annihilator";
    public static final int SLOT_COUNT = 11;
    public static final int SLOT_TRASH = 0;
    public static final int SLOT_IDENTIFIER = 1;
    public static final int PAYOUT_FIRST = 2;
    public static final int PAYOUT_LAST = 7;
    public static final int SLOT_MONITOR = 8;
    public static final int SLOT_REQUEST = 9;
    public static final int SLOT_REQUEST_OUTPUT = 10;
    public static final int TANK_CAPACITY = 2_500_000;
    private static final String DEFAULT_POOL = "Recycling";

    private String pool = DEFAULT_POOL;
    private BigInteger monitor = BigInteger.ZERO;
    private int syncTicks;

    public AnnihilatorMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ANNIHILATOR_MACHINE.get(), pos, state, SLOT_COUNT, TANK_CAPACITY);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AnnihilatorMachineBlockEntity annihilator) {
        if (level.isClientSide) {
            return;
        }
        annihilator.tickServer(level);
    }

    /** Direct port of TileEntityMachineAnnihilator#updateEntity. */
    private void tickServer(Level level) {
        configureFluidInput();
        if (!(level instanceof ServerLevel serverLevel) || this.pool.isBlank()) {
            return;
        }

        AnnihilatorSavedData data = AnnihilatorSavedData.get(serverLevel);
        boolean didSomething = false;

        ItemStack trash = this.items.get(SLOT_TRASH);
        if (!trash.isEmpty()) {
            destroyItem(serverLevel, trash);
            AnnihilatorRecipes.incrementAll(trash, data, this.pool, trash.getCount());
            tryAddPayout(AnnihilatorRecipes.highestPayout(trash, data, this.pool, trash.getCount(), false));
            this.items.set(SLOT_TRASH, ItemStack.EMPTY);
            didSomething = true;
        }

        HbmFluidTank tank = this.tanks.length == 0 ? null : this.tanks[0];
        if (tank != null && tank.amount() > 0 && !tank.type().isNone()) {
            HbmFluidRelease.onRelease(level, this.worldPosition, tank.type(),
                    HbmPollution.ReleaseType.BURN, tank.amount() * 2.0D);
            AnnihilatorRecipes.incrementFluid(tank.type().name(), data, this.pool, tank.amount());
            tank.clear();
            didSomething = true;
        }

        ItemStack monitorStack = this.items.get(SLOT_MONITOR);
        this.monitor = monitorStack.isEmpty()
                ? BigInteger.ZERO
                : data.count(this.pool, AnnihilatorRecipes.monitorKey(monitorStack));

        ItemStack request = this.items.get(SLOT_REQUEST);
        if (!request.isEmpty()) {
            ItemStack single = request.copyWithCount(1);
            destroyItem(serverLevel, single);
            AnnihilatorRecipes.incrementAll(single, data, this.pool, 1);
            AnnihilatorRecipes.Payout payout = AnnihilatorRecipes.highestPayout(single, data, this.pool, 1, true);
            this.items.get(SLOT_REQUEST).shrink(1);
            if (this.items.get(SLOT_REQUEST).isEmpty()) {
                this.items.set(SLOT_REQUEST, ItemStack.EMPTY);
            }
            tryAddRequestPayout(payout);
            didSomething = true;
        }

        if (didSomething) {
            BlockPos flame = flamePos();
            serverLevel.sendParticles(HbmParticleTypes.GAS_FLARE_FLAME.get(),
                    flame.getX() + 0.5D, flame.getY() - 0.25D, flame.getZ() + 0.5D,
                    1, 0.05D, 0.0D, 0.05D, 0.1D);
            if (level.getGameTime() % 3L == 0L) {
                level.playSound(null, flame.getX() + 0.5D, flame.getY() - 0.25D, flame.getZ() + 0.5D,
                        HbmSoundEvents.FLAMETHROWER_SHOOT.get(), SoundSource.BLOCKS,
                        1.0F, 0.5F + level.random.nextFloat() * 0.25F);
            }
            setChanged();
        }

        if (++this.syncTicks >= 25) {
            this.syncTicks = 0;
            setChangedAndSync();
        }
    }

    private void configureFluidInput() {
        if (this.tanks.length == 0 || !(this.items.get(SLOT_IDENTIFIER).getItem() instanceof FluidIdentifierItem)) {
            return;
        }
        HbmFluidDefinition selected = FluidIdentifierItem.primary(this.items.get(SLOT_IDENTIFIER));
        if (!selected.isNone() && this.tanks[0].amount() == 0 && this.tanks[0].type() != selected) {
            this.tanks[0].setType(selected);
        }
    }

    private BlockPos flamePos() {
        // 1.7.10 TileEntityMachineAnnihilator uses core - metadataDirection * 3 at y + 9.
        return switch (facing()) {
            case NORTH -> this.worldPosition.offset(0, 9, 3).immutable();
            case SOUTH -> this.worldPosition.offset(0, 9, -3).immutable();
            case WEST -> this.worldPosition.offset(3, 9, 0).immutable();
            case EAST -> this.worldPosition.offset(-3, 9, 0).immutable();
            case UP, DOWN -> throw new IllegalStateException("Annihilator requires a horizontal facing");
        };
    }

    private void destroyItem(ServerLevel level, ItemStack stack) {
        double radiation = HbmHazardSystem.hazards(stack).radiation();
        if (radiation > 0.0D) {
            ChunkRadiationData.get(level).incrementRadiation(flamePos(), Math.min(radiation * 5.0D, 1_000.0D));
        }
    }

    private void tryAddPayout(@Nullable AnnihilatorRecipes.Payout payout) {
        if (payout == null) {
            return;
        }
        ItemStack reward = payout.stack();
        for (int slot = PAYOUT_FIRST; slot <= PAYOUT_LAST; slot++) {
            ItemStack present = this.items.get(slot);
            if (ItemStack.isSameItemSameComponents(present, reward)
                    && present.getCount() + reward.getCount() <= present.getMaxStackSize()) {
                present.grow(reward.getCount());
                return;
            }
        }
        for (int slot = PAYOUT_FIRST; slot <= PAYOUT_LAST; slot++) {
            if (this.items.get(slot).isEmpty()) {
                this.items.set(slot, reward);
                return;
            }
        }
    }

    private void tryAddRequestPayout(@Nullable AnnihilatorRecipes.Payout payout) {
        if (payout == null) {
            return;
        }
        ItemStack reward = payout.stack();
        ItemStack output = this.items.get(SLOT_REQUEST_OUTPUT);
        if (output.isEmpty()) {
            this.items.set(SLOT_REQUEST_OUTPUT, reward);
        } else if (ItemStack.isSameItemSameComponents(output, reward)
                && output.getCount() + reward.getCount() <= output.getMaxStackSize()) {
            output.grow(reward.getCount());
        }
    }

    // ------------------------------------------------------------------
    // Machine contract
    // ------------------------------------------------------------------

    @Override
    public String machineId() {
        return MACHINE_ID;
    }

    @Override
    public long energyCapacity() {
        return 0L;
    }

    @Override
    public int outputStart() {
        return SLOT_REQUEST_OUTPUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == SLOT_TRASH || slot == SLOT_MONITOR || slot == SLOT_REQUEST
                || (slot == SLOT_IDENTIFIER && stack.getItem() instanceof FluidIdentifierItem);
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{0, 2, 3, 4, 5, 6, 7};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot >= PAYOUT_FIRST && slot <= PAYOUT_LAST;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new AnnihilatorMenu(containerId, inventory, this);
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return annihilatorServicePorts();
    }

    private List<BlockPos> annihilatorServicePorts() {
        // Exact expansion of TileEntityMachineAnnihilator#getConPos.
        return switch (facing()) {
            case NORTH -> List.of(
                    this.worldPosition.offset(0, 0, -5).immutable(),
                    this.worldPosition.offset(2, 0, -3).immutable(),
                    this.worldPosition.offset(-2, 0, -3).immutable());
            case SOUTH -> List.of(
                    this.worldPosition.offset(0, 0, 5).immutable(),
                    this.worldPosition.offset(-2, 0, 3).immutable(),
                    this.worldPosition.offset(2, 0, 3).immutable());
            case WEST -> List.of(
                    this.worldPosition.offset(-5, 0, 0).immutable(),
                    this.worldPosition.offset(-3, 0, -2).immutable(),
                    this.worldPosition.offset(-3, 0, 2).immutable());
            case EAST -> List.of(
                    this.worldPosition.offset(5, 0, 0).immutable(),
                    this.worldPosition.offset(3, 0, 2).immutable(),
                    this.worldPosition.offset(3, 0, -2).immutable());
            case UP, DOWN -> throw new IllegalStateException("Annihilator requires a horizontal facing");
        };
    }

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }

    /** Fluid automation is exposed at the three service ports; the tank only accepts. */
    @Nullable
    public net.neoforged.neoforge.fluids.capability.IFluidHandler fluidHandler(
            BlockPos queriedPos, @Nullable Direction side) {
        if (!annihilatorServicePorts().contains(queriedPos) || this.tanks.length == 0) {
            return null;
        }
        return new FillOnlyHandler();
    }

    private final class FillOnlyHandler implements net.neoforged.neoforge.fluids.capability.IFluidHandler {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int index) {
            return tanks[0].getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int index) {
            return tanks[0].capacity();
        }

        @Override
        public boolean isFluidValid(int index, net.neoforged.neoforge.fluids.FluidStack stack) {
            return !stack.isEmpty();
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource,
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction action) {
            if (resource.isEmpty()) {
                return 0;
            }
            HbmFluidDefinition fluid = com.reinhardt.hbm.registry.HbmFluids
                    .fromNeoFluid(resource.getFluid())
                    .orElse(com.reinhardt.hbm.registry.HbmFluids.none());
            int filled = tanks[0].fill(fluid, resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChangedAndSync();
            }
            return filled;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(
                net.neoforged.neoforge.fluids.FluidStack resource,
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(
                int maxDrain, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    }

    @Override
    public boolean allowsAutomationPort(BlockPos accessorPos) {
        return annihilatorServicePorts().contains(accessorPos);
    }

    public String annihilatorPool() {
        return this.pool;
    }

    public BigInteger annihilatorMonitor() {
        return this.monitor;
    }

    public void setAnnihilatorPool(String pool) {
        if (pool == null) {
            return;
        }
        String normalized = pool.trim();
        this.pool = normalized.isEmpty() ? DEFAULT_POOL : normalized.substring(0, Math.min(20, normalized.length()));
        this.monitor = BigInteger.ZERO;
        setChangedAndSync();
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putString("annihilator_pool", this.pool);
        tag.putByteArray("annihilator_monitor", this.monitor.toByteArray());
        for (int tank = 0; tank < this.tanks.length; tank++) {
            tag.put("Tank" + tank, this.tanks[tank].save());
        }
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
        this.pool = tag.contains("annihilator_pool") && !tag.getString("annihilator_pool").isBlank()
                ? tag.getString("annihilator_pool") : DEFAULT_POOL;
        try {
            byte[] monitorBytes = tag.getByteArray("annihilator_monitor");
            this.monitor = monitorBytes.length == 0 ? BigInteger.ZERO : new BigInteger(monitorBytes);
        } catch (NumberFormatException ignored) {
            this.monitor = BigInteger.ZERO;
        }
        for (int tank = 0; tank < this.tanks.length; tank++) {
            this.tanks[tank].load(tag.getCompound("Tank" + tank));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }
}
