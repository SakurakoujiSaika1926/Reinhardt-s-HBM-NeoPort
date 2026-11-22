package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.item.BatteryPackItem;
import com.reinhardt.hbm.menu.MilkReformerMenu;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.recipe.MilkReformerRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.FluidActionResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Legacy milk reformer: native milk fluid in, three dairy-fluid streams out. */
public class MilkReformerBlockEntity extends BlockEntity implements PowerEndpoint, MachineInventory, WorldlyContainer, MenuProvider {
    public static final int BATTERY_SLOT = 0;
    public static final int MILK_SLOT = 1;
    public static final int BUCKET_OUTPUT_SLOT = 2;
    public static final int SLOT_COUNT = 3;
    public static final int DATA_COUNT = 12;
    public static final int MILK_TANK_CAPACITY = FluidType.BUCKET_VOLUME;
    public static final int OUTPUT_TANK_CAPACITY = 32_000;
    public static final long MAX_POWER = 1_000_000L;
    private static final int PUSH_PER_PORT = 8_000;
    private static final int[] AUTOMATION_SLOTS = {BATTERY_SLOT, MILK_SLOT, BUCKET_OUTPUT_SLOT};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private final HbmFluidTank milkTank = new HbmFluidTank(MILK_TANK_CAPACITY);
    private final HbmFluidTank emilkTank = new HbmFluidTank(OUTPUT_TANK_CAPACITY);
    private final HbmFluidTank cmilkTank = new HbmFluidTank(OUTPUT_TANK_CAPACITY);
    private final HbmFluidTank creamTank = new HbmFluidTank(OUTPUT_TANK_CAPACITY);
    private long power;
    private long lastInput;
    private int progress;
    private int processTime = 10;
    private int usage = 10_000;
    private boolean working;

    private final ContainerData menuData = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) MilkReformerBlockEntity.this.power;
                case 1 -> (int) MilkReformerBlockEntity.this.lastInput;
                case 2 -> MilkReformerBlockEntity.this.progress;
                case 3 -> MilkReformerBlockEntity.this.processTime;
                case 4 -> MilkReformerBlockEntity.this.usage;
                case 5 -> MilkReformerBlockEntity.this.emilkTank.type().oldId();
                case 6 -> MilkReformerBlockEntity.this.emilkTank.amount();
                case 7 -> MilkReformerBlockEntity.this.cmilkTank.type().oldId();
                case 8 -> MilkReformerBlockEntity.this.cmilkTank.amount();
                case 9 -> MilkReformerBlockEntity.this.creamTank.type().oldId();
                case 10 -> MilkReformerBlockEntity.this.creamTank.amount();
                case 11 -> MilkReformerBlockEntity.this.milkTank.amount();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 0 -> MilkReformerBlockEntity.this.power = value;
                case 1 -> MilkReformerBlockEntity.this.lastInput = value;
                case 2 -> MilkReformerBlockEntity.this.progress = value;
                case 3 -> MilkReformerBlockEntity.this.processTime = Math.max(1, value);
                case 4 -> MilkReformerBlockEntity.this.usage = Math.max(1, value);
                case 5 -> MilkReformerBlockEntity.this.emilkTank.setType(HbmFluids.byOldId(value).orElse(HbmFluids.none()));
                case 6 -> MilkReformerBlockEntity.this.emilkTank.setAmount(value);
                case 7 -> MilkReformerBlockEntity.this.cmilkTank.setType(HbmFluids.byOldId(value).orElse(HbmFluids.none()));
                case 8 -> MilkReformerBlockEntity.this.cmilkTank.setAmount(value);
                case 9 -> MilkReformerBlockEntity.this.creamTank.setType(HbmFluids.byOldId(value).orElse(HbmFluids.none()));
                case 10 -> MilkReformerBlockEntity.this.creamTank.setAmount(value);
                case 11 -> MilkReformerBlockEntity.this.milkTank.setAmount(value);
                default -> {
                }
            }
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public MilkReformerBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.MILK_REFORMER.get(), pos, state);
        this.milkTank.setType(HbmFluids.byName("milk").orElse(HbmFluids.none()));
        this.emilkTank.setType(HbmFluids.byName("emilk").orElse(HbmFluids.none()));
        this.cmilkTank.setType(HbmFluids.byName("cmilk").orElse(HbmFluids.none()));
        this.creamTank.setType(HbmFluids.byName("cream").orElse(HbmFluids.none()));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MilkReformerBlockEntity reformer) {
        if (level.isClientSide) {
            return;
        }
        PowerNetworkManager.tickFromEndpoint(level, reformer);
        reformer.tickServer(level);
    }

    public ContainerData getMenuData() {
        return this.menuData;
    }

    public HbmFluidTank emilkTank() {
        return this.emilkTank;
    }

    public HbmFluidTank cmilkTank() {
        return this.cmilkTank;
    }

    public HbmFluidTank creamTank() {
        return this.creamTank;
    }

    public int progress() {
        return this.progress;
    }

    public int processTime() {
        return this.processTime;
    }

    public int usage() {
        return this.usage;
    }

    public long power() {
        return this.power;
    }

    @Override
    public BlockPos getPowerPos() {
        return this.worldPosition;
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return portsFor(this.worldPosition).stream().map(Port::connectorPos).toList();
    }

    @Override
    public long getAvailableOutput() {
        return 0L;
    }

    @Override
    public long getRequestedInput() {
        return this.power >= MAX_POWER ? 0L : Math.min(10_000L, MAX_POWER - this.power);
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
        this.power = Math.min(MAX_POWER, this.power + receivedInput);
        this.lastInput = receivedInput;
        setChangedAndSync(false);
    }

    @Override
    public Component getPowerStatus() {
        int percent = this.processTime <= 0 ? 0 : this.progress * 100 / this.processTime;
        return Component.translatable("message.reinhardtshbm.power.milk_reformer",
                this.lastInput, this.usage, this.power, MAX_POWER, percent);
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        if (!allowsFluidPort(queriedPos, side)) {
            return null;
        }
        return new MilkReformerFluidHandler(queriedPos.immutable(), side);
    }

    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return fluidHandler(this.worldPosition, side);
    }

    private static List<Port> portsFor(BlockPos pos) {
        return List.of(
                new Port(pos.offset(1, 0, 1), Direction.EAST),
                new Port(pos.offset(1, 0, -1), Direction.EAST),
                new Port(pos.offset(-1, 0, 1), Direction.WEST),
                new Port(pos.offset(-1, 0, -1), Direction.WEST),
                new Port(pos.offset(1, 0, 1), Direction.SOUTH),
                new Port(pos.offset(-1, 0, 1), Direction.SOUTH),
                new Port(pos.offset(1, 0, -1), Direction.NORTH),
                new Port(pos.offset(-1, 0, -1), Direction.NORTH)
        );
    }

    private boolean allowsFluidPort(BlockPos queriedPos, @Nullable Direction side) {
        for (Port port : portsFor(this.worldPosition)) {
            if (port.pos().equals(queriedPos) && (side == null || side == port.face())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        return this.items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot) {
        return isValidSlot(slot) ? this.items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!isValidSlot(slot) || amount <= 0 || this.items.get(slot).isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack removed = this.items.get(slot).split(amount);
        if (this.items.get(slot).isEmpty()) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        if (slot == MILK_SLOT) {
            this.progress = 0;
        }
        setChangedAndSync(false);
        return removed;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (!isValidSlot(slot)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = this.items.get(slot);
        this.items.set(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!isValidSlot(slot)) {
            return;
        }
        this.items.set(slot, stack);
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize(stack)) {
            stack.setCount(getMaxStackSize(stack));
        }
        if (slot == MILK_SLOT) {
            this.progress = 0;
        }
        setChangedAndSync(false);
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return switch (slot) {
            case BATTERY_SLOT -> ShredderBlockEntity.isBattery(stack);
            case MILK_SLOT -> stack.is(Items.MILK_BUCKET);
            case BUCKET_OUTPUT_SLOT -> false;
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return AUTOMATION_SLOTS;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return (slot == BATTERY_SLOT || slot == MILK_SLOT) && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == BUCKET_OUTPUT_SLOT;
    }

    @Override
    public boolean stillValid(Player player) {
        return MachineDummyMenuAccess.stillValid(this, player);
    }

    @Override
    public void clearContent() {
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.EMPTY);
        }
        this.progress = 0;
        setChangedAndSync(false);
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("container.reinhardtshbm.machine_milk_reformer");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MilkReformerMenu(containerId, playerInventory, this, this.menuData, this.worldPosition);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < this.items.size(); slot++) {
            ItemStack stack = this.items.get(slot);
            if (!stack.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.5D,
                        pos.getZ() + 0.5D, stack.copy()));
                this.items.set(slot, ItemStack.EMPTY);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int slot = 0; slot < this.items.size(); slot++) {
            tag.put("Slot" + slot, this.items.get(slot).saveOptional(registries));
        }
        tag.put("EMilk", this.emilkTank.save());
        tag.put("CMilk", this.cmilkTank.save());
        tag.put("Cream", this.creamTank.save());
        tag.put("Milk", this.milkTank.save());
        tag.putLong("Power", this.power);
        tag.putLong("LastInput", this.lastInput);
        tag.putInt("Progress", this.progress);
        tag.putInt("ProcessTime", this.processTime);
        tag.putInt("Usage", this.usage);
        tag.putBoolean("Working", this.working);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
        this.emilkTank.load(tag.getCompound("EMilk"));
        this.cmilkTank.load(tag.getCompound("CMilk"));
        this.creamTank.load(tag.getCompound("Cream"));
        this.milkTank.load(tag.getCompound("Milk"));
        this.milkTank.setType(HbmFluids.byName("milk").orElse(HbmFluids.none()));
        this.emilkTank.setType(HbmFluids.byName("emilk").orElse(HbmFluids.none()));
        this.cmilkTank.setType(HbmFluids.byName("cmilk").orElse(HbmFluids.none()));
        this.creamTank.setType(HbmFluids.byName("cream").orElse(HbmFluids.none()));
        this.power = Math.max(0L, Math.min(MAX_POWER, tag.getLong("Power")));
        this.lastInput = tag.getLong("LastInput");
        this.progress = Math.max(0, tag.getInt("Progress"));
        this.processTime = Math.max(1, tag.getInt("ProcessTime"));
        this.usage = Math.max(1, tag.getInt("Usage"));
        this.working = tag.getBoolean("Working");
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

    private void tickServer(Level level) {
        this.power = BatteryPackItem.dischargeIntoMachine(this.items.get(BATTERY_SLOT), this.power, MAX_POWER);
        transferBucketMilkToTank();
        RecipeHolder<MilkReformerRecipe> recipe = findRecipe(level);
        boolean wasWorking = this.working;
        this.working = false;
        if (recipe == null || !canProcess(recipe.value())) {
            this.progress = 0;
            syncIfWorkingChanged(wasWorking);
            pushOutput(level);
            return;
        }

        MilkReformerRecipe selected = recipe.value();
        this.usage = selected.power();
        this.processTime = selected.duration();
        if (this.power < selected.power()) {
            syncIfWorkingChanged(wasWorking);
            pushOutput(level);
            return;
        }

        this.power -= selected.power();
        this.progress++;
        this.working = true;
        if (this.progress >= selected.duration()) {
            finishRecipe(selected);
            this.progress = 0;
            setChangedAndSync(true);
        } else {
            syncIfWorkingChanged(wasWorking);
        }
        pushOutput(level);
    }

    @Nullable
    private RecipeHolder<MilkReformerRecipe> findRecipe(Level level) {
        FluidStack input = this.milkTank.getFluidInTank(0);
        if (input.isEmpty()) {
            return null;
        }
        return level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.MILK_REFORMER.get()).stream()
                .filter(holder -> holder.value().matches(new MilkReformerRecipe.Input(input), level))
                .findFirst().orElse(null);
    }

    private boolean canProcess(MilkReformerRecipe recipe) {
        return this.milkTank.amount() >= recipe.input().amount()
                && fits(this.emilkTank, recipe.emilk())
                && fits(this.cmilkTank, recipe.cmilk())
                && fits(this.creamTank, recipe.cream());
    }

    private static boolean fits(HbmFluidTank tank, MilkReformerRecipe.FluidOutput output) {
        return tank.type() == output.fluid() && tank.capacity() - tank.amount() >= output.amount();
    }

    private void finishRecipe(MilkReformerRecipe recipe) {
        this.milkTank.drain(recipe.input().getFluids()[0], IFluidHandler.FluidAction.EXECUTE);
        fill(this.emilkTank, recipe.emilk());
        fill(this.cmilkTank, recipe.cmilk());
        fill(this.creamTank, recipe.cream());
    }

    private static void fill(HbmFluidTank tank, MilkReformerRecipe.FluidOutput output) {
        tank.fill(output.fluid(), output.amount(), false);
    }

    private void transferBucketMilkToTank() {
        ItemStack input = this.items.get(MILK_SLOT);
        if (!input.is(Items.MILK_BUCKET)) {
            return;
        }
        ItemStack bucketOutput = this.items.get(BUCKET_OUTPUT_SLOT);
        if (!bucketOutput.isEmpty() && (!bucketOutput.is(Items.BUCKET)
                || bucketOutput.getCount() >= bucketOutput.getMaxStackSize())) {
            return;
        }

        FluidActionResult transfer = FluidUtil.tryEmptyContainer(
                input, this.milkTank, FluidType.BUCKET_VOLUME, null, true);
        if (!transfer.isSuccess()) {
            return;
        }

        input.shrink(1);
        if (input.isEmpty()) {
            this.items.set(MILK_SLOT, ItemStack.EMPTY);
        }
        ItemStack emptyBucket = transfer.getResult();
        if (!emptyBucket.isEmpty()) {
            if (bucketOutput.isEmpty()) {
                this.items.set(BUCKET_OUTPUT_SLOT, emptyBucket);
            } else {
                bucketOutput.grow(emptyBucket.getCount());
            }
        }
        this.progress = 0;
        setChangedAndSync(true);
    }

    private void pushOutput(Level level) {
        for (Port port : portsFor(this.worldPosition)) {
            pushTank(level, port, this.emilkTank);
            pushTank(level, port, this.cmilkTank);
            pushTank(level, port, this.creamTank);
        }
    }

    private void pushTank(Level level, Port port, HbmFluidTank tank) {
        if (tank.amount() <= 0) {
            return;
        }
        FluidStack stack = HbmFluids.toNeoStack(tank.type(), Math.min(PUSH_PER_PORT, tank.amount()));
        int accepted = HbmFluidNetworks.fillInto(level, port.connectorPos(), port.face().getOpposite(), stack,
                this.worldPosition, true);
        if (accepted > 0) {
            tank.drain(tank.type(), accepted, false);
            setChangedAndSync(true);
        }
    }

    private void syncIfWorkingChanged(boolean wasWorking) {
        if (wasWorking != this.working) {
            setChangedAndSync(true);
        }
    }

    private void setChangedAndSync(boolean sync) {
        setChanged();
        if (this.level != null) {
            this.level.invalidateCapabilities(this.worldPosition);
            for (Port port : portsFor(this.worldPosition)) {
                this.level.invalidateCapabilities(port.pos());
                this.level.invalidateCapabilities(port.connectorPos());
            }
            if (sync && !this.level.isClientSide) {
                this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private static boolean isValidSlot(int slot) {
        return slot >= 0 && slot < SLOT_COUNT;
    }

    private record Port(BlockPos pos, Direction face) {
        private BlockPos connectorPos() {
            return this.pos.relative(this.face).immutable();
        }
    }

    private final class MilkReformerFluidHandler implements IFluidHandler {
        private final BlockPos queriedPos;
        @Nullable
        private final Direction side;

        private MilkReformerFluidHandler(BlockPos queriedPos, @Nullable Direction side) {
            this.queriedPos = queriedPos;
            this.side = side;
        }

        @Override
        public int getTanks() {
            return 4;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tankAt(tank) == null ? FluidStack.EMPTY : tankAt(tank).getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank) {
            return tankAt(tank) == null ? 0 : tankAt(tank).capacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 3 && !stack.isEmpty()
                    && HbmFluids.fromNeoFluid(stack.getFluid())
                    .filter(fluid -> fluid == milkTank.type()).isPresent();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !allowsFluidPort(this.queriedPos, this.side)) {
                return 0;
            }
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (fluid != milkTank.type()) {
                return 0;
            }
            int accepted = milkTank.fill(fluid, resource.getAmount(), action.simulate());
            if (accepted > 0 && action.execute()) {
                setChangedAndSync(true);
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !allowsFluidPort(this.queriedPos, this.side)) {
                return FluidStack.EMPTY;
            }
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            HbmFluidTank tank = outputTankFor(fluid);
            if (tank == null) {
                return FluidStack.EMPTY;
            }
            HbmFluidStack drained = tank.drain(fluid, resource.getAmount(), action.simulate());
            if (!drained.isEmpty() && action.execute()) {
                setChangedAndSync(true);
            }
            return drained.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(drained.type(), drained.amount());
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (maxDrain <= 0 || !allowsFluidPort(this.queriedPos, this.side)) {
                return FluidStack.EMPTY;
            }
            for (HbmFluidTank tank : List.of(emilkTank, cmilkTank, creamTank)) {
                HbmFluidStack drained = tank.drain(tank.type(), maxDrain, action.simulate());
                if (!drained.isEmpty()) {
                    if (action.execute()) {
                        setChangedAndSync(true);
                    }
                    return HbmFluids.toNeoStack(drained.type(), drained.amount());
                }
            }
            return FluidStack.EMPTY;
        }

        @Nullable
        private HbmFluidTank tankAt(int index) {
            return switch (index) {
                case 0 -> emilkTank;
                case 1 -> cmilkTank;
                case 2 -> creamTank;
                case 3 -> milkTank;
                default -> null;
            };
        }

        @Nullable
        private HbmFluidTank outputTankFor(HbmFluidDefinition fluid) {
            if (fluid == emilkTank.type()) return emilkTank;
            if (fluid == cmilkTank.type()) return cmilkTank;
            if (fluid == creamTank.type()) return creamTank;
            return null;
        }
    }
}
