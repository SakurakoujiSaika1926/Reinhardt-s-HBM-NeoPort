package com.reinhardt.hbm.network;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class HbmNetwork {
    private HbmNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(AnnihilatorControlPayload.TYPE, AnnihilatorControlPayload.STREAM_CODEC, AnnihilatorControlPayload::handle);
        registrar.playToServer(SetFluidIdentifierPayload.TYPE, SetFluidIdentifierPayload.STREAM_CODEC, SetFluidIdentifierPayload::handle);
        registrar.playToServer(SetFluidIdentifierBookmarksPayload.TYPE, SetFluidIdentifierBookmarksPayload.STREAM_CODEC, SetFluidIdentifierBookmarksPayload::handle);
        registrar.playToServer(SettingsToolKeysPayload.TYPE, SettingsToolKeysPayload.STREAM_CODEC, SettingsToolKeysPayload::handle);
        registrar.playToServer(LegacyDuckPayload.TYPE, LegacyDuckPayload.STREAM_CODEC, LegacyDuckPayload::handle);
        registrar.playToServer(ToggleMagnetPayload.TYPE, ToggleMagnetPayload.STREAM_CODEC, ToggleMagnetPayload::handle);
        registrar.playToServer(JetpackControlPayload.TYPE, JetpackControlPayload.STREAM_CODEC, JetpackControlPayload::handle);
        registrar.playToServer(ArmorDashPayload.TYPE, ArmorDashPayload.STREAM_CODEC, ArmorDashPayload::handle);
        registrar.playToServer(ToggleHeaterPayload.TYPE, ToggleHeaterPayload.STREAM_CODEC, ToggleHeaterPayload::handle);
        registrar.playToServer(OilburnerRatePayload.TYPE, OilburnerRatePayload.STREAM_CODEC,
                OilburnerRatePayload::handle);
        registrar.playToServer(FluidPumpControlPayload.TYPE, FluidPumpControlPayload.STREAM_CODEC,
                FluidPumpControlPayload::handle);
        registrar.playToServer(HeatExchangerControlPayload.TYPE, HeatExchangerControlPayload.STREAM_CODEC, HeatExchangerControlPayload::handle);
        registrar.playToServer(GasTurbineControlPayload.TYPE, GasTurbineControlPayload.STREAM_CODEC, GasTurbineControlPayload::handle);
        registrar.playToServer(WoodBurnerControlPayload.TYPE, WoodBurnerControlPayload.STREAM_CODEC, WoodBurnerControlPayload::handle);
        registrar.playToServer(MicrowaveControlPayload.TYPE, MicrowaveControlPayload.STREAM_CODEC, MicrowaveControlPayload::handle);
        registrar.playToServer(LambdaLaunchpadControlPayload.TYPE, LambdaLaunchpadControlPayload.STREAM_CODEC, LambdaLaunchpadControlPayload::handle);
        registrar.playToServer(SoyuzLaunchpadControlPayload.TYPE, SoyuzLaunchpadControlPayload.STREAM_CODEC, SoyuzLaunchpadControlPayload::handle);
        registrar.playToServer(CompressorControlPayload.TYPE, CompressorControlPayload.STREAM_CODEC, CompressorControlPayload::handle);
        registrar.playToServer(FunnelControlPayload.TYPE, FunnelControlPayload.STREAM_CODEC, FunnelControlPayload::handle);
        registrar.playToServer(MissileAssemblyControlPayload.TYPE, MissileAssemblyControlPayload.STREAM_CODEC, MissileAssemblyControlPayload::handle);
        registrar.playToServer(RocketAssemblyControlPayload.TYPE, RocketAssemblyControlPayload.STREAM_CODEC, RocketAssemblyControlPayload::handle);
        registrar.playToServer(RocketLaunchPadControlPayload.TYPE, RocketLaunchPadControlPayload.STREAM_CODEC, RocketLaunchPadControlPayload::handle);
        registrar.playToServer(OrbitalStationLauncherControlPayload.TYPE, OrbitalStationLauncherControlPayload.STREAM_CODEC, OrbitalStationLauncherControlPayload::handle);
        registrar.playToServer(OrbitalStationComputerControlPayload.TYPE, OrbitalStationComputerControlPayload.STREAM_CODEC, OrbitalStationComputerControlPayload::handle);
        registrar.playToServer(RadarControlPayload.TYPE, RadarControlPayload.STREAM_CODEC, RadarControlPayload::handle);
        registrar.playToServer(RadarCommandPayload.TYPE, RadarCommandPayload.STREAM_CODEC, RadarCommandPayload::handle);
        registrar.playToServer(FusionMachineControlPayload.TYPE, FusionMachineControlPayload.STREAM_CODEC, FusionMachineControlPayload::handle);
        registrar.playToServer(MixerControlPayload.TYPE, MixerControlPayload.STREAM_CODEC, MixerControlPayload::handle);
        registrar.playToServer(ResearchReactorControlPayload.TYPE, ResearchReactorControlPayload.STREAM_CODEC, ResearchReactorControlPayload::handle);
        registrar.playToServer(ReactorControlPayload.TYPE, ReactorControlPayload.STREAM_CODEC, ReactorControlPayload::handle);
        registrar.playToServer(RbmkConsoleControlPayload.TYPE, RbmkConsoleControlPayload.STREAM_CODEC, RbmkConsoleControlPayload::handle);
        registrar.playToServer(RbmkControlRodPayload.TYPE, RbmkControlRodPayload.STREAM_CODEC, RbmkControlRodPayload::handle);
        registrar.playToServer(RbmkAutoControlPayload.TYPE, RbmkAutoControlPayload.STREAM_CODEC, RbmkAutoControlPayload::handle);
        registrar.playToServer(RbmkCraneControlPayload.TYPE, RbmkCraneControlPayload.STREAM_CODEC, RbmkCraneControlPayload::handle);
        registrar.playToServer(ZirnoxControlPayload.TYPE, ZirnoxControlPayload.STREAM_CODEC, ZirnoxControlPayload::handle);
        registrar.playToServer(PwrControlPayload.TYPE, PwrControlPayload.STREAM_CODEC, PwrControlPayload::handle);
        registrar.playToServer(ParticleAcceleratorControlPayload.TYPE, ParticleAcceleratorControlPayload.STREAM_CODEC, ParticleAcceleratorControlPayload::handle);
        registrar.playToServer(BatteryReddControlPayload.TYPE, BatteryReddControlPayload.STREAM_CODEC, BatteryReddControlPayload::handle);
        registrar.playToServer(BatterySocketControlPayload.TYPE, BatterySocketControlPayload.STREAM_CODEC, BatterySocketControlPayload::handle);
        registrar.playToServer(NetworkSeparatorControlPayload.TYPE, NetworkSeparatorControlPayload.STREAM_CODEC,
                NetworkSeparatorControlPayload::handle);
        registrar.playToServer(DfcControlPayload.TYPE, DfcControlPayload.STREAM_CODEC, DfcControlPayload::handle);
        registrar.playToServer(TurretJeremyControlPayload.TYPE, TurretJeremyControlPayload.STREAM_CODEC, TurretJeremyControlPayload::handle);
        registrar.playToServer(TurretChekhovControlPayload.TYPE, TurretChekhovControlPayload.STREAM_CODEC, TurretChekhovControlPayload::handle);
        registrar.playToServer(LegacyTurretControlPayload.TYPE, LegacyTurretControlPayload.STREAM_CODEC, LegacyTurretControlPayload::handle);
        registrar.playToServer(WandConfigPayload.TYPE, WandConfigPayload.STREAM_CODEC, WandConfigPayload::handle);
        registrar.playToServer(SetRttyPagerChannelPayload.TYPE, SetRttyPagerChannelPayload.STREAM_CODEC, SetRttyPagerChannelPayload::handle);
        registrar.playToServer(SetRttyDesignatorChannelPayload.TYPE, SetRttyDesignatorChannelPayload.STREAM_CODEC, SetRttyDesignatorChannelPayload::handle);
        registrar.playToServer(RadioRecControlPayload.TYPE, RadioRecControlPayload.STREAM_CODEC, RadioRecControlPayload::handle);
        registrar.playToServer(RttyConfigPayload.TYPE, RttyConfigPayload.STREAM_CODEC, RttyConfigPayload::handle);
        registrar.playToServer(RttyRelayControlPayload.TYPE, RttyRelayControlPayload.STREAM_CODEC,
                RttyRelayControlPayload::handle);
        registrar.playToServer(RadioTelexControlPayload.TYPE, RadioTelexControlPayload.STREAM_CODEC, RadioTelexControlPayload::handle);
        registrar.playToServer(AutocalControlPayload.TYPE, AutocalControlPayload.STREAM_CODEC, AutocalControlPayload::handle);
        registrar.playToServer(BobmazonOrderPayload.TYPE, BobmazonOrderPayload.STREAM_CODEC, BobmazonOrderPayload::handle);
        registrar.playToServer(PortableCrateOpenPayload.TYPE, PortableCrateOpenPayload.STREAM_CODEC, PortableCrateOpenPayload::handle);
        registrar.playToServer(ManualDesignatorActionPayload.TYPE, ManualDesignatorActionPayload.STREAM_CODEC, ManualDesignatorActionPayload::handle);
        registrar.playToServer(SatellitePanelClickPayload.TYPE, SatellitePanelClickPayload.STREAM_CODEC, SatellitePanelClickPayload::handle);
        registrar.playToServer(SatelliteCoordinateActionPayload.TYPE, SatelliteCoordinateActionPayload.STREAM_CODEC, SatelliteCoordinateActionPayload::handle);
        registrar.playToServer(TeleLinkCoordinateActionPayload.TYPE, TeleLinkCoordinateActionPayload.STREAM_CODEC, TeleLinkCoordinateActionPayload::handle);
        registrar.playToServer(TransporterLinkerActionPayload.TYPE, TransporterLinkerActionPayload.STREAM_CODEC, TransporterLinkerActionPayload::handle);
        registrar.playToServer(TransporterRocketControlPayload.TYPE, TransporterRocketControlPayload.STREAM_CODEC, TransporterRocketControlPayload::handle);
        registrar.playToServer(SafeCircuitActionPayload.TYPE, SafeCircuitActionPayload.STREAM_CODEC, SafeCircuitActionPayload::handle);
        registrar.playToServer(DefuseInputPayload.TYPE, DefuseInputPayload.STREAM_CODEC, DefuseInputPayload::handle);
        registrar.playToClient(PlayerInformPayload.TYPE, PlayerInformPayload.STREAM_CODEC, PlayerInformPayload::handle);
        registrar.playToClient(SurveyMarkersPayload.TYPE, SurveyMarkersPayload.STREAM_CODEC, SurveyMarkersPayload::handle);
        registrar.playToClient(PollutionSyncPayload.TYPE, PollutionSyncPayload.STREAM_CODEC, PollutionSyncPayload::handle);
        registrar.playToClient(TomImpactSyncPayload.TYPE, TomImpactSyncPayload.STREAM_CODEC, TomImpactSyncPayload::handle);
        registrar.playToClient(BatteryReddSyncPayload.TYPE, BatteryReddSyncPayload.STREAM_CODEC, BatteryReddSyncPayload::handle);
        registrar.playToClient(ExplosionEffectPayload.TYPE, ExplosionEffectPayload.STREAM_CODEC, ExplosionEffectPayload::handle);
        registrar.playToClient(SmallExplosionEffectPayload.TYPE, SmallExplosionEffectPayload.STREAM_CODEC, SmallExplosionEffectPayload::handle);
        registrar.playToClient(TurretCasingEffectPayload.TYPE, TurretCasingEffectPayload.STREAM_CODEC, TurretCasingEffectPayload::handle);
        registrar.playToClient(TurretMuzzleFlashPayload.TYPE, TurretMuzzleFlashPayload.STREAM_CODEC, TurretMuzzleFlashPayload::handle);
        registrar.playToClient(MaxwellGibEffectPayload.TYPE, MaxwellGibEffectPayload.STREAM_CODEC, MaxwellGibEffectPayload::handle);
        registrar.playToClient(LandmineEffectPayload.TYPE, LandmineEffectPayload.STREAM_CODEC, LandmineEffectPayload::handle);
        registrar.playToClient(SirenSoundPayload.TYPE, SirenSoundPayload.STREAM_CODEC, SirenSoundPayload::handle);
        registrar.playToClient(PressAnimationPayload.TYPE, PressAnimationPayload.STREAM_CODEC, PressAnimationPayload::handle);
        registrar.playToClient(RbmkRenderSyncPayload.TYPE, RbmkRenderSyncPayload.STREAM_CODEC, RbmkRenderSyncPayload::handle);
        registrar.playToClient(SatellitePanelOpenPayload.TYPE, SatellitePanelOpenPayload.STREAM_CODEC, SatellitePanelOpenPayload::handle);
        registrar.playToClient(SatelliteCoordinateOpenPayload.TYPE, SatelliteCoordinateOpenPayload.STREAM_CODEC, SatelliteCoordinateOpenPayload::handle);
        registrar.playToClient(ManualDesignatorOpenPayload.TYPE, ManualDesignatorOpenPayload.STREAM_CODEC, ManualDesignatorOpenPayload::handle);
        registrar.playToClient(TeleLinkCoordinateOpenPayload.TYPE, TeleLinkCoordinateOpenPayload.STREAM_CODEC, TeleLinkCoordinateOpenPayload::handle);
        registrar.playToClient(TransporterLinkerOpenPayload.TYPE, TransporterLinkerOpenPayload.STREAM_CODEC, TransporterLinkerOpenPayload::handle);
        registrar.playToClient(PwrPrinterOpenPayload.TYPE, PwrPrinterOpenPayload.STREAM_CODEC, PwrPrinterOpenPayload::handle);
        registrar.playToClient(OrbitalStationGravityPayload.TYPE, OrbitalStationGravityPayload.STREAM_CODEC,
                OrbitalStationGravityPayload::handle);
    }
}
