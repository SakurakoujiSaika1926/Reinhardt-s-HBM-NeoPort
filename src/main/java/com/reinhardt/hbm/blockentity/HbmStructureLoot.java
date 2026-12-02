package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.integration.tacz.TaczWeaponCrateCompat;
import com.reinhardt.hbm.item.LegacyBookLoreItem;
import com.reinhardt.hbm.loot.LegacyLootStacks;
import com.reinhardt.hbm.recipe.MkuCraftingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HbmStructureLoot {
    private static final String TACZ_RANDOM_GUN = "tacz:random_gun";
    private static final Map<String, List<Entry>> POOLS = new LinkedHashMap<>();

    static {
        registerPilePools();
    }

    private HbmStructureLoot() {
    }

    public static void applyPileLoot(DecoLootBlockEntity loot, String pool, RandomSource random) {
        if (!loot.items().isEmpty()) {
            return;
        }

        List<String> names = lootNames();
        int start = names.indexOf(pool);
        if (start < 0) {
            start = names.indexOf("LOOT_BONES");
        }

        for (int i = Math.max(0, start); i < names.size(); i++) {
            applyVisiblePile(loot, names.get(i), random);
            if (!loot.items().isEmpty()) {
                return;
            }
        }
        lootBones(loot, random);
    }

    private static void applyVisiblePile(DecoLootBlockEntity loot, String pool, RandomSource random) {
        switch (pool) {
            case "LOOT_BOOKLET" -> loot.addItem(
                    LegacyBookLoreItem.create(stack("reinhardtshbm:book_lore", 1), "beacon", 12, 0x404040, 0xD637B3),
                    0.0D, 0.0D, 0.0D);
            case "LOOT_CAPNUKE" -> {
                boolean nuclearAmmo = random.nextInt(5) == 0;
                String variant = nuclearAmmo ? "nuke_standard" : "rocket_heat";
                loot.addItem(stack("reinhardtshbm:ammo_standard", 1, variant), -0.25D, 0.0D, nuclearAmmo ? -0.125D : -0.25D);
                for (int i = 0; i < 4; i++) {
                    addItemWithDeviation(loot, random, stack("reinhardtshbm:cap_nuka", 2), 0.125D, i * 0.03125D, 0.25D);
                }
                for (int i = 0; i < 2; i++) {
                    addItemWithDeviation(loot, random, stack("reinhardtshbm:syringe_metal_stimpak", 1), -0.25D, i * 0.03125D, 0.25D);
                }
                for (int i = 0; i < 6; i++) {
                    addItemWithDeviation(loot, random, stack("reinhardtshbm:cap_nuka", 2), 0.125D, i * 0.03125D, -0.25D);
                }
            }
            case "LOOT_MEDICINE" -> {
                for (int i = 0; i < 4; i++) {
                    addItemWithDeviation(loot, random, randomStack("POOL_PILE_MED_SYRINGE", random), 0.125D, i * 0.03125D, 0.25D);
                }
                addItemWithDeviation(loot, random, randomStack("POOL_PILE_MED_PILLS", random), -0.25D, 0.0D, -0.125D);
            }
            case "LOOT_CAPSTASH" -> {
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        int count = random.nextInt(5) + 3;
                        for (int i = 0; i < count; i++) {
                            addItemWithDeviation(loot, random, randomStack("POOL_PILE_CAPS", random), x * 0.3125D, i * 0.03125D, z * 0.3125D);
                        }
                    }
                }
            }
            case "LOOT_MAKESHIFT_GUN" -> {
                boolean firearmRoll = random.nextBoolean();
                if (firearmRoll) {
                    addItemWithDeviation(loot, random,
                            randomStack("POOL_PILE_MAKESHIFT_GUN", random, registries(loot)),
                            0.125D, 0.025D, 0.25D);
                }
                if (!firearmRoll || random.nextBoolean()) {
                    addItemWithDeviation(loot, random, randomStack("POOL_PILE_MAKESHIFT_WRENCH", random), -0.25D, 0.0D, -0.28125D);
                }
                int count = random.nextInt(2) + 1;
                for (int i = 0; i < count; i++) {
                    addItemWithDeviation(loot, random, randomStack("POOL_PILE_MAKESHIFT_PLATES", random), -0.25D, i * 0.03125D, 0.3125D);
                }
                count = random.nextInt(2) + 2;
                for (int i = 0; i < count; i++) {
                    addItemWithDeviation(loot, random, randomStack("POOL_PILE_MAKESHIFT_WIRE", random), 0.25D, i * 0.03125D, 0.1875D);
                }
            }
            case "LOOT_NUKE_STORAGE" -> {
                for (int x = 0; x < 4; x++) {
                    for (int z = 0; z < 4; z++) {
                        if (random.nextBoolean()) {
                            loot.addItem(randomStack("POOL_PILE_NUKE_STORAGE", random), -0.375D + x * 0.25D, 0.0D, -0.375D + z * 0.25D);
                        }
                    }
                }
            }
            case "LOOT_BONES" -> lootBones(loot, random);
            case "LOOT_GLYPHID_HIVE" -> pile(loot, "POOL_PILE_HIVE", random, random.nextInt(3) + 3);
            case "LOOT_METEOR" -> {
                if (loot.getLevel() != null) {
                    ItemStack ingredient = MkuCraftingRecipe.randomClueIngredient(loot.getLevel());
                    addItemWithDeviation(loot, random, ingredient, 0.0D, 0.0D, 0.25D);
                    addItemWithDeviation(loot, random,
                            MkuCraftingRecipe.clueBook(loot.getLevel(), ingredient.getItem()),
                            0.0D, 0.0D, -0.25D);
                }
            }
            case "LOOT_FLAREGUN" -> {
                addItemWithDeviation(loot, random,
                        TaczWeaponCrateCompat.randomGunDrop(registries(loot), random),
                        0.0D, 0.0D, -0.25D);
                int count = random.nextInt(3) + 2;
                for (int i = 0; i < count; i++) {
                    addItemWithDeviation(loot, random, stack("reinhardtshbm:ammo_standard", 1, "g26_flare"), -0.25D, i * 0.03125D, 0.25D);
                }
                String request = random.nextBoolean() ? "g26_flare_supply" : "g26_flare_weapon";
                addItemWithDeviation(loot, random, stack("reinhardtshbm:ammo_standard", 1, request), 0.25D, 0.0D, 0.125D);
            }
            case "LOOT_SHIT" -> pile(loot, "POOL_PILE_OF_GARBAGE", random, random.nextInt(3) + 3);
            case "LOOT_MECHANICAL" -> pile(loot, "POOL_PILE_MECHANICAL", random, random.nextInt(6) + 1);
            // The 1.7.10 dispatcher routed LOOT_GEAR to lootMechanical; retain
            // that actual marker behavior even though lootGear() existed separately.
            case "LOOT_GEAR" -> pile(loot, "POOL_PILE_MECHANICAL", random, random.nextInt(6) + 1);
            default -> lootBones(loot, random);
        }
    }

    private static void lootBones(DecoLootBlockEntity loot, RandomSource random) {
        pile(loot, "POOL_PILE_BONES", random, random.nextInt(3) + 3);
    }

    private static void pile(DecoLootBlockEntity loot, String pool, RandomSource random, int count) {
        HolderLookup.Provider registries = registries(loot);
        List<Entry> entries = availablePool(pool, registries);
        for (int i = 0; i < count; i++) {
            addItemWithDeviation(loot, random, randomStack(entries, random, registries), random.nextDouble() - 0.5D, i * 0.03125D, random.nextDouble() - 0.5D);
        }
    }

    private static HolderLookup.Provider registries(DecoLootBlockEntity loot) {
        return loot.getLevel() == null ? null : loot.getLevel().registryAccess();
    }

    private static void addItemWithDeviation(DecoLootBlockEntity loot, RandomSource random, ItemStack stack, double x, double y, double z) {
        loot.addItem(stack, x + random.nextGaussian() * 0.02D, y, z + random.nextGaussian() * 0.02D);
    }

    public static ItemStack randomStack(String pool, RandomSource random) {
        return randomStack(pool, random, null);
    }

    private static ItemStack randomStack(String pool, RandomSource random, HolderLookup.Provider registries) {
        return randomStack(availablePool(pool, registries), random, registries);
    }

    private static ItemStack randomStack(List<Entry> entries, RandomSource random, HolderLookup.Provider registries) {
        if (entries.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int total = entries.stream().mapToInt(Entry::weight).sum();
        int roll = random.nextInt(Math.max(1, total));
        for (Entry entry : entries) {
            roll -= entry.weight();
            if (roll < 0) {
                return entry.stack(random, registries);
            }
        }
        return entries.get(0).stack(random, registries);
    }

    private static List<Entry> availablePool(String pool, HolderLookup.Provider registries) {
        List<Entry> entries = POOLS.get(pool);
        if (entries == null) {
            return List.of();
        }
        List<Entry> available = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.exists(registries)) {
                available.add(entry);
            }
        }
        return available;
    }

    private static ItemStack stack(String id, int count) {
        Entry entry = new Entry(id, count, count, 1);
        return entry.exists(null) ? entry.stack(null, null) : ItemStack.EMPTY;
    }

    private static ItemStack stack(String id, int count, String variant) {
        Entry entry = new Entry(id, count, count, 1, variant);
        return entry.exists(null) ? entry.stack(null, null) : ItemStack.EMPTY;
    }

    static List<String> lootNames() {
        return List.of(
                "LOOT_BOOKLET",
                "LOOT_CAPNUKE",
                "LOOT_MEDICINE",
                "LOOT_CAPSTASH",
                "LOOT_MAKESHIFT_GUN",
                "LOOT_NUKE_STORAGE",
                "LOOT_BONES",
                "LOOT_GLYPHID_HIVE",
                "LOOT_METEOR",
                "LOOT_FLAREGUN",
                "LOOT_MECHANICAL",
                "LOOT_GEAR",
                "LOOT_SHIT"
        );
    }

    private static void registerPilePools() {
        pool("POOL_PILE_HIVE",
                eTaczGun(6),
                e("minecraft:iron_ingot", 1, 3, 10),
                e("reinhardtshbm:ingot_steel", 1, 2, 10),
                e("reinhardtshbm:ingot_aluminium", 1, 2, 10),
                e("reinhardtshbm:scrap", 3, 6, 10),
                e("reinhardtshbm:gas_mask_m65", 1, 1, 10),
                e("reinhardtshbm:steel_plate", 1, 1, 5),
                e("reinhardtshbm:steel_legs", 1, 1, 5),
                e("reinhardtshbm:steel_pickaxe", 1, 1, 5),
                e("reinhardtshbm:steel_shovel", 1, 1, 5),
                e("reinhardtshbm:grenade_universal", 1, 2, 5, "frag:he:s3:frag_sleeve"),
                e("reinhardtshbm:grenade_universal", 1, 2, 3, "stick:demo:impact"),
                e("reinhardtshbm:ammo_standard", 4, 4, 10, "g12_bp"),
                e("reinhardtshbm:ammo_standard", 6, 12, 10, "m357_sp"),
                e("reinhardtshbm:ammo_standard", 1, 1, 2, "g40_he"),
                e("reinhardtshbm:bottle_nuka", 1, 2, 20),
                e("reinhardtshbm:bottle_quantum", 1, 2, 1),
                e("reinhardtshbm:definitelyfood", 5, 12, 20),
                e("reinhardtshbm:egg_glyphid", 1, 3, 30),
                e("reinhardtshbm:syringe_metal_stimpak", 1, 1, 5),
                e("reinhardtshbm:iv_blood", 1, 1, 10),
                e("minecraft:experience_bottle", 1, 3, 5)
        );
        pool("POOL_PILE_BONES",
                e("minecraft:bone", 1, 1, 10),
                e("minecraft:rotten_flesh", 1, 1, 5),
                e("reinhardtshbm:biomass", 1, 1, 2)
        );
        pool("POOL_PILE_CAPS",
                e("reinhardtshbm:cap_nuka", 4, 4, 20),
                e("reinhardtshbm:cap_quantum", 4, 4, 3),
                e("reinhardtshbm:cap_sparkle", 4, 4, 1)
        );
        pool("POOL_PILE_MED_SYRINGE",
                e("reinhardtshbm:syringe_metal_stimpak", 1, 1, 10),
                e("reinhardtshbm:syringe_metal_medx", 1, 1, 5),
                e("reinhardtshbm:syringe_metal_psycho", 1, 1, 5)
        );
        pool("POOL_PILE_MED_PILLS",
                e("reinhardtshbm:radaway", 1, 1, 10),
                e("reinhardtshbm:radx", 1, 1, 10),
                e("reinhardtshbm:iv_blood", 1, 1, 15),
                e("reinhardtshbm:siox", 1, 1, 5)
        );
        pool("POOL_PILE_MAKESHIFT_GUN", eTaczGun(10));
        pool("POOL_PILE_MAKESHIFT_WRENCH", e("reinhardtshbm:wrench", 1, 1, 10));
        pool("POOL_PILE_MAKESHIFT_PLATES", e("reinhardtshbm:plate_steel", 1, 1, 10));
        pool("POOL_PILE_MAKESHIFT_WIRE", e("reinhardtshbm:wire_aluminium", 1, 1, 10));
        pool("POOL_PILE_NUKE_STORAGE",
                e("reinhardtshbm:ammo_standard", 1, 1, 50, "nuke_standard"),
                e("reinhardtshbm:ammo_standard", 1, 1, 10, "nuke_high"),
                e("reinhardtshbm:ammo_standard", 1, 1, 10, "nuke_tots")
        );
        pool("POOL_PILE_OF_GARBAGE",
                e("reinhardtshbm:pipe_iron", 0, 2, 20),
                e("reinhardtshbm:scrap", 1, 5, 20),
                e("reinhardtshbm:dust", 1, 3, 40),
                e("reinhardtshbm:dust_tiny", 1, 7, 40),
                e("reinhardtshbm:powder_cement", 1, 6, 40),
                e("reinhardtshbm:nugget_lead", 0, 3, 20),
                e("reinhardtshbm:wire_lead", 1, 2, 20),
                e("reinhardtshbm:powder_ash_wood", 0, 1, 15),
                e("reinhardtshbm:plate_lead", 0, 1, 15),
                e("minecraft:string", 0, 1, 15),
                e("reinhardtshbm:bolt_lead", 0, 2, 15),
                e("reinhardtshbm:pin", 0, 2, 15),
                e("reinhardtshbm:cap_nuka", 0, 8, 15),
                e("reinhardtshbm:plate_iron", 0, 2, 15),
                e("reinhardtshbm:fallout", 0, 2, 15),
                e("reinhardtshbm:coil_tungsten", 0, 2, 15),
                e("reinhardtshbm:can_empty", 0, 1, 15),
                e("reinhardtshbm:ingot_asbestos", 0, 1, 15),
                e("reinhardtshbm:syringe_metal_empty", 0, 1, 15),
                e("reinhardtshbm:syringe_empty", 0, 1, 15),
                e("reinhardtshbm:pipe_lead", 0, 1, 5),
                e("reinhardtshbm:motor", 0, 1, 5),
                e("reinhardtshbm:canned_conserve", 0, 1, 5, "mystery")
        );
        pool("POOL_PILE_MECHANICAL",
                e("reinhardtshbm:defuser", 1, 1, 30),
                e("reinhardtshbm:screwdriver", 1, 1, 30),
                e("reinhardtshbm:wire_copper", 8, 12, 120),
                e("reinhardtshbm:plate_steel", 3, 8, 40),
                e("reinhardtshbm:plate_copper", 2, 5, 40),
                e("reinhardtshbm:coil_copper", 2, 5, 40),
                e("reinhardtshbm:coil_tungsten", 2, 5, 40)
        );
        pool("POOL_PILE_GEAR",
                e("reinhardtshbm:defuser", 1, 1, 40),
                e("reinhardtshbm:screwdriver", 1, 1, 30),
                e("reinhardtshbm:canteen_vodka", 1, 1, 40),
                e("reinhardtshbm:casing_small", 1, 4, 30),
                e("reinhardtshbm:casing_small_steel", 1, 4, 30),
                e("reinhardtshbm:casing_buckshot", 3, 8, 40),
                e("reinhardtshbm:canned_conserve", 2, 5, 40, "beef"),
                e("reinhardtshbm:taurun_helmet", 1, 1, 20),
                e("reinhardtshbm:taurun_plate", 1, 1, 20),
                e("reinhardtshbm:taurun_legs", 1, 1, 20),
                e("reinhardtshbm:taurun_boots", 1, 1, 20)
        );
    }

    private static Entry e(String id, int min, int max, int weight) {
        return new Entry(id, min, max, weight, null);
    }

    private static Entry eTaczGun(int weight) {
        return new Entry(TACZ_RANDOM_GUN, 1, 1, weight, null);
    }

    private static Entry e(String id, int min, int max, int weight, String variant) {
        return new Entry(id, min, max, weight, variant);
    }

    private static void pool(String name, Entry... entries) {
        POOLS.put(name, List.of(entries));
    }

    private record Entry(String id, int min, int max, int weight, String variant, int damage) {
        private Entry(String id, int min, int max, int weight) {
            this(id, min, max, weight, null, 0);
        }

        private Entry(String id, int min, int max, int weight, String variant) {
            this(id, min, max, weight, variant, 0);
        }

        private boolean exists(HolderLookup.Provider registries) {
            if (TACZ_RANDOM_GUN.equals(id)) {
                return registries != null && TaczWeaponCrateCompat.hasRandomGuns();
            }
            ResourceLocation location = ResourceLocation.tryParse(id);
            return location != null && BuiltInRegistries.ITEM.containsKey(location);
        }

        private ItemStack stack(RandomSource random, HolderLookup.Provider registries) {
            if (TACZ_RANDOM_GUN.equals(id)) {
                return TaczWeaponCrateCompat.randomGunDrop(registries, random);
            }
            ResourceLocation location = ResourceLocation.tryParse(id);
            Item item = location != null && BuiltInRegistries.ITEM.containsKey(location) ? BuiltInRegistries.ITEM.get(location) : Items.AIR;
            if (item == Items.AIR) {
                return ItemStack.EMPTY;
            }
            int low = Math.max(0, min);
            int high = Math.max(low, max);
            int count = random == null || high == low ? low : low + random.nextInt(high - low + 1);
            if (count <= 0) {
                return ItemStack.EMPTY;
            }
            return LegacyLootStacks.apply(new ItemStack(item, count), variant, damage);
        }
    }
}
