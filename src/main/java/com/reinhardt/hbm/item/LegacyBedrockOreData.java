package com.reinhardt.hbm.item;

/**
 * The non-space HBM 1.7.10 bedrock ore abundance sampler. Unlike the space
 * branch, these six channels are global, coordinate-only noise fields and do
 * not depend on the world seed or dimension.
 */
public final class LegacyBedrockOreData {
    private LegacyBedrockOreData() {
    }

    public static double amount(int x, int z, BedrockOreItem.Type type) {
        return LegacyBedrockOreSampler.amount(x, z, type.ordinal());
    }

    public static double average(int x, int z) {
        return LegacyBedrockOreSampler.average(x, z);
    }
}
