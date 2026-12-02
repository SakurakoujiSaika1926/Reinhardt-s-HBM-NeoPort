package com.reinhardt.hbm.menu;

import com.reinhardt.hbm.block.CrashedBombBlock;
import com.reinhardt.hbm.block.LandmineBlock;
import com.reinhardt.hbm.block.TimedExplosiveBlock;
import com.reinhardt.hbm.block.WallChargeBlock;
import com.reinhardt.hbm.blockentity.WallChargeBlockEntity;
import com.reinhardt.hbm.blockentity.WallChargeExplosions;
import com.reinhardt.hbm.explosion.CrashedBombExplosions;
import com.reinhardt.hbm.registry.HbmMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 拆弹终端菜单：打开后按方向键依次输入随机序列，10 秒内完成即拆除，
 * 按错立即引爆，超时则取消并退出（下次打开重新生成序列）。
 */
public final class DefuseMenu extends AbstractContainerMenu {
    public static final int DATA_STEP = 0;
    public static final int DATA_REMAINING = 1;
    public static final int DATA_COUNT = 2;
    private static final int TIME_LIMIT = 200;

    private final BlockPos pos;
    private final BombKind kind;
    private final int[] sequence;
    private final ContainerData data;

    private int step;
    private int remaining = TIME_LIMIT;
    private boolean active = true;

    private DefuseMenu(int id, Inventory inventory, BlockPos pos, BombKind kind, int[] sequence) {
        super(HbmMenus.DEFUSE.get(), id);
        this.pos = pos;
        this.kind = kind;
        this.sequence = sequence;
        this.data = new ContainerData() {
            private final int[] values = new int[DATA_COUNT];

            @Override
            public int get(int index) {
                return index >= 0 && index < values.length ? values[index] : 0;
            }

            @Override
            public void set(int index, int value) {
                if (index >= 0 && index < values.length) {
                    values[index] = value;
                }
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
        addDataSlots(data);
        data.set(DATA_STEP, 0);
        data.set(DATA_REMAINING, TIME_LIMIT);
    }

    public DefuseMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, buffer.readBlockPos(), buffer.readEnum(BombKind.class), readSequence(buffer));
    }

    public static void open(ServerPlayer player, BlockPos pos, BombKind kind) {
        open(player, pos, kind, kind.length());
    }

    public static void open(ServerPlayer player, BlockPos pos, BombKind kind, int length) {
        int[] sequence = new int[Math.max(1, length)];
        for (int index = 0; index < sequence.length; index++) {
            sequence[index] = player.getRandom().nextInt(4);
        }
        player.openMenu(
                new SimpleMenuProvider(
                        (id, inventory, menuPlayer) -> new DefuseMenu(id, inventory, pos, kind, sequence),
                        Component.translatable("container.reinhardtshbm.defuse")),
                buffer -> {
                    buffer.writeBlockPos(pos);
                    buffer.writeEnum(kind);
                    buffer.writeVarInt(sequence.length);
                    for (int direction : sequence) {
                        buffer.writeVarInt(direction);
                    }
                });
    }

    private static int[] readSequence(RegistryFriendlyByteBuf buffer) {
        int[] sequence = new int[buffer.readVarInt()];
        for (int index = 0; index < sequence.length; index++) {
            sequence[index] = buffer.readVarInt();
        }
        return sequence;
    }

    public BlockPos getPos() {
        return pos;
    }

    public int[] sequence() {
        return sequence;
    }

    public int step() {
        return data.get(DATA_STEP);
    }

    public int remainingTicks() {
        return data.get(DATA_REMAINING);
    }

    /** 服务端每 tick 调用：超时后关闭界面并放弃本次拆弹。 */
    public void tick(ServerPlayer player) {
        if (!active) {
            return;
        }
        if (!isTarget(player)) {
            active = false;
            player.closeContainer();
            return;
        }
        remaining--;
        if (remaining <= 0) {
            active = false;
            player.closeContainer();
            return;
        }
        data.set(DATA_REMAINING, remaining);
    }

    /** 处理一次方向输入：按错立即引爆，按完整段拆除。 */
    public void input(ServerPlayer player, int direction) {
        if (!active) {
            return;
        }
        if (!isTarget(player)) {
            active = false;
            player.closeContainer();
            return;
        }
        if (direction != sequence[step]) {
            active = false;
            detonate(player);
            player.closeContainer();
            return;
        }
        step++;
        data.set(DATA_STEP, step);
        if (step >= sequence.length) {
            active = false;
            defuse(player);
            player.closeContainer();
        }
    }

    private boolean isTarget(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!stillValid(player)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return switch (kind) {
            case TIMED_EXPLOSIVE -> state.getBlock() instanceof TimedExplosiveBlock;
            case LANDMINE -> state.getBlock() instanceof LandmineBlock;
            case WALL_CHARGE -> state.getBlock() instanceof WallChargeBlock;
            case CRASHED_BOMB -> state.getBlock() instanceof CrashedBombBlock;
        };
    }

    private void defuse(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        switch (kind) {
            case TIMED_EXPLOSIVE -> {
                level.removeBlock(pos, false);
                Block.popResource(level, pos, new ItemStack(block));
            }
            case LANDMINE -> {
                level.removeBlock(pos, false);
                Block.popResource(level, pos, new ItemStack(block));
            }
            case WALL_CHARGE -> {
                if (level.getBlockEntity(pos) instanceof WallChargeBlockEntity charge && charge.started()) {
                    charge.disarm();
                } else {
                    level.removeBlock(pos, false);
                    Block.popResource(level, pos, new ItemStack(block));
                }
            }
            case CRASHED_BOMB -> {
                CrashedBombExplosions.dropDefusedContents(level, pos, CrashedBombBlock.type(state));
                level.removeBlock(pos, false);
            }
        }
    }

    private void detonate(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        switch (kind) {
            case TIMED_EXPLOSIVE -> {
                if (state.getBlock() instanceof TimedExplosiveBlock timed) {
                    timed.detonateNow(level, pos, player);
                }
            }
            case LANDMINE -> {
                if (state.getBlock() instanceof LandmineBlock mine) {
                    mine.detonate(level, pos);
                }
            }
            case WALL_CHARGE -> {
                if (state.getBlock() instanceof WallChargeBlock charge) {
                    WallChargeExplosions.detonate(level, pos, charge.kind());
                }
            }
            case CRASHED_BOMB -> {
                CrashedBombBlock.Type type = CrashedBombBlock.type(state);
                level.removeBlock(pos, false);
                CrashedBombExplosions.detonate(level, pos, type);
            }
        }
    }

    @Override
    public void removed(Player player) {
        active = false;
        super.removed(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }

    /** 不同炸弹的序列长度与判定归属。 */
    public enum BombKind {
        TIMED_EXPLOSIVE(4),
        LANDMINE(3),
        WALL_CHARGE(4),
        CRASHED_BOMB(5);

        private final int length;

        BombKind(int length) {
            this.length = length;
        }

        public int length() {
            return length;
        }
    }
}
