package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.world.item.ItemStack;

/** Tier values, tier ordering, and drops from the aerospace 1.7.10 SiegeTier registration. */
public enum SiegeTier {
    DEFAULT_BUFF("buff", 20.0F, 0.2F, 0.0F, 0.0F, 2.0F, 0.0F, 0.0F, false, false, false),
    CLAY("clay", 30.0F, 0.2F, 0.0F, 0.0F, 3.0F, 0.0F, 0.0F, false, false, false),
    STONE("stone", 40.0F, 0.3F, 1.0F, 0.0F, 5.0F, 0.0F, 0.0F, true, false, false),
    IRON("iron", 50.0F, 0.3F, 2.0F, 0.0F, 7.5F, 0.0F, 1.0F, true, false, true),
    SILVER("silver", 70.0F, 0.5F, 3.0F, 0.5F, 10.0F, 0.01F, 1.0F, true, true, true),
    GOLD("gold", 100.0F, 0.5F, 5.0F, 0.5F, 15.0F, 0.02F, 1.5F, true, true, true),
    DESH("desh", 150.0F, 0.7F, 7.0F, 0.5F, 25.0F, 0.05F, 1.5F, true, true, true),
    SCHRAB("schrab", 250.0F, 0.7F, 10.0F, 1.0F, 50.0F, 0.1F, 2.0F, true, true, true),
    DNT("dnt", 500.0F, 0.9F, 20.0F, 1.0F, 100.0F, 0.2F, 2.0F, true, true, true);

    private final String textureKey;
    private final float health;
    private final float damageReduction;
    private final float damageThreshold;
    private final float speed;
    private final float damage;
    private final float blockBreakChance;
    private final float explosive;
    private final boolean fireProof;
    private final boolean noFall;
    private final boolean noFriendlyFire;

    SiegeTier(String textureKey, float health, float damageReduction, float damageThreshold,
              float speed, float damage, float blockBreakChance, float explosive,
              boolean fireProof, boolean noFall, boolean noFriendlyFire) {
        this.textureKey = textureKey;
        this.health = health;
        this.damageReduction = damageReduction;
        this.damageThreshold = damageThreshold;
        this.speed = speed;
        this.damage = damage;
        this.blockBreakChance = blockBreakChance;
        this.explosive = explosive;
        this.fireProof = fireProof;
        this.noFall = noFall;
        this.noFriendlyFire = noFriendlyFire;
    }

    public String textureKey() { return textureKey; }
    public float health() { return health; }
    public float damageReduction() { return damageReduction; }
    public float damageThreshold() { return damageThreshold; }
    public float speed() { return speed; }
    public float damage() { return damage; }
    public float blockBreakChance() { return blockBreakChance; }
    public float explosive() { return explosive; }
    public boolean fireProof() { return fireProof; }
    public boolean noFall() { return noFall; }
    public boolean noFriendlyFire() { return noFriendlyFire; }

    public ItemStack[] drops() {
        return switch (this) {
            case DEFAULT_BUFF, CLAY -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 1)};
            case STONE -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 4)};
            case IRON -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 6)};
            case SILVER -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 8)};
            case GOLD -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 8),
                    new ItemStack(HbmItems.CIRCUIT_CAPACITOR.get(), 2)};
            case DESH -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 16),
                    new ItemStack(HbmItems.CIRCUIT_CAPACITOR.get(), 3)};
            case SCHRAB -> new ItemStack[]{new ItemStack(HbmItems.INGOT_STEEL.get(), 32),
                    new ItemStack(HbmItems.INGOT_COBALT.get(), 2), new ItemStack(HbmItems.CIRCUIT_ADVANCED.get(), 3)};
            case DNT -> new ItemStack[]{new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .get(com.reinhardt.hbm.ReinhardtsHBM.id("ingot_starmetal")), 1)};
        };
    }
}
