package com.reinhardt.hbm.worldgen.structure;

import java.util.OptionalInt;

/** Standalone regression vectors for modern-height legacy structure placement. */
public final class LegacyStructureHeightVerification {
    private LegacyStructureHeightVerification() {
    }

    public static void main(String[] args) {
        // The 1..128 pair is the unmodified 1.7.10 SpawnCondition default.
        // It must not bury ordinary surface structures in modern tall terrain.
        verifyPresent("default bounds above Y=128", 180,
                LegacyStructureHeightResolver.resolve(190, -10, 1, 128, -64, 320, 32));
        verifyPresent("default bounds below legacy Y=1", -27,
                LegacyStructureHeightResolver.resolve(-20, -7, 1, 128, -64, 320, 12));

        // Author-specified legacy bounds remain exact for intentionally
        // submerged/fixed-depth structures.
        verifyPresent("oil-rig fixed depth", 12,
                LegacyStructureHeightResolver.resolve(63, -20, 11, 12, -64, 320, 48));
        verifyPresent("lighthouse fixed depth", 28,
                LegacyStructureHeightResolver.resolve(63, -40, 28, 29, -64, 320, 64));
        verifyPresent("meteor dungeon fixed depth", 32,
                LegacyStructureHeightResolver.resolve(90, 0, 32, 32, -64, 320, 24));

        // Do not silently clip a structure against the modern build ceiling;
        // rejecting this candidate is safer than creating another buried or
        // incomplete structure.
        verifyEmpty("structure cannot fit below build ceiling",
                LegacyStructureHeightResolver.resolve(315, -1, 1, 128, -64, 320, 16));
    }

    private static void verifyPresent(String label, int expected, OptionalInt actual) {
        if (actual.isEmpty() || actual.getAsInt() != expected) {
            throw new AssertionError(label + ": expected=" + expected + ", actual="
                    + (actual.isPresent() ? actual.getAsInt() : "empty"));
        }
    }

    private static void verifyEmpty(String label, OptionalInt actual) {
        if (actual.isPresent()) {
            throw new AssertionError(label + ": expected empty, actual=" + actual.getAsInt());
        }
    }
}
