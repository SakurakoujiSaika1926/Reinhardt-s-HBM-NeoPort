package com.reinhardt.hbm;

import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.config.HbmClientConfig;
import com.reinhardt.hbm.integration.create.HbmCreateAdditionCompat;
import com.reinhardt.hbm.integration.create.HbmCreateBoilerCompat;
import com.reinhardt.hbm.integration.create.HbmCreateMultiblockCompat;
import com.reinhardt.hbm.integration.createbigcannons.HbmCreateBigCannonsCompat;
import com.reinhardt.hbm.integration.immersiveengineering.HbmImmersiveEngineeringCompat;
import com.reinhardt.hbm.integration.curios.PortableCrateCuriosIntegration;
import com.reinhardt.hbm.item.LegacyItemComponents;
import com.reinhardt.hbm.handler.LegacyDispenserBehaviors;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmArmorMaterials;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmCreativeTabs;
import com.reinhardt.hbm.registry.HbmDataAttachments;
import com.reinhardt.hbm.registry.HbmEntityTypes;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmMenus;
import com.reinhardt.hbm.registry.HbmMobEffects;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.network.HbmNetwork;
import com.reinhardt.hbm.registry.HbmConditionSerializers;
import com.reinhardt.hbm.registry.HbmChunkTickets;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.registry.HbmWorldgenFeatures;
import com.reinhardt.hbm.registry.HbmWorldgenStructures;
import com.reinhardt.hbm.registry.HbmBiomeModifierSerializers;
import com.reinhardt.hbm.registry.LegacyHbmContent;
import com.reinhardt.hbm.registry.PortStatus;
import com.reinhardt.hbm.worldgen.structure.HbmLegacyScatterStructure;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ReinhardtsHBM.MOD_ID)
public class ReinhardtsHBM {
    public static final String MOD_ID = "reinhardtshbm";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public ReinhardtsHBM(IEventBus modEventBus) {
        modEventBus.addListener(HbmNetwork::register);
        modEventBus.addListener(HbmChunkTickets::register);
        modEventBus.addListener((FMLCommonSetupEvent event) ->
                event.enqueueWork(() -> {
                    HbmLegacyScatterStructure.validateTemplates();
                    LegacyDispenserBehaviors.register();
                }));
        if (ModList.get().isLoaded("create")) {
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(() -> {
                        HbmCreateMultiblockCompat.install();
                        HbmCreateBoilerCompat.install();
                    }));
        }
        if (ModList.get().isLoaded("createaddition")) {
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(HbmCreateAdditionCompat::applyMotorBalanceDefaults));
        }
        if (ModList.get().isLoaded("createbigcannons")) {
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(HbmCreateBigCannonsCompat::registerMustardGasFluidShellEffects));
        }
        if (ModList.get().isLoaded("immersiveengineering")) {
            modEventBus.addListener((FMLCommonSetupEvent event) ->
                    event.enqueueWork(HbmImmersiveEngineeringCompat::applyDieselGeneratorBalanceDefaults));
        }
        if (ModList.get().isLoaded("curios")) {
            PortableCrateCuriosIntegration.register();
        }
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.COMMON, HbmConfig.SPEC);
        ModLoadingContext.get().getActiveContainer().registerConfig(ModConfig.Type.CLIENT, HbmClientConfig.SPEC);

        HbmFluids.bootstrap();
        LegacyHbmContent.bootstrap();

        HbmArmorMaterials.register(modEventBus);
        HbmFluids.register(modEventBus);
        HbmItems.register(modEventBus);
        HbmBlocks.register(modEventBus);
        HbmBlockEntities.register(modEventBus);
        HbmMenus.register(modEventBus);
        HbmParticleTypes.register(modEventBus);
        HbmEntityTypes.register(modEventBus);
        HbmMobEffects.register(modEventBus);
        HbmRecipeTypes.register(modEventBus);
        LegacyItemComponents.register(modEventBus);
        HbmConditionSerializers.register(modEventBus);
        HbmSoundEvents.register(modEventBus);
        HbmWorldgenFeatures.register(modEventBus);
        HbmWorldgenStructures.register(modEventBus);
        HbmBiomeModifierSerializers.register(modEventBus);
        HbmCreativeTabs.register(modEventBus);
        HbmDataAttachments.register(modEventBus);

        PortStatus.logBootstrapSummary(LOGGER);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
