package com.reinhardt.hbm.dyson;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/**
 * Persisted trait of Kerbol, ported from {@code CBT_Dyson}.
 *
 * <p>The old trait belongs to the system's star, not to the planet on which a
 * launcher/receiver is built.  Modern dimensions own separate data storages,
 * so the authoritative file intentionally lives in the server's overworld
 * storage and every celestial level resolves to that same instance.</p>
 */
public final class DysonSwarmSavedData extends SavedData {
    private static final String DATA_NAME = ReinhardtsHBM.MOD_ID + "_dyson_swarms";
    private static final SavedData.Factory<DysonSwarmSavedData> FACTORY = new SavedData.Factory<>(
            DysonSwarmSavedData::new, DysonSwarmSavedData::load
    );

    private final Map<Integer, Swarm> swarms = new HashMap<>();

    public static DysonSwarmSavedData get(ServerLevel anyCelestialLevel) {
        return anyCelestialLevel.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    public void launch(int frequency, int amount) {
        if (frequency <= 0 || amount <= 0) return;
        this.swarms.computeIfAbsent(frequency, ignored -> new Swarm()).members += amount;
        setDirty();
    }

    public int count(int frequency) {
        Swarm swarm = this.swarms.get(frequency);
        return swarm == null ? 0 : swarm.members;
    }

    /**
     * Mirrors {@code CBT_Dyson#consumers}: it increments the next tick's
     * count and returns the previous tick's fixed divisor.
     */
    public int consumers(int frequency) {
        Swarm swarm = this.swarms.get(frequency);
        if (swarm == null) return 0;
        swarm.addedConsumers++;
        return swarm.consumers;
    }

    /** Called exactly once per server tick from the overworld tick hook. */
    public void attenuate() {
        int total = size();
        boolean changed = false;
        for (Swarm swarm : this.swarms.values()) {
            swarm.consumers = swarm.addedConsumers;
            swarm.addedConsumers = 0;
            if (swarm.members <= 0) continue;
            double decayChance = (double) total / (1024.0D * 5.0D * 20.0D);
            if (Math.random() < decayChance) {
                swarm.members--;
                changed = true;
            }
        }
        // Consumer turnover is transient in the old trait and deliberately is
        // not serialized.  Mark only member-count changes to preserve that.
        if (changed) setDirty();
    }

    public int size() {
        return this.swarms.values().stream().mapToInt(swarm -> swarm.members).sum();
    }

    private static DysonSwarmSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        DysonSwarmSavedData data = new DysonSwarmSavedData();
        ListTag entries = tag.getList("swarms", Tag.TAG_COMPOUND);
        for (int index = 0; index < entries.size(); index++) {
            CompoundTag entry = entries.getCompound(index);
            int frequency = entry.getInt("id");
            if (frequency > 0) {
                Swarm swarm = new Swarm();
                swarm.members = Math.max(0, entry.getInt("members"));
                data.swarms.put(frequency, swarm);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        for (Map.Entry<Integer, Swarm> entry : this.swarms.entrySet()) {
            CompoundTag swarm = new CompoundTag();
            swarm.putInt("id", entry.getKey());
            swarm.putInt("members", entry.getValue().members);
            entries.add(swarm);
        }
        tag.put("swarms", entries);
        return tag;
    }

    private static final class Swarm {
        private int members;
        private int consumers;
        private int addedConsumers;
    }
}
