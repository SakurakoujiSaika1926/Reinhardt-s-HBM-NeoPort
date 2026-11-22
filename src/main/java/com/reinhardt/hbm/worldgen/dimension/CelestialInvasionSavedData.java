package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Persistent server-side state for the aerospace branch's celestial invasion trait. */
public final class CelestialInvasionSavedData extends SavedData {
    private static final String DATA_ID = ReinhardtsHBM.MOD_ID + "_celestial_invasions";
    private static final Factory<CelestialInvasionSavedData> FACTORY =
            new Factory<>(CelestialInvasionSavedData::new, CelestialInvasionSavedData::load);

    private final Map<ResourceLocation, Invasion> invasions = new LinkedHashMap<>();

    public static CelestialInvasionSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    public static boolean start(ServerLevel level) {
        CelestialInvasionSavedData data = get(level);
        ResourceLocation dimension = level.dimension().location();
        if (data.invasions.containsKey(dimension)) return false;
        data.invasions.put(dimension, new Invasion(dimension));
        data.setDirty();
        return true;
    }

    public Collection<Invasion> invasions() {
        return invasions.values();
    }

    public Invasion getInvasion(ResourceLocation dimension) {
        return invasions.get(dimension);
    }

    public void removeInvasion(ResourceLocation dimension) {
        if (invasions.remove(dimension) != null) setDirty();
    }

    public void markChanged() {
        setDirty();
    }

    private static CelestialInvasionSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CelestialInvasionSavedData data = new CelestialInvasionSavedData();
        ListTag list = tag.getList("invasions", CompoundTag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag entry = list.getCompound(index);
            ResourceLocation dimension = ResourceLocation.tryParse(entry.getString("dimension"));
            if (dimension == null) continue;
            Invasion invasion = new Invasion(dimension);
            invasion.wave = entry.getInt("wave");
            invasion.kills = entry.getInt("kills");
            invasion.killRequirement = entry.getInt("killRequirement");
            invasion.waveTime = entry.getDouble("waveTime");
            invasion.invading = entry.getBoolean("invading");
            invasion.warningSent = entry.getBoolean("warningSent");
            invasion.podBurstCounter = entry.getInt("podBurstCounter");
            invasion.podCooldown = entry.getInt("podCooldown");
            invasion.bossSpawned = entry.getBoolean("bossSpawned");
            data.invasions.put(dimension, invasion);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Invasion invasion : invasions.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putString("dimension", invasion.dimension.toString());
            entry.putInt("wave", invasion.wave);
            entry.putInt("kills", invasion.kills);
            entry.putInt("killRequirement", invasion.killRequirement);
            entry.putDouble("waveTime", invasion.waveTime);
            entry.putBoolean("invading", invasion.invading);
            entry.putBoolean("warningSent", invasion.warningSent);
            entry.putInt("podBurstCounter", invasion.podBurstCounter);
            entry.putInt("podCooldown", invasion.podCooldown);
            entry.putBoolean("bossSpawned", invasion.bossSpawned);
            list.add(entry);
        }
        tag.put("invasions", list);
        return tag;
    }

    public static final class Invasion {
        public final ResourceLocation dimension;
        public int wave;
        public int kills;
        public int killRequirement;
        public double waveTime = 122.0D;
        public boolean invading;
        public boolean warningSent;
        public int podBurstCounter;
        public int podCooldown;
        public boolean bossSpawned;

        private Invasion(ResourceLocation dimension) {
            this.dimension = dimension;
        }
    }
}
