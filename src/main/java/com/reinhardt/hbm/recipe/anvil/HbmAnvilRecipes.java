package com.reinhardt.hbm.recipe.anvil;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.foundry.FoundryMaterial;
import com.reinhardt.hbm.foundry.FoundryMaterialItems;
import com.reinhardt.hbm.foundry.FoundryShape;
import com.reinhardt.hbm.item.FilingCabinetBlockItem;
import com.reinhardt.hbm.item.FoundryMoldItem;
import com.reinhardt.hbm.item.LegacyVariantItem;
import com.reinhardt.hbm.item.LegacyHotItem;
import com.reinhardt.hbm.item.PowerCableBoxBlockItem;
import com.reinhardt.hbm.item.SirenTrackItem;
import com.reinhardt.hbm.item.ToasterBlockItem;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public final class HbmAnvilRecipes {
    private static final List<AnvilSmithingRecipe> SMITHING = new ArrayList<>();
    private static final List<AnvilConstructionRecipe> CONSTRUCTION = new ArrayList<>();
    private static boolean initialized;

    private enum MoldReferenceShape {
        NUGGET(FoundryShape.NUGGET),
        BILLET(FoundryShape.BILLET),
        INGOT(FoundryShape.INGOT),
        PLATE(FoundryShape.PLATE),
        CAST_PLATE(FoundryShape.CAST_PLATE),
        WIRE(FoundryShape.WIRE),
        DENSE_WIRE(FoundryShape.DENSE_WIRE),
        SHELL(FoundryShape.SHELL),
        PIPE(FoundryShape.PIPE),
        BLOCK(FoundryShape.BLOCK);

        private final FoundryShape foundryShape;

        MoldReferenceShape(FoundryShape foundryShape) {
            this.foundryShape = foundryShape;
        }
    }

    private HbmAnvilRecipes() {
    }

    public static List<AnvilSmithingRecipe> smithing() {
        ensureInitialized();
        return SMITHING;
    }

    public static List<AnvilConstructionRecipe> construction() {
        ensureInitialized();
        return CONSTRUCTION;
    }

    public static List<AnvilConstructionRecipe> constructionForTier(int tier) {
        ensureInitialized();
        List<AnvilConstructionRecipe> recipes = new ArrayList<>();
        for (AnvilConstructionRecipe recipe : CONSTRUCTION) {
            if (recipe.isTierValid(tier)) {
                recipes.add(recipe);
            }
        }
        return recipes;
    }

    public static AnvilSmithingRecipe.Match findSmithing(ItemStack left, ItemStack right, int tier) {
        ensureInitialized();
        for (AnvilSmithingRecipe recipe : SMITHING) {
            if (recipe.tier() > tier) {
                continue;
            }

            AnvilSmithingRecipe.Match match = recipe.match(left, right);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    private static synchronized void ensureInitialized() {
        if (initialized) {
            return;
        }

        registerSmithing();
        registerConstruction();
        initialized = true;
    }

    private static void registerSmithing() {
        ItemLike[] baseAnvils = new ItemLike[]{
                HbmBlocks.ANVIL_IRON.get(),
                HbmBlocks.ANVIL_LEAD.get()
        };

        for (ItemLike baseAnvil : baseAnvils) {
            addAnvilUpgrade(baseAnvil, "ingot_steel", HbmBlocks.ANVIL_STEEL.get());
            addAnvilUpgrade(baseAnvil, "ingot_desh", HbmBlocks.ANVIL_DESH.get());
            addAnvilUpgrade(baseAnvil, "ingot_saturnite", HbmBlocks.ANVIL_SATURNITE.get());
            addAnvilUpgrade(baseAnvil, "ingot_ferrouranium", HbmBlocks.ANVIL_FERROURANIUM.get());
            addAnvilUpgrade(baseAnvil, "ingot_bismuth_bronze", HbmBlocks.ANVIL_BISMUTH_BRONZE.get());
            addAnvilUpgrade(baseAnvil, "ingot_arsenic_bronze", HbmBlocks.ANVIL_ARSENIC_BRONZE.get());
            addAnvilUpgrade(baseAnvil, "ingot_schrabidate", HbmBlocks.ANVIL_SCHRABIDATE.get());
            addAnvilUpgrade(baseAnvil, "ingot_dineutronium", HbmBlocks.ANVIL_DNT.get());
            addAnvilUpgrade(baseAnvil, "ingot_osmiridium", HbmBlocks.ANVIL_OSMIRIDIUM.get());
        }

        registerChainsteelSmithingRecipes();
        addHotSmithing(3, item("ingot_meteorite_forged", 1), ingredient("ingot_meteorite", 1), ingredient("ingot_meteorite", 1));
        addHotSmithing(3, item("blade_meteorite", 1), ingredient("ingot_meteorite_forged", 1), ingredient("ingot_meteorite_forged", 1));
        addHotSmithing(3, item("meteorite_sword_reforged", 1), ingredient("meteorite_sword_seared", 1), ingredient("ingot_meteorite_forged", 1));
        addHotSmithing(3, item("cobalt_decorated_sword", 1), ingredient("cobalt_sword", 1), ingredient("ingot_meteorite", 1));
        addHotSmithing(3, item("cobalt_decorated_pickaxe", 1), ingredient("cobalt_pickaxe", 1), ingredient("ingot_meteorite", 1));
        addHotSmithing(3, item("cobalt_decorated_axe", 1), ingredient("cobalt_axe", 1), ingredient("ingot_meteorite", 1));
        addHotSmithing(3, item("cobalt_decorated_shovel", 1), ingredient("cobalt_shovel", 1), ingredient("ingot_meteorite", 1));
        addHotSmithing(3, item("cobalt_decorated_hoe", 1), ingredient("cobalt_hoe", 1), ingredient("ingot_meteorite", 1));
        // Latest HBM 1.7.10 AnvilRecipes#registerSmithing keeps these two
        // special upgrades in the ordinary two-input smithing table.
        addSmithing(1_916_169, item("wings_murk", 1), ingredient("wings_limp", 1), ingredient("particle_tachyon", 1));
        addSmithing(4, item("flask_infusion", 1), ingredient("gem_alexandrite", 1), ingredient("bottle_nuka", 1));
        addSmithing(1, item("ingot_gunmetal", 1), ingotIngredient("copper", 1, mc("copper_ingot")), ingotIngredient("aluminium", 1));
        registerMoldSmithingRecipes();
        SMITHING.add(new AnvilPoisoningRecipe());
        SMITHING.add(new AnvilRenamingRecipe());
    }

    private static void registerChainsteelSmithingRecipes() {
        for (int grade = 0; grade < 9; grade++) {
            Optional<ItemStack> input = steelDustedStack(grade);
            addHotSmithing(3, steelDustedStack(grade + 1),
                    input.flatMap(stack -> AnvilIngredient.ofStacks(1, stack)),
                    input.flatMap(stack -> AnvilIngredient.ofStacks(1, stack)));
        }
        Optional<ItemStack> finalInput = steelDustedStack(9);
        addHotSmithing(3, item("ingot_chainsteel", 1),
                finalInput.flatMap(stack -> AnvilIngredient.ofStacks(1, stack)),
                finalInput.flatMap(stack -> AnvilIngredient.ofStacks(1, stack)));
    }

    private static Optional<ItemStack> steelDustedStack(int grade) {
        return item("ingot_steel_dusted", 1).map(stack -> {
            LegacyHotItem.withGrade(stack, grade);
            return LegacyHotItem.heatUp(stack);
        });
    }

    private static void registerConstruction() {
        addLegacyBat9000RecyclingRecipe();
        addLegacyDecorationApplianceRecyclingRecipes();
        addLegacyMachineAndReactorRecyclingRecipes();
        addPlatemetalRecipes();
        addRedCopperCableBoxRecipes();
        addFluidDuctBoxRecipes();
        addExhaustDuctRecipes();
        // Literal ports of the 1.7.10 AnvilRecipes entries. Do not infer
        // additional plate recipes from the registered ingot/plate items.
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("iron", 1, mc("iron_ingot")).orElseThrow(),
                item("plate_iron", 1).orElseThrow(),
                3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("gold", 1, mc("gold_ingot")).orElseThrow(),
                item("plate_gold", 1).orElseThrow(),
                3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("titanium", 1).orElseThrow(), item("plate_titanium", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("nickel", 1).orElseThrow(), item("plate_nickel", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("aluminium", 1).orElseThrow(), item("plate_aluminium", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("steel", 1).orElseThrow(), item("plate_steel", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("stainless", 1).orElseThrow(), item("plate_stainless", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("lead", 1).orElseThrow(), item("plate_lead", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("copper", 1, mc("copper_ingot")).orElseThrow(),
                item("plate_copper", 1).orElseThrow(),
                3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("gunmetal", 1).orElseThrow(), item("plate_gunmetal", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("weaponsteel", 1).orElseThrow(), item("plate_weaponsteel", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("saturnite", 1).orElseThrow(), item("plate_saturnite", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("dura_steel", 1).orElseThrow(), item("plate_dura_steel", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("schrabidium", 1).orElseThrow(), item("plate_schrabidium", 1).orElseThrow(), 3
        ));
        CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(
                ingotIngredient("combine_steel", 1).orElseThrow(), item("plate_combine_steel", 1).orElseThrow(), 3
        ));
        // Latest upstream exposes the complete fine-wire conversion family on
        // the tier-four smithing page. These routes are independent from the
        // press recipes and therefore must not be inferred from them.
        addWireRecipe("carbon");
        addWireRecipe("gold");
        addWireRecipe("schrabidium");
        addWireRecipe("copper");
        addWireRecipe("tungsten");
        addWireRecipe("aluminium");
        addWireRecipe("lead");
        addWireRecipe("zirconium");
        addWireRecipe("steel");
        addWireRecipe("red_copper");
        addWireRecipe("magnetized_tungsten");

        addConstruction(
                List.of(
                        tagIngredient(ItemTags.PLANKS, 16, mc("oak_planks")),
                        plateIngredient("steel", 6),
                        ingotIngredient("copper", 8, mc("copper_ingot")),
                        ingotIngredient("iron", 4, mc("iron_ingot")),
                        ingredient("sawblade", 1)
                ),
                blockItem("machine_sawmill", 1),
                2
        );

        addOneToOne("powder_coal", new ItemStack(Items.COAL), 3);
        addOneToOne("powder_quartz", new ItemStack(Items.QUARTZ), 3);
        addOneToOne("powder_lapis", new ItemStack(Items.LAPIS_LAZULI), 3);
        addOneToOne("powder_diamond", new ItemStack(Items.DIAMOND), 3);
        addOneToOne("powder_emerald", new ItemStack(Items.EMERALD), 3);

        addFuelPlateRecipe("ingot_u233", "plate_fuel_u233");
        addFuelPlateRecipe("ingot_u235", "plate_fuel_u235");
        addFuelPlateRecipe("ingot_mox_fuel", "plate_fuel_mox");
        addFuelPlateRecipe("ingot_pu239", "plate_fuel_pu239");
        addFuelPlateRecipe("ingot_schrabidium", "plate_fuel_sa326");
        addFuelPlateRecipe("billet_ra226be", "plate_fuel_ra226be");
        addFuelPlateRecipe("billet_pu238be", "plate_fuel_pu238be");

        // Latest HBM 1.7.10 special bismuth plate recipe. It is deliberately
        // separate from the ordinary one-ingot plate conversion.
        addConstruction(
                List.of(
                        ingredient("nugget_bismuth", 2),
                        tagIngredient(commonTag("billets/u238"), 2, hbm("billet_u238")),
                        tagIngredient(commonTag("dusts/niobium"), 1, hbm("powder_niobium"))
                ),
                item("plate_bismuth", 1),
                4
        );

        addConstruction(List.of(ingotIngredient("aluminium", 1)), blockItem("deco_aluminium", 4), 1);
        addConstruction(List.of(ingotIngredient("beryllium", 1)), blockItem("deco_beryllium", 4), 1);
        addConstruction(List.of(ingotIngredient("lead", 1)), blockItem("deco_lead", 4), 1);
        addConstruction(List.of(ingotIngredient("red_copper", 1)), blockItem("deco_red_copper", 4), 1);
        addConstruction(List.of(ingotIngredient("steel", 1)), blockItem("deco_steel", 4), 1);
        addConstruction(List.of(ingotIngredient("stainless", 1)), blockItem("deco_stainless", 4), 1);
        addConstruction(List.of(ingotIngredient("titanium", 1)), blockItem("deco_titanium", 4), 1);
        addConstruction(List.of(ingotIngredient("tungsten", 1)), blockItem("deco_tungsten", 4), 1);
        addConstruction(List.of(ingotIngredient("asbestos", 1)), blockItem("deco_asbestos", 4), 1);
        addConstruction(List.of(ingredient("coil_copper", 2)), item("coil_copper_torus", 1), 1);
        addShellRecipe("titanium", 1);
        addShellRecipe("copper", 1);
        addShellRecipe("aluminium", 1);
        addShellRecipe("steel", 1);
        addShellRecipe("weaponsteel", 1);
        addShellRecipe("saturnite", 1);
        addPipeRecipe("iron", true, 1);
        addPipeRecipe("copper", true, 1);
        addPipeRecipe("aluminium", true, 1);
        addPipeRecipe("lead", true, 1);
        addPipeRecipe("steel", true, 1);
        addPipeRecipe("dura_steel", true, 1);
        addPipeRecipe("rubber", false, 1);
        addConstruction(List.of(ingredient("coil_advanced_alloy", 2)), item("coil_advanced_torus", 1), 1);
        addConstruction(List.of(ingredient("coil_gold", 2)), item("coil_gold_torus", 1), 1);
        addConstruction(
                List.of(plateIngredient("iron", 2), ingredient("coil_copper", 1), ingredient("coil_copper_torus", 1)),
                item("motor", 2),
                1
        );
        addConstruction(
                List.of(plateIngredient("lead", 3)),
                item("pipe_lead", 1),
                1
        );
        addConstruction(
                List.of(ingredient("motor", 1), ingotIngredient("polymer", 2), ingotIngredient("desh", 2), ingredient("wire_dense_gold", 1)),
                item("motor_desh", 1),
                3
        );
        registerConstructionSirens();
        addConstruction(
                List.of(
                        tagIngredient(commonTag("ingots/desh"), 4, hbm("ingot_desh")),
                        tagIngredient(commonTag("dusts/plastic"), 2, hbm("powder_polymer")),
                        tagIngredient(commonTag("ingots/dura_steel"), 1, hbm("ingot_dura_steel"))
                ),
                item("plate_desh", 4),
                3
        );
        addConstruction(
                List.of(
                        ingredient("reinforced_stone", 16),
                        plateIngredient("steel", 12),
                        foundryShapeIngredient(FoundryShape.SHELL, "steel", 2),
                        ingredient("coil_copper", 4),
                        ingredient("gear_large", 1)
                ),
                blockItem("machine_steam_engine", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient("sulfur", 12),
                        foundryShapeIngredient(FoundryShape.SHELL, "steel", 4),
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "copper", 6),
                        ingredient("circuit_basic", 2)
                ),
                blockItem("machine_deuterium_extractor", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient("deuterium_filter", 2),
                        foundryShapeIngredient(FoundryShape.SHELL, "steel", 5),
                        tagIngredient(commonTag("pipes/steel"), 12, hbm("pipe_steel")),
                        ingredient("concrete_asbestos", 8),
                        ingredient("steel_scaffold", 16),
                        fluidIngredient("sourgas", 8_000)
                ),
                blockItem("machine_deuterium_tower", 1),
                4
        );
        // AnvilRecipes#registerConstructionRecipes in the latest 1.7.10
        // space-travel source.  The atmospheric tower is part of the
        // off-world atmosphere-processing chain, not an uncraftable display
        // block.
        addConstruction(
                List.of(
                        foundryShapeIngredient(FoundryShape.SHELL, "steel", 6),
                        plateIngredient("stainless", 8),
                        ingredient("concrete_smooth", 4),
                        ingredient("heater_heatex", 1)
                ),
                blockItem("machine_atmo_tower", 1),
                2
        );
        // Literal AnvilRecipes constructions for the two atmospheric
        // terraforming machines.  Keep the distinct cast stainless plate and
        // the broad legacy plastic-dictionary input on the emitter.
        addConstruction(
                List.of(
                        foundryShapeIngredient(FoundryShape.SHELL, "steel", 4),
                        plateIngredient("stainless", 4),
                        ingredient("concrete_smooth", 4),
                        ingredient("turbine_titanium", 1)
                ),
                blockItem("machine_atmo_vent", 1),
                2
        );
        addConstruction(
                List.of(
                        tagIngredient(commonTag("pipes/steel"), 6, hbm("pipe_steel")),
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "stainless", 8),
                        tagIngredient(commonTag("ingots/plastic"), 4, hbm("ingot_polymer")),
                        ingredient("turbine_titanium", 1)
                ),
                blockItem("machine_atmo_emitter", 1),
                2
        );
        addConstruction(
                List.of(
                        ingotIngredient("firebrick", 20),
                        ingotIngredient("copper", 8, mc("copper_ingot")),
                        plateIngredient("steel", 8)
                ),
                blockItem("machine_crucible", 1),
                2
        );
        registerPileRecipes();
        // HBM 1.7.10 AnvilRecipes: repair the damaged doomsday missile into
        // the launchable doomsday missile on a tier 5 anvil.
        addConstruction(
                List.of(
                        ingredient("missile_doomsday_rusted", 1),
                        tagIngredient(commonTag("ingots/hard_plastic"), 8, hbm("ingot_pc")),
                        foundryShapeIngredient(FoundryShape.WELDED_PLATE, "aluminium", 2),
                        ingredient("billet_pu239", 3)
                ),
                item("missile_doomsday", 1),
                5
        );
        addConstruction(
                List.of(
                        ingotIngredient("steel", 4),
                        plateIngredient("copper", 16),
                        plateIngredient("polymer", 8)
                ),
                blockItem("machine_boiler", 1),
                2
        );
        addConstruction(
                List.of(
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "steel", 8),
                        ingotIngredient("copper", 8, mc("copper_ingot")),
                        ingotIngredient("polymer", 4)
                ),
                blockItem("machine_industrial_boiler", 1),
                3
        );
        addConstruction(
                List.of(
                        tagIngredient(ItemTags.PLANKS, 16, mc("oak_planks")),
                        plateIngredient("steel", 6),
                        ingotIngredient("copper", 8, mc("copper_ingot")),
                        ingredient("coil_copper", 4),
                        ingredient("gear_large", 1)
                ),
                blockItem("machine_stirling", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("steel", 16),
                        ingotIngredient("beryllium", 6),
                        ingotIngredient("copper", 4, mc("copper_ingot")),
                        ingredient("coil_gold", 8),
                        ingredient("gear_large_steel", 1)
                ),
                blockItem("machine_stirling_steel", 1),
                2
        );
        addConstruction(
                List.of(ingredient("tank_steel", 1), plateIngredient("lead", 2), ingredient("nuclear_waste", 10)),
                blockItem("yellow_barrel", 1),
                3
        );
        addConstruction(
                List.of(ingredient("tank_steel", 1), plateIngredient("lead", 2), ingredient("nuclear_waste_vitrified", 10)),
                blockItem("vitrified_barrel", 1),
                3
        );
        addConstruction(
                List.of(ingredient("man_core", 1), ingotIngredient("beryllium", 4), ingredient("screwdriver", 1)),
                item("demon_core_open", 1),
                3
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.YELLOW_BARREL.get(), 1)),
                3,
                List.of(output("tank_steel", 1), output("plate_lead", 2), output("nuclear_waste", 10))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.VITRIFIED_BARREL.get(), 1)),
                3,
                List.of(output("tank_steel", 1), output("plate_lead", 2), output("nuclear_waste_vitrified", 10))
        );
        registerStampConstructionRecipes();
        registerFoundryMoldConstructionRecipes();
        addConstruction(
                List.of(ingredient(mc("stone_bricks"), 4), ingotIngredient("firebrick", 32), plateIngredient("copper", 8)),
                blockItem("machine_blast_furnace", 1),
                1
        );
        addConstruction(
                List.of(
                        tagIngredient(commonTag("stones"), 16, mc("stone")),
                        plateIngredient("steel", 4),
                        tagIngredient(commonTag("pipes/copper"), 1, hbm("pipe_copper")),
                        ingredient("motor", 1)
                ),
                blockItem("machine_rockmill", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient(mc("stone_bricks"), 8),
                        ingotIngredient("firebrick", 16),
                        tagIngredient(commonTag("ingots/iron"), 4, mc("iron_ingot")),
                        plateIngredient("copper", 8)
                ),
                blockItem("machine_rotary_furnace", 1),
                2
        );
        // MachineAnnihilator, AnvilRecipes#registerConstructionRecipes (1.7.10).
        addConstruction(
                List.of(
                        ingredient(mc("stone_bricks"), 16),
                        tagIngredient(commonTag("ingots/firebrick"), 16, hbm("ingot_firebrick")),
                        tagIngredient(commonTag("ingots/iron"), 8, mc("iron_ingot")),
                        tagIngredient(commonTag("ingots/copper"), 8, mc("copper_ingot"))
                ),
                blockItem("machine_annihilator", 1),
                2
        );
        addConstruction(
                List.of(
                        ingotIngredient("steel", 8),
                        plateIngredient("copper", 4),
                        ingredient("motor", 2),
                        HbmConfig.ENABLE_EXPENSIVE_MODE.get()
                                ? ingredient("circuit_analog", 2)
                                : ingredient("circuit_vacuum_tube", 4)
                ),
                blockItem("machine_assembly_machine", 1),
                2
        );
        addConstruction(
                List.of(
                        tagIngredient(commonTag("cobblestones"), 8, mc("cobblestone")),
                        tagIngredient(ItemTags.PLANKS, 16, mc("oak_planks")),
                        plateIngredient("copper", 8),
                        ingredient("pipe_lead", 2)
                ),
                blockItem("pump_steam", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient(mc("stone_bricks"), 8),
                        plateIngredient("steel", 16),
                        ingredient("pipe_lead", 4),
                        ingredient("motor", 2),
                        ingredient("circuit_vacuum_tube", 4)
                ),
                blockItem("pump_electric", 1),
                3
        );
        addConstruction(
                List.of(
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "steel", 2),
                        ingredient("coil_copper", 4),
                        ingredient("bolt_tungsten", 4),
                        ingredient("circuit_vacuum_tube", 2)
                ),
                blockItem("machine_soldering_station", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("titanium", 2),
                        ingotIngredient("steel", 1),
                        foundryShapeIngredient(FoundryShape.BOLT, "steel", 4)
                ),
                item("plate_armor_titanium", 1),
                2
        );
        addConstruction(
                List.of(
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "steel", 4),
                        ingotIngredient("tungsten", 8),
                        ingredient("machine_transformer", 1),
                        ingredient("arc_electrode_graphite", 2)
                ),
                blockItem("machine_arc_welder", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient("brick_concrete", 64),
                        ingredient(mc("iron_bars"), 128),
                        ingredient("machine_condenser", 4)
                ),
                blockItem("machine_tower_small", 1),
                3
        );
        addConstruction(
                List.of(
                        ingredient("concrete_smooth", 128),
                        ingredient("steel_scaffold", 32),
                        ingredient("machine_condenser", 16),
                        ingredient("pipe_steel", 8)
                ),
                blockItem("machine_tower_large", 1),
                4
        );
        addConstruction(
                List.of(
                        ingredient(mc("bone"), 16),
                        ingredient(mc("leather"), 4),
                        ingredient(mc("feather"), 24)
                ),
                item("wings_limp", 1),
                2
        );
        addConstruction(
                List.of(plateIngredient("iron", 6), ingotIngredient("niobium", 1), ingredient("plate_armor_titanium", 1)),
                item("plate_armor_ajr", 2),
                3
        );
        addConstruction(
                List.of(plateIngredient("dura_steel", 4), ingredient("plate_armor_titanium", 1),
                        foundryShapeIngredient(FoundryShape.WIRE, "tungsten", 8)),
                item("plate_armor_hev", 1),
                4
        );
        addConstruction(
                List.of(plateIngredient("weaponsteel", 4), ingotIngredient("starmetal", 1),
                        foundryShapeIngredient(FoundryShape.WIRE, "magnetized_tungsten", 8)),
                item("plate_armor_lunar", 1),
                4
        );
        addConstruction(
                List.of(ingredient("ingot_meteorite_forged", 4), ingotIngredient("desh", 1), ingredient("billet_yharonite", 1)),
                item("plate_armor_fau", 1),
                6
        );
        addConstruction(
                List.of(ingredient("plate_dineutronium", 4), ingredient("particle_sparkticle", 1), ingredient("plate_armor_fau", 6)),
                item("plate_armor_dnt", 1),
                7
        );
        addConstruction(
                List.of(
                        tagIngredient(commonTag("concretes"), 2, hbm("brick_concrete")),
                        ingredient("steel_scaffold", 8),
                        plateIngredient("polymer", 8),
                        ingredient("coil_copper", 4)
                ),
                blockItem("red_pylon_large", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient("red_connector", 4),
                        ingredient("steel_scaffold", 2),
                        plateIngredient("polymer", 8),
                        ingredient("coil_copper", 4)
                ),
                blockItem("red_connector_super", 1),
                2
        );
        addConstruction(
                List.of(
                        tagIngredient(commonTag("concretes"), 8, hbm("brick_concrete")),
                        ingotIngredient("steel", 8),
                        plateIngredient("polymer", 12),
                        ingredient("coil_copper", 8)
                ),
                blockItem("substation", 2),
                2
        );
        addConstruction(
                List.of(ingredient(mc("furnace"), 1), plateIngredient("steel", 8), ingotIngredient("copper", 8, mc("copper_ingot"))),
                blockItem("heater_firebox", 1),
                2
        );
        addConstruction(
                List.of(ingotIngredient("firebrick", 16), plateIngredient("steel", 4), ingotIngredient("copper", 8, mc("copper_ingot"))),
                blockItem("heater_oven", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("steel", 8),
                        ingotIngredient("iron", 12, mc("iron_ingot")),
                        ingotIngredient("copper", 2, mc("copper_ingot")),
                        ingredient("circuit_vacuum_tube", 1)
                ),
                blockItem("machine_thresher", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("steel", 4),
                        ingotIngredient("iron", 12, mc("iron_ingot")),
                        ingotIngredient("copper", 2, mc("copper_ingot")),
                        ingredient("circuit_vacuum_tube", 2),
                        ingredient("sawblade", 1)
                ),
                blockItem("machine_autosaw", 1),
                2
        );
        addConstruction(
                List.of(ingredient("tank_steel", 4), ingredient("pipe_steel", 3), ingotIngredient("titanium", 12), ingotIngredient("copper", 8, mc("copper_ingot"))),
                blockItem("heater_oilburner", 1),
                2
        );
        addConstruction(
                List.of(ingotIngredient("polymer", 4), ingotIngredient("copper", 8, mc("copper_ingot")), plateIngredient("steel", 8), ingredient("coil_tungsten", 8), ingredient("circuit_basic", 1)),
                blockItem("heater_electric", 1),
                3
        );
        addConstruction(
                List.of(ingotIngredient("rubber", 4), ingotIngredient("copper", 16, mc("copper_ingot")), plateIngredient("steel", 16), ingredient("pipe_steel", 3)),
                blockItem("heater_heatex", 1),
                3
        );
        addConstruction(
                List.of(
                        ingredient(mc("stone"), 8),
                        plateIngredient("steel", 2),
                        ingotIngredient("iron", 4, mc("iron_ingot"))
                ),
                blockItem("machine_ashpit", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("steel", 4),
                        ingredient(mc("bricks"), 16),
                        ingredient("steel_grate", 2)
                ),
                blockItem("chimney_brick", 1),
                2
        );
        addConstruction(
                List.of(
                        plateIngredient("steel", 16),
                        tagIngredient(commonTag("concretes"), 64, hbm("brick_concrete")),
                        ingredient("steel_grate", 4),
                        ingredient("filter_coal", 4)
                ),
                blockItem("chimney_industrial", 1),
                3
        );
        // AnvilRecipes#constructionRecipes, HBM 1.7.10: combination furnace.
        addConstruction(
                List.of(
                        ingredient(mc("stone_bricks"), 8),
                        tagIngredient(ItemTags.LOGS, 16, mc("oak_log")),
                        foundryShapeIngredient(FoundryShape.CAST_PLATE, "copper", 2),
                        ingredient(mc("brick"), 16)
                ),
                blockItem("furnace_combination", 1),
                2
        );
        addConstruction(
                List.of(
                        ingredient(mc("stone_bricks"), 16),
                        tagIngredient(commonTag("ingots/iron"), 4, mc("iron_ingot")),
                        plateIngredient("steel", 16),
                        ingotIngredient("copper", 8, mc("copper_ingot")),
                        ingredient("steel_grate", 16)
                ),
                blockItem("furnace_steel", 1),
                2
        );
    }

    private static void registerPileRecipes() {
        addSingleInputRecipe(ingredient("billet_ra226be", 3), item("pile_rod_ra226be", 1), 2,
                AnvilConstructionRecipe.OverlayType.RECYCLING);
        addSingleInputRecipe(ingredient("billet_po210be", 3), item("pile_rod_po210be", 1), 2,
                AnvilConstructionRecipe.OverlayType.RECYCLING);
        addSingleInputRecipe(tagIngredient(commonTag("billets/zirconium"), 3, hbm("billet_zirconium")), item("pile_rod_zr", 1), 2,
                AnvilConstructionRecipe.OverlayType.RECYCLING);
        addSingleInputRecipe(tagIngredient(commonTag("billets/uranium"), 3, hbm("billet_uranium")), item("pile_rod_nu", 1), 2,
                AnvilConstructionRecipe.OverlayType.RECYCLING);
        addConstruction(
                List.of(ingredient("billet_uranium", 3), plateIngredient("iron", 2)),
                item("pile_rod_uranium", 1),
                2
        );
        addConstruction(
                List.of(ingredient("billet_ra226be", 3), plateIngredient("iron", 2)),
                item("pile_rod_source", 1),
                2
        );
        addConstruction(
                List.of(ingotIngredient("boron", 2), ingredient(mc("stick"), 2)),
                item("pile_rod_boron", 1),
                2
        );
        addConstruction(
                List.of(ingotIngredient("boron", 2), ingredient("motor", 1), ingredient("circuit_vacuum_tube", 1)),
                item("pile_rod_detector", 1),
                2
        );
        addConstruction(
                List.of(ingredient("lithium", 1), ingredient("cell_empty", 1)),
                item("pile_rod_lithium", 1),
                2
        );

        if (!HbmConfig.ENABLE_528_MODE.get()) {
            addConstruction(
                    List.of(ingredient("billet_pu_mix", 2), ingredient("billet_uranium", 1), plateIngredient("iron", 2)),
                    item("pile_rod_plutonium", 1),
                    2
            );
            addConstruction(
                    List.of(ingredient("billet_pu239", 1), ingredient("billet_pu_mix", 1), ingredient("billet_uranium", 1), plateIngredient("iron", 2)),
                    item("pile_rod_pu239_graphite", 1),
                    2
            );
            return;
        }

        addConstruction(
                List.of(ingredient("billet_pu_mix", 2), ingredient("billet_nuclear_waste", 1), plateIngredient("iron", 1)),
                item("pile_rod_plutonium", 1),
                2
        );
        addConstruction(
                List.of(ingredient("billet_pu239", 1), ingredient("billet_pu_mix", 1), ingredient("billet_nuclear_waste", 1), plateIngredient("iron", 2)),
                item("pile_rod_pu239_graphite", 1),
                2
        );
    }

    private static void registerMoldSmithingRecipes() {
        Optional<AnvilIngredient> blank = ingredientOptional("mold_base", 1);
        addMoldSmithing(0, ingredient(mc("gold_nugget"), 1), blank, MoldReferenceShape.NUGGET, 1);
        addMoldSmithing(1, ingredient("billet_uranium", 1), blank, MoldReferenceShape.BILLET, 1);
        addMoldSmithing(2, tagIngredient(commonTag("ingots/iron"), 1, mc("iron_ingot")), blank, MoldReferenceShape.INGOT, 1);
        addMoldSmithing(3, tagIngredient(commonTag("plates/iron"), 1, hbm("plate_iron")), blank, MoldReferenceShape.PLATE, 1);
        addMoldSmithing(19, foundryShapeIngredient(FoundryShape.CAST_PLATE, "iron", 1), blank, MoldReferenceShape.CAST_PLATE, 1);
        addMoldSmithing(15, foundryShapeIngredient(FoundryShape.CAST_PLATE, "iron", 3), blank, MoldReferenceShape.CAST_PLATE, 3);
        addMoldSmithing(4, foundryShapeIngredient(FoundryShape.WIRE, "copper", 1), blank, MoldReferenceShape.WIRE, 1);
        addMoldSmithing(5, ingredients(1, "blade_titanium", "blade_tungsten"), blank);
        addMoldSmithing(6, ingredients(1, "blades_steel", "blades_titanium", "blades_advanced_alloy"), blank);
        addMoldSmithing(7, ingredients(1, "stamp_stone_flat", "stamp_iron_flat", "stamp_steel_flat", "stamp_titanium_flat", "stamp_obsidian_flat"), blank);
        addMoldSmithing(8, foundryShapeIngredient(FoundryShape.SHELL, "steel", 1), blank, MoldReferenceShape.SHELL, 1);
        addMoldSmithing(9, tagIngredient(commonTag("pipes/steel"), 1, hbm("pipe_steel")), blank, MoldReferenceShape.PIPE, 1);
        addMoldSmithing(10, tagIngredient(commonTag("ingots/iron"), 9, mc("iron_ingot")), blank, MoldReferenceShape.INGOT, 9);
        addMoldSmithing(11, tagIngredient(commonTag("plates/iron"), 9, hbm("plate_iron")), blank, MoldReferenceShape.PLATE, 9);
        addMoldSmithing(12, ingredient(mc("iron_block"), 1), blank, MoldReferenceShape.BLOCK, 1);
        addMoldSmithing(13, ingredient("pipes_steel", 1), blank);
        // HBM 1.7.10 uses MINGRADE here; FoundryMaterial aliases MINGRADE to red copper.
        addMoldSmithing(20, foundryShapeIngredient(FoundryShape.DENSE_WIRE, "red_copper", 1), blank, MoldReferenceShape.DENSE_WIRE, 1);
        addMoldSmithing(21, foundryShapeIngredient(FoundryShape.DENSE_WIRE, "red_copper", 9), blank, MoldReferenceShape.DENSE_WIRE, 9);
    }

    private static void registerStampConstructionRecipes() {
        addStampFamily("stone", 1);
        addStampFamily("iron", 1);
        addStampFamily("steel", 2);
        addStampFamily("titanium", 2);
        addStampFamily("obsidian", 2);
        addStampFamily("desh", 3);

        addConstruction(
                List.of(ingredient("stamp_iron_flat", 1), ingotIngredient("gunmetal", 2)),
                item("stamp_9", 1),
                2
        );
        addConstruction(
                List.of(ingredient("stamp_iron_flat", 1), ingotIngredient("gunmetal", 2)),
                item("stamp_50", 1),
                2
        );
        addConstruction(
                List.of(ingredient("stamp_desh_flat", 1), ingotIngredient("weaponsteel", 4)),
                item("stamp_desh_9", 1),
                4
        );
        addConstruction(
                List.of(ingredient("stamp_desh_flat", 1), ingotIngredient("weaponsteel", 4)),
                item("stamp_desh_50", 1),
                4
        );
    }

    /**
     * HBM 1.7.10 AnvilRecipes#registerConstructionAmmo: the mechanism mold is
     * constructed directly from one blank mold and four steel ingots on a
     * tier-two anvil. It cannot use the reference-copy smithing path because
     * every mechanism output requires this mold in the first place.
     */
    private static void registerFoundryMoldConstructionRecipes() {
        addConstruction(
                List.of(ingredient("mold_base", 1), ingotIngredient("steel", 4)),
                Optional.of(FoundryMoldItem.stackFor(26)),
                2
        );
    }

    private static void addStampFamily(String material, int tier) {
        String base = "stamp_" + material + "_flat";
        addSingleInputRecipe(ingredient(base, 1), item("stamp_" + material + "_plate", 1), tier,
                AnvilConstructionRecipe.OverlayType.SMITHING);
        addSingleInputRecipe(ingredient(base, 1), item("stamp_" + material + "_wire", 1), tier,
                AnvilConstructionRecipe.OverlayType.SMITHING);
        addSingleInputRecipe(ingredient(base, 1), item("stamp_" + material + "_circuit", 1), tier,
                AnvilConstructionRecipe.OverlayType.SMITHING);
    }

    private static void addShellRecipe(String material, int tier) {
        addSingleInputRecipe(
                plateIngredient(material, 4),
                foundryShapeStack(FoundryShape.SHELL, material, 1),
                tier,
                AnvilConstructionRecipe.OverlayType.SMITHING
        );
    }

    private static void addPipeRecipe(String material, boolean usesPlate, int tier) {
        Optional<AnvilIngredient> input = usesPlate
                ? plateIngredient(material, 3)
                : ingotIngredient(material, 3);
        addSingleInputRecipe(
                input,
                foundryShapeStack(FoundryShape.PIPE, material, 1),
                tier,
                AnvilConstructionRecipe.OverlayType.SMITHING
        );
    }

    private static void addFuelPlateRecipe(String inputId, String outputId) {
        item(outputId, 1).ifPresent(output -> addOneToOne(inputId, output, 4));
    }

    private static void registerConstructionSirens() {
        for (int trackId = 1; trackId <= 20; trackId++) {
            addConstruction(
                    List.of(plateIngredient("steel", 1), plateIngredient("polymer", 1)),
                    sirenTrack(trackId),
                    2
            );
        }
    }

    private static Optional<ItemStack> sirenTrack(int trackId) {
        if (trackId <= 0 || trackId >= SirenTrackItem.Track.values().length) {
            return Optional.empty();
        }
        return Optional.of(SirenTrackItem.stackFor(HbmItems.SIREN_TRACK.get(), trackId));
    }

    private static void addAnvilUpgrade(ItemLike baseAnvil, String ingotId, ItemLike outputAnvil) {
        Optional<AnvilIngredient> ingot = ingredientOptional(ingotId, 10);
        ingot.ifPresent(anvilIngot -> SMITHING.add(new AnvilSmithingRecipe(
                1,
                new ItemStack(outputAnvil),
                AnvilIngredient.of(baseAnvil, 1),
                anvilIngot
        )));
    }

    private static void addSmithing(int tier, Optional<ItemStack> output, Optional<AnvilIngredient> left, Optional<AnvilIngredient> right) {
        if (output.isPresent() && left.isPresent() && right.isPresent()) {
            SMITHING.add(new AnvilSmithingRecipe(tier, output.get(), left.get(), right.get()));
        }
    }

    private static void addHotSmithing(int tier, Optional<ItemStack> output, Optional<AnvilIngredient> left, Optional<AnvilIngredient> right) {
        if (output.isPresent() && left.isPresent() && right.isPresent()) {
            SMITHING.add(new AnvilSmithingHotRecipe(tier, output.get(), left.get(), right.get()));
        }
    }

    private static void addMoldSmithing(int moldId, Optional<AnvilIngredient> reference, Optional<AnvilIngredient> moldBase) {
        if (reference.isPresent() && moldBase.isPresent()) {
            SMITHING.add(new AnvilMoldSmithingRecipe(
                    1,
                    FoundryMoldItem.stackFor(moldId),
                    reference.get(),
                    moldBase.get()
            ));
        }
    }

    private static void addMoldSmithing(int moldId, Optional<AnvilIngredient> reference, Optional<AnvilIngredient> moldBase, MoldReferenceShape shape, int count) {
        addMoldSmithing(moldId, reference, moldBase, stack -> matchesMoldReference(stack, shape, count));
    }

    private static void addMoldSmithing(int moldId, Optional<AnvilIngredient> reference, Optional<AnvilIngredient> moldBase, Predicate<ItemStack> leftMatcher) {
        if (reference.isPresent() && moldBase.isPresent()) {
            SMITHING.add(new AnvilMoldSmithingRecipe(
                    1,
                    FoundryMoldItem.stackFor(moldId),
                    reference.get(),
                    moldBase.get(),
                    leftMatcher
            ));
        }
    }

    private static boolean matchesMoldReference(ItemStack stack, MoldReferenceShape shape, int count) {
        if (stack.isEmpty() || stack.getCount() != count) {
            return false;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String path = itemId.getPath();
        return switch (shape) {
            case NUGGET -> hasCommonTagFamily(stack, "nuggets") || path.startsWith("nugget_") || path.endsWith("_nugget");
            case BILLET -> hasCommonTagFamily(stack, "billets") || path.startsWith("billet_");
            case INGOT -> hasCommonTagFamily(stack, "ingots") || path.startsWith("ingot_") || path.endsWith("_ingot");
            case PLATE -> !isCastOrWeldedPlate(stack, path) && (hasCommonTagFamily(stack, "plates") || path.startsWith("plate_"));
            case CAST_PLATE -> hasCastPlateTag(stack) || path.startsWith("plate_cast");
            case WIRE -> hasCommonTagFamily(stack, "wires") || path.equals("wire_fine") || path.startsWith("wire_fine_");
            case DENSE_WIRE -> hasCommonTagFamily(stack, "wires_dense") || path.equals("wire_dense") || path.startsWith("wire_dense_");
            case SHELL -> hasCommonTagFamily(stack, "shells") || path.equals("shell") || path.startsWith("shell_");
            case PIPE -> hasCommonTagFamily(stack, "pipes") || path.equals("pipe") || path.startsWith("pipe_");
            case BLOCK -> hasCommonTagFamily(stack, "storage_blocks") || path.startsWith("block_") || path.endsWith("_block");
        };
    }

    private static boolean isCastOrWeldedPlate(ItemStack stack, String path) {
        return hasCastPlateTag(stack)
                || hasCommonTagFamily(stack, "plates/welded")
                || hasCommonTagPathPrefix(stack, "plates/welded_")
                || path.startsWith("plate_cast")
                || path.startsWith("plate_welded");
    }

    private static boolean hasCastPlateTag(ItemStack stack) {
        return hasCommonTagFamily(stack, "plates/cast")
                || hasCommonTagPathPrefix(stack, "plates/cast_")
                || hasCommonTagPathSuffix(stack, "_cast");
    }

    private static boolean hasCommonTagFamily(ItemStack stack, String family) {
        return stack.getTags().anyMatch(tag -> {
            ResourceLocation location = tag.location();
            String path = location.getPath();
            return location.getNamespace().equals("c") && (path.equals(family) || path.startsWith(family + "/"));
        });
    }

    private static boolean hasCommonTagPathPrefix(ItemStack stack, String prefix) {
        return stack.getTags().anyMatch(tag -> {
            ResourceLocation location = tag.location();
            return location.getNamespace().equals("c") && location.getPath().startsWith(prefix);
        });
    }

    private static boolean hasCommonTagPathSuffix(ItemStack stack, String suffix) {
        return stack.getTags().anyMatch(tag -> {
            ResourceLocation location = tag.location();
            String path = location.getPath();
            return location.getNamespace().equals("c") && path.startsWith("plates/") && path.endsWith(suffix);
        });
    }

    private static void addOneToOne(String inputId, ItemStack output, int tier) {
        ingredientOptional(inputId, 1).ifPresent(input -> CONSTRUCTION.add(AnvilConstructionRecipe.oneToOne(input, output, tier)));
    }

    private static void addWireRecipe(String material) {
        Optional<AnvilIngredient> input = tagIngredient(commonTag("ingots/" + material), 1, hbm("ingot_" + material));
        Optional<ItemStack> output = item("wire_" + material, 8);
        addSingleInputRecipe(input, output, 4, AnvilConstructionRecipe.OverlayType.SMITHING);
    }

    private static void addSingleInputRecipe(Optional<AnvilIngredient> input, Optional<ItemStack> output, int tier,
                                             AnvilConstructionRecipe.OverlayType overlay) {
        if (input.isEmpty() || output.isEmpty()) {
            return;
        }
        CONSTRUCTION.add(new AnvilConstructionRecipe(
                List.of(input.get()),
                List.of(new AnvilOutput(output.get())),
                tier,
                -1,
                overlay
        ));
    }

    private static void addConstruction(List<Optional<AnvilIngredient>> inputOptions, Optional<ItemStack> output, int tier) {
        if (output.isEmpty()) {
            return;
        }

        List<AnvilIngredient> inputs = new ArrayList<>();
        for (Optional<AnvilIngredient> input : inputOptions) {
            if (input.isEmpty()) {
                return;
            }
            inputs.add(input.get());
        }
        CONSTRUCTION.add(AnvilConstructionRecipe.construction(inputs, output.get(), tier));
    }

    private static void addLegacyBat9000RecyclingRecipe() {
        FoundryMaterial tcalloy = FoundryMaterial.get("tcalloy");
        Optional<ItemStack> steelPlates = item("plate_steel", 16);
        Optional<ItemStack> weldedPlates = foundryShapeStack(FoundryShape.WELDED_PLATE, "tcalloy", 4);
        if (tcalloy == null || steelPlates.isEmpty() || weldedPlates.isEmpty()) {
            return;
        }

        CONSTRUCTION.add(new AnvilConstructionRecipe(
                List.of(AnvilIngredient.of(HbmBlocks.MACHINE_BAT9000.get(), 1)),
                List.of(
                        new AnvilOutput(weldedPlates.get()),
                        new AnvilOutput(steelPlates.get())
                ),
                3,
                -1,
                AnvilConstructionRecipe.OverlayType.RECYCLING
        ));
    }

    /** Direct 1.7.10 decorative/appliance block recycling recipes from AnvilRecipes#registerConstructionRecipes. */
    private static void addLegacyDecorationApplianceRecyclingRecipes() {
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_TITANIUM.get(), 4)),
                1,
                List.of(output("ingot_titanium", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_RED_COPPER.get(), 4)),
                1,
                List.of(output("ingot_red_copper", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_TUNGSTEN.get(), 4)),
                1,
                List.of(output("ingot_tungsten", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_ALUMINIUM.get(), 4)),
                1,
                List.of(output("ingot_aluminium", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_STEEL.get(), 4)),
                1,
                List.of(output("ingot_steel", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_STAINLESS.get(), 4)),
                1,
                List.of(output("ingot_stainless", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_RUSTY_STEEL.get(), 8)),
                1,
                List.of(output("ingot_steel", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_LEAD.get(), 4)),
                1,
                List.of(output("ingot_lead", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_BERYLLIUM.get(), 4)),
                1,
                List.of(output("ingot_beryllium", 1))
        );
        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_ASBESTOS.get(), 4)),
                1,
                List.of(output("ingot_asbestos", 1))
        );

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_COMPUTER.get(), 1)),
                2,
                List.of(
                        output("crt_display", 1),
                        output("scrap", 3),
                        foundryShapeOutput(FoundryShape.WIRE, "copper", 4),
                        output("circuit_pcb", 2),
                        output("circuit_vacuum_tube", 1, 0.5F),
                        output("circuit_capacitor", 1, 0.75F),
                        output("circuit_capacitor", 1, 0.5F),
                        output("circuit_analog", 1, 0.1F)
                )
        );

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.DECO_CRT.get(), 1)),
                2,
                List.of(
                        output("crt_display", 1),
                        output("scrap", 2),
                        foundryShapeOutput(FoundryShape.WIRE, "copper", 2),
                        foundryShapeOutput(FoundryShape.WIRE, "gold", 2, 0.25F),
                        output("circuit_vacuum_tube", 1, 0.25F)
                )
        );

        if (HbmBlocks.DECO_TOASTER_ITEM.get() instanceof ToasterBlockItem toaster) {
            AnvilIngredient.ofStacks(1, ToasterBlockItem.stackFor(toaster, 0)).ifPresent(input -> addLegacyRecyclingRecipe(
                    Optional.of(input),
                    2,
                    List.of(
                            output("plate_iron", 3),
                            output("scrap", 1),
                            output("coil_tungsten", 1),
                            output(new ItemStack(Items.BREAD), 0.5F),
                            output("fusion_core", 1, 0.01F)
                    )
            ));

            AnvilIngredient.ofStacks(1, ToasterBlockItem.stackFor(toaster, 1)).ifPresent(input -> addLegacyRecyclingRecipe(
                    Optional.of(input),
                    2,
                    List.of(
                            output("plate_steel", 3),
                            output("scrap", 1),
                            output("coil_tungsten", 2),
                            output(new ItemStack(Items.BREAD), 0.5F),
                            output(LegacyVariantItem.stackFor(HbmItems.BATTERY_SC, "ra226"), 0.1F),
                            output("fusion_core", 1, 0.05F)
                    )
            ));

            AnvilIngredient.ofStacks(1, ToasterBlockItem.stackFor(toaster, 2)).ifPresent(input -> addLegacyRecyclingRecipe(
                    Optional.of(input),
                    2,
                    List.of(
                            output("powder_sawdust", 4),
                            output("scrap", 1),
                            output("coil_tungsten", 4),
                            output(new ItemStack(Items.BREAD), 0.5F),
                            output("fusion_core", 1, 0.5F),
                            output("fusion_core", 1, 0.5F),
                            output("gem_alexandrite", 1, 0.25F),
                            output("flame_pony", 1, 0.01F)
                    )
            ));
        }

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.TAPE_RECORDER.get(), 1)),
                2,
                List.of(
                        output("ingot_steel", 1),
                        output("ingot_tungsten", 1, 0.25F)
                )
        );

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.RADIOREC.get(), 1)),
                2,
                List.of(
                        output("plate_steel", 4),
                        foundryShapeOutput(FoundryShape.WIRE, "copper", 1),
                        output("circuit_vacuum_tube", 1, 0.5F),
                        output("ingot_polymer", 1, 0.25F)
                )
        );

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.POLE_TOP.get(), 1)),
                2,
                List.of(
                        output("ingot_tungsten", 3),
                        output("ingot_red_copper", 1),
                        output("ingot_beryllium", 2),
                        output("ingot_beryllium", 1, 0.5F)
                )
        );

        addLegacyRecyclingRecipe(
                Optional.of(AnvilIngredient.of(HbmBlocks.POLE_SATELLITE_RECEIVER.get(), 1)),
                2,
                List.of(
                        output("ingot_steel", 3),
                        output("ingot_steel", 2, 0.5F),
                        output("circuit_vacuum_tube", 1, 0.5F),
                        foundryShapeOutput(FoundryShape.WIRE, "red_copper", 1)
                )
        );

        if (HbmBlocks.FILING_CABINET_ITEM.get() instanceof FilingCabinetBlockItem cabinet) {
            AnvilIngredient.ofStacks(1, FilingCabinetBlockItem.stackFor(cabinet, 0)).ifPresent(input -> addLegacyRecyclingRecipe(
                    Optional.of(input),
                    1,
                    List.of(
                            output("plate_steel", 2),
                            output("plate_steel", 2, 0.5F),
                            output("plate_polymer", 2, 0.25F),
                            output("scrap", 1)
                    )
            ));
        }
    }

    /** Latest upstream: one iron plate constructs four base platemetal blocks; four base blocks recycle to one plate. */
    private static void addPlatemetalRecipes() {
        addConstruction(
                List.of(plateIngredient("iron", 1)),
                blockItem("platemetal", 4),
                1
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("platemetal", 4),
                1,
                List.of(output("plate_iron", 1))
        );
    }

    /**
     * Direct ports of the remaining 1.7.10 {@code registerConstructionRecycling}
     * entries.  Keep these explicit: several outputs are not obtainable from the
     * datapack recipe registry and therefore cannot be covered by JSON-only audits.
     */
    private static void addLegacyMachineAndReactorRecyclingRecipes() {
        addLegacyRecyclingRecipe(
                ingredientOptional("chunk_ore_rare", 1),
                2,
                List.of(
                        output("fragment_boron", 1),
                        output("fragment_boron", 1, 0.5F),
                        output("fragment_lanthanium", 1, 0.1F),
                        output("fragment_cobalt", 1),
                        output("fragment_cobalt", 1, 0.5F),
                        output("fragment_cerium", 1, 0.1F),
                        output("fragment_neodymium", 1, 0.5F),
                        output("fragment_niobium", 1, 0.5F)
                )
        );

        addLegacyRecyclingRecipe(
                ingredientOptional("heater_firebox", 1),
                2,
                List.of(output("plate_steel", 8), output(new ItemStack(Items.COPPER_INGOT, 6)))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("heater_oven", 1),
                2,
                List.of(output("ingot_firebrick", 16), output(new ItemStack(Items.COPPER_INGOT, 8)))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("machine_stirling", 1),
                2,
                List.of(output("plate_steel", 6), output(new ItemStack(Items.COPPER_INGOT, 8)), output("coil_copper", 4), output("gear_large", 1))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("machine_stirling_steel", 1),
                2,
                List.of(output("plate_steel", 16), output("ingot_beryllium", 6), output(new ItemStack(Items.COPPER_INGOT, 4)),
                        output("coil_gold", 8), output("gear_large_steel", 1))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("gear_large_steel", 1),
                2,
                List.of(output("plate_steel", 8), output("ingot_titanium", 1))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("gear_large", 1),
                2,
                List.of(output("plate_iron", 8), output(new ItemStack(Items.COPPER_INGOT)))
        );

        addLegacyRecyclingRecipe(
                ingredientOptional("pile_rod_uranium", 1),
                2,
                List.of(output("billet_uranium", 3), output("plate_iron", 2))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("pile_rod_source", 1),
                2,
                List.of(output("billet_ra226be", 3), output("plate_iron", 2))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("pile_rod_boron", 1),
                2,
                List.of(output("ingot_boron", 2), output(new ItemStack(Items.STICK, 2)))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("pile_rod_detector", 1),
                2,
                List.of(output("ingot_boron", 2), output("motor", 1), output("circuit_vacuum_tube", 1))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("pile_rod_lithium", 1),
                2,
                List.of(output("lithium", 1), output("cell_empty", 1))
        );

        if (!HbmConfig.ENABLE_528_MODE.get()) {
            addLegacyRecyclingRecipe(
                    ingredientOptional("pile_rod_plutonium", 1),
                    2,
                    List.of(output("billet_pu_mix", 2), output("billet_uranium", 1), output("plate_iron", 2))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("pile_rod_pu239", 1),
                    2,
                    List.of(output("billet_pu239", 1), output("billet_pu_mix", 1), output("billet_uranium", 1), output("plate_iron", 2))
            );
        } else {
            addLegacyRecyclingRecipe(
                    ingredientOptional("pile_rod_plutonium", 1),
                    2,
                    List.of(output("billet_pu_mix", 2), output("billet_nuclear_waste", 1), output("plate_iron", 1))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("pile_rod_pu239", 1),
                    2,
                    List.of(output("billet_pu239", 1), output("billet_pu_mix", 1), output("billet_nuclear_waste", 1), output("plate_iron", 2))
            );
        }

        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_moderator", 1),
                4,
                List.of(output("rbmk_blank", 1), output("block_graphite", 4))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_absorber", 1),
                4,
                List.of(output("rbmk_blank", 1), output("ingot_boron", 8))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_reflector", 1),
                4,
                List.of(output("rbmk_blank", 1), output("neutron_reflector", 8))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_control", 1),
                4,
                List.of(output("rbmk_absorber", 1), output("ingot_graphite", 2), output("motor", 2))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_control_mod", 1),
                4,
                List.of(output("rbmk_control", 1), output("block_graphite", 4), output("nugget_bismuth", 4))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_control_auto", 1),
                4,
                List.of(output("rbmk_control", 1), output("circuit_advanced", 1), output("crt_display", 1))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_rod_reasim", 1),
                4,
                List.of(output("rbmk_blank", 1), output("ingot_zirconium", 4), output("shell_steel", 2))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_rod_reasim_mod", 1),
                4,
                List.of(output("rbmk_rod_reasim", 1), output("block_graphite", 4), output("ingot_tcalloy", 4))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_outgasser", 1),
                4,
                List.of(output("rbmk_blank", 1), output("steel_grate", 6), output("tank_steel", 1), output(new ItemStack(Items.HOPPER)))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("rbmk_storage", 1),
                4,
                List.of(output("rbmk_blank", 1), output("crate_steel", 2))
        );

        if (!HbmConfig.ENABLE_528_MODE.get()) {
            addLegacyRecyclingRecipe(
                    ingredientOptional("rbmk_rod", 1),
                    4,
                    List.of(output("rbmk_blank", 1), output("shell_steel", 2))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("rbmk_rod_mod", 1),
                    4,
                    List.of(output("rbmk_rod", 1), output("block_graphite", 4), output("nugget_bismuth", 4))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("rbmk_boiler", 1),
                    4,
                    List.of(output("rbmk_blank", 1), output("pipe_copper", 6), output("shell_copper", 2))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("rbmk_cooler", 1),
                    4,
                    List.of(output("rbmk_blank", 1), output("steel_grate", 4), output("plate_polymer", 4))
            );
            addLegacyRecyclingRecipe(
                    ingredientOptional("machine_reactor_small", 1),
                    4,
                    List.of(output("ingot_steel", 8), output("ingot_tcalloy", 4), output("motor_desh", 2),
                            output("ingot_boron", 5), output("plate_lead", 8), output("crt_display", 3),
                            output("circuit_basic", 1), output("circuit_basic", 1, 0.5F))
            );
        }

        addLegacyRecyclingRecipe(
                ingredientOptional("egg_glyphid", 1),
                1,
                List.of(output("glyphid_meat", 2), output("glyphid_meat", 1, 0.5F),
                        output(new ItemStack(Items.BONE), 0.75F), output(new ItemStack(Items.EXPERIENCE_BOTTLE), 0.5F))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("fusion_heater", 1),
                1,
                List.of(output("pipe_steel", 4), output("pipe_copper", 2), output("circuit_analog", 1, 0.5F))
        );
        addLegacyRecyclingRecipe(
                ingredientOptional("fusion_hatch", 1),
                1,
                List.of(output("pipe_steel", 4), output("pipe_copper", 4), output("circuit_analog", 1, 0.75F))
        );
    }

    private static void addLegacyRecyclingRecipe(Optional<AnvilIngredient> input, int tier, List<Optional<AnvilOutput>> outputOptions) {
        if (input.isEmpty()) {
            return;
        }

        List<AnvilOutput> outputs = new ArrayList<>();
        for (Optional<AnvilOutput> output : outputOptions) {
            if (output.isEmpty()) {
                return;
            }
            outputs.add(output.get());
        }

        CONSTRUCTION.add(new AnvilConstructionRecipe(
                List.of(input.get()),
                outputs,
                tier,
                -1,
                AnvilConstructionRecipe.OverlayType.RECYCLING
        ));
    }

    private static Optional<AnvilOutput> output(String path, int count) {
        return item(path, count).map(AnvilOutput::new);
    }

    private static Optional<AnvilOutput> output(String path, int count, float chance) {
        return item(path, count).map(stack -> new AnvilOutput(stack, chance));
    }

    private static Optional<AnvilOutput> output(ItemStack stack) {
        return stack.isEmpty() ? Optional.empty() : Optional.of(new AnvilOutput(stack));
    }

    private static Optional<AnvilOutput> output(ItemStack stack, float chance) {
        return stack.isEmpty() ? Optional.empty() : Optional.of(new AnvilOutput(stack, chance));
    }

    private static Optional<AnvilOutput> foundryShapeOutput(FoundryShape shape, String materialName, int count) {
        return foundryShapeStack(shape, materialName, count).map(AnvilOutput::new);
    }

    private static Optional<AnvilOutput> foundryShapeOutput(FoundryShape shape, String materialName, int count, float chance) {
        return foundryShapeStack(shape, materialName, count).map(stack -> new AnvilOutput(stack, chance));
    }

    /** Direct 1.7.10 PowerCableBox construction and recycling recipes. */
    private static void addRedCopperCableBoxRecipes() {
        if (!(HbmBlocks.RED_CABLE_BOX.get().asItem() instanceof PowerCableBoxBlockItem boxCable)) {
            return;
        }
        Optional<AnvilIngredient> redCopper = ingotIngredient("red_copper", 1);
        Optional<AnvilIngredient> polymerPlate = plateIngredient("polymer", 1);
        Optional<ItemStack> redCopperOutput = stack(hbm("ingot_red_copper"), 1);
        Optional<ItemStack> polymerPlateOutput = stack(hbm("plate_polymer"), 1);
        if (redCopper.isEmpty() || polymerPlate.isEmpty()
                || redCopperOutput.isEmpty() || polymerPlateOutput.isEmpty()) {
            return;
        }

        for (int size = 0; size < 5; size++) {
            ItemStack cableStack = PowerCableBoxBlockItem.stackFor(boxCable, size);
            ItemStack output = cableStack.copyWithCount(16);
            CONSTRUCTION.add(AnvilConstructionRecipe.construction(
                    List.of(redCopper.get(), polymerPlate.get()), output, 2));

            Optional<AnvilIngredient> cableInput = AnvilIngredient.ofStacks(16, cableStack);
            if (cableInput.isPresent()) {
                CONSTRUCTION.add(new AnvilConstructionRecipe(
                        List.of(cableInput.get()),
                        List.of(
                                new AnvilOutput(redCopperOutput.get()),
                                new AnvilOutput(polymerPlateOutput.get())
                        ),
                        2,
                        -1,
                        AnvilConstructionRecipe.OverlayType.RECYCLING
                ));
            }
        }
    }

    /** Exact flattened form of all 15 legacy FluidDuctBox metadata recipes. */
    private static void addFluidDuctBoxRecipes() {
        Optional<AnvilIngredient> ironPlate = plateIngredient("iron", 1);
        Optional<AnvilIngredient> copperPlate = plateIngredient("copper", 1);
        Optional<AnvilIngredient> aluminiumPlate = plateIngredient("aluminium", 1);
        Optional<ItemStack> ironPlateOutput = stack(hbm("plate_iron"), 1);
        Optional<ItemStack> copperPlateOutput = stack(hbm("plate_copper"), 1);
        Optional<ItemStack> aluminiumPlateOutput = stack(hbm("plate_aluminium"), 1);
        if (ironPlate.isEmpty() || copperPlate.isEmpty() || aluminiumPlate.isEmpty()
                || ironPlateOutput.isEmpty() || copperPlateOutput.isEmpty() || aluminiumPlateOutput.isEmpty()) {
            return;
        }

        List<AnvilIngredient> plateInputs = List.of(ironPlate.get(), copperPlate.get(), aluminiumPlate.get());
        List<ItemStack> plateOutputs = List.of(ironPlateOutput.get(), copperPlateOutput.get(), aluminiumPlateOutput.get());
        for (int size = 0; size < 5; size++) {
            for (int material = 0; material < 3; material++) {
                ItemStack ductBox = new ItemStack(HbmBlocks.FLUID_DUCT_BOX_VARIANTS.get(size * 3 + material).get());
                CONSTRUCTION.add(AnvilConstructionRecipe.construction(
                        List.of(plateInputs.get(material)),
                        ductBox.copyWithCount(1),
                        2
                ));
                int materialIndex = material;
                AnvilIngredient.ofStacks(1, ductBox).ifPresent(input -> CONSTRUCTION.add(
                        new AnvilConstructionRecipe(
                                List.of(input),
                                List.of(new AnvilOutput(plateOutputs.get(materialIndex))),
                                2,
                                -1,
                                AnvilConstructionRecipe.OverlayType.RECYCLING
                        )
                ));
            }
        }
    }

    /** Direct 1.7.10 FluidDuctBoxExhaust construction and recycling recipes. */
    private static void addExhaustDuctRecipes() {
        Optional<AnvilIngredient> ironPlate = plateIngredient("iron", 1);
        Optional<AnvilIngredient> polymerPlate = plateIngredient("polymer", 1);
        Optional<ItemStack> ironPlateOutput = stack(hbm("plate_iron"), 1);
        Optional<ItemStack> polymerPlateOutput = stack(hbm("plate_polymer"), 1);
        if (ironPlate.isEmpty() || polymerPlate.isEmpty()
                || ironPlateOutput.isEmpty() || polymerPlateOutput.isEmpty()) {
            return;
        }

        for (var exhaustBlock : HbmBlocks.FLUID_DUCT_EXHAUST_VARIANTS) {
            ItemStack exhaustDuct = new ItemStack(exhaustBlock.get());
            CONSTRUCTION.add(AnvilConstructionRecipe.construction(
                    List.of(ironPlate.get(), polymerPlate.get()),
                    exhaustDuct.copyWithCount(8),
                    2
            ));

            AnvilIngredient.ofStacks(8, exhaustDuct).ifPresent(input -> CONSTRUCTION.add(
                    new AnvilConstructionRecipe(
                            List.of(input),
                            List.of(new AnvilOutput(ironPlateOutput.get()), new AnvilOutput(polymerPlateOutput.get())),
                            2,
                            -1,
                            AnvilConstructionRecipe.OverlayType.RECYCLING
                    )
            ));
        }
    }

    private static Optional<AnvilIngredient> ingredientOptional(String path, int count) {
        return AnvilIngredient.ofExisting(count, hbm(path));
    }

    private static Optional<AnvilIngredient> ingredient(String path, int count) {
        return ingredientOptional(path, count);
    }

    private static Optional<AnvilIngredient> ingredient(String path, int count, ResourceLocation fallback) {
        return AnvilIngredient.ofExisting(count, hbm(path), fallback);
    }

    private static Optional<AnvilIngredient> ingredient(ResourceLocation itemId, int count) {
        return AnvilIngredient.ofExisting(count, itemId);
    }

    private static Optional<AnvilIngredient> ingredients(int count, String... paths) {
        ResourceLocation[] ids = new ResourceLocation[paths.length];
        for (int index = 0; index < paths.length; index++) {
            ids[index] = hbm(paths[index]);
        }
        return AnvilIngredient.ofExisting(count, ids);
    }

    private static Optional<AnvilIngredient> tagIngredient(TagKey<Item> tag, int count, ResourceLocation displayItemId) {
        return AnvilIngredient.ofTag(count, tag, displayItemId);
    }

    private static Optional<AnvilIngredient> plateIngredient(String material, int count) {
        return tagIngredient(commonTag("plates/" + material), count, hbm("plate_" + material));
    }

    private static Optional<AnvilIngredient> ingotIngredient(String material, int count) {
        return ingotIngredient(material, count, hbm("ingot_" + material));
    }

    private static Optional<AnvilIngredient> ingotIngredient(String material, int count, ResourceLocation displayItemId) {
        return tagIngredient(commonTag("ingots/" + material), count, displayItemId);
    }

    private static Optional<AnvilIngredient> foundryShapeIngredient(FoundryShape shape, String materialName, int count) {
        return foundryShapeStack(shape, materialName, 1)
                .flatMap(stack -> AnvilIngredient.ofStacks(count, stack));
    }

    private static Optional<AnvilIngredient> fluidIngredient(String fluidName, int amount) {
        return HbmFluids.byName(fluidName).flatMap(fluid -> AnvilIngredient.ofFluid(fluid, amount));
    }

    private static Optional<ItemStack> foundryShapeStack(FoundryShape shape, String materialName, int count) {
        FoundryMaterial material = FoundryMaterial.get(materialName);
        if (!FoundryMaterialItems.supportsShape(shape, material)) {
            return Optional.empty();
        }
        return item(HbmItems.independentFoundryItemPath(shape, material), count);
    }

    private static Optional<ItemStack> item(String path, int count) {
        return stack(hbm(path), count);
    }

    private static Optional<ItemStack> blockItem(String path, int count) {
        return stack(hbm(path), count);
    }

    private static Optional<ItemStack> stack(ResourceLocation id, int count) {
        if (!BuiltInRegistries.ITEM.containsKey(id)) {
            return Optional.empty();
        }
        return Optional.of(new ItemStack(BuiltInRegistries.ITEM.get(id), count));
    }

    private static ResourceLocation hbm(String path) {
        return ReinhardtsHBM.id(path);
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static TagKey<Item> commonTag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
