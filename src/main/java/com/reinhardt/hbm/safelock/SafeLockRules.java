package com.reinhardt.hbm.safelock;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

/**
 * 保险箱解谜难度规则，数据包位于 data/&lt;namespace&gt;/safe_lock/&lt;name&gt;.json。
 *
 * <p>字段：</p>
 * <ul>
 *   <li>size：网格边长。</li>
 *   <li>min_palette / max_palette：元件栏中拼块数量范围。</li>
 *   <li>locked_pieces：网格中预置锁定块的拼块数量（从生成的拼合区域中固定）。</li>
 *   <li>shape_tier：可使用拼块的复杂度等级（1 简单、2 普通、3 复杂）。</li>
 *   <li>loot_pool：该难度对应的结构战利品池，保险箱按难度取用各自的战利品表。</li>
 * </ul>
 */
public record SafeLockRules(int size, int minPalette, int maxPalette, int lockedPieces, int shapeTier,
                            String lootPool) {
    public static final Codec<SafeLockRules> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(5, 9).fieldOf("size").forGetter(SafeLockRules::size),
            Codec.intRange(2, 20).optionalFieldOf("min_palette", 4).forGetter(SafeLockRules::minPalette),
            Codec.intRange(2, 20).optionalFieldOf("max_palette", 6).forGetter(SafeLockRules::maxPalette),
            Codec.intRange(0, 6).optionalFieldOf("locked_pieces", 2).forGetter(SafeLockRules::lockedPieces),
            Codec.intRange(1, 3).optionalFieldOf("shape_tier", 2).forGetter(SafeLockRules::shapeTier),
            Codec.STRING.optionalFieldOf("loot_pool", "POOL_VAULT_STANDARD").forGetter(SafeLockRules::lootPool)
    ).apply(instance, SafeLockRules::new));

    private static final SafeLockRules DEFAULT = new SafeLockRules(6, 4, 6, 2, 2, "POOL_VAULT_STANDARD");
    private static final Map<ResourceLocation, SafeLockRules> BUILTIN = Map.of(
            id("easy"), new SafeLockRules(5, 3, 4, 0, 1, "POOL_VAULT_RUSTY"),
            id("normal"), new SafeLockRules(6, 5, 6, 2, 2, "POOL_VAULT_STANDARD"),
            id("hard"), new SafeLockRules(7, 7, 8, 3, 3, "POOL_VAULT_REINFORCED"),
            id("impossible"), new SafeLockRules(8, 9, 10, 4, 3, "POOL_VAULT_UNBREAKABLE")
    );
    private static final Map<ResourceLocation, SafeLockRules> RULES = new HashMap<>(BUILTIN);

    public static SafeLockRules get(ResourceLocation id) {
        SafeLockRules rules = RULES.get(id);
        return rules != null ? rules : DEFAULT;
    }

    /** 由战利品池反推锁具等级，保证生成时的战利品品质与解谜难度一致。 */
    public static double lockModForLootPool(String lootPool) {
        return switch (lootPool) {
            case "POOL_VAULT_RUSTY" -> 1.0D;
            case "POOL_VAULT_REINFORCED" -> 0.02D;
            case "POOL_VAULT_UNBREAKABLE" -> 0.0D;
            default -> 0.1D;
        };
    }

    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener(new ReloadListener());
    }

    private static ResourceLocation id(String path) {
        return ReinhardtsHBM.id("safe_lock/" + path);
    }

    private static final class ReloadListener implements PreparableReloadListener {
        @Override
        public CompletableFuture<Void> reload(PreparationBarrier barrier, ResourceManager manager,
                                              ProfilerFiller preparationsProfiler, ProfilerFiller reloadProfiler,
                                              Executor backgroundExecutor, Executor gameExecutor) {
            return CompletableFuture.supplyAsync(() -> load(manager), backgroundExecutor)
                    .thenCompose(barrier::wait)
                    .thenAcceptAsync(loaded -> {
                        RULES.clear();
                        RULES.putAll(BUILTIN);
                        RULES.putAll(loaded);
                    }, gameExecutor);
        }

        private Map<ResourceLocation, SafeLockRules> load(ResourceManager manager) {
            Map<ResourceLocation, SafeLockRules> loaded = new HashMap<>();
            Map<ResourceLocation, Resource> resources = manager.listResources("safe_lock",
                    location -> location.getPath().endsWith(".json"));
            for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
                ResourceLocation file = entry.getKey();
                String path = file.getPath();
                String name = path.substring("safe_lock/".length(), path.length() - ".json".length());
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath(file.getNamespace(), "safe_lock/" + name);
                try (Reader reader = entry.getValue().openAsReader()) {
                    SafeLockRules rules = CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
                    loaded.put(id, rules);
                } catch (Exception exception) {
                    ReinhardtsHBM.LOGGER.error("Failed to load safe lock rules {}", file, exception);
                }
            }
            return loaded;
        }
    }
}
