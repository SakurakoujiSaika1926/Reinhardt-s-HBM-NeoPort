package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Persistent counterpart to the 1.7.10 {@code HbmPlayerProps.hasWarped}
 * flag.  The source stored it per player; keeping this set in the primary
 * world's data is the modern server-safe equivalent and lets the Martian
 * world-type emulation survive restarts before every player has joined.
 */
public final class MartianStartSavedData extends SavedData {
    private static final String DATA_ID = ReinhardtsHBM.MOD_ID + "_martian_start";
    private static final Factory<MartianStartSavedData> FACTORY =
            new Factory<>(MartianStartSavedData::new, MartianStartSavedData::load);

    private final Set<UUID> warpedPlayers = new HashSet<>();
    private boolean basePlaced;

    public static MartianStartSavedData get(ServerLevel level) {
        ServerLevel primaryLevel = level.getServer().overworld();
        return primaryLevel.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    private static MartianStartSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        MartianStartSavedData data = new MartianStartSavedData();
        data.basePlaced = tag.getBoolean("basePlaced");
        ListTag players = tag.getList("warpedPlayers", CompoundTag.TAG_COMPOUND);
        for (int index = 0; index < players.size(); index++) {
            CompoundTag player = players.getCompound(index);
            if (player.hasUUID("id")) {
                data.warpedPlayers.add(player.getUUID("id"));
            }
        }
        return data;
    }

    /** @return true only when this is the player's first Martian-world login. */
    public boolean markPlayerWarped(UUID playerId) {
        if (!warpedPlayers.add(playerId)) {
            return false;
        }
        setDirty();
        return true;
    }

    public boolean hasBasePlaced() {
        return basePlaced;
    }

    public void markBasePlaced() {
        if (!basePlaced) {
            basePlaced = true;
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("basePlaced", basePlaced);
        ListTag players = new ListTag();
        for (UUID playerId : warpedPlayers) {
            CompoundTag player = new CompoundTag();
            player.putUUID("id", playerId);
            players.add(player);
        }
        tag.put("warpedPlayers", players);
        return tag;
    }
}
