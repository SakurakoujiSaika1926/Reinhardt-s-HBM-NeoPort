package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.blockentity.SafeBlockEntity;
import com.reinhardt.hbm.registry.HbmMenus;
import com.reinhardt.hbm.safelock.SafeCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

/**
 * 保险箱拼块解谜菜单。客户端持有一份可变的解谜状态，
 * 拖拽操作先在本地生效再同步给服务端。
 */
public final class SafeCircuitMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final SafeCircuit.State state;

    public SafeCircuitMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), SafeCircuit.State.read(buffer));
    }

    public SafeCircuitMenu(int id, Inventory inventory, SafeBlockEntity safe) {
        this(id, inventory, safe.getBlockPos(), safe.circuitState());
    }

    private SafeCircuitMenu(int id, Inventory inventory, BlockPos pos, SafeCircuit.State state) {
        super(HbmMenus.SAFE_CIRCUIT.get(), id);
        this.pos = pos;
        this.state = state;
    }

    public BlockPos getPos() {
        return pos;
    }

    public SafeCircuit.State state() {
        return state;
    }

    public int getSize() {
        return state.size();
    }

    public int rowRequired(int row) {
        return row >= 0 && row < state.rowRequired().length ? state.rowRequired()[row] : 0;
    }

    public int colRequired(int col) {
        return col >= 0 && col < state.colRequired().length ? state.colRequired()[col] : 0;
    }

    public boolean isLocked(int cell) {
        return SafeCircuit.isLocked(state, cell);
    }

    public int pieceCount() {
        return state.pieceShape().length;
    }

    public int pieceShape(int piece) {
        return piece >= 0 && piece < pieceCount() ? state.pieceShape()[piece] : 0;
    }

    public int pieceCell(int piece) {
        return piece >= 0 && piece < pieceCount() ? state.pieceCell()[piece] : SafeCircuit.NO_CELL;
    }

    public int pieceRot(int piece) {
        return piece >= 0 && piece < pieceCount() ? state.pieceRot()[piece] & 3 : 0;
    }

    public int pieceAt(int cell) {
        return SafeCircuit.pieceAt(state, cell);
    }

    public boolean canPlaceLocal(int piece, int anchor, int rotation) {
        return SafeCircuit.canPlace(state, piece, anchor, rotation);
    }

    public boolean placeLocal(int piece, int anchor, int rotation) {
        return SafeCircuit.place(state, piece, anchor, rotation);
    }

    public boolean rotateLocal(int piece) {
        return SafeCircuit.rotatePiece(state, piece);
    }

    public boolean returnLocal(int piece) {
        return SafeCircuit.returnPiece(state, piece);
    }

    public boolean solvedLocal() {
        return SafeCircuit.solved(state);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D
                && player.level().getBlockEntity(pos) instanceof SafeBlockEntity;
    }
}
