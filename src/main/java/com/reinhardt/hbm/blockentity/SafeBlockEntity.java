package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.menu.SafeMenu;
import com.reinhardt.hbm.loot.HbmLootTables;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.safelock.SafeCircuit;
import com.reinhardt.hbm.safelock.SafeLockRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.CaveSpider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Random;

public final class SafeBlockEntity extends BlockEntity implements MenuProvider, WorldlyContainer, MachineInventory, LockableBlockEntity {
    public static final int SLOT_COUNT = 15;
    private static final int[] SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14};
    private static final String ITEM_DATA_KEY = "safe_data";

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);
    private int pins;
    private boolean locked;
    private double lockMod = 0.1D;
    private boolean cheesable = true;
    private boolean hasSpiders;
    private ResourceLocation circuitRules;
    private SafeCircuit.State circuit;

    public SafeBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.SAFE.get(), pos, state);
    }

    @Override
    public int getContainerSize() { return SLOT_COUNT; }

    @Override
    public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }

    @Override
    public ItemStack getItem(int slot) { return valid(slot) ? items.get(slot) : ItemStack.EMPTY; }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (!valid(slot)) return ItemStack.EMPTY;
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return valid(slot) ? ContainerHelper.takeItem(items, slot) : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (!valid(slot)) return;
        items.set(slot, stack);
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize(stack)) stack.setCount(getMaxStackSize(stack));
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) { return valid(slot) && !locked; }

    @Override
    public int[] getSlotsForFace(Direction side) { return SLOTS; }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return canPlaceItem(slot, stack); }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return valid(slot) && !locked; }

    @Override
    public boolean stillValid(Player player) { return MachineDummyMenuAccess.stillValid(this, player); }

    @Override
    public void clearContent() { items.clear(); setChanged(); }

    @Override
    public Component getDisplayName() { return Component.translatable("container.reinhardtshbm.safe"); }

    @Override
    @Nullable
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new SafeMenu(containerId, inventory, this);
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = items.get(slot);
            if (!stack.isEmpty()) level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack.copy()));
            items.set(slot, ItemStack.EMPTY);
        }
    }

    /** TileEntityCrateBase#fillWithSpiders. */
    public void fillWithSpiders() {
        hasSpiders = true;
        sync();
    }

    /** Exact placed-crate branch of TileEntityCrateBase#spawnSpiders. */
    public void releaseSpiders(Player player) {
        if (!hasSpiders || level == null || level.isClientSide) {
            return;
        }
        Random random = new Random();
        for (int index = 0; index < 3; index++) {
            CaveSpider spider = new CaveSpider(EntityType.CAVE_SPIDER, level);
            spider.moveTo(worldPosition.getX() + random.nextGaussian() * 2.0D,
                    worldPosition.getY() + 1.0D,
                    worldPosition.getZ() + random.nextGaussian() * 2.0D,
                    random.nextFloat(), 0.0F);
            spider.setTarget(player);
            level.addFreshEntity(spider);
        }
        hasSpiders = false;
        sync();
    }

    @Override public boolean isLocked() { return locked; }
    @Override public void lock() { locked = true; lockChanged(); }
    @Override public void unlock() { locked = false; lockChanged(); }
    @Override public int pins() { return pins; }
    @Override public void setPins(int pins) { this.pins = pins; lockChanged(); }
    @Override public double lockMod() { return lockMod; }
    @Override public void setLockMod(double mod) { lockMod = mod; lockChanged(); }
    @Override public boolean cheesable() { return cheesable; }
    @Override public void setCheesable(boolean value) { cheesable = value; lockChanged(); }
    @Override public void lockChanged() { sync(); }

    /** 保险箱不再走钥匙/撬锁，锁定时只能通过电路解谜开启。 */
    @Override
    public boolean canAccess(Player player) {
        return !isLocked();
    }

    public boolean hasCircuit() {
        return circuit != null;
    }

    public void ensureCircuit(RandomSource random) {
        if (hasCircuit()) {
            return;
        }
        ResourceLocation rulesId = circuitRulesId();
        SafeLockRules rules = SafeLockRules.get(rulesId);
        this.circuitRules = rulesId;
        this.circuit = SafeCircuit.generate(random, rules);
        setChanged();
    }

    public SafeCircuit.State circuitState() {
        return circuit == null ? SafeCircuit.emptyState() : circuit.copy();
    }

    /** 当前难度档位对应的战利品池，由 safe_lock 数据包配置。 */
    public String circuitLootPool() {
        return SafeLockRules.get(circuitRulesId()).lootPool();
    }

    /** 按当前难度档位填充战利品；必须在 lock() 之前调用。 */
    public void fillCircuitLoot(ServerLevelAccessor levelAccessor, int min, int max, RandomSource random) {
        HbmLootTables.fillContainer(levelAccessor, this, circuitLootPool(), min, max, random);
    }

    /**
     * 应用一次解谜操作。
     *
     * @param action   动作类型：放置/移动/旋转/收回
     * @param a        拼块编号
     * @param b        目标锚点格
     * @param rotation 放置旋转
     * @return 操作成功且解谜完成时返回 true
     */
    public boolean applyCircuitAction(int action, int a, int b, int rotation, int shape) {
        if (circuit == null) {
            return false;
        }
        boolean changed = switch (action) {
            case SafeCircuit.ACTION_PLACE, SafeCircuit.ACTION_MOVE ->
                    SafeCircuit.place(circuit, a, b, rotation);
            case SafeCircuit.ACTION_ROTATE -> SafeCircuit.rotatePiece(circuit, a);
            case SafeCircuit.ACTION_RETURN -> SafeCircuit.returnPiece(circuit, a);
            default -> false;
        };
        if (!changed) {
            return false;
        }
        setChanged();
        return SafeCircuit.solved(circuit);
    }

    public void writeCircuit(RegistryFriendlyByteBuf buffer) {
        buffer.writeBlockPos(worldPosition);
        SafeCircuit.State.write(buffer, circuitState());
    }

    private ResourceLocation circuitRulesId() {
        if (lockMod >= 0.5D) {
            return ReinhardtsHBM.id("safe_lock/easy");
        }
        if (lockMod >= 0.05D) {
            return ReinhardtsHBM.id("safe_lock/normal");
        }
        if (lockMod > 0.0D) {
            return ReinhardtsHBM.id("safe_lock/hard");
        }
        return ReinhardtsHBM.id("safe_lock/impossible");
    }

    public void loadFromItem(ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (root.contains(ITEM_DATA_KEY)) {
            readData(root.getCompound(ITEM_DATA_KEY), registries);
            sync();
        }
    }

    public void saveToItem(ItemStack stack, HolderLookup.Provider registries) {
        CompoundTag data = new CompoundTag();
        ContainerHelper.saveAllItems(data, items, registries);
        data.putInt("lock", pins);
        data.putBoolean("isLocked", locked);
        data.putDouble("lockMod", lockMod);
        data.putBoolean("cheesable", cheesable);
        if (hasSpiders) {
            data.putBoolean("spiders", true);
        }
        writeCircuitData(data);
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        root.put(ITEM_DATA_KEY, data);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putInt("lock", pins);
        tag.putBoolean("isLocked", locked);
        tag.putDouble("lockMod", lockMod);
        tag.putBoolean("cheesable", cheesable);
        tag.putBoolean("spiders", hasSpiders);
        writeCircuitData(tag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        // Lock/spider updates omit the inventory. Menu slots own live
        // inventory synchronization, so partial block updates must not clear
        // or rewind them.
        if (tag.contains("Items", Tag.TAG_LIST)) {
            ContainerHelper.loadAllItems(tag, items, registries);
        }
        readLockData(tag);
        hasSpiders = tag.getBoolean("spiders");
    }

    private void readData(CompoundTag tag, HolderLookup.Provider registries) {
        ContainerHelper.loadAllItems(tag, items, registries);
        readLockData(tag);
    }

    private void readLockData(CompoundTag tag) {
        pins = tag.getInt("lock");
        locked = tag.getBoolean("isLocked");
        lockMod = tag.contains("lockMod") ? tag.getDouble("lockMod") : 0.1D;
        cheesable = !tag.contains("cheesable") || tag.getBoolean("cheesable");
        hasSpiders = tag.getBoolean("spiders");
        readCircuitData(tag);
    }

    private void writeCircuitData(CompoundTag tag) {
        if (circuitRules != null) {
            tag.putString("circuitRules", circuitRules.toString());
        }
        if (circuit == null) {
            return;
        }
        tag.putInt("circuitSize", circuit.size());
        tag.putIntArray("circuitRows", circuit.rowRequired());
        tag.putIntArray("circuitCols", circuit.colRequired());
        tag.putByteArray("circuitLocked", circuit.locked());
        tag.putIntArray("circuitPieceShape", circuit.pieceShape());
        tag.putIntArray("circuitPieceCell", circuit.pieceCell());
        tag.putByteArray("circuitPieceRot", circuit.pieceRot());
    }

    private void readCircuitData(CompoundTag tag) {
        circuitRules = tag.contains("circuitRules") ? ResourceLocation.tryParse(tag.getString("circuitRules")) : null;
        if (!tag.contains("circuitLocked")) {
            circuit = null;
            return;
        }
        int size = tag.getInt("circuitSize");
        int[] rows = tag.getIntArray("circuitRows");
        int[] cols = tag.getIntArray("circuitCols");
        byte[] locked = tag.getByteArray("circuitLocked");
        int[] pieceShape = tag.getIntArray("circuitPieceShape");
        int[] pieceCell = tag.getIntArray("circuitPieceCell");
        byte[] pieceRot = tag.getByteArray("circuitPieceRot");
        int cells = size * size;
        if (size <= 0 || rows.length != size || cols.length != size || locked.length != cells
                || pieceShape.length != pieceCell.length || pieceShape.length != pieceRot.length) {
            circuit = null;
            return;
        }
        circuit = new SafeCircuit.State(size, rows, cols, locked, pieceShape, pieceCell, pieceRot);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    @Nullable
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this, (blockEntity, registries) -> {
            CompoundTag tag = new CompoundTag();
            tag.putInt("lock", pins);
            tag.putBoolean("isLocked", locked);
            tag.putDouble("lockMod", lockMod);
            tag.putBoolean("cheesable", cheesable);
            tag.putBoolean("spiders", hasSpiders);
            return tag;
        });
    }

    private void sync() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    private boolean valid(int slot) { return slot >= 0 && slot < SLOT_COUNT; }
}
