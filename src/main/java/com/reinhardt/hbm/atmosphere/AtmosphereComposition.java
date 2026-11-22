package com.reinhardt.hbm.atmosphere;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;

import java.util.ArrayList;
import java.util.List;

/**
 * Exact mutable partial-pressure model used by 1.7.10's
 * {@code CBT_Atmosphere}.  Pressure values are atmospheres, not percentages.
 */
public final class AtmosphereComposition {
    private final List<Entry> entries = new ArrayList<>();

    public AtmosphereComposition() {
    }

    public AtmosphereComposition(HbmFluidDefinition fluid, double pressure) {
        add(fluid, pressure);
    }

    public AtmosphereComposition copy() {
        AtmosphereComposition copy = new AtmosphereComposition();
        for (Entry entry : entries) {
            copy.entries.add(new Entry(entry.fluid, entry.pressure));
        }
        return copy;
    }

    public List<Entry> entries() {
        return List.copyOf(entries);
    }

    public void add(HbmFluidDefinition fluid, double pressure) {
        if (fluid == null || fluid.isNone()) {
            return;
        }
        for (Entry entry : entries) {
            if (entry.fluid == fluid) {
                entry.pressure += pressure;
                return;
            }
        }
        entries.add(new Entry(fluid, pressure));
    }

    /**
     * This intentionally mirrors the legacy method, including its unusual
     * proportional-result semantics: a requested reduction of {@code p}
     * leaves total pressure {@code p}, rather than {@code total - p}.
     */
    public void reduce(double pressure) {
        double total = pressure();
        if (pressure >= total) {
            entries.clear();
            return;
        }
        double ratio = pressure / total;
        for (Entry entry : entries) {
            entry.pressure *= ratio;
        }
    }

    public boolean hasFluid(HbmFluidDefinition fluid, double abovePressure) {
        for (Entry entry : entries) {
            if (entry.fluid == fluid) {
                return entry.pressure >= abovePressure;
            }
        }
        return false;
    }

    public double pressure() {
        double total = 0.0D;
        for (Entry entry : entries) {
            total += entry.pressure;
        }
        return total;
    }

    public boolean isVacuum() {
        return entries.isEmpty();
    }

    public record View(HbmFluidDefinition fluid, double pressure) {
    }

    public final class Entry {
        private final HbmFluidDefinition fluid;
        private double pressure;

        private Entry(HbmFluidDefinition fluid, double pressure) {
            this.fluid = fluid;
            this.pressure = pressure;
        }

        public HbmFluidDefinition fluid() {
            return fluid;
        }

        public double pressure() {
            return pressure;
        }
    }
}
