package com.reinhardt.hbm.item;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.satellite.SatelliteSavedData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Component-backed equivalent of the 1.7.10 {@code RocketStruct}.
 *
 * <p>This is deliberately separate from {@link CustomMissileData}. The old
 * space rocket was an assembled, rideable vehicle; it was never a variant of
 * the missile-silo projectile. The NBT key names are retained from the old
 * {@code RocketStruct} so the assembly/launch code has one stable payload
 * format rather than reconstructing a rocket from display names.</p>
 */
public final class RideableRocketData {
    public static final int MAX_STAGES = 5;

    private static final String CAPSULE = "capsule";
    private static final String CAPSULE_DATA = "capsuleData";
    private static final String STAGES = "stages";
    private static final String FUSELAGE = "fuselage";
    private static final String FINS = "fins";
    private static final String THRUSTER = "thruster";
    private static final String FUSELAGE_COUNT = "fc";
    private static final String THRUSTER_COUNT = "tc";
    private static final String FREQUENCY = "freq";
    private static final String HAS_FUEL = "hasFuel";

    private final ItemStack capsule;
    private final List<Stage> stages;
    private final int satelliteFrequency;

    public RideableRocketData(ItemStack capsule) {
        this(capsule, List.of(), SatelliteChipItem.frequency(capsule));
    }

    private RideableRocketData(ItemStack capsule, List<Stage> stages, int satelliteFrequency) {
        this.capsule = one(capsule);
        this.stages = List.copyOf(stages);
        this.satelliteFrequency = satelliteFrequency;
    }

    public ItemStack capsule() {
        return this.capsule.copy();
    }

    public List<Stage> stages() {
        return this.stages;
    }

    public int satelliteFrequency() {
        return this.satelliteFrequency;
    }

    /** Source {@code addStage}: the newest selected stage becomes the first/active stage. */
    public RideableRocketData addStage(ItemStack fuselage, ItemStack fins, ItemStack thruster,
                                       int fuselageCount, int thrusterCount) {
        List<Stage> updated = new ArrayList<>(this.stages.size() + 1);
        updated.add(new Stage(fuselage, fins, thruster, fuselageCount, thrusterCount));
        updated.addAll(this.stages);
        return new RideableRocketData(this.capsule, updated, this.satelliteFrequency);
    }

    /** Exact structural checks from {@code RocketStruct.validate()}. */
    public boolean validate() {
        if (!isPayload(this.capsule) || this.stages.isEmpty() || this.stages.size() > MAX_STAGES) {
            return false;
        }
        for (Stage stage : this.stages) {
            MissilePartItem.Definition fuselage = definition(stage.fuselage);
            MissilePartItem.Definition fins = definition(stage.fins);
            MissilePartItem.Definition thruster = definition(stage.thruster);
            if (fuselage == null || fuselage.type() != MissilePartItem.Type.FUSELAGE
                    || thruster == null || thruster.type() != MissilePartItem.Type.THRUSTER
                    || (!stage.fins.isEmpty() && (fins == null || fins.type() != MissilePartItem.Type.FINS))) {
                return false;
            }
            if (stage.thrusterCount > stage.fuselageCount
                    || stage.fuselageCount % stage.thrusterCount != 0) {
                return false;
            }
            if (fuselage.fuel() != MissilePartItem.Fuel.ANY && fuselage.fuel() != thruster.fuel()) {
                return false;
            }
        }
        return true;
    }

    /** Same tank-size rule as the old getFuelCapacity(stageNum). */
    public int fuelCapacity(int stageNumber) {
        if (stageNumber < 0 || stageNumber >= this.stages.size()) return -1;
        MissilePartItem.Definition fuselage = definition(this.stages.get(stageNumber).fuselage);
        return fuselage == null ? -1 : Math.round(fuselage.primary()) * this.stages.get(stageNumber).fuselageCount;
    }

    /**
     * Exact {@code RocketStruct#getFillRequirement()} result, represented by
     * the persistent 1.21 fluid ids.  A bipropellant stage deliberately adds
     * a full tank to <em>both</em> entries; it must not be divided in half.
     * Solid propellant uses the old {@code Fluids.NONE} sentinel and is
     * exposed separately by {@link #solidFuelRequirement()}.
     */
    public Map<String, Integer> fluidFillRequirements() {
        Map<String, Integer> requirements = new LinkedHashMap<>();
        for (Stage stage : this.stages) {
            MissilePartItem.Definition fuselage = definition(stage.fuselage);
            MissilePartItem.Definition thruster = definition(stage.thruster);
            if (fuselage == null || thruster == null) continue;
            int amount = Math.round(fuselage.primary()) * stage.fuselageCount;
            PropellantPair propellant = propellantPair(thruster.fuel());
            if (propellant.fuelFluid() != null) {
                requirements.merge(propellant.fuelFluid(), amount, Integer::sum);
            }
            if (propellant.oxidizerFluid() != null) {
                requirements.merge(propellant.oxidizerFluid(), amount, Integer::sum);
            }
        }
        return Map.copyOf(requirements);
    }

    /** Amount of source {@code rocket_fuel} kilograms required by solid stages. */
    public int solidFuelRequirement() {
        int required = 0;
        for (Stage stage : this.stages) {
            MissilePartItem.Definition fuselage = definition(stage.fuselage);
            MissilePartItem.Definition thruster = definition(stage.thruster);
            if (fuselage != null && thruster != null && thruster.fuel() == MissilePartItem.Fuel.SOLID) {
                required += Math.round(fuselage.primary()) * stage.fuselageCount;
            }
        }
        return required;
    }

    /** Old ItemCustomMissilePart#getFuel/getOxidizer mapping. */
    public static PropellantPair propellantPair(MissilePartItem.Fuel fuel) {
        if (fuel == null) return PropellantPair.NONE;
        return switch (fuel) {
            case KEROSENE -> new PropellantPair("kerosene", "peroxide");
            case KEROLOX -> new PropellantPair("kerosene", "oxygen");
            case METHALOX -> new PropellantPair("gas", "oxygen");
            case HYDROGEN -> new PropellantPair("hydrogen", "oxygen");
            case XENON -> new PropellantPair("xenon", null);
            case BALEFIRE -> new PropellantPair("balefire", "peroxide");
            case HYDRAZINE -> new PropellantPair("hydrazine", null);
            case SOLID, ANY -> PropellantPair.NONE;
        };
    }

    /** Source getMass(stageNum, wet): active-stage propellant only counts when wet. */
    public int mass(int stageNumber, boolean wet) {
        int mass = payloadMass(this.capsule);
        for (int index = Math.max(0, stageNumber); index < this.stages.size(); index++) {
            Stage stage = this.stages.get(index);
            MissilePartItem.Definition fuselage = definition(stage.fuselage);
            MissilePartItem.Definition thruster = definition(stage.thruster);
            if (fuselage != null) {
                mass += fuselage.massKilograms() * stage.fuselageCount;
                if (index > stageNumber || wet) {
                    mass += Math.round(fuselage.primary()) * stage.fuselageCount / 4;
                }
            }
            if (thruster != null) {
                MissilePartItem.RocketEngineSpec engine = MissilePartItem.rocketEngine(stage.thruster);
                mass += (engine.present() ? engine.massKilograms() : thruster.massKilograms())
                        * stage.thrusterCount;
            }
        }
        return mass;
    }

    public int launchMass() {
        return mass(0, false);
    }

    public int wetMass(int stageNumber) {
        return mass(stageNumber, true);
    }

    /** Exact source RocketStruct#getThrust() for the active stage. */
    public int thrustNewtons() {
        if (this.stages.isEmpty()) return 0;
        Stage stage = this.stages.getFirst();
        return MissilePartItem.rocketEngine(stage.thruster).thrustNewtons() * stage.thrusterCount;
    }

    /** Exact source RocketStruct#getISP() for the active stage. */
    public int specificImpulseSeconds() {
        if (this.stages.isEmpty()) return 0;
        return MissilePartItem.rocketEngine(this.stages.getFirst().thruster).specificImpulseSeconds();
    }

    /**
     * Exact old {@code RocketStruct#getHeight()} composition using the source
     * model heights.  This is intentionally data-side: the VAB collision
     * scaffold must agree with the visual rocket even when no client is
     * tracking the assembly base.
     */
    public double height() {
        double height = partHeight(this.capsule);
        boolean deployed = true;
        for (Stage stage : this.stages) {
            height += partHeight(stage.fuselage) * stage.fuselageCount;
            height += Math.max(partHeight(stage.thruster), deployed ? partHeight(stage.fins) : 0.0D);
            deployed = false;
        }
        return height;
    }

    /** Source VAB platform heights from TileEntityMachineRocketAssembly#updateEntity. */
    public List<Integer> assemblyPlatformHeights() {
        List<Integer> heights = new ArrayList<>();
        double targetHeight = 0.0D;
        for (int index = 0; index < this.stages.size(); index++) {
            Stage stage = this.stages.get(index);
            targetHeight += partHeight(stage.fuselage) * stage.fuselageCount;
            if (index + 1 < this.stages.size()) {
                targetHeight += partHeight(this.stages.get(index + 1).thruster);
            }
            int platform = (int) Math.round(targetHeight);
            if (platform > 0) heights.add(platform);
        }
        return List.copyOf(heights);
    }

    /** Last source-VAB support level (the old targetHeight variable). */
    public int assemblySupportHeight() {
        List<Integer> platforms = assemblyPlatformHeights();
        return platforms.isEmpty() ? 0 : platforms.getLast();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString(CAPSULE, id(this.capsule));
        CompoundTag capsuleData = this.capsule.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!capsuleData.isEmpty()) tag.put(CAPSULE_DATA, capsuleData);
        ListTag stageTags = new ListTag();
        for (Stage stage : this.stages) {
            CompoundTag stageTag = new CompoundTag();
            stageTag.putString(FUSELAGE, id(stage.fuselage));
            stageTag.putString(FINS, id(stage.fins));
            stageTag.putString(THRUSTER, id(stage.thruster));
            stageTag.putInt(FUSELAGE_COUNT, stage.fuselageCount);
            stageTag.putInt(THRUSTER_COUNT, stage.thrusterCount);
            stageTags.add(stageTag);
        }
        tag.put(STAGES, stageTags);
        tag.putInt(FREQUENCY, this.satelliteFrequency);
        return tag;
    }

    public static @Nullable RideableRocketData read(ItemStack stack) {
        if (!(stack.getItem() instanceof CustomRocketItem)) return null;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(CAPSULE, Tag.TAG_STRING) || !tag.contains(STAGES, Tag.TAG_LIST)) return null;
        ItemStack capsule = part(tag.getString(CAPSULE));
        if (tag.contains(CAPSULE_DATA, Tag.TAG_COMPOUND) && !capsule.isEmpty()) {
            capsule.set(DataComponents.CUSTOM_DATA, CustomData.of(tag.getCompound(CAPSULE_DATA).copy()));
        }
        ListTag stageTags = tag.getList(STAGES, Tag.TAG_COMPOUND);
        if (stageTags.size() > MAX_STAGES) return null;
        List<Stage> stages = new ArrayList<>(stageTags.size());
        for (int index = 0; index < stageTags.size(); index++) {
            CompoundTag stageTag = stageTags.getCompound(index);
            if (!stageTag.contains(FUSELAGE, Tag.TAG_STRING) || !stageTag.contains(THRUSTER, Tag.TAG_STRING)) return null;
            ItemStack fuselage = part(stageTag.getString(FUSELAGE));
            ItemStack fins = stageTag.contains(FINS, Tag.TAG_STRING) ? part(stageTag.getString(FINS)) : ItemStack.EMPTY;
            ItemStack thruster = part(stageTag.getString(THRUSTER));
            // Old RocketStruct.readFromNBT used Math.max(value, 1), not a silent stack-size clamp.
            stages.add(new Stage(fuselage, fins, thruster,
                    Math.max(stageTag.getInt(FUSELAGE_COUNT), 1),
                    Math.max(stageTag.getInt(THRUSTER_COUNT), 1)));
        }
        return new RideableRocketData(capsule, stages, tag.getInt(FREQUENCY));
    }

    public static boolean hasFuel(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(HAS_FUEL);
    }

    public static void setFuel(ItemStack stack, boolean hasFuel) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putBoolean(HAS_FUEL, hasFuel);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Source capsule validation shared by the VAB and the orbital-station launcher. */
    public static boolean isPayload(ItemStack stack) {
        if (stack.getItem() instanceof SatelliteChipItem) {
            return SatelliteSavedData.SatelliteKind.fromItem(stack) != null;
        }
        MissilePartItem.Definition definition = definition(stack);
        return definition != null && definition.type() == MissilePartItem.Type.WARHEAD
                && (definition.warhead() == MissilePartItem.Warhead.APOLLO
                || definition.warhead() == MissilePartItem.Warhead.SATELLITE);
    }

    private static MissilePartItem.Definition definition(ItemStack stack) {
        return stack.isEmpty() ? null : MissilePartItem.definition(stack);
    }

    private static int payloadMass(ItemStack stack) {
        MissilePartItem.Definition definition = definition(stack);
        if (definition != null) return definition.massKilograms();
        return satelliteMass(stack);
    }

    /**
     * {@code MissilePart.registerAllParts()} is the sole reference for these
     * values.  This keeps the assembly gantry's generated platforms in sync
     * with the 1.7.10 OBJ/model dimensions instead of deriving them from a
     * tank capacity or an item name shown to the player.
     */
    public static double partHeight(ItemStack stack) {
        String id = MissilePartItem.id(stack);
        if (id.isEmpty()) return 0.0D;
        return switch (id) {
            case "rp_c_20" -> 3.5D;
            case "rp_sc_20" -> 7.0D;
            case "rp_pod_20" -> 3.0D;
            case "rp_f_20_12" -> 12.0D;
            case "rp_f_20_6" -> 6.0D;
            case "rp_f_20_3" -> 3.0D;
            case "rp_f_20_1" -> 1.0D;
            case "mp_fuselage_20_hydrazine" -> 10.0D;
            case "rp_l_20" -> 2.4D;
            case "mp_thruster_20_hydrazine" -> 3.0D;
            case "mp_thruster_20_solid" -> 1.0D;
            case "mp_thruster_20_solid_multi", "mp_thruster_20_solid_multier" -> 0.5D;
            case "mp_thruster_20_kerosene", "mp_thruster_20_kerosene_dual", "mp_thruster_20_kerosene_triple",
                    "mp_thruster_20_methalox", "mp_thruster_20_methalox_dual", "mp_thruster_20_methalox_triple",
                    "mp_thruster_20_hydrogen", "mp_thruster_20_hydrogen_dual", "mp_thruster_20_hydrogen_triple" -> 2.0D;
            case "mp_thruster_15_kerosene", "mp_thruster_15_hydrogen" -> 1.5D;
            case "mp_thruster_15_kerosene_dual", "mp_thruster_15_kerosene_triple",
                    "mp_thruster_15_hydrogen_dual" -> 1.0D;
            case "mp_thruster_15_solid", "mp_thruster_15_solid_hexdecuple" -> 0.5D;
            case "mp_thruster_15_balefire_short" -> 2.0D;
            case "mp_thruster_15_balefire", "mp_thruster_15_balefire_large", "mp_thruster_15_balefire_large_rad" -> 3.0D;
            case "mp_thruster_10_kerosene" -> 1.0D;
            case "mp_thruster_10_solid", "mp_thruster_10_xenon", "mp_thruster_10_hydrazine" -> 0.5D;
            case "mp_stability_10_flat", "mp_stability_10_space" -> 2.0D;
            case "mp_stability_10_cruise", "mp_stability_15_flat", "mp_stability_15_thin",
                    "mp_stability_15_soyuz", "mp_stability_20_flat" -> 3.0D;
            default -> genericPartHeight(id, stack);
        };
    }

    private static double genericPartHeight(String id, ItemStack stack) {
        if (stack.getItem() instanceof SatelliteChipItem) return 7.0D;
        if (id.startsWith("mp_fuselage_15_20_")) return 16.0D;
        if (id.startsWith("mp_fuselage_15_")) return 10.0D;
        if (id.startsWith("mp_fuselage_10_15_")) return 9.0D;
        if (id.startsWith("mp_fuselage_10_long_")) return 7.0D;
        if (id.startsWith("mp_fuselage_10_")) return 4.0D;
        return 0.0D;
    }

    /** Exact ItemSatellite masses in the 1.7.10 Space Travel ModItems table. */
    private static int satelliteMass(ItemStack stack) {
        SatelliteSavedData.SatelliteKind kind = SatelliteSavedData.SatelliteKind.fromItem(stack);
        if (kind == null) return 0;
        return switch (kind) {
            case MAPPER, SCANNER, RADAR -> 16_000;
            case LASER -> 48_000;
            case RELAY, RESONATOR -> 20_000;
            case MINER, LUNAR_MINER -> 64_000;
            case HORIZONS -> 128_000;
            case PRECISION_LASER -> 42_000;
            case DETECTOR -> 24_000;
            case RAY_SCAN -> 34_000;
            case SCIENCE -> 28_000;
            case DYSON_RELAY -> 20_000;
        };
    }

    private static ItemStack part(String rawId) {
        if (rawId == null || rawId.isBlank()) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(rawId.indexOf(':') >= 0 ? rawId : ReinhardtsHBM.MOD_ID + ":" + rawId);
        if (id == null) return ItemStack.EMPTY;
        Item item = BuiltInRegistries.ITEM.getOptional(id).orElse(null);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static ItemStack one(ItemStack stack) {
        ItemStack result = stack.copy();
        if (!result.isEmpty()) result.setCount(1);
        return result;
    }

    private static String id(ItemStack stack) {
        return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public record Stage(ItemStack fuselage, ItemStack fins, ItemStack thruster, int fuselageCount, int thrusterCount) {
        public Stage {
            fuselage = one(fuselage);
            fins = one(fins);
            thruster = one(thruster);
            fuselageCount = Math.max(fuselageCount, 1);
            thrusterCount = Math.max(thrusterCount, 1);
        }
    }

    public record PropellantPair(@Nullable String fuelFluid, @Nullable String oxidizerFluid) {
        public static final PropellantPair NONE = new PropellantPair(null, null);
    }
}
