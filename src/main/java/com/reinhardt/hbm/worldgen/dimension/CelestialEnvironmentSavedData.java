package com.reinhardt.hbm.worldgen.dimension;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.atmosphere.AtmosphereComposition;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Persistent, body-wide environment traits from the 1.7.10 space branch.
 *
 * <p>The old {@code SolarSystemWorldSavedData} only stored a body after one
 * of its traits had changed.  Until then, reads were served from the immutable
 * {@code SolarSystem} defaults.  This class keeps that same copy-on-write
 * behaviour: an untouched world has no generated environment NBT, while gas
 * release, gas capture, water-table changes, or temperature changes survive a
 * restart in the primary world's saved-data store.</p>
 */
public final class CelestialEnvironmentSavedData extends SavedData {
    public static final double MILLIBUCKETS_PER_ATMOSPHERE = 1_000_000_000_000.0D;

    private static final String DATA_ID = ReinhardtsHBM.MOD_ID + "_celestial_environment";
    private static final String BODIES_TAG = "bodies";
    private static final String BODY_TAG = "body";
    private static final String ATMOSPHERE_TAG = "atmosphere";
    private static final String ATMOSPHERE_SET_TAG = "atmosphereSet";
    private static final String WATER_TAG = "water";
    private static final String WATER_SET_TAG = "waterSet";
    private static final String TEMPERATURE_TAG = "temperature";
    private static final String TEMPERATURE_SET_TAG = "temperatureSet";
    private static final String WEATHER_SET_TAG = "weatherSet";
    private static final String FLUIDS_TAG = "fluids";
    private static final String FLUID_TAG = "fluid";
    private static final String PRESSURE_TAG = "pressure";
    private static final int WEATHER_SAVE_INTERVAL = 200;
    private static final float LIGHTNING_CLOUD_PRESSURE = 0.5F;
    private static final float LIGHTNING_HAZE_PRESSURE = 3.0F;
    private static final float LIGHTNING_OPAQUE_PRESSURE = 5.0F;
    private static final float CLOUD_LIGHTNING_ACTIVITY = 0.55F;
    private static final float HAZE_LIGHTNING_ACTIVITY = 0.82F;
    private static final BlockPos[] LIGHTNING_BIOME_SAMPLES = {
            BlockPos.ZERO,
            new BlockPos(512, 0, 0),
            new BlockPos(-512, 0, 0),
            new BlockPos(0, 0, 512),
            new BlockPos(0, 0, -512)
    };

    private static final SavedData.Factory<CelestialEnvironmentSavedData> FACTORY =
            new SavedData.Factory<>(CelestialEnvironmentSavedData::new, CelestialEnvironmentSavedData::load);

    private static final Map<String, Defaults> DEFAULTS = Map.ofEntries(
            Map.entry("kerbin", new Defaults(List.of(new Gas("earthair", 1.0D)), "water", null)),
            Map.entry("mun", Defaults.VACUUM),
            Map.entry("minmus", new Defaults(List.of(), "milk", null)),
            Map.entry("duna", new Defaults(List.of(new Gas("dunaair", 0.10D)), null, null)),
            Map.entry("ike", new Defaults(List.of(), "bromine", null)),
            Map.entry("moho", new Defaults(List.of(), null, 200.0F)),
            Map.entry("dres", Defaults.VACUUM),
            Map.entry("eve", new Defaults(List.of(new Gas("eveair", 5.0D)), "mercury", 400.0F)),
            Map.entry("laythe", new Defaults(List.of(new Gas("earthair", 0.45D), new Gas("xenon", 0.15D)), "water", null)),
            Map.entry("tekto", new Defaults(List.of(new Gas("tektoair", 1.5D)), "ccl", null)),
            Map.entry("thatmo", new Defaults(List.of(new Gas("nitrogen", 0.005D)), null, null))
    );

    private final Map<String, BodyState> bodies = new LinkedHashMap<>();

    public static CelestialEnvironmentSavedData get(ServerLevel level) {
        ServerLevel primaryLevel = level.getServer().overworld();
        return primaryLevel.getDataStorage().computeIfAbsent(FACTORY, DATA_ID);
    }

    /** Returns a detached atmosphere; callers cannot mutate persistent state accidentally. */
    public static AtmosphereComposition atmosphere(Level level) {
        String body = bodyKey(level);
        if (level instanceof ServerLevel serverLevel) {
            return get(serverLevel).atmosphereFor(body);
        }
        return defaultAtmosphere(body);
    }

    /** The old {@code CBT_Water} value, when this body has one. */
    public static Optional<HbmFluidDefinition> waterTable(Level level) {
        String body = bodyKey(level);
        if (level instanceof ServerLevel serverLevel) {
            return get(serverLevel).waterFor(body);
        }
        return fluid(defaults(body).water());
    }

    /** The old {@code CBT_Temperature} value, when this body has one. */
    public static Optional<Float> temperatureCelsius(Level level) {
        String body = bodyKey(level);
        if (level instanceof ServerLevel serverLevel) {
            return get(serverLevel).temperatureFor(body);
        }
        return Optional.ofNullable(defaults(body).temperature());
    }

    /** Exact {@code CelestialBody#degas}: replace the atmosphere trait with no trait at all. */
    public static void degas(ServerLevel level) {
        CelestialEnvironmentSavedData data = get(level);
        BodyState state = data.stateForWrite(bodyKey(level));
        state.atmosphere = new AtmosphereComposition();
        state.atmosphereSet = true;
        data.setDirty();
    }

    /**
     * Exact {@code CelestialBody#consumeGas} partial-pressure rule.  The
     * method reports a matching entry even if the requested amount exhausts
     * it, just as the 1.7.10 implementation did.
     */
    public static boolean consumeGas(ServerLevel level, HbmFluidDefinition fluid, double millibuckets) {
        if (fluid == null || fluid.isNone() || millibuckets <= 0.0D) {
            return false;
        }
        CelestialEnvironmentSavedData data = get(level);
        String body = bodyKey(level);
        AtmosphereComposition atmosphere = data.atmosphereFor(body);
        double requestedPressure = millibuckets / MILLIBUCKETS_PER_ATMOSPHERE;
        AtmosphereComposition replacement = new AtmosphereComposition();
        boolean consumed = false;
        for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
            if (!consumed && entry.fluid() == fluid) {
                double remaining = entry.pressure() - requestedPressure;
                if (remaining > 0.0D) {
                    replacement.add(entry.fluid(), remaining);
                }
                consumed = true;
            } else {
                replacement.add(entry.fluid(), entry.pressure());
            }
        }
        if (!consumed) {
            return false;
        }
        BodyState state = data.stateForWrite(body);
        state.atmosphere = replacement;
        state.atmosphereSet = true;
        data.setDirty();
        return true;
    }

    /** Exact {@code CelestialBody#emitGas}, including its eight-gas cap. */
    public static void emitGas(ServerLevel level, HbmFluidDefinition fluid, double millibuckets) {
        if (fluid == null || fluid.isNone() || millibuckets <= 0.0D) {
            return;
        }
        CelestialEnvironmentSavedData data = get(level);
        String body = bodyKey(level);
        AtmosphereComposition atmosphere = data.atmosphereFor(body);
        double addedPressure = millibuckets / MILLIBUCKETS_PER_ATMOSPHERE;
        boolean found = false;
        for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
            if (entry.fluid() == fluid) {
                found = true;
                break;
            }
        }

        AtmosphereComposition replacement = new AtmosphereComposition();
        if (found) {
            for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
                replacement.add(entry.fluid(), entry.pressure() + (entry.fluid() == fluid ? addedPressure : 0.0D));
            }
        } else {
            List<AtmosphereComposition.Entry> entries = atmosphere.entries().stream()
                    .sorted((left, right) -> Double.compare(right.pressure(), left.pressure()))
                    .toList();
            int keep = Math.min(entries.size(), 7);
            for (int index = 0; index < keep; index++) {
                AtmosphereComposition.Entry entry = entries.get(index);
                replacement.add(entry.fluid(), entry.pressure());
            }
            replacement.add(fluid, addedPressure);
        }

        BodyState state = data.stateForWrite(body);
        state.atmosphere = replacement;
        state.atmosphereSet = true;
        data.setDirty();
    }

    public static void setWaterTable(ServerLevel level, HbmFluidDefinition fluid) {
        CelestialEnvironmentSavedData data = get(level);
        BodyState state = data.stateForWrite(bodyKey(level));
        state.water = fluid == null || fluid.isNone() ? null : fluid.name();
        state.waterSet = true;
        data.setDirty();
    }

    public static void setTemperatureCelsius(ServerLevel level, Float temperature) {
        CelestialEnvironmentSavedData data = get(level);
        BodyState state = data.stateForWrite(bodyKey(level));
        state.temperature = temperature;
        state.temperatureSet = true;
        data.setDirty();
    }

    /** Exact {@code CelestialBody#clearTraits}: discard all saved overrides. */
    public static void clearOverrides(ServerLevel level) {
        CelestialEnvironmentSavedData data = get(level);
        if (data.bodies.remove(bodyKey(level)) != null) {
            data.setDirty();
        }
    }

    /**
     * Exact {@code CBT_Weather#updateGlobalWeather} state machine.  The old
     * trait lives on celestial bodies, not chunks; this is consequently
     * called once for each real body level on the server tick.
     */
    public static void tickWeather(ServerLevel level, long tick) {
        if (!isWeatherBody(level)) {
            return;
        }
        CelestialEnvironmentSavedData data = get(level);
        String body = bodyKey(level);
        BodyState state = data.stateForWrite(body);
        boolean changed = state.updateWeather(level, data.atmosphereFor(body), data.waterFor(body).isPresent(), tick);
        state.applyVanillaWeather(level);
        if (changed || Math.floorMod((int) tick, WEATHER_SAVE_INTERVAL) == 0) {
            data.setDirty();
        }
    }

    private AtmosphereComposition atmosphereFor(String body) {
        BodyState state = this.bodies.get(body);
        return state != null && state.atmosphereSet ? state.atmosphere.copy() : defaultAtmosphere(body);
    }

    private Optional<HbmFluidDefinition> waterFor(String body) {
        BodyState state = this.bodies.get(body);
        return fluid(state != null && state.waterSet ? state.water : defaults(body).water());
    }

    private Optional<Float> temperatureFor(String body) {
        BodyState state = this.bodies.get(body);
        return Optional.ofNullable(state != null && state.temperatureSet ? state.temperature : defaults(body).temperature());
    }

    private BodyState stateForWrite(String body) {
        return this.bodies.computeIfAbsent(body, ignored -> new BodyState());
    }

    private static String bodyKey(Level level) {
        // 1.7.10 CelestialBody#getBody(int) fell back to dimension 0.  The
        // orbital dimension had no own CelestialBody, so it too resolves to
        // Kerbin rather than an invented "orbit atmosphere".
        if (level.dimension() == Level.OVERWORLD) {
            return "kerbin";
        }
        return CelestialDimensionEnvironment.forLevel(level)
                .filter(environment -> environment != CelestialDimensionEnvironment.ORBIT)
                .map(environment -> environment.dimension().getPath())
                .orElse("kerbin");
    }

    private static boolean isWeatherBody(Level level) {
        if (level.dimension() == Level.OVERWORLD) {
            return true;
        }
        return CelestialDimensionEnvironment.forLevel(level)
                .filter(environment -> environment != CelestialDimensionEnvironment.ORBIT)
                .isPresent();
    }

    private static Defaults defaults(String body) {
        return DEFAULTS.getOrDefault(body, DEFAULTS.get("kerbin"));
    }

    private static Optional<HbmFluidDefinition> fluid(String name) {
        return name == null ? Optional.empty() : HbmFluids.byName(name);
    }

    private static AtmosphereComposition defaultAtmosphere(String body) {
        AtmosphereComposition atmosphere = new AtmosphereComposition();
        for (Gas gas : defaults(body).atmosphere()) {
            fluid(gas.fluid()).ifPresent(fluid -> atmosphere.add(fluid, gas.pressure()));
        }
        return atmosphere;
    }

    private static CelestialEnvironmentSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        CelestialEnvironmentSavedData data = new CelestialEnvironmentSavedData();
        ListTag bodies = tag.getList(BODIES_TAG, CompoundTag.TAG_COMPOUND);
        for (int index = 0; index < bodies.size(); index++) {
            CompoundTag bodyTag = bodies.getCompound(index);
            String body = bodyTag.getString(BODY_TAG);
            if (body.isEmpty()) {
                continue;
            }
            BodyState state = BodyState.load(bodyTag);
            if (state.hasOverrides()) {
                data.bodies.put(body, state);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag serializedBodies = new ListTag();
        for (Map.Entry<String, BodyState> entry : this.bodies.entrySet()) {
            if (!entry.getValue().hasOverrides()) {
                continue;
            }
            CompoundTag body = entry.getValue().save();
            body.putString(BODY_TAG, entry.getKey());
            serializedBodies.add(body);
        }
        tag.put(BODIES_TAG, serializedBodies);
        return tag;
    }

    private record Gas(String fluid, double pressure) {
    }

    private record Defaults(List<Gas> atmosphere, String water, Float temperature) {
        private static final Defaults VACUUM = new Defaults(List.of(), null, null);
    }

    private static final class BodyState {
        private AtmosphereComposition atmosphere = new AtmosphereComposition();
        private boolean atmosphereSet;
        private String water;
        private boolean waterSet;
        private Float temperature;
        private boolean temperatureSet;
        private WeatherState weather = new WeatherState();
        private boolean weatherSet;

        private boolean hasOverrides() {
            return atmosphereSet || waterSet || temperatureSet || weatherSet;
        }

        private boolean updateWeather(ServerLevel level, AtmosphereComposition atmosphere, boolean hasWater, long tick) {
            boolean supportsWeather = atmosphere.pressure() > LIGHTNING_CLOUD_PRESSURE && hasWater;
            if (!weatherSet && supportsWeather) {
                weatherSet = true;
                weather = new WeatherState();
            }
            if (!weatherSet) {
                level.setWeatherParameters(1, 0, false, false);
                return false;
            }
            return weather.updateForTick(level, atmosphere.pressure(), supportsWeather, tick);
        }

        private void applyVanillaWeather(ServerLevel level) {
            if (!weatherSet) {
                return;
            }
            int clearTime = weather.raining ? 0 : Math.max(1, weather.rainTime);
            level.setWeatherParameters(clearTime, Math.max(0, weather.rainTime), weather.raining,
                    weather.thundering);
        }

        private static BodyState load(CompoundTag tag) {
            BodyState state = new BodyState();
            state.atmosphereSet = tag.getBoolean(ATMOSPHERE_SET_TAG);
            if (state.atmosphereSet) {
                ListTag fluids = tag.getList(FLUIDS_TAG, CompoundTag.TAG_COMPOUND);
                for (int index = 0; index < fluids.size(); index++) {
                    CompoundTag fluid = fluids.getCompound(index);
                    HbmFluids.byName(fluid.getString(FLUID_TAG)).ifPresent(definition ->
                            state.atmosphere.add(definition, fluid.getDouble(PRESSURE_TAG))
                    );
                }
            }
            state.waterSet = tag.getBoolean(WATER_SET_TAG);
            state.water = state.waterSet && tag.contains(WATER_TAG) ? tag.getString(WATER_TAG) : null;
            state.temperatureSet = tag.getBoolean(TEMPERATURE_SET_TAG);
            state.temperature = state.temperatureSet ? tag.getFloat(TEMPERATURE_TAG) : null;
            state.weatherSet = tag.getBoolean(WEATHER_SET_TAG);
            if (state.weatherSet) {
                state.weather = WeatherState.load(tag);
            }
            return state;
        }

        private CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean(ATMOSPHERE_SET_TAG, atmosphereSet);
            if (atmosphereSet) {
                ListTag fluids = new ListTag();
                for (AtmosphereComposition.Entry entry : atmosphere.entries()) {
                    CompoundTag fluid = new CompoundTag();
                    fluid.putString(FLUID_TAG, entry.fluid().name());
                    fluid.putDouble(PRESSURE_TAG, entry.pressure());
                    fluids.add(fluid);
                }
                tag.put(FLUIDS_TAG, fluids);
            }
            tag.putBoolean(WATER_SET_TAG, waterSet);
            if (waterSet && water != null) {
                tag.putString(WATER_TAG, water);
            }
            tag.putBoolean(TEMPERATURE_SET_TAG, temperatureSet);
            if (temperatureSet && temperature != null) {
                tag.putFloat(TEMPERATURE_TAG, temperature);
            }
            tag.putBoolean(WEATHER_SET_TAG, weatherSet);
            if (weatherSet) {
                weather.save(tag);
            }
            return tag;
        }
    }

    /** Direct port of the old {@code CBT_Weather} NBT and duration logic. */
    private static final class WeatherState {
        private boolean raining;
        private boolean thundering;
        private boolean canSpawnLightning = true;
        private int rainTime;
        private int thunderTime;
        private float previousRainStrength;
        private float rainStrength;
        private float previousThunderStrength;
        private float thunderStrength;
        private long lastUpdateTick = Long.MIN_VALUE;

        private boolean updateForTick(ServerLevel level, double atmospherePressure,
                                      boolean supportsWeather, long tick) {
            if (lastUpdateTick == tick) {
                return false;
            }
            lastUpdateTick = tick;
            if (!supportsWeather) {
                boolean hadWeather = rainTime != 0 || thunderTime != 0 || canSpawnLightning
                        || raining || thundering || previousRainStrength > 0.0F || rainStrength > 0.0F
                        || previousThunderStrength > 0.0F || thunderStrength > 0.0F;
                rainTime = 0;
                thunderTime = 0;
                canSpawnLightning = false;
                raining = false;
                thundering = false;
                previousRainStrength = 0.0F;
                rainStrength = 0.0F;
                previousThunderStrength = 0.0F;
                thunderStrength = 0.0F;
                return hadWeather;
            }

            boolean stateChanged = false;
            float severity = lightningSeverity(atmospherePressure);
            boolean lightningAllowed = canSpawnLightning(level);
            if (canSpawnLightning != lightningAllowed) {
                canSpawnLightning = lightningAllowed;
                stateChanged = true;
            }
            if (!canSpawnLightning && thundering) {
                thundering = false;
                thunderTime = thunderClearDuration(level.random, severity);
                stateChanged = true;
            }

            if (thunderTime <= 0) {
                thunderTime = thundering ? stormDuration(level.random, severity) : thunderClearDuration(level.random, severity);
                stateChanged = true;
            } else if (--thunderTime <= 0) {
                thundering = canSpawnLightning && !thundering;
                thunderTime = thundering ? stormDuration(level.random, severity) : thunderClearDuration(level.random, severity);
                stateChanged = true;
            }
            previousThunderStrength = thunderStrength;
            thunderStrength = Mth.clamp(thunderStrength + (thundering ? 0.01F : -0.01F), 0.0F, 1.0F);

            if (rainTime <= 0) {
                rainTime = raining ? rainDuration(level.random) : clearDuration(level.random);
                stateChanged = true;
            } else if (--rainTime <= 0) {
                raining = !raining;
                if (!raining) {
                    thundering = false;
                    thunderTime = thunderClearDuration(level.random, severity);
                }
                rainTime = raining ? rainDuration(level.random) : clearDuration(level.random);
                stateChanged = true;
            }
            previousRainStrength = rainStrength;
            rainStrength = Mth.clamp(rainStrength + (raining ? 0.01F : -0.01F), 0.0F, 1.0F);
            return stateChanged;
        }

        private static boolean canSpawnLightning(ServerLevel level) {
            for (BlockPos sample : LIGHTNING_BIOME_SAMPLES) {
                if (level.getBiome(sample).value().getPrecipitationAt(sample) == Biome.Precipitation.RAIN) {
                    return true;
                }
            }
            return false;
        }

        private static float lightningSeverity(double pressure) {
            float value = Math.max(0.0F, (float) pressure);
            if (value > LIGHTNING_HAZE_PRESSURE) {
                float hazeMix = Mth.clamp((value - LIGHTNING_HAZE_PRESSURE)
                        / (LIGHTNING_OPAQUE_PRESSURE - LIGHTNING_HAZE_PRESSURE), 0.0F, 1.0F);
                return Mth.clamp(0.65F + hazeMix * 0.35F, 0.65F, 1.0F);
            }
            return Mth.clamp((value - LIGHTNING_CLOUD_PRESSURE)
                    / (LIGHTNING_HAZE_PRESSURE - LIGHTNING_CLOUD_PRESSURE) * 0.65F, 0.0F, 0.65F);
        }

        @SuppressWarnings("unused")
        private static float lightningActivityFactor(double pressure) {
            float value = Math.max(0.0F, (float) pressure);
            if (value > LIGHTNING_HAZE_PRESSURE) {
                float hazeMix = Mth.clamp((value - LIGHTNING_HAZE_PRESSURE)
                        / (LIGHTNING_OPAQUE_PRESSURE - LIGHTNING_HAZE_PRESSURE), 0.0F, 1.0F);
                return Mth.clamp(HAZE_LIGHTNING_ACTIVITY + hazeMix * (1.0F - HAZE_LIGHTNING_ACTIVITY),
                        HAZE_LIGHTNING_ACTIVITY, 1.0F);
            }
            float cloudMix = Mth.clamp((value - LIGHTNING_CLOUD_PRESSURE)
                    / (LIGHTNING_HAZE_PRESSURE - LIGHTNING_CLOUD_PRESSURE), 0.0F, 1.0F);
            return Mth.clamp(CLOUD_LIGHTNING_ACTIVITY
                    + cloudMix * (HAZE_LIGHTNING_ACTIVITY - CLOUD_LIGHTNING_ACTIVITY),
                    CLOUD_LIGHTNING_ACTIVITY, HAZE_LIGHTNING_ACTIVITY);
        }

        private static int stormDuration(RandomSource random, float severity) {
            int baseDuration = random.nextInt(12_000) + 3_600;
            return Math.max(1_200, Mth.floor(baseDuration * (0.95F + severity * 0.45F)));
        }

        private static int rainDuration(RandomSource random) {
            return random.nextInt(12_000) + 12_000;
        }

        private static int clearDuration(RandomSource random) {
            return random.nextInt(168_000) + 12_000;
        }

        private static int thunderClearDuration(RandomSource random, float severity) {
            return Math.max(2_400, Mth.floor(clearDuration(random) * (1.05F - severity * 0.45F)));
        }

        private static WeatherState load(CompoundTag tag) {
            WeatherState weather = new WeatherState();
            weather.raining = tag.getBoolean("raining");
            weather.thundering = tag.getBoolean("thundering");
            weather.canSpawnLightning = !tag.contains("canSpawnLightning") || tag.getBoolean("canSpawnLightning");
            weather.rainTime = tag.getInt("rainTime");
            weather.thunderTime = tag.getInt("thunderTime");
            weather.previousRainStrength = tag.getFloat("prevRainStrength");
            weather.rainStrength = tag.getFloat("rainStrength");
            weather.previousThunderStrength = tag.getFloat("prevThunderStrength");
            weather.thunderStrength = tag.getFloat("thunderStrength");
            return weather;
        }

        private void save(CompoundTag tag) {
            tag.putBoolean("raining", raining);
            tag.putBoolean("thundering", thundering);
            tag.putBoolean("canSpawnLightning", canSpawnLightning);
            tag.putInt("rainTime", rainTime);
            tag.putInt("thunderTime", thunderTime);
            tag.putFloat("prevRainStrength", previousRainStrength);
            tag.putFloat("rainStrength", rainStrength);
            tag.putFloat("prevThunderStrength", previousThunderStrength);
            tag.putFloat("thunderStrength", thunderStrength);
        }
    }
}
