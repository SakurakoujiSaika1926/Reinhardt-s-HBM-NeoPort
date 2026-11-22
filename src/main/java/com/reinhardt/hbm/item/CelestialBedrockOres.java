package com.reinhardt.hbm.item;

import com.reinhardt.hbm.config.HbmConfig;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Literal data port of {@code ItemBedrockOreNew.CelestialBedrockOre} from the
 * 1.7.10 space-travel branch.
 *
 * <p>The old item did not have six global ore classes.  Every celestial body
 * owns its own set of fractions and every fraction owns four exact material
 * outputs.  Keeping that relationship in one immutable source table prevents
 * a planet's bedrock deposit from silently becoming a Kerbin deposit after it
 * enters an Ore Slopper.</p>
 */
public final class CelestialBedrockOres {
    private static final Map<Body, List<Definition>> BY_BODY = new EnumMap<>(Body.class);
    private static final List<Definition> ALL = new ArrayList<>();
    private static final Map<String, Definition> BY_ID = new HashMap<>();

    private CelestialBedrockOres() {
    }

    static {
        register(Body.KERBIN,
                type("light", out("iron", 18), out("copper", 9), out("cryolite", 6), out("sodium", 3)),
                type("heavy", out("tungsten", 18), out("tungsten", 9), out("zinc", 6), out("zinc", 3)),
                type("nonmetal", out("coal", 18), out("lignite", 9), out("sulfur", 6), out("kno", 3)),
                type("crystal", out("redstone", 18), out("asbestos", 9), out("diamond", 6), out("emerald", 3))
        );
        register(Body.MUN,
                type("light", out("lithium", 18), out("iron", 9), out("sodium", 6), out("chlorocalcite", 3)),
                type("heavy", out("lead", 18), out("zinc", 9), out("gold", 6), out("bismuth", 3)),
                type("rare", out("cobalt", 18), out("rareearth", 9), out("neodymium", 6), out("strontium", 3)),
                type("nonmetal", out("sulfur", 18), out("fluorite", 9), out("kno", 6), out("silicon", 3)),
                type("crystal", out("quartz", 18), out("lapis", 9), out("emerald", 6), out("cinnabar", 3))
        );
        register(Body.MINMUS,
                type("light", out("copper", 18), out("ilmenite", 9), out("chlorocalcite", 6), out("copper", 3)),
                type("heavy", out("lead", 18), out("gold", 9), out("tungsten", 6), out("bismuth", 3)),
                type("rare", out("zirconium", 18), out("boron", 9), out("cobalt", 6), out("strontium", 3)),
                type("nonmetal", out("sulfur", 18), out("kno", 9), out("fluorite", 6), out("silicon", 3)),
                type("crystal", out("emerald", 18), out("lapis", 9), out("diamond", 6), out("emerald", 3))
        );
        register(Body.DUNA,
                type("light", out("iron", 18), out("nickel", 9), out("ilmenite", 6), out("chlorocalcite", 3)),
                type("heavy", out("beryllium", 18), out("tungsten", 9), out("zinc", 6), out("bismuth", 3)),
                type("rare", out("rareearth", 18), out("boron", 9), out("zirconium", 6), out("strontium", 3)),
                type("actinide", out("thorium", 18), out("radium", 9), out("polonium", 6), out("u233", 3)),
                type("nonmetal", out("fluorite", 18), out("sulfur", 9), out("silicon", 6), out("phosphorus", 3)),
                type("crystal", out("redstone", 18), out("cinnabar", 9), out("diamond", 6), out("molysite", 3))
        );
        register(Body.MOHO,
                type("light", out("ilmenite", 18), out("chlorocalcite", 9), out("nickel", 6), out("lithium", 3)),
                type("heavy", out("gold", 18), out("zinc", 9), out("lead", 6), out("bismuth", 3)),
                type("rare", out("neodymium", 18), out("zirconium", 9), out("bromine", 6), out("strontium", 3)),
                type("actinide", out("australium", 18), out("australium", 9), out("tasmanite", 6), out("ayerite", 3)),
                type("nonmetal", out("glowstone", 18), out("phosphorus", 9), out("sulfur", 6), out("phosphorus_w", 3)),
                type("crystal", out("cinnabar", 18), out("redstone", 9), out("quartz", 6), out("molysite", 3))
        );
        register(Body.DRES,
                type("light", out("nickel", 18), out("ilmenite", 9), out("cadmium", 6), out("gallium", 3)),
                type("heavy", out("zinc", 18), out("gold", 9), out("bismuth", 6), out("arsenic", 3)),
                type("rare", out("tantalium", 18), out("lanthanium", 9), out("niobium", 6), out("strontium", 3)),
                type("actinide", out("uranium", 18), out("radium", 9), out("technetium", 6), out("u238", 3)),
                type("nonmetal", out("silicon", 18), out("silicon", 9), out("fluorite", 6), out("fluorite", 3)),
                type("crystal", out("diamond", 18), out("borax", 9), out("molysite", 6), out("molysite", 3))
        );
        register(Body.EVE,
                type("light", out("sodium", 18), out("chlorocalcite", 9), out("iron", 6), out("co60", 3)),
                type("heavy", out("tungsten", 18), out("lead", 9), out("arsenic", 6), out("pb209", 3)),
                type("rare", out("niobium", 18), out("strontium", 9), out("iodine", 6), out("au198", 3)),
                type("actinide", out("plutonium", 18), out("polonium", 9), out("neptunium", 6), out("pu239", 3)),
                type("schrabidic", out("schrabidium", 18), out("solinium", 9), out("ghiorsium", 6), out("schrabidium", 3)),
                type("crystal", out("sodalite", 18), out("molysite", 9), out("diamond", 6), out("borax", 3))
        );
        register(Body.IKE,
                type("light", out("copper", 18), out("bauxite", 9), out("nickel", 6), out("sodium", 3)),
                type("heavy", out("lead", 18), out("zinc", 9), out("gold", 6), out("arsenic", 3)),
                type("rare", out("boron", 18), out("neodymium", 9), out("strontium", 6), out("lanthanium", 3)),
                type("hazard", out("uranium", 18), out("u238", 9), out("plutonium", 6), out("technetium", 3))
        );
        register(Body.LAYTHE,
                type("light", out("aluminium", 18), out("ilmenite", 9), out("gallium", 6), out("hafnium", 3)),
                type("heavy", out("beryllium", 18), out("tungsten", 9), out("lead", 6), out("arsenic", 3)),
                type("rare", out("rareearth", 18), out("neodymium", 9), out("strontium", 6), out("niobium", 3)),
                type("actinide", out("uranium", 18), out("thorium", 9), out("polonium", 6), out("u235", 3)),
                type("nonmetal", out("chlorocalcite", 18), out("coal", 9), out("fluorite", 6), out("silicon", 3)),
                type("crystal", out("asbestos", 18), out("sodalite", 9), out("diamond", 6), out("sodalite", 3))
        );
        register(Body.TEKTO,
                type("light", out("titanium", 18), out("copper", 9), out("nickel", 6), out("lithium", 3)),
                type("heavy", out("beryllium", 18), out("lead", 9), out("zinc", 6), out("zinc", 3)),
                type("rare", out("boron", 18), out("rareearth", 9), out("tantalium", 6), out("bismuth", 3)),
                type("actinide", out("uranium", 18), out("neptunium", 9), out("radium", 6), out("technetium", 3)),
                type("crystal", out("emerald", 18), out("silicon", 9), out("molysite", 6), out("borax", 3)),
                type("plastic", out("polymer", 18), out("rubber", 9), out("semtex", 6), out("pvc", 3))
        );
    }

    public static List<Definition> definitions() {
        return List.copyOf(ALL);
    }

    public static List<Definition> definitions(Body body) {
        return BY_BODY.getOrDefault(body, List.of());
    }

    public static Definition definition(Body body, String suffix) {
        if (body == null || suffix == null) {
            return null;
        }
        return BY_ID.get(body.id + ":" + suffix.toLowerCase(Locale.ROOT));
    }

    public static Body bodyFor(Level level) {
        if (level == null) {
            return Body.KERBIN;
        }
        return bodyForDimension(level.dimension().location());
    }

    public static Body bodyForDimension(ResourceLocation dimension) {
        if (dimension == null || dimension.getNamespace().equals("minecraft")) {
            return Body.KERBIN;
        }
        for (Body body : Body.values()) {
            if (body.dimensionPath.equals(dimension.getPath())) {
                return body;
            }
        }
        return Body.KERBIN;
    }

    /** Exact ItemBedrockOreBase noise expression, including legacy chunk centering. */
    public static double oreLevel(long worldSeed, Body body, int x, int z, Definition definition) {
        if (definition == null || definition.body != body) {
            return 0.0D;
        }
        int legacyDimensionSalt = HbmConfig.bedrockOreLegacyNoiseSalt(body.id, body.legacyDimensionId);
        return CelestialBedrockOreSampler.amount(worldSeed, legacyDimensionSalt, definition.index, x, z);
    }

    public static double averageOreLevel(long worldSeed, Body body, int x, int z) {
        List<Definition> definitions = definitions(body);
        if (definitions.isEmpty()) {
            return 0.0D;
        }
        double total = 0.0D;
        for (Definition definition : definitions) {
            total += oreLevel(worldSeed, body, x, z, definition);
        }
        return total / definitions.size();
    }

    private static void register(Body body, PendingDefinition... pending) {
        List<Definition> definitions = new ArrayList<>(pending.length);
        for (PendingDefinition value : pending) {
            Definition definition = new Definition(body, ALL.size(), value.suffix, value.primary, value.acid, value.solvent, value.rad);
            definitions.add(definition);
            ALL.add(definition);
            BY_ID.put(body.id + ":" + definition.suffix, definition);
        }
        BY_BODY.put(body, List.copyOf(definitions));
    }

    private static PendingDefinition type(String suffix, Output primary, Output acid, Output solvent, Output rad) {
        return new PendingDefinition(suffix, primary, acid, solvent, rad);
    }

    private static Output out(String material, int amount) {
        return new Output(material, amount);
    }

    public enum Body {
        KERBIN("kerbin", "overworld", 0, false),
        MUN("mun", "mun", 413_015, true),
        MINMUS("minmus", "minmus", 413_021, true),
        DUNA("duna", "duna", 413_016, true),
        MOHO("moho", "moho", 413_020, false),
        DRES("dres", "dres", 413_019, true),
        EVE("eve", "eve", 413_018, false),
        IKE("ike", "ike", 413_017, true),
        LAYTHE("laythe", "laythe", 413_022, false),
        TEKTO("tekto", "tekto", 413_024, false);

        private final String id;
        private final String dimensionPath;
        private final int legacyDimensionId;
        private final boolean iceFallback;

        Body(String id, String dimensionPath, int legacyDimensionId, boolean iceFallback) {
            this.id = id;
            this.dimensionPath = dimensionPath;
            this.legacyDimensionId = legacyDimensionId;
            this.iceFallback = iceFallback;
        }

        public String id() {
            return id;
        }

        public int legacyDimensionId() {
            return legacyDimensionId;
        }

        public boolean iceFallback() {
            return iceFallback;
        }

        public static Body byId(String id) {
            if (id != null) {
                for (Body body : values()) {
                    if (body.id.equalsIgnoreCase(id)) {
                        return body;
                    }
                }
            }
            return KERBIN;
        }
    }

    public record Output(String material, int amount) {
    }

    public record Definition(Body body, int index, String suffix, Output primary, Output acid, Output solvent, Output rad) {
        public String id() {
            return body.id + ":" + suffix;
        }
    }

    private record PendingDefinition(String suffix, Output primary, Output acid, Output solvent, Output rad) {
    }
}
