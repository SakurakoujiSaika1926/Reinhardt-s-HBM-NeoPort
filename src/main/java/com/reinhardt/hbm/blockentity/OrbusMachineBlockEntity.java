package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.util.HbmFluidContainerTransfer;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.menu.OrbusMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineOrbus}: a 512,000 mB
 * single-fluid tank whose four modes control which sides accept or provide
 * fluid. Identifier slots and drain/fill canister slots work without a menu.
 */
public final class OrbusMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_orbus";
    public static final int SLOT_COUNT = 6;
    public static final int SLOT_IDENTIFIER = 0;
    public static final int SLOT_IDENTIFIER_OUTPUT = 1;
    public static final int SLOT_DRAIN_INPUT = 2;
    public static final int SLOT_DRAIN_OUTPUT = 3;
    public static final int SLOT_FILL_INPUT = 4;
    public static final int SLOT_FILL_OUTPUT = 5;
    public static final int TANK_CAPACITY = 512_000;
    /** 0 = insert, 1 = both, 2 = extract, 3 = closed. */
    public static final int MODE_COUNT = 4;

    private int mode;

    public OrbusMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ORBUS_MACHINE.get(), pos, state, SLOT_COUNT, TANK_CAPACITY);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, OrbusMachineBlockEntity orbus) {
        if (level.isClientSide) {
            return;
        }
        orbus.tickServer();
    }

    /** Direct port of TileEntityBarrel's identifier, drain-canister and fill-canister processing. */
    private void tickServer() {
        HbmFluidTank tank = tank();
        if (tank == null) {
            return;
        }
        boolean changed = false;
        ItemStack identifier = this.items.get(SLOT_IDENTIFIER);
        if (identifier.getItem() instanceof FluidIdentifierItem
                && this.items.get(SLOT_IDENTIFIER_OUTPUT).isEmpty()) {
            HbmFluidDefinition type = FluidIdentifierItem.primary(identifier);
            if (type != tank.type()) {
                tank.setType(type);
                this.items.set(SLOT_IDENTIFIER_OUTPUT, identifier.copyWithCount(1));
                this.items.set(SLOT_IDENTIFIER, ItemStack.EMPTY);
                changed = true;
            }
        }
        changed |= HbmFluidContainerTransfer.drainIntoTank(
                this.items.get(SLOT_DRAIN_INPUT),
                tank,
                fluid -> tank.type().isNone() || tank.type() == fluid,
                output -> canPlaceOutput(SLOT_DRAIN_OUTPUT, output),
                output -> placeOutput(SLOT_DRAIN_OUTPUT, output)
        );
        changed |= HbmFluidContainerTransfer.fillFromTank(
                this.items.get(SLOT_FILL_INPUT),
                tank,
                output -> canPlaceOutput(SLOT_FILL_OUTPUT, output),
                output -> placeOutput(SLOT_FILL_OUTPUT, output)
        );
        if (changed) {
            setChangedAndSync();
        }
    }

    private boolean canPlaceOutput(int slot, ItemStack stack) {
        ItemStack current = this.items.get(slot);
        return current.isEmpty() || (ItemStack.isSameItemSameComponents(current, stack)
                && current.getCount() + stack.getCount() <= current.getMaxStackSize());
    }

    private void placeOutput(int slot, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        ItemStack current = this.items.get(slot);
        if (current.isEmpty()) {
            this.items.set(slot, stack.copy());
        } else {
            current.grow(stack.getCount());
        }
    }

    public void cycleOrbusMode() {
        this.mode = (this.mode + 1) % MODE_COUNT;
        setChangedAndSync();
    }

    /**
     * Crouching use with an identifier changes only the accepted tank type;
     * 1.7.10 never drained or cleared the existing contents here.
     */
    public boolean applyIdentifier(Player player, ItemStack heldStack) {
        if (!(heldStack.getItem() instanceof FluidIdentifierItem)) {
            return false;
        }
        HbmFluidTank tank = tank();
        if (tank == null) {
            return false;
        }
        HbmFluidDefinition fluid = FluidIdentifierItem.primary(heldStack);
        tank.setType(fluid);
        setChangedAndSync();
        if (this.level != null && !this.level.isClientSide) {
            player.displayClientMessage(
                    Component.literal("Changed type to ")
                            .withStyle(net.minecraft.ChatFormatting.YELLOW)
                            .append(Component.translatable(fluid.translationKey()))
                            .append("!"),
                    false
            );
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Ports and automation
    // ------------------------------------------------------------------

    /** 1.7.10 TileEntityMachineOrbus#getConPos: the footprint at y - 1 and y + 5. */
    public List<BlockPos> ports() {
        Direction facing = facing();
        return switch (facing) {
            case NORTH -> List.of(
                    this.worldPosition.offset(0, -1, 0).immutable(), this.worldPosition.offset(0, -1, 1).immutable(),
                    this.worldPosition.offset(1, -1, 0).immutable(), this.worldPosition.offset(1, -1, 1).immutable(),
                    this.worldPosition.offset(0, 5, 0).immutable(), this.worldPosition.offset(0, 5, 1).immutable(),
                    this.worldPosition.offset(1, 5, 0).immutable(), this.worldPosition.offset(1, 5, 1).immutable());
            case SOUTH -> List.of(
                    this.worldPosition.offset(0, -1, 0).immutable(), this.worldPosition.offset(0, -1, -1).immutable(),
                    this.worldPosition.offset(-1, -1, 0).immutable(), this.worldPosition.offset(-1, -1, -1).immutable(),
                    this.worldPosition.offset(0, 5, 0).immutable(), this.worldPosition.offset(0, 5, -1).immutable(),
                    this.worldPosition.offset(-1, 5, 0).immutable(), this.worldPosition.offset(-1, 5, -1).immutable());
            case WEST -> List.of(
                    this.worldPosition.offset(0, -1, 0).immutable(), this.worldPosition.offset(1, -1, 0).immutable(),
                    this.worldPosition.offset(0, -1, -1).immutable(), this.worldPosition.offset(1, -1, -1).immutable(),
                    this.worldPosition.offset(0, 5, 0).immutable(), this.worldPosition.offset(1, 5, 0).immutable(),
                    this.worldPosition.offset(0, 5, -1).immutable(), this.worldPosition.offset(1, 5, -1).immutable());
            case EAST -> List.of(
                    this.worldPosition.offset(0, -1, 0).immutable(), this.worldPosition.offset(-1, -1, 0).immutable(),
                    this.worldPosition.offset(0, -1, 1).immutable(), this.worldPosition.offset(-1, -1, 1).immutable(),
                    this.worldPosition.offset(0, 5, 0).immutable(), this.worldPosition.offset(-1, 5, 0).immutable(),
                    this.worldPosition.offset(0, 5, 1).immutable(), this.worldPosition.offset(-1, 5, 1).immutable());
            case UP, DOWN -> throw new IllegalStateException("Orbus requires a horizontal facing");
        };
    }

    @Override
    public boolean allowsAutomationPort(BlockPos position) {
        return ports().contains(position);
    }

    @Nullable
    public IFluidHandler fluidHandler(BlockPos queriedPos, @Nullable Direction side) {
        if (!allowsAutomationPort(queriedPos)) {
            return null;
        }
        return switch (this.mode) {
            case 0 -> new TankHandler(true, false);
            case 1 -> new TankHandler(true, true);
            case 2 -> new TankHandler(false, true);
            default -> null;
        };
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
        return SLOT_DRAIN_OUTPUT;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        HbmFluidTank tank = tank();
        if (tank == null) {
            return false;
        }
        return switch (slot) {
            case SLOT_IDENTIFIER -> stack.getItem() instanceof FluidIdentifierItem;
            case SLOT_DRAIN_INPUT -> HbmFluidContainerTransfer.canInsertIntoInputSlot(stack, tank,
                    fluid -> tank.type().isNone() || tank.type() == fluid,
                    output -> canPlaceOutput(SLOT_DRAIN_OUTPUT, output));
            case SLOT_FILL_INPUT -> HbmFluidContainerTransfer.canFillFromTank(stack, tank);
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{SLOT_DRAIN_INPUT, SLOT_DRAIN_OUTPUT, SLOT_FILL_INPUT, SLOT_FILL_OUTPUT};
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return slot == SLOT_DRAIN_OUTPUT || slot == SLOT_FILL_OUTPUT;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new OrbusMenu(containerId, inventory, this);
    }

    @Override
    protected int getMenuData(int index) {
        HbmFluidTank tank = tank();
        return switch (index) {
            case 5 -> tank == null ? 0 : tank.type().oldId();
            case 6 -> tank == null ? 0 : tank.amount();
            case 9 -> this.mode;
            default -> super.getMenuData(index);
        };
    }

    @Override
    protected void setMenuData(int index, int value) {
        if (index == 9) {
            this.mode = Math.floorMod(value, MODE_COUNT);
            return;
        }
        super.setMenuData(index, value);
    }

    // ------------------------------------------------------------------
    // Renderer accessors
    // ------------------------------------------------------------------

    @Nullable
    public HbmFluidTank tank() {
        return this.tanks.length == 0 ? null : this.tanks[0];
    }

    public float fillFraction() {
        HbmFluidTank tank = tank();
        return tank == null || tank.capacity() <= 0 ? 0.0F : (float) tank.amount() / tank.capacity();
    }

    public int fluidColor() {
        HbmFluidTank tank = tank();
        return tank == null ? 0 : tank.type().color();
    }

    public int mode() {
        return this.mode;
    }

    // ------------------------------------------------------------------
    // Persistence
    // ------------------------------------------------------------------

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("orbus_mode", this.mode);
        if (this.tanks.length > 0) {
            tag.put("Tank0", this.tanks[0].save());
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
        this.mode = Math.floorMod(tag.getInt("orbus_mode"), MODE_COUNT);
        if (this.tanks.length > 0) {
            this.tanks[0].load(tag.getCompound("Tank0"));
        }
        for (int slot = 0; slot < this.items.size(); slot++) {
            this.items.set(slot, ItemStack.parseOptional(registries, tag.getCompound("Slot" + slot)));
        }
    }

    private Direction facing() {
        return this.getBlockState().hasProperty(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                ? this.getBlockState().getValue(com.reinhardt.hbm.block.LargeMachineBlock.FACING)
                : Direction.SOUTH;
    }

    /** Mode-gated view over the single tank. */
    private final class TankHandler implements IFluidHandler {
        private final boolean acceptsInput;
        private final boolean providesOutput;

        private TankHandler(boolean acceptsInput, boolean providesOutput) {
            this.acceptsInput = acceptsInput;
            this.providesOutput = providesOutput;
        }

        private HbmFluidTank target() {
            return tank();
        }

        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int index) {
            HbmFluidTank tank = target();
            return tank == null ? net.neoforged.neoforge.fluids.FluidStack.EMPTY : tank.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int index) {
            HbmFluidTank tank = target();
            return tank == null ? 0 : tank.capacity();
        }

        @Override
        public boolean isFluidValid(int index, net.neoforged.neoforge.fluids.FluidStack stack) {
            HbmFluidTank tank = target();
            return this.acceptsInput && tank != null && tank.getFluidInTank(0).getFluid() == stack.getFluid()
                    || this.acceptsInput && tank != null && tank.type().isNone() && !stack.isEmpty();
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            HbmFluidTank tank = target();
            if (!this.acceptsInput || tank == null || resource.isEmpty()) {
                return 0;
            }
            HbmFluidDefinition fluid = com.reinhardt.hbm.registry.HbmFluids
                    .fromNeoFluid(resource.getFluid()).orElse(com.reinhardt.hbm.registry.HbmFluids.none());
            int filled = tank.fill(fluid, resource.getAmount(), action.simulate());
            if (filled > 0 && action.execute()) {
                setChangedAndSync();
            }
            return filled;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(
                net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            HbmFluidTank tank = target();
            if (!this.providesOutput || tank == null || resource.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            HbmFluidDefinition fluid = tank.type();
            HbmFluidStack drained = tank.drain(fluid, resource.getAmount(), action.simulate());
            if (drained.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (action.execute()) {
                setChangedAndSync();
            }
            return com.reinhardt.hbm.registry.HbmFluids.toNeoStack(fluid, drained.amount());
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidTank tank = target();
            if (!this.providesOutput || tank == null || maxDrain <= 0) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            HbmFluidDefinition fluid = tank.type();
            HbmFluidStack drained = tank.drain(fluid, maxDrain, action.simulate());
            if (drained.isEmpty()) {
                return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
            }
            if (action.execute()) {
                setChangedAndSync();
            }
            return com.reinhardt.hbm.registry.HbmFluids.toNeoStack(fluid, drained.amount());
        }
    }
}
