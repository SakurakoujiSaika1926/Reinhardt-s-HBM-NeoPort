package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.item.CustomMissileItem;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.menu.MissileAssemblyMenu;
import com.reinhardt.hbm.registry.HbmBlockEntities;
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
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Direct port of 1.7.10 {@code TileEntityMachineMissileAssembly}: five ordered
 * parts (chip, warhead, fuselage, fins, thruster) plus a result slot.
 */
public final class MissileAssemblyMachineBlockEntity extends AbstractMachineBlockEntity {
    public static final String MACHINE_ID = "machine_missile_assembly";
    public static final int SLOT_COUNT = 6;
    public static final int SLOT_CHIP = 0;
    public static final int SLOT_WARHEAD = 1;
    public static final int SLOT_FUSELAGE = 2;
    public static final int SLOT_FINS = 3;
    public static final int SLOT_THRUSTER = 4;
    public static final int SLOT_RESULT = 5;

    public MissileAssemblyMachineBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.MISSILE_ASSEMBLY_MACHINE.get(), pos, state, SLOT_COUNT);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, MissileAssemblyMachineBlockEntity machine) {
        // The missile assembly is entirely player-driven; the block only stores parts.
    }

    // ------------------------------------------------------------------
    // Part states
    // ------------------------------------------------------------------

    private int chipState() {
        MissilePartItem.Definition definition = MissilePartItem.definition(this.items.get(SLOT_CHIP));
        return definition != null && definition.type() == MissilePartItem.Type.CHIP ? 1 : 0;
    }

    private int fuselageState() {
        MissilePartItem.Definition definition = MissilePartItem.definition(this.items.get(SLOT_FUSELAGE));
        return definition != null && definition.type() == MissilePartItem.Type.FUSELAGE ? 1 : 0;
    }

    private int warheadState() {
        MissilePartItem.Definition warhead = MissilePartItem.definition(this.items.get(SLOT_WARHEAD));
        MissilePartItem.Definition fuselage = MissilePartItem.definition(this.items.get(SLOT_FUSELAGE));
        MissilePartItem.Definition thruster = MissilePartItem.definition(this.items.get(SLOT_THRUSTER));
        if (warhead == null || fuselage == null || thruster == null
                || warhead.type() != MissilePartItem.Type.WARHEAD
                || fuselage.type() != MissilePartItem.Type.FUSELAGE
                || thruster.type() != MissilePartItem.Type.THRUSTER) {
            return 0;
        }
        return warhead.bottom() == fuselage.top() && warhead.secondary() <= thruster.secondary() ? 1 : 0;
    }

    private int stabilityState() {
        if (this.items.get(SLOT_FINS).isEmpty()) {
            return -1;
        }
        MissilePartItem.Definition fins = MissilePartItem.definition(this.items.get(SLOT_FINS));
        MissilePartItem.Definition fuselage = MissilePartItem.definition(this.items.get(SLOT_FUSELAGE));
        return fins != null && fuselage != null && fins.type() == MissilePartItem.Type.FINS
                && fuselage.type() == MissilePartItem.Type.FUSELAGE && fins.top() == fuselage.bottom() ? 1 : 0;
    }

    private int thrusterState() {
        MissilePartItem.Definition thruster = MissilePartItem.definition(this.items.get(SLOT_THRUSTER));
        MissilePartItem.Definition fuselage = MissilePartItem.definition(this.items.get(SLOT_FUSELAGE));
        return thruster != null && fuselage != null && thruster.type() == MissilePartItem.Type.THRUSTER
                && fuselage.type() == MissilePartItem.Type.FUSELAGE && thruster.top() == fuselage.bottom()
                && thruster.fuel() == fuselage.fuel() ? 1 : 0;
    }

    public int stateMask() {
        int fins = stabilityState();
        int encodedFins = fins < 0 ? 0 : fins == 0 ? 2 : 1;
        return chipState()
                | (warheadState() << 2)
                | (fuselageState() << 4)
                | (encodedFins << 6)
                | (thrusterState() << 8);
    }

    public boolean canConstructMissile() {
        return this.items.get(SLOT_RESULT).isEmpty()
                && chipState() == 1 && warheadState() == 1 && fuselageState() == 1
                && thrusterState() == 1 && stabilityState() != 0;
    }

    /** Direct port of TileEntityMachineMissileAssembly#construct. */
    public void constructMissile() {
        if (!canConstructMissile()) {
            return;
        }
        ItemStack fins = this.items.get(SLOT_FINS);
        boolean consumeFins = stabilityState() == 1;
        this.items.set(SLOT_RESULT, CustomMissileItem.build(
                this.items.get(SLOT_CHIP), this.items.get(SLOT_WARHEAD), this.items.get(SLOT_FUSELAGE),
                fins, this.items.get(SLOT_THRUSTER)));
        this.items.set(SLOT_CHIP, ItemStack.EMPTY);
        this.items.set(SLOT_WARHEAD, ItemStack.EMPTY);
        this.items.set(SLOT_FUSELAGE, ItemStack.EMPTY);
        if (consumeFins) {
            this.items.set(SLOT_FINS, ItemStack.EMPTY);
        }
        this.items.set(SLOT_THRUSTER, ItemStack.EMPTY);
        if (this.level != null) {
            this.level.playSound(null, this.worldPosition, HbmSoundEvents.MISSILE_ASSEMBLY.get(),
                    SoundSource.BLOCKS, 1.0F, 1.0F);
        }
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
        MissilePartItem.Definition definition = MissilePartItem.definition(stack);
        if (definition == null) {
            return false;
        }
        return switch (slot) {
            case SLOT_CHIP -> definition.type() == MissilePartItem.Type.CHIP;
            case SLOT_WARHEAD -> definition.type() == MissilePartItem.Type.WARHEAD;
            case SLOT_FUSELAGE -> definition.type() == MissilePartItem.Type.FUSELAGE;
            case SLOT_FINS -> definition.type() == MissilePartItem.Type.FINS;
            case SLOT_THRUSTER -> definition.type() == MissilePartItem.Type.THRUSTER;
            default -> false;
        };
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return new int[]{SLOT_CHIP};
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, Direction side) {
        // The 1.7.10 implementation deliberately rejected automated insertion.
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) {
        return false;
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new MissileAssemblyMenu(containerId, inventory, this);
    }

    @Override
    protected int getMenuData(int index) {
        return switch (index) {
            case 13 -> stateMask();
            case 14 -> canConstructMissile() ? 1 : 0;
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
