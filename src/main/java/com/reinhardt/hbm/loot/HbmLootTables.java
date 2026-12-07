package com.reinhardt.hbm.loot;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Bridges the legacy structure container pools to vanilla data-driven
 * {@code loot_table/chests/*.json} tables; safe loot lives in
 * {@code loot_table/chests/safe/*.json}.
 *
 * <p>Each legacy pool name maps to a single-roll table. Legacy pool names are
 * kept verbatim (uppercase) so existing structure markers, TSV rows and wand
 * settings continue to work.</p>
 */
public final class HbmLootTables {
    private static final Set<String> SAFE_POOLS = Set.of(
            "POOL_VAULT_RUSTY",
            "POOL_VAULT_STANDARD",
            "POOL_VAULT_REINFORCED",
            "POOL_VAULT_UNBREAKABLE"
    );
    private static final ResourceKey<LootTable> BACKUP = key("BACKUP");
    /**
     * Containers placed during worldgen are filled on the server thread once
     * their chunk is fully loaded.  Rolling a loot table from a worldgen
     * worker would let loot modifiers (e.g. IE's location predicate) call
     * {@code ServerLevel#getBlockState} for the chunk currently being
     * generated, which deadlocks the chunk-generation future.
     */
    private static final ConcurrentLinkedQueue<PendingFill> PENDING_FILLS = new ConcurrentLinkedQueue<>();
    private static final long PENDING_FILL_TIMEOUT_TICKS = 24_000L;

    private record PendingFill(ResourceKey<Level> dimension, BlockPos pos, String pool,
                               int minStacks, int maxStacks, long seed, long queuedAt) {
    }

    private static final List<String> CONTAINER_POOLS = List.of(
            "POOL_RED_PEDESTAL",
            "POOL_BLACK_SLAB",
            "POOL_BLACK_PART",
            "POOL_GENERIC",
            "POOL_MACHINE_PARTS",
            "POOL_FILING_CABINET",
            "POOL_BLUEPRINTS",
            "POOL_SUPPLIES",
            "POOL_AMMO",
            "POOL_ANTENNA",
            "POOL_EXPENSIVE",
            "POOL_NUKE_FUEL",
            "POOL_OFFICE_TRASH",
            "POOL_SOLID_FUEL",
            "POOL_VAULT_LAB",
            "POOL_VAULT_LOCKERS",
            "POOL_OIL_RIG",
            "POOL_RTG",
            "POOL_REPAIR_MATERIALS",
            "POOL_SILO",
            "POOL_VERTIBIRD",
            "POOL_WEAPONS",
            "POOL_NUKE_TRASH",
            "POOL_NUKE_MISC",
            "POOL_SPACESHIP",
            "POOL_METEOR_SAFE",
            "POOL_METEORITE_TREASURE",
            "POOL_VAULT_RUSTY",
            "POOL_VAULT_STANDARD",
            "POOL_VAULT_REINFORCED",
            "POOL_VAULT_UNBREAKABLE"
    );

    private HbmLootTables() {
    }

    public static ResourceKey<LootTable> key(String legacyPool) {
        String lower = legacyPool.toLowerCase(Locale.ROOT);
        String path = SAFE_POOLS.contains(legacyPool)
                ? "chests/safe/" + lower.substring("pool_".length())
                : "chests/" + lower;
        return ResourceKey.create(Registries.LOOT_TABLE, ReinhardtsHBM.id(path));
    }

    public static List<String> containerPoolNames() {
        return CONTAINER_POOLS;
    }

    public static ItemStack randomStack(ServerLevel level, Vec3 origin, String legacyPool, RandomSource random) {
        LootTable table = table(level, legacyPool);
        if (table == LootTable.EMPTY) {
            return ItemStack.EMPTY;
        }
        return firstStack(table, params(level, origin), random);
    }

    public static void fillContainer(ServerLevelAccessor levelAccessor, Container container, String legacyPool,
                                     int min, int max, RandomSource random) {
        ServerLevel level = levelAccessor.getLevel();
        if (!(levelAccessor instanceof ServerLevel)) {
            // Worldgen workers must not roll loot tables: modifiers can read
            // block states through ServerLevel and re-enter chunk generation.
            if (container instanceof BlockEntity blockEntity) {
                PENDING_FILLS.add(new PendingFill(
                        level.dimension(),
                        blockEntity.getBlockPos().immutable(),
                        legacyPool,
                        min,
                        max,
                        random.nextLong(),
                        level.getGameTime()
                ));
            }
            return;
        }
        fillContainerNow(level, container, legacyPool, min, max, random);
    }

    /**
     * Fills deferred worldgen containers whose chunks are now fully loaded.
     * Called from the server tick, so loot modifiers may safely resolve block
     * states without waiting on the chunk that is being generated.
     */
    public static void tickPendingFills(MinecraftServer server) {
        if (PENDING_FILLS.isEmpty()) {
            return;
        }
        long now = server.overworld().getGameTime();
        for (Iterator<PendingFill> iterator = PENDING_FILLS.iterator(); iterator.hasNext(); ) {
            PendingFill pending = iterator.next();
            ServerLevel level = server.getLevel(pending.dimension());
            if (level == null || now - pending.queuedAt() > PENDING_FILL_TIMEOUT_TICKS) {
                iterator.remove();
                continue;
            }
            if (!level.isLoaded(pending.pos())) {
                continue;
            }
            if (!(level.getBlockEntity(pending.pos()) instanceof Container container)) {
                iterator.remove();
                continue;
            }
            if (!isEmpty(container)) {
                iterator.remove();
                continue;
            }
            fillContainerNow(level, container, pending.pool(), pending.minStacks(), pending.maxStacks(),
                    RandomSource.create(pending.seed()));
            iterator.remove();
        }
    }

    private static void fillContainerNow(ServerLevel level, Container container, String legacyPool,
                                         int min, int max, RandomSource random) {
        LootTable table = table(level, legacyPool);
        if (table == LootTable.EMPTY) {
            return;
        }
        Vec3 origin = container instanceof BlockEntity blockEntity
                ? Vec3.atCenterOf(blockEntity.getBlockPos())
                : Vec3.ZERO;
        LootParams params = params(level, origin);
        LootTable fallback = level.getServer().reloadableRegistries().getLootTable(BACKUP);
        int count = Math.max(0, min);
        if (max > min) {
            count += random.nextInt(max - min);
        }
        for (int i = 0; i < count; i++) {
            ItemStack stack = firstStack(table, params, random);
            // 数据包禁用条目（如未安装 TACZ 时的枪械条目）可能让整轮掷骰为空，回退备用池避免空箱。
            if (stack.isEmpty() && table != fallback) {
                stack = firstStack(fallback, params, random);
            }
            if (stack.isEmpty()) {
                continue;
            }
            if (!insert(container, stack)) {
                return;
            }
        }
    }

    private static boolean isEmpty(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (!container.getItem(slot).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static LootTable table(ServerLevel level, String legacyPool) {
        ReloadableServerRegistries.Holder registries = level.getServer().reloadableRegistries();
        LootTable table = registries.getLootTable(key(legacyPool));
        return table == LootTable.EMPTY ? registries.getLootTable(BACKUP) : table;
    }

    private static LootParams params(ServerLevel level, Vec3 origin) {
        return new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, origin)
                .create(LootContextParamSets.CHEST);
    }

    private static ItemStack firstStack(LootTable table, LootParams params, RandomSource random) {
        for (ItemStack stack : table.getRandomItems(params, random)) {
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    private static boolean insert(Container container, ItemStack stack) {
        if (stack.isEmpty()) {
            return true;
        }
        ItemStack remaining = stack.copy();
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (!container.canPlaceItem(slot, remaining)) {
                continue;
            }
            ItemStack inSlot = container.getItem(slot);
            if (inSlot.isEmpty()) {
                container.setItem(slot, remaining);
                return true;
            }
            if (ItemStack.isSameItemSameComponents(inSlot, remaining) && inSlot.getCount() < inSlot.getMaxStackSize()) {
                int move = Math.min(remaining.getCount(), inSlot.getMaxStackSize() - inSlot.getCount());
                inSlot.grow(move);
                remaining.shrink(move);
                container.setChanged();
                if (remaining.isEmpty()) {
                    return true;
                }
            }
        }
        return false;
    }
}
