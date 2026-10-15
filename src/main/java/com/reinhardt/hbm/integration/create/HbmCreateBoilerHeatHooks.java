package com.reinhardt.hbm.integration.create;

import com.reinhardt.hbm.blockentity.HeaterBlockEntity;

/**
 * Optional bridge from HBM heaters to Create boilers.
 *
 * <p>This class intentionally contains no Create types. {@link HeaterBlockEntity}
 * is loaded whether or not Create is installed, while the implementation is
 * installed only from the Create compatibility bootstrap.</p>
 */
public final class HbmCreateBoilerHeatHooks {
    @FunctionalInterface
    public interface HeatConsumer {
        int consumeForAttachedBoiler(HeaterBlockEntity heater);
    }

    @FunctionalInterface
    public interface HeatStateRefresher {
        void refreshAttachedBoiler(HeaterBlockEntity heater);
    }

    private static final HeatConsumer NO_HEAT_CONSUMER = heater -> 0;
    private static final HeatStateRefresher NO_HEAT_STATE_REFRESHER = heater -> {
    };

    private static HeatConsumer heatConsumer = NO_HEAT_CONSUMER;
    private static HeatStateRefresher heatStateRefresher = NO_HEAT_STATE_REFRESHER;

    private HbmCreateBoilerHeatHooks() {
    }

    public static void install(HeatConsumer consumer, HeatStateRefresher refresher) {
        heatConsumer = consumer;
        heatStateRefresher = refresher;
    }

    /**
     * Drains only the heat that an attached, water-fed Create steam boiler is
     * currently using. With Create absent this is a no-op.
     */
    public static int consumeForAttachedBoiler(HeaterBlockEntity heater) {
        return Math.max(0, heatConsumer.consumeForAttachedBoiler(heater));
    }

    /** Refreshes Create's cached boiler heat after a heater changes tier. */
    public static void refreshAttachedBoiler(HeaterBlockEntity heater) {
        heatStateRefresher.refreshAttachedBoiler(heater);
    }
}
