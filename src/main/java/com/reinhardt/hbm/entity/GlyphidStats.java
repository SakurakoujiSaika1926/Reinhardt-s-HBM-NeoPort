package com.reinhardt.hbm.entity;

import com.reinhardt.hbm.registry.HbmDamageTypes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.DamageTypeTags;

/** The default 1.7.10 Nuclear Tech glyphid stat table and damage handling. */
public final class GlyphidStats {
    public record StatBundle(double health, double speed, double damage,
                             float damageThreshold, float thresholdPerArmor,
                             float resistanceMultiplier) {
    }

    private static final StatBundle GRUNT = new StatBundle(20.0D, 1.0D, 2.0D, 0.0F, 1.0F, 0.1F);
    private static final StatBundle BOMBARDIER = new StatBundle(15.0D, 1.0D, 2.0D, 0.0F, 1.0F, 0.1F);
    private static final StatBundle BRAWLER = new StatBundle(35.0D, 1.0D, 10.0D, 0.5F, 2.0F, 0.15F);
    private static final StatBundle DIGGER = new StatBundle(50.0D, 1.0D, 10.0D, 0.5F, 3.0F, 0.20F);
    private static final StatBundle BLASTER = new StatBundle(35.0D, 1.0D, 10.0D, 0.5F, 2.0F, 0.15F);
    private static final StatBundle BEHEMOTH = new StatBundle(125.0D, 0.8D, 25.0D, 2.0F, 5.0F, 0.35F);
    private static final StatBundle BRENDA = new StatBundle(250.0D, 1.2D, 50.0D, 5.0F, 10.0F, 0.5F);
    private static final StatBundle NUCLEAR = new StatBundle(100.0D, 0.8D, 50.0D, 5.0F, 10.0F, 0.5F);
    private static final StatBundle SCOUT = new StatBundle(20.0D, 1.5D, 5.0D, 0.0F, 0.5F, 0.5F);

    private GlyphidStats() {
    }

    public static StatBundle forVariant(GlyphidEntity.Variant variant) {
        return switch (variant) {
            case BOMBARDIER -> BOMBARDIER;
            case BRAWLER -> BRAWLER;
            case DIGGER -> DIGGER;
            case BLASTER -> BLASTER;
            case BEHEMOTH -> BEHEMOTH;
            case BRENDA -> BRENDA;
            case NUCLEAR -> NUCLEAR;
            case SCOUT -> SCOUT;
            default -> GRUNT;
        };
    }

    public static boolean handleAttack(GlyphidEntity glyphid, DamageSource source, float amount) {
        if (source.is(HbmDamageTypes.ACID) && source.getDirectEntity() instanceof GlyphidEntity) {
            return false;
        }
        float adjustedAmount = applyLegacyDamageResistance(glyphid, source, amount);
        if (amount > 0.0F && adjustedAmount <= 0.0F) {
            return false;
        }
        boolean damaged = glyphid.attackSuperclass(source, adjustedAmount);
        if (damaged && glyphid.shouldBreakArmor(adjustedAmount)) {
            glyphid.breakOffArmor();
        }
        return damaged;
    }

    /** Applies the 1.7.10 NT-profile Glyphid DT/DR before vanilla health damage. */
    public static float applyLegacyDamageResistance(GlyphidEntity glyphid, DamageSource source, float amount) {
        float threshold = glyphid.armorDamageThreshold();
        float thresholdScale = 1.0F;
        float resistanceScale = 1.0F;
        String messageId = source.type().msgId();

        if (source.is(HbmDamageTypes.NUCLEAR_BLAST)) {
            // The old nuclearBlast DamageSource was an explosion, not absolute
            // or unblockable: it used one quarter of Glyphid DT and ignored DR.
            thresholdScale = 0.25F;
            resistanceScale = 0.0F;
        } else if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypeTags.BYPASSES_ARMOR)
                || source.is(DamageTypeTags.BYPASSES_RESISTANCE)
                // These 1.7.10 damage sources were absolute or marked
                // unblockable, but their 1.21 damage types do not carry an
                // equivalent tag. Preserve the old DT/DR bypass for them.
                || source.is(HbmDamageTypes.TAU)
                || source.is(HbmDamageTypes.MUD_POISONING)
                || source.is(HbmDamageTypes.TAINT)
                || source.is(HbmDamageTypes.BLACK_HOLE)
                || source.is(HbmDamageTypes.TURBOFAN)
                || source.is(HbmDamageTypes.BOXCAR)
                || source.is(HbmDamageTypes.MKU)) {
            // 1.7.10 isDamageAbsolute()/isUnblockable() skipped Glyphid DT/DR.
            return amount;
        } else if ("laser".equalsIgnoreCase(messageId)) {
            thresholdScale = 0.5F;
            resistanceScale = 0.5F;
        } else if ("electric".equalsIgnoreCase(messageId)) {
            thresholdScale = 0.25F;
            resistanceScale = 0.25F;
        } else if (messageId.regionMatches(true, 0, "subAtomic", 0, "subAtomic".length())) {
            thresholdScale = 0.0F;
            resistanceScale = 0.1F;
        } else if (source.is(DamageTypeTags.IS_FIRE)) {
            thresholdScale = 0.0F;
            resistanceScale = 0.2F;
        } else if (source.is(DamageTypeTags.IS_EXPLOSION)) {
            thresholdScale = 0.5F;
            resistanceScale = 0.35F;
        }

        float effectiveThreshold = threshold * thresholdScale;
        if (effectiveThreshold >= amount && effectiveThreshold > 0.0F) {
            return 0.0F;
        }
        return Math.max(0.0F, amount - effectiveThreshold)
                * (1.0F - glyphid.stats().resistanceMultiplier() * resistanceScale);
    }

    public static float armorBreakMultiplier(GlyphidEntity.Variant variant) {
        return switch (variant) {
            case SCOUT -> 0.0F;
            case BRAWLER, DIGGER, BLASTER -> 0.25F;
            case BEHEMOTH -> 0.15F;
            case BRENDA, NUCLEAR -> 0.12F;
            default -> 0.6F;
        };
    }
}
