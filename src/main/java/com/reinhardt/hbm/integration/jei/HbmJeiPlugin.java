package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.ArcWelderScreen;
import com.reinhardt.hbm.client.screen.ArcFurnaceScreen;
import com.reinhardt.hbm.client.screen.AmmoPressScreen;
import com.reinhardt.hbm.client.screen.CompressorScreen;
import com.reinhardt.hbm.client.screen.CustomMachineScreen;
import com.reinhardt.hbm.client.screen.CyclotronScreen;
import com.reinhardt.hbm.client.screen.ExposureChamberScreen;
import com.reinhardt.hbm.client.screen.HydrotreaterScreen;
import com.reinhardt.hbm.client.screen.IronFurnaceScreen;
import com.reinhardt.hbm.client.screen.MixerScreen;
import com.reinhardt.hbm.client.screen.ParticleAcceleratorScreen;
import com.reinhardt.hbm.client.screen.PrecisionAssemblerScreen;
import com.reinhardt.hbm.client.screen.PyroOvenScreen;
import com.reinhardt.hbm.client.screen.RockMillScreen;
import com.reinhardt.hbm.client.screen.SteelFurnaceScreen;
import com.reinhardt.hbm.client.screen.SupercomputerScreen;
import com.reinhardt.hbm.item.BedrockOreBaseItem;
import com.reinhardt.hbm.item.BedrockOreItem;
import com.reinhardt.hbm.item.BlueprintItem;
import com.reinhardt.hbm.item.BlueprintFolderItem;
import com.reinhardt.hbm.item.CelestialBedrockOres;
import com.reinhardt.hbm.recipe.ArcWelderRecipe;
import com.reinhardt.hbm.recipe.AlkylationRecipe;
import com.reinhardt.hbm.recipe.ArcFurnaceRecipe;
import com.reinhardt.hbm.recipe.AmmoPressRecipe;
import com.reinhardt.hbm.recipe.AssemblyMachineRecipe;
import com.reinhardt.hbm.recipe.BlastFurnaceFuelRecipe;
import com.reinhardt.hbm.recipe.BlastFurnaceRecipe;
import com.reinhardt.hbm.recipe.BdclRecipe;
import com.reinhardt.hbm.recipe.BreederReactorRecipe;
import com.reinhardt.hbm.recipe.CentrifugeRecipe;
import com.reinhardt.hbm.recipe.CelestialBedrockOreProcessing;
import com.reinhardt.hbm.recipe.BedrockOreShredderProcessing;
import com.reinhardt.hbm.recipe.ChemicalPlantRecipe;
import com.reinhardt.hbm.recipe.CokerRecipe;
import com.reinhardt.hbm.recipe.CombinationOvenRecipe;
import com.reinhardt.hbm.recipe.CompressorRecipe;
import com.reinhardt.hbm.recipe.CustomMachineRecipe;
import com.reinhardt.hbm.recipe.CrackingRecipe;
import com.reinhardt.hbm.recipe.CrystallizerRecipe;
import com.reinhardt.hbm.recipe.LegacyBedrockOreProcessing;
import com.reinhardt.hbm.recipe.CrucibleRecipe;
import com.reinhardt.hbm.recipe.CyclotronRecipe;
import com.reinhardt.hbm.recipe.ElectrolyzerFluidRecipe;
import com.reinhardt.hbm.recipe.ElectrolyzerMetalRecipe;
import com.reinhardt.hbm.recipe.ExposureChamberRecipe;
import com.reinhardt.hbm.recipe.FractionTowerRecipe;
import com.reinhardt.hbm.recipe.FuelPoolRecipe;
import com.reinhardt.hbm.recipe.FusionBreederFluidRecipe;
import com.reinhardt.hbm.recipe.FusionBreederItemRecipe;
import com.reinhardt.hbm.recipe.FusionRecipe;
import com.reinhardt.hbm.recipe.GasCentrifugeRecipe;
import com.reinhardt.hbm.recipe.LiquefactionRecipe;
import com.reinhardt.hbm.recipe.MixerRecipe;
import com.reinhardt.hbm.recipe.MilkReformerRecipe;
import com.reinhardt.hbm.recipe.ParticleAcceleratorRecipe;
import com.reinhardt.hbm.recipe.PlasmaForgeRecipe;
import com.reinhardt.hbm.recipe.PrecisionAssemblerRecipe;
import com.reinhardt.hbm.recipe.PressRecipe;
import com.reinhardt.hbm.recipe.PyroOvenRecipe;
import com.reinhardt.hbm.recipe.PurexRecipe;
import com.reinhardt.hbm.recipe.RefineryRecipe;
import com.reinhardt.hbm.recipe.ReformingRecipe;
import com.reinhardt.hbm.recipe.HydrotreatingRecipe;
import com.reinhardt.hbm.recipe.RbmkOutgasserRecipe;
import com.reinhardt.hbm.recipe.RotaryFurnaceRecipe;
import com.reinhardt.hbm.recipe.RockMillRecipe;
import com.reinhardt.hbm.recipe.SupercomputerRecipe;
import com.reinhardt.hbm.recipe.SpaceAssemblerRecipe;
import com.reinhardt.hbm.recipe.ShredderRecipe;
import com.reinhardt.hbm.recipe.SilexRecipe;
import com.reinhardt.hbm.recipe.SolidificationRecipe;
import com.reinhardt.hbm.recipe.SolderingStationRecipe;
import com.reinhardt.hbm.recipe.VacuumDistillRecipe;
import com.reinhardt.hbm.recipe.anvil.AnvilConstructionRecipe;
import com.reinhardt.hbm.recipe.anvil.AnvilSmithingRecipe;
import com.reinhardt.hbm.recipe.anvil.HbmAnvilRecipes;
import com.reinhardt.hbm.foundry.FoundryMaterial;
import com.reinhardt.hbm.foundry.FoundryMaterialStack;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.HbmFluidContainerItem;
import com.reinhardt.hbm.item.HbmFluidDuctItem;
import com.reinhardt.hbm.item.LegacyVariantBlockItem;
import com.reinhardt.hbm.item.LegacyVariantItem;
import com.reinhardt.hbm.item.NuclearWasteItem;
import com.reinhardt.hbm.item.RbmkPelletItem;
import com.reinhardt.hbm.item.ScrapsItem;
import com.reinhardt.hbm.item.WasteFuelItem;
import com.reinhardt.hbm.item.WatzPelletItem;
import com.reinhardt.hbm.integration.tacz.TaczAmmoAssemblyRecipes;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import com.reinhardt.hbm.registry.LegacyContentVisibility;
import com.reinhardt.hbm.util.Wavelength;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.helpers.IPlatformFluidHelper;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IExtraIngredientRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

@JeiPlugin
public class HbmJeiPlugin implements IModPlugin {
    private static final String NO_SUBTYPE = "";
    private IIngredientTypeWithSubtypes<Fluid, FluidStack> fluidIngredientType;
    private static final ISubtypeInterpreter<ItemStack> COMPONENT_SUBTYPE_INTERPRETER = new ISubtypeInterpreter<>() {
        @Override
        public Object getSubtypeData(ItemStack stack, UidContext context) {
            return componentSubtype(stack);
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            return componentSubtype(stack);
        }
    };

    public static final RecipeType<RecipeHolder<ShredderRecipe>> SHREDDER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("shredder"));
    public static final RecipeType<SawmillJeiRecipe> SAWMILL =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "sawmill", SawmillJeiRecipe.class);
    public static final RecipeType<RecipeHolder<AssemblyMachineRecipe>> ASSEMBLY_MACHINE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("assembly_machine"));
    public static final RecipeType<RecipeHolder<AssemblyMachineRecipe>> TACZ_AMMO_ASSEMBLER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("tacz_ammo_assembler"));
    public static final RecipeType<RecipeHolder<PrecisionAssemblerRecipe>> PRECISION_ASSEMBLER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("precision_assembler"));
    public static final RecipeType<RecipeHolder<ChemicalPlantRecipe>> CHEMICAL_PLANT =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("chemical_plant"));
    public static final RecipeType<RecipeHolder<SolderingStationRecipe>> SOLDERING_STATION =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("soldering_station"));
    public static final RecipeType<RecipeHolder<ArcWelderRecipe>> ARC_WELDER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("arc_welder"));
    public static final RecipeType<RecipeHolder<CompressorRecipe>> COMPRESSOR =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("compressor"));
    public static final RecipeType<RecipeHolder<CustomMachineRecipe>> CUSTOM_MACHINE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("custom_machine"));
    public static final RecipeType<RecipeHolder<MixerRecipe>> MIXER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("mixer"));
    public static final RecipeType<RecipeHolder<MilkReformerRecipe>> MILK_REFORMER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("milk_reformer"));
    public static final RecipeType<RecipeHolder<CrystallizerRecipe>> CRYSTALLIZER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("crystallizer"));
    public static final RecipeType<RecipeHolder<CyclotronRecipe>> CYCLOTRON =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("cyclotron"));
    public static final RecipeType<RecipeHolder<ExposureChamberRecipe>> EXPOSURE_CHAMBER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("exposure_chamber"));
    public static final RecipeType<RecipeHolder<ParticleAcceleratorRecipe>> PARTICLE_ACCELERATOR =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("particle_accelerator"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX_IR =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex_ir"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX_VISIBLE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex_visible"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX_UV =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex_uv"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX_GAMMA =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex_gamma"));
    public static final RecipeType<RecipeHolder<SilexRecipe>> SILEX_DIGAMMA =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("silex_digamma"));
    public static final RecipeType<RecipeHolder<ElectrolyzerFluidRecipe>> ELECTROLYZER_FLUID =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("electrolyzer_fluid"));
    public static final RecipeType<RecipeHolder<ElectrolyzerMetalRecipe>> ELECTROLYZER_METAL =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("electrolyzer_metal"));
    public static final RecipeType<RecipeHolder<PressRecipe>> PRESS =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("press"));
    public static final RecipeType<RecipeHolder<PyroOvenRecipe>> PYRO_OVEN =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("pyrolysis"));
    public static final RecipeType<RecipeHolder<AmmoPressRecipe>> AMMO_PRESS =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("ammo_press"));
    public static final RecipeType<RecipeHolder<CentrifugeRecipe>> CENTRIFUGE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("centrifuge"));
    public static final RecipeType<RecipeHolder<GasCentrifugeRecipe>> GAS_CENTRIFUGE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("gas_centrifuge"));
    public static final RecipeType<RecipeHolder<BreederReactorRecipe>> BREEDER_REACTOR =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("breeder_reactor"));
    public static final RecipeType<PwrJeiRecipe> PWR =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "pwr", PwrJeiRecipe.class);
    public static final RecipeType<RecipeHolder<FuelPoolRecipe>> FUEL_POOL =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("fuel_pool"));
    public static final RecipeType<StorageDrumJeiRecipe> STORAGE_DRUM =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "storage_drum", StorageDrumJeiRecipe.class);
    public static final RecipeType<BoilingJeiRecipe> BOILING =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "boiling", BoilingJeiRecipe.class);
    public static final RecipeType<LegacyFluidContainerJeiRecipe> LEGACY_FLUID_CONTAINER =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "legacy_fluid_container", LegacyFluidContainerJeiRecipe.class);
    public static final RecipeType<OreSlopperJeiRecipe> ORE_SLOPPER =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "ore_slopper", OreSlopperJeiRecipe.class);
    public static final RecipeType<RecipeHolder<RockMillRecipe>> ROCK_MILL =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("rock_mill"));
    public static final RecipeType<RecipeHolder<SupercomputerRecipe>> SUPERCOMPUTER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("supercomputer"));
    public static final RecipeType<RecipeHolder<SpaceAssemblerRecipe>> SPACE_ASSEMBLER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("space_assembler"));
    public static final RecipeType<RecipeHolder<PurexRecipe>> PUREX =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("purex"));
    public static final RecipeType<RecipeHolder<FusionRecipe>> FUSION =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("fusion"));
    public static final RecipeType<RecipeHolder<PlasmaForgeRecipe>> PLASMA_FORGE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("plasma_forge"));
    public static final RecipeType<RecipeHolder<FusionBreederFluidRecipe>> FUSION_BREEDER_FLUID =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("fusion_breeder_fluid"));
    public static final RecipeType<RecipeHolder<FusionBreederItemRecipe>> FUSION_BREEDER_ITEM =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("fusion_breeder_item"));
    public static final RecipeType<RecipeHolder<RbmkOutgasserRecipe>> RBMK_OUTGASSER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("rbmk_outgasser"));
    public static final RecipeType<RecipeHolder<CrucibleRecipe>> CRUCIBLE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("crucible"));
    public static final RecipeType<RecipeHolder<RefineryRecipe>> REFINERY =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("refinery"));
    public static final RecipeType<RecipeHolder<VacuumDistillRecipe>> VACUUM_DISTILL =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("vacuum_distill"));
    public static final RecipeType<RecipeHolder<CokerRecipe>> COKER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("coking"));
    public static final RecipeType<RecipeHolder<CombinationOvenRecipe>> COMBINATION_OVEN =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("combination_oven"));
    public static final RecipeType<RecipeHolder<RotaryFurnaceRecipe>> ROTARY_FURNACE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("rotary_furnace"));
    public static final RecipeType<RecipeHolder<ArcFurnaceRecipe>> ARC_FURNACE_SOLID =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("arc_furnace_solid"));
    public static final RecipeType<RecipeHolder<ArcFurnaceRecipe>> ARC_FURNACE_LIQUID =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("arc_furnace_liquid"));
    public static final RecipeType<RecipeHolder<SolidificationRecipe>> SOLIDIFICATION =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("solidification"));
    public static final RecipeType<RecipeHolder<LiquefactionRecipe>> LIQUEFACTION =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("liquefaction"));
    public static final RecipeType<RecipeHolder<FractionTowerRecipe>> FRACTION_TOWER =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("fraction_tower"));
    public static final RecipeType<RecipeHolder<CrackingRecipe>> CRACKING =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("cracking"));
    public static final RecipeType<RadiolysisJeiRecipe> RADIOLYSIS =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "radiolysis", RadiolysisJeiRecipe.class);
    public static final RecipeType<RecipeHolder<ReformingRecipe>> REFORMING =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("reforming"));
    public static final RecipeType<RecipeHolder<HydrotreatingRecipe>> HYDROTREATING =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("hydrotreating"));
    public static final RecipeType<RecipeHolder<AlkylationRecipe>> ALKYLATION =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("alkylation"));
    public static final RecipeType<RecipeHolder<BlastFurnaceRecipe>> BLAST_FURNACE =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("blast_furnace"));
    public static final RecipeType<RecipeHolder<BlastFurnaceFuelRecipe>> BLAST_FURNACE_FUEL =
            RecipeType.createRecipeHolderType(ReinhardtsHBM.id("blast_furnace_fuel"));
    public static final RecipeType<FoundryCastingJeiRecipe> CRUCIBLE_CASTING =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "crucible_foundry", FoundryCastingJeiRecipe.class);
    public static final RecipeType<FoundrySmeltingJeiRecipe> FOUNDRY_SMELTING =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "crucible_smelting", FoundrySmeltingJeiRecipe.class);
    public static final RecipeType<AnvilConstructionRecipe> ANVIL_CONSTRUCTION =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "anvil_construction", AnvilConstructionRecipe.class);
    public static final RecipeType<AnvilSmithingRecipe> ANVIL_SMITHING =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "anvil_smithing", AnvilSmithingRecipe.class);
    public static final RecipeType<ArmorTableJeiRecipe> ARMOR_TABLE =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "armor_table", ArmorTableJeiRecipe.class);
    public static final RecipeType<WatzJeiRecipe> WATZ =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "watz", WatzJeiRecipe.class);
    public static final RecipeType<WatzConstructionJeiRecipe> WATZ_CONSTRUCTION =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "watz_construction", WatzConstructionJeiRecipe.class);
    public static final RecipeType<IcfConstructionJeiRecipe> ICF_CONSTRUCTION =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "icf_construction", IcfConstructionJeiRecipe.class);
    public static final RecipeType<IcfToolingJeiRecipe> ICF_TOOLING =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "icf_tooling", IcfToolingJeiRecipe.class);
    public static final RecipeType<IcfWorkJeiRecipe> ICF_WORK =
            RecipeType.create(ReinhardtsHBM.MOD_ID, "icf_work", IcfWorkJeiRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return ReinhardtsHBM.id("jei");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        List<ItemStack> hidden = runtime.getIngredientManager()
                .getAllIngredients(VanillaTypes.ITEM_STACK)
                .stream()
                .filter(stack -> LegacyContentVisibility.isJeiHidden(stack)
                        || stack.is(HbmItems.BEDROCK_ORE_BASE.get()) && !BedrockOreBaseItem.hasOreData(stack))
                .toList();
        if (!hidden.isEmpty()) {
            runtime.getIngredientManager().removeIngredientsAtRuntime(
                    VanillaTypes.ITEM_STACK,
                    hidden
            );
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> void registerFluidSubtypes(
            ISubtypeRegistration registration,
            IPlatformFluidHelper<T> fluidHelper
    ) {
        this.fluidIngredientType = (IIngredientTypeWithSubtypes<Fluid, FluidStack>) (IIngredientTypeWithSubtypes<?, ?>)
                fluidHelper.getFluidIngredientType();
    }

    /** Adds HBM's actual NeoForge fluids to JEI rather than legacy icon items. */
    @Override
    public void registerExtraIngredients(IExtraIngredientRegistration registration) {
        HbmFluids.bootstrap();
        if (this.fluidIngredientType == null) {
            throw new IllegalStateException("JEI fluid ingredient type was not registered");
        }
        registration.addExtraIngredients(this.fluidIngredientType, HbmFluids.niceOrder().stream()
                .filter(definition -> definition.registersNeoForgeFluid())
                .map(definition -> HbmFluids.toNeoStack(definition, 1_000))
                .filter(stack -> !stack.isEmpty())
                .toList());
        registration.addExtraIngredients(
                VanillaTypes.ITEM_STACK,
                List.of(BedrockOreBaseItem.previewStack(HbmItems.BEDROCK_ORE_BASE))
        );
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            if (ReinhardtsHBM.MOD_ID.equals(id.getNamespace()) && needsComponentSubtype(item)) {
                registration.registerSubtypeInterpreter(item, COMPONENT_SUBTYPE_INTERPRETER);
            }
        }
    }

    private static boolean needsComponentSubtype(Item item) {
        return item instanceof ScrapsItem
                || item instanceof BedrockOreBaseItem
                || item instanceof BedrockOreItem
                || item instanceof LegacyVariantItem
                || item instanceof LegacyVariantBlockItem
                || item instanceof NuclearWasteItem
                || item instanceof RbmkPelletItem
                || item instanceof WasteFuelItem
                || item instanceof WatzPelletItem
                || item instanceof HbmFluidDuctItem
                || item instanceof FluidIdentifierItem
                || item == HbmItems.BLUEPRINTS.get()
                || item instanceof BlueprintFolderItem
                || item instanceof HbmFluidContainerItem container && container.isFilledContainer();
    }

    private static String componentSubtype(ItemStack stack) {
        if (stack.getItem() instanceof ScrapsItem) {
            FoundryMaterialStack contents = ScrapsItem.contents(stack);
            if (contents == null) {
                return NO_SUBTYPE;
            }
            return materialSubtype(contents.material())
                    + (ScrapsItem.isLiquid(stack) ? ":liquid" : ":solid");
        }
        if (stack.getItem() instanceof BedrockOreBaseItem) {
            if (BedrockOreBaseItem.hasLegacyOreData(stack)) {
                StringBuilder subtype = new StringBuilder("bedrock_ore_base:legacy");
                for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
                    subtype.append(':').append(BedrockOreBaseItem.getLegacyOreAmount(stack, type));
                }
                return subtype.toString();
            }
            CelestialBedrockOres.Body body = BedrockOreBaseItem.bodyOf(stack);
            StringBuilder subtype = new StringBuilder("bedrock_ore_base:").append(body.id());
            for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions(body)) {
                subtype.append(':').append(BedrockOreBaseItem.getOreAmount(stack, definition));
            }
            return subtype.toString();
        }
        if (stack.getItem() instanceof BedrockOreItem) {
            BedrockOreItem.Grade grade = BedrockOreItem.gradeOf(stack);
            CelestialBedrockOres.Definition definition = BedrockOreItem.definitionOf(stack);
            if (definition != null) {
                return "bedrock_ore_new:celestial:" + definition.id() + ":" + grade.id();
            }
            return "bedrock_ore_new:legacy:" + BedrockOreItem.typeOf(stack).id() + ":" + grade.id();
        }
        if (stack.getItem() instanceof LegacyVariantItem legacyVariant) {
            return "variant:" + legacyVariant.variant(stack).id();
        }
        if (stack.getItem() instanceof LegacyVariantBlockItem legacyVariantBlock) {
            return "block_variant:" + legacyVariantBlock.variant(stack);
        }
        if (stack.getItem() instanceof RbmkPelletItem pellet) {
            return "rbmk_pellet_state:" + pellet.state(stack);
        }
        if (stack.getItem() instanceof NuclearWasteItem waste) {
            return "nuclear_waste:"
                    + waste.family()
                    + ":"
                    + waste.depleted()
                    + ":"
                    + waste.tiny()
                    + ":"
                    + NuclearWasteItem.classOf(stack).metadata();
        }
        if (stack.getItem() instanceof WasteFuelItem) {
            return WasteFuelItem.isHot(stack) ? "spent_fuel:hot" : "spent_fuel:cooled";
        }
        if (stack.getItem() instanceof WatzPelletItem) {
            return "watz_type:" + WatzPelletItem.type(stack).id
                    + (WatzPelletItem.isDepletedPellet(stack) ? ":depleted" : ":active");
        }
        if (stack.getItem() instanceof HbmFluidDuctItem) {
            return "fluid:" + HbmFluidDuctItem.fluid(stack).name();
        }
        if (stack.getItem() instanceof FluidIdentifierItem) {
            return "fluid_identifier:"
                    + FluidIdentifierItem.primary(stack).name()
                    + ":"
                    + FluidIdentifierItem.secondary(stack).name();
        }
        if (BlueprintItem.isBlueprint(stack)) {
            return "blueprint:" + BlueprintItem.pool(stack).orElse("unassigned");
        }
        if (stack.getItem() instanceof BlueprintFolderItem) {
            var modelData = stack.get(DataComponents.CUSTOM_MODEL_DATA);
            return "blueprint_folder:" + (modelData == null ? 0 : modelData.value());
        }
        if (stack.getItem() instanceof HbmFluidContainerItem container && container.isFilledContainer()) {
            return "fluid:" + HbmFluidContainerItem.fluid(stack).name();
        }
        return NO_SUBTYPE;
    }

    private static String materialSubtype(FoundryMaterial material) {
        if (material == null) {
            return NO_SUBTYPE;
        }
        return "material:" + material.id() + ":" + material.name();
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(
                new ShredderRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SawmillRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AssemblyMachineRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AssemblyMachineRecipeCategory(
                        registration.getJeiHelpers().getGuiHelper(),
                        TACZ_AMMO_ASSEMBLER,
                        Component.translatable("container.reinhardtshbm.tacz_ammo_assembler"),
                        new ItemStack(HbmBlocks.MACHINE_TACZ_AMMO_ASSEMBLER.get())
                ),
                new PrecisionAssemblerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ChemicalPlantRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SolderingStationRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ArcWelderRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CompressorRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CustomMachineRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new MixerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new MilkReformerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AmmoPressRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CrystallizerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CyclotronRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ExposureChamberRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ParticleAcceleratorRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX, "container.reinhardtshbm.machine_silex"),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX_IR, "jei.silexinfr"),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX_VISIBLE, "jei.silexvisible"),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX_UV, "jei.silexuv"),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX_GAMMA, "jei.silexgamma"),
                new SilexRecipeCategory(registration.getJeiHelpers().getGuiHelper(), SILEX_DIGAMMA, "jei.silexdigamma"),
                new ElectrolyzerFluidRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ElectrolyzerMetalRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PressRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PyroOvenRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CentrifugeRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new GasCentrifugeRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new BreederReactorRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PwrRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FuelPoolRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new StorageDrumRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new BoilingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new LegacyFluidContainerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new OreSlopperRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RockMillRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SupercomputerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new SpaceAssemblerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PurexRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FusionRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new PlasmaForgeRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FusionBreederFluidRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FusionBreederItemRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RbmkOutgasserRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CrucibleRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FoundrySmeltingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RefineryRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new VacuumDistillRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CokerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CombinationOvenRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RotaryFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ArcFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper(), false),
                new ArcFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper(), true),
                new SolidificationRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new LiquefactionRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FractionTowerRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new CrackingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new RadiolysisRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ReformingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new HydrotreatingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AlkylationRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new BlastFurnaceRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new BlastFurnaceFuelRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new FoundryCastingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AnvilConstructionRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new AnvilSmithingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new ArmorTableRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new WatzRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new WatzConstructionRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new IcfConstructionRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new IcfToolingRecipeCategory(registration.getJeiHelpers().getGuiHelper()),
                new IcfWorkRecipeCategory(registration.getJeiHelpers().getGuiHelper())
        );
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(ANVIL_CONSTRUCTION, HbmAnvilRecipes.construction());
        registration.addRecipes(ANVIL_SMITHING, HbmAnvilRecipes.smithing());
        registration.addRecipes(BOILING, BoilingJeiRecipe.createAll());
        registration.addRecipes(LEGACY_FLUID_CONTAINER, LegacyFluidContainerJeiRecipe.createAll());
        registration.addRecipes(SAWMILL, SawmillJeiRecipe.createAll());
        registration.addRecipes(ORE_SLOPPER, OreSlopperJeiRecipe.createAll());
        registration.addRecipes(WATZ, WatzJeiRecipe.createAll());
        registration.addRecipes(WATZ_CONSTRUCTION, java.util.List.of(WatzConstructionJeiRecipe.create()));
        registration.addRecipes(ICF_CONSTRUCTION, java.util.List.of(IcfConstructionJeiRecipe.create()));
        registration.addRecipes(ICF_TOOLING, IcfToolingJeiRecipe.createAll());
        registration.addRecipes(ICF_WORK, java.util.List.of(IcfWorkJeiRecipe.create()));
        registration.addRecipes(PWR, PwrJeiRecipe.createAll());

        Minecraft minecraft = Minecraft.getInstance();
        registration.addRecipes(ARMOR_TABLE, ArmorTableJeiRecipe.createAll(
                minecraft.level == null ? null : minecraft.level.registryAccess()
        ));
        if (minecraft.level == null) {
            return;
        }

        // CustomRecipe reports itself as special, so JEI correctly skips it during its vanilla
        // recipe scan. BDCL is nevertheless a player-facing crafting recipe, not an opaque
        // dynamic conversion; expose the exact loaded recipe explicitly.
        List<RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> bdclRecipes = minecraft.level
                .getRecipeManager()
                .getAllRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING)
                .stream()
                .filter(holder -> holder.id().equals(ReinhardtsHBM.id("bdcl")))
                .filter(holder -> holder.value() instanceof BdclRecipe)
                .toList();
        registration.addRecipes(RecipeTypes.CRAFTING, bdclRecipes);

        List<RecipeHolder<RockMillRecipe>> rockMillRecipes = minecraft.level.getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.ROCK_MILL.get());
        registration.addRecipes(ROCK_MILL, rockMillRecipes);
        List<RecipeHolder<SupercomputerRecipe>> supercomputerRecipes = minecraft.level.getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.SUPERCOMPUTER.get());
        registration.addRecipes(SUPERCOMPUTER, supercomputerRecipes);
        List<RecipeHolder<SpaceAssemblerRecipe>> spaceAssemblerRecipes = minecraft.level.getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.SPACE_ASSEMBLER.get());
        registration.addRecipes(SPACE_ASSEMBLER, spaceAssemblerRecipes);

        List<RecipeHolder<ShredderRecipe>> recipes = new java.util.ArrayList<>(minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.SHREDDER.get()));
        recipes.addAll(LegacyBedrockOreProcessing.shredderJeiRecipes());
        recipes.addAll(BedrockOreShredderProcessing.shredderJeiRecipes());
        registration.addRecipes(SHREDDER, recipes);
        List<RecipeHolder<AssemblyMachineRecipe>> assemblyRecipes = AssemblyMachineRecipe.activeVariants(
                minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ASSEMBLY_MACHINE.get())
        );
        registration.addRecipes(ASSEMBLY_MACHINE, assemblyRecipes);
        registration.addRecipes(TACZ_AMMO_ASSEMBLER, TaczAmmoAssemblyRecipes.available(minecraft.level));
        List<RecipeHolder<PrecisionAssemblerRecipe>> precisionAssemblerRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PRECISION_ASSEMBLER.get());
        registration.addRecipes(PRECISION_ASSEMBLER, precisionAssemblerRecipes);
        List<RecipeHolder<ChemicalPlantRecipe>> chemicalPlantRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CHEMICAL_PLANT.get());
        registration.addRecipes(CHEMICAL_PLANT, chemicalPlantRecipes);
        List<RecipeHolder<SolderingStationRecipe>> solderingRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.SOLDERING_STATION.get());
        registration.addRecipes(SOLDERING_STATION, solderingRecipes);
        List<RecipeHolder<ArcWelderRecipe>> arcWelderRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ARC_WELDER.get());
        registration.addRecipes(ARC_WELDER, arcWelderRecipes);
        List<RecipeHolder<CompressorRecipe>> compressorRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.COMPRESSOR.get());
        registration.addRecipes(COMPRESSOR, compressorRecipes);
        List<RecipeHolder<CustomMachineRecipe>> customMachineRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CUSTOM_MACHINE.get());
        registration.addRecipes(CUSTOM_MACHINE, customMachineRecipes);
        List<RecipeHolder<MixerRecipe>> mixerRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.MIXER.get());
        registration.addRecipes(MIXER, mixerRecipes);
        List<RecipeHolder<MilkReformerRecipe>> milkReformerRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.MILK_REFORMER.get());
        registration.addRecipes(MILK_REFORMER, milkReformerRecipes);
        List<RecipeHolder<CrystallizerRecipe>> crystallizerRecipes = new java.util.ArrayList<>(minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CRYSTALLIZER.get()));
        crystallizerRecipes.addAll(LegacyBedrockOreProcessing.crystallizerJeiRecipes());
        crystallizerRecipes.addAll(CelestialBedrockOreProcessing.crystallizerJeiRecipes());
        registration.addRecipes(CRYSTALLIZER, crystallizerRecipes);
        List<RecipeHolder<CyclotronRecipe>> cyclotronRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CYCLOTRON.get());
        registration.addRecipes(CYCLOTRON, cyclotronRecipes);
        List<RecipeHolder<ExposureChamberRecipe>> exposureChamberRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.EXPOSURE_CHAMBER.get());
        registration.addRecipes(EXPOSURE_CHAMBER, exposureChamberRecipes);
        List<RecipeHolder<ParticleAcceleratorRecipe>> particleAcceleratorRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PARTICLE_ACCELERATOR.get());
        registration.addRecipes(PARTICLE_ACCELERATOR, particleAcceleratorRecipes);
        List<RecipeHolder<SilexRecipe>> silexRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.SILEX.get());
        registration.addRecipes(SILEX, silexRecipes);
        registration.addRecipes(SILEX_IR, filterSilex(silexRecipes, Wavelength.IR));
        registration.addRecipes(SILEX_VISIBLE, filterSilex(silexRecipes, Wavelength.VISIBLE));
        registration.addRecipes(SILEX_UV, filterSilex(silexRecipes, Wavelength.UV));
        registration.addRecipes(SILEX_GAMMA, filterSilex(silexRecipes, Wavelength.GAMMA));
        registration.addRecipes(SILEX_DIGAMMA, filterSilex(silexRecipes, Wavelength.DRX));
        List<RecipeHolder<ElectrolyzerFluidRecipe>> electrolyzerFluidRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ELECTROLYZER_FLUID.get());
        registration.addRecipes(ELECTROLYZER_FLUID, electrolyzerFluidRecipes);
        List<RecipeHolder<ElectrolyzerMetalRecipe>> electrolyzerMetalRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ELECTROLYZER_METAL.get());
        List<RecipeHolder<ElectrolyzerMetalRecipe>> displayedElectrolyzerMetalRecipes = new java.util.ArrayList<>(electrolyzerMetalRecipes);
        displayedElectrolyzerMetalRecipes.addAll(CelestialBedrockOreProcessing.electrolysisJeiRecipes());
        registration.addRecipes(ELECTROLYZER_METAL, displayedElectrolyzerMetalRecipes);
        List<RecipeHolder<PressRecipe>> pressRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PRESS.get());
        registration.addRecipes(PRESS, pressRecipes);
        List<RecipeHolder<PyroOvenRecipe>> pyroOvenRecipes = PyroOvenJeiRecipes.appendSolidFuelRecipes(
                minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PYRO_OVEN.get())
        );
        pyroOvenRecipes.addAll(CelestialBedrockOreProcessing.pyroJeiRecipes());
        registration.addRecipes(PYRO_OVEN, pyroOvenRecipes);
        List<RecipeHolder<AmmoPressRecipe>> ammoPressRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.AMMO_PRESS.get());
        registration.addRecipes(AMMO_PRESS, ammoPressRecipes);
        List<RecipeHolder<CentrifugeRecipe>> centrifugeRecipes = new java.util.ArrayList<>(minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CENTRIFUGE.get()));
        centrifugeRecipes.addAll(LegacyBedrockOreProcessing.centrifugeJeiRecipes());
        centrifugeRecipes.addAll(CelestialBedrockOreProcessing.centrifugeJeiRecipes());
        registration.addRecipes(CENTRIFUGE, centrifugeRecipes);
        List<RecipeHolder<GasCentrifugeRecipe>> gasCentrifugeRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.GAS_CENTRIFUGE.get());
        registration.addRecipes(GAS_CENTRIFUGE, gasCentrifugeRecipes);
        List<RecipeHolder<BreederReactorRecipe>> breederRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.BREEDER_REACTOR.get());
        registration.addRecipes(BREEDER_REACTOR, breederRecipes);
        List<RecipeHolder<FuelPoolRecipe>> fuelPoolRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.FUEL_POOL.get());
        registration.addRecipes(FUEL_POOL, fuelPoolRecipes);
        registration.addRecipes(STORAGE_DRUM, StorageDrumJeiRecipe.createAll());
        List<RecipeHolder<PurexRecipe>> purexRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PUREX.get());
        registration.addRecipes(PUREX, purexRecipes);
        List<RecipeHolder<FusionRecipe>> fusionRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.FUSION.get());
        registration.addRecipes(FUSION, fusionRecipes);
        List<RecipeHolder<PlasmaForgeRecipe>> plasmaForgeRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.PLASMA_FORGE.get());
        registration.addRecipes(PLASMA_FORGE, plasmaForgeRecipes);
        List<RecipeHolder<FusionBreederFluidRecipe>> fusionBreederFluidRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.FUSION_BREEDER_FLUID.get());
        registration.addRecipes(FUSION_BREEDER_FLUID, fusionBreederFluidRecipes);
        List<RecipeHolder<FusionBreederItemRecipe>> fusionBreederItemRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.FUSION_BREEDER_ITEM.get());
        registration.addRecipes(FUSION_BREEDER_ITEM, fusionBreederItemRecipes);
        List<RecipeHolder<RbmkOutgasserRecipe>> outgasserRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.RBMK_OUTGASSER.get()).stream()
                .filter(holder -> !holder.value().fusionOnly())
                .toList();
        registration.addRecipes(RBMK_OUTGASSER, outgasserRecipes);
        List<RecipeHolder<CrucibleRecipe>> crucibleRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CRUCIBLE.get());
        registration.addRecipes(CRUCIBLE, crucibleRecipes);
        registration.addRecipes(FOUNDRY_SMELTING, FoundrySmeltingJeiRecipe.moltenCarbonRoutes());
        List<RecipeHolder<RefineryRecipe>> refineryRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.REFINERY.get());
        registration.addRecipes(REFINERY, refineryRecipes);
        List<RecipeHolder<VacuumDistillRecipe>> vacuumDistillRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.VACUUM_DISTILL.get());
        registration.addRecipes(VACUUM_DISTILL, vacuumDistillRecipes);
        List<RecipeHolder<CokerRecipe>> cokerRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.COKER.get());
        registration.addRecipes(COKER, cokerRecipes);
        List<RecipeHolder<CombinationOvenRecipe>> combinationOvenRecipes = new java.util.ArrayList<>(minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.COMBINATION_OVEN.get()));
        combinationOvenRecipes.addAll(CelestialBedrockOreProcessing.combinationJeiRecipes());
        registration.addRecipes(COMBINATION_OVEN, combinationOvenRecipes);
        List<RecipeHolder<RotaryFurnaceRecipe>> rotaryFurnaceRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ROTARY_FURNACE.get());
        registration.addRecipes(ROTARY_FURNACE, rotaryFurnaceRecipes);
        List<RecipeHolder<ArcFurnaceRecipe>> arcFurnaceRecipes = ArcFurnaceJeiRecipes.appendDynamic(
                minecraft.level.getRecipeManager(),
                minecraft.level.registryAccess(),
                minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.ARC_FURNACE.get())
        );
        arcFurnaceRecipes.addAll(CelestialBedrockOreProcessing.arcJeiRecipes());
        registration.addRecipes(ARC_FURNACE_SOLID, arcFurnaceRecipes.stream()
                .filter(holder -> holder.value().hasSolidOutput()).toList());
        registration.addRecipes(ARC_FURNACE_LIQUID, arcFurnaceRecipes.stream()
                .filter(holder -> holder.value().hasLiquidOutput()).toList());
        List<RecipeHolder<SolidificationRecipe>> solidificationRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.SOLIDIFICATION.get());
        registration.addRecipes(SOLIDIFICATION, solidificationRecipes);
        List<RecipeHolder<LiquefactionRecipe>> liquefactionRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.LIQUEFACTION.get());
        registration.addRecipes(LIQUEFACTION, liquefactionRecipes);
        List<RecipeHolder<FractionTowerRecipe>> fractionTowerRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.FRACTION_TOWER.get());
        registration.addRecipes(FRACTION_TOWER, fractionTowerRecipes);
        List<RecipeHolder<CrackingRecipe>> crackingRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.CRACKING.get());
        registration.addRecipes(CRACKING, crackingRecipes);
        registration.addRecipes(RADIOLYSIS, RadiolysisJeiRecipe.createAll(minecraft.level.getRecipeManager()));
        List<RecipeHolder<ReformingRecipe>> reformingRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.REFORMING.get());
        registration.addRecipes(REFORMING, reformingRecipes);
        List<RecipeHolder<HydrotreatingRecipe>> hydrotreatingRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.HYDROTREATING.get());
        registration.addRecipes(HYDROTREATING, hydrotreatingRecipes);
        List<RecipeHolder<AlkylationRecipe>> alkylationRecipes = minecraft.level.getRecipeManager()
                .getAllRecipesFor(HbmRecipeTypes.ALKYLATION.get());
        registration.addRecipes(ALKYLATION, alkylationRecipes);
        List<RecipeHolder<BlastFurnaceRecipe>> blastFurnaceRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.BLAST_FURNACE.get()).stream()
                .filter(holder -> !holder.value().hidden())
                .toList();
        registration.addRecipes(BLAST_FURNACE, blastFurnaceRecipes);
        List<RecipeHolder<BlastFurnaceFuelRecipe>> blastFurnaceFuelRecipes = minecraft.level.getRecipeManager().getAllRecipesFor(HbmRecipeTypes.BLAST_FURNACE_FUEL.get());
        registration.addRecipes(BLAST_FURNACE_FUEL, blastFurnaceFuelRecipes);
        registration.addRecipes(CRUCIBLE_CASTING, FoundryCastingJeiRecipe.createAll());
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addRecipeClickArea(IronFurnaceScreen.class, 52, 36, 70, 5, RecipeTypes.SMELTING);
        registration.addRecipeClickArea(ArcWelderScreen.class, 72, 28, 33, 14, ARC_WELDER);
        registration.addRecipeClickArea(ArcFurnaceScreen.class, 7, 17, 18, 18, ARC_FURNACE_SOLID, ARC_FURNACE_LIQUID);
        registration.addRecipeClickArea(CompressorScreen.class, 42, 26, 55, 17, COMPRESSOR);
        registration.addRecipeClickArea(CustomMachineScreen.class, 66, 35, 42, 24, CUSTOM_MACHINE);
        registration.addRecipeClickArea(MixerScreen.class, 62, 36, 53, 44, MIXER);
        registration.addRecipeClickArea(AmmoPressScreen.class, 116, 18, 54, 72, AMMO_PRESS);
        registration.addRecipeClickArea(PyroOvenScreen.class, 57, 47, 27, 12, PYRO_OVEN);
        registration.addRecipeClickArea(CyclotronScreen.class, 48, 27, 34, 34, CYCLOTRON);
        registration.addRecipeClickArea(ExposureChamberScreen.class, 36, 39, 42, 10, EXPOSURE_CHAMBER);
        registration.addRecipeClickArea(ParticleAcceleratorScreen.class, 62, 18, 36, 45, PARTICLE_ACCELERATOR);
        registration.addRecipeClickArea(PrecisionAssemblerScreen.class, 62, 126, 70, 16, PRECISION_ASSEMBLER);
        registration.addRecipeClickArea(HydrotreaterScreen.class, 35, 18, 124, 52, HYDROTREATING);
        registration.addRecipeClickArea(SteelFurnaceScreen.class, 54, 18, 68, 5, RecipeTypes.SMELTING);
        registration.addRecipeClickArea(SteelFurnaceScreen.class, 54, 36, 68, 5, RecipeTypes.SMELTING);
        registration.addRecipeClickArea(SteelFurnaceScreen.class, 54, 54, 68, 5, RecipeTypes.SMELTING);
        registration.addRecipeClickArea(RockMillScreen.class, 62, 90, 70, 16, ROCK_MILL);
        registration.addRecipeClickArea(SupercomputerScreen.class, 62, 81, 70, 16, SUPERCOMPUTER);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SHREDDER.get(), SHREDDER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SAWMILL.get(), SAWMILL);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ASSEMBLY_MACHINE.get(), ASSEMBLY_MACHINE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ASSEMBLY_FACTORY.get(), ASSEMBLY_MACHINE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_TACZ_AMMO_ASSEMBLER.get(), TACZ_AMMO_ASSEMBLER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_PRECASS.get(), PRECISION_ASSEMBLER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CHEMICAL_PLANT.get(), CHEMICAL_PLANT);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CHEMICAL_FACTORY.get(), CHEMICAL_PLANT);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SOLDERING_STATION.get(), SOLDERING_STATION);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ARC_WELDER.get(), ARC_WELDER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_COMPRESSOR.get(), COMPRESSOR);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_COMPRESSOR_COMPACT.get(), COMPRESSOR);
        registration.addRecipeCatalyst(HbmBlocks.CUSTOM_MACHINE.get(), CUSTOM_MACHINE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_RADIOLYSIS.get(), RADIOLYSIS);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_MIXER.get(), MIXER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_MILK_REFORMER.get(), MILK_REFORMER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_AMMO_PRESS.get(), AMMO_PRESS);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CRYSTALLIZER.get(), CRYSTALLIZER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CYCLOTRON.get(), CYCLOTRON);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_EXPOSURE_CHAMBER.get(), EXPOSURE_CHAMBER);
        registration.addRecipeCatalyst(HbmBlocks.PA_DETECTOR.get(), PARTICLE_ACCELERATOR);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SILEX.get(), SILEX);
        addOptionalItemCatalyst(registration, "laser_crystal_co2", SILEX_IR);
        addOptionalItemCatalyst(registration, "laser_crystal_bismuth", SILEX_VISIBLE);
        addOptionalItemCatalyst(registration, "laser_crystal_cmb", SILEX_UV);
        addOptionalItemCatalyst(registration, "laser_crystal_bale", SILEX_GAMMA);
        addOptionalItemCatalyst(registration, "laser_crystal_digamma", SILEX_DIGAMMA);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ELECTROLYSER.get(), ELECTROLYZER_FLUID);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ELECTROLYSER.get(), ELECTROLYZER_METAL);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_PRESS.get(), PRESS);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_EPRESS.get(), PRESS);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_PYROOVEN.get(), PYRO_OVEN);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CENTRIFUGE.get(), CENTRIFUGE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_GASCENT.get(), GAS_CENTRIFUGE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_REACTOR_BREEDING.get(), BREEDER_REACTOR);
        registration.addRecipeCatalyst(HbmBlocks.PWR_CONTROLLER.get(), PWR);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_WASTE_DRUM.get(), FUEL_POOL);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_STORAGE_DRUM.get(), STORAGE_DRUM);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_BOILER.get(), BOILING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_INDUSTRIAL_BOILER.get(), BOILING);
        registration.addRecipeCatalyst(HbmItems.TANK_STEEL.get(), LEGACY_FLUID_CONTAINER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ORE_SLOPPER.get(), ORE_SLOPPER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ROCKMILL.get(), ROCK_MILL);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SUPERCOMPUTER.get(), SUPERCOMPUTER);
        registration.addRecipeCatalyst(HbmItems.SATELLITE_SCIENCE_ASSEMBLER.get(), SPACE_ASSEMBLER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_PUREX.get(), PUREX);
        registration.addRecipeCatalyst(HbmBlocks.FUSION_TORUS.get(), FUSION);
        registration.addRecipeCatalyst(HbmBlocks.FUSION_PLASMA_FORGE.get(), PLASMA_FORGE);
        registration.addRecipeCatalyst(HbmBlocks.FUSION_BREEDER.get(), FUSION_BREEDER_FLUID);
        registration.addRecipeCatalyst(HbmBlocks.FUSION_BREEDER.get(), FUSION_BREEDER_ITEM);
        registration.addRecipeCatalyst(HbmBlocks.FUSION_BREEDER.get(), RBMK_OUTGASSER);
        registration.addRecipeCatalyst(HbmBlocks.RBMK_OUTGASSER.get(), RBMK_OUTGASSER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CRUCIBLE.get(), CRUCIBLE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CRUCIBLE.get(), FOUNDRY_SMELTING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_REFINERY.get(), REFINERY);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_VACUUM_DISTILL.get(), VACUUM_DISTILL);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_COKER.get(), COKER);
        registration.addRecipeCatalyst(HbmBlocks.FURNACE_COMBINATION.get(), COMBINATION_OVEN);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ROTARY_FURNACE.get(), ROTARY_FURNACE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ARC_FURNACE.get(), ARC_FURNACE_SOLID);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ARC_FURNACE.get(), ARC_FURNACE_LIQUID);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_SOLIDIFIER.get(), SOLIDIFICATION);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_LIQUEFACTOR.get(), LIQUEFACTION);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_FRACTION_TOWER.get(), FRACTION_TOWER);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CATALYTIC_CRACKER.get(), CRACKING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_CATALYTIC_REFORMER.get(), REFORMING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_HYDROTREATER.get(), HYDROTREATING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ALKYLATION.get(), ALKYLATION);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_BLAST_FURNACE.get(), BLAST_FURNACE);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_BLAST_FURNACE.get(), BLAST_FURNACE_FUEL);
        registration.addRecipeCatalyst(HbmBlocks.FURNACE_IRON.get(), RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(HbmBlocks.FURNACE_STEEL.get(), RecipeTypes.SMELTING);
        registration.addRecipeCatalyst(HbmBlocks.FOUNDRY_MOLD.get(), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(HbmBlocks.FOUNDRY_BASIN.get(), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_STRAND_CASTER.get(), CRUCIBLE_CASTING);
        registration.addRecipeCatalyst(HbmBlocks.MACHINE_ARMOR_TABLE.get(), ARMOR_TABLE);
        registration.addRecipeCatalyst(HbmBlocks.WATZ.get(), WATZ);
        registration.addRecipeCatalyst(HbmBlocks.WATZ.get(), WATZ_CONSTRUCTION);
        registration.addRecipeCatalyst(HbmBlocks.STRUCT_WATZ_CORE.get(), WATZ_CONSTRUCTION);
        registration.addRecipeCatalyst(HbmItems.BOLTGUN.get(), WATZ_CONSTRUCTION);
        registration.addRecipeCatalyst(HbmBlocks.ICF.get(), ICF_WORK);
        registration.addRecipeCatalyst(HbmBlocks.STRUCT_ICF_CORE.get(), ICF_CONSTRUCTION);
        for (var component : List.of(
                HbmBlocks.ICF_COMPONENT_SCAFFOLD,
                HbmBlocks.ICF_COMPONENT_VESSEL,
                HbmBlocks.ICF_COMPONENT_VESSEL_WELDED,
                HbmBlocks.ICF_COMPONENT_STRUCTURE,
                HbmBlocks.ICF_COMPONENT_STRUCTURE_BOLTED)) {
            registration.addRecipeCatalyst(component.get(), ICF_CONSTRUCTION, ICF_TOOLING);
        }
        registration.addRecipeCatalyst(HbmItems.BLOWTORCH.get(), ICF_CONSTRUCTION, ICF_TOOLING);
        registration.addRecipeCatalyst(HbmItems.BOLTGUN.get(), ICF_CONSTRUCTION, ICF_TOOLING);
        for (var anvil : HbmBlocks.ANVIL_BLOCKS) {
            registration.addRecipeCatalyst(anvil.get(), ANVIL_CONSTRUCTION);
            registration.addRecipeCatalyst(anvil.get(), ANVIL_SMITHING);
        }
    }

    private static List<RecipeHolder<SilexRecipe>> filterSilex(List<RecipeHolder<SilexRecipe>> recipes, Wavelength wavelength) {
        return recipes.stream()
                .filter(holder -> holder.value().wavelength() == wavelength)
                .toList();
    }

    private static void addOptionalItemCatalyst(IRecipeCatalystRegistration registration, String itemId, RecipeType<RecipeHolder<SilexRecipe>> recipeType) {
        BuiltInRegistries.ITEM.getOptional(ReinhardtsHBM.id(itemId))
                .ifPresent(item -> registration.addRecipeCatalyst(new ItemStack(item), recipeType));
    }
}
