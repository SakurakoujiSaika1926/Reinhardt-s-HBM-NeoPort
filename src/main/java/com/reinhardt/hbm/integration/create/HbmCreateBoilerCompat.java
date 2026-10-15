package com.reinhardt.hbm.integration.create;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.HeaterBlockEntity;
import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.simibubi.create.api.boiler.BoilerHeater;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Registers actively producing HBM heaters as dynamic Create boiler heaters. */
public final class HbmCreateBoilerCompat {
    private static boolean installed;
    /**
     * Large HBM heaters reserve the cell directly above their controller with
     * a machine dummy.  Create samples that cell beneath a boiler, rather than
     * the controller two blocks below it.  Only this exact centre-top proxy is
     * allowed to forward heat: the eight surrounding footprint proxies must
     * remain cold or a 3x3 heater would contribute nine times its heat.
     */
    private static final BlockPos CENTER_TOP_PROXY_TO_CORE = new BlockPos(0, -1, 0);

    private HbmCreateBoilerCompat() {
    }

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;

        BoilerHeater.REGISTRY.register(HbmBlocks.HEATER_FIREBOX.get(), HbmCreateBoilerCompat::getHeat);
        BoilerHeater.REGISTRY.register(HbmBlocks.HEATER_OVEN.get(), HbmCreateBoilerCompat::getHeat);
        BoilerHeater.REGISTRY.register(HbmBlocks.HEATER_OILBURNER.get(), HbmCreateBoilerCompat::getHeat);
        BoilerHeater.REGISTRY.register(HbmBlocks.HEATER_ELECTRIC.get(), HbmCreateBoilerCompat::getHeat);
        BoilerHeater.REGISTRY.register(HbmBlocks.HEATER_HEATEX.get(), HbmCreateBoilerCompat::getHeat);
        BoilerHeater.REGISTRY.register(HbmBlocks.MACHINE_DUMMY.get(), HbmCreateBoilerCompat::getProxyHeat);

        HbmCreateBoilerHeatHooks.install(
                HbmCreateBoilerCompat::consumeForAttachedBoiler,
                HbmCreateBoilerCompat::refreshAttachedBoiler
        );
        ReinhardtsHBM.LOGGER.info("Installed Create boiler heating compatibility for HBM heaters");
    }

    private static float getHeat(Level level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof HeaterBlockEntity heater)) {
            return BoilerHeater.NO_HEAT;
        }
        return heater.createBoilerHeatLevel();
    }

    private static float getProxyHeat(Level level, BlockPos pos, BlockState state) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (!(blockEntity instanceof MachineDummyBlockEntity dummy)
                || !CENTER_TOP_PROXY_TO_CORE.equals(dummy.getCoreOffset())
                || !(dummy.core() instanceof HeaterBlockEntity heater)) {
            return BoilerHeater.NO_HEAT;
        }
        return heater.createBoilerHeatLevel();
    }

    private static int consumeForAttachedBoiler(HeaterBlockEntity heater) {
        Level level = heater.getLevel();
        if (level == null || level.isClientSide) {
            return 0;
        }

        BlockEntity blockEntity = attachedTank(level, heater);
        if (!(blockEntity instanceof FluidTankBlockEntity tank)) {
            return 0;
        }
        FluidTankBlockEntity controller = tank.getControllerBE();
        if (controller == null || controller.boiler.attachedEngines <= 0) {
            return 0;
        }
        if (controller.boiler.getMaxHeatLevelForBoilerSize(controller.getTotalTankSize()) <= 0
                || controller.boiler.getMaxHeatLevelForWaterSupply() <= 0) {
            return 0;
        }

        return heater.createBoilerThermalOutput();
    }

    private static void refreshAttachedBoiler(HeaterBlockEntity heater) {
        Level level = heater.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        BlockPos tankPos = attachedTankPos(level, heater);
        FluidTankBlock.updateBoilerState(level.getBlockState(tankPos), level, tankPos);
    }

    private static BlockEntity attachedTank(Level level, HeaterBlockEntity heater) {
        return level.getBlockEntity(attachedTankPos(level, heater));
    }

    private static BlockPos attachedTankPos(Level level, HeaterBlockEntity heater) {
        BlockPos directAbove = heater.getBlockPos().above();
        BlockEntity blockEntity = level.getBlockEntity(directAbove);
        if (blockEntity instanceof MachineDummyBlockEntity dummy
                && heater.getBlockPos().equals(dummy.getCorePos())
                && CENTER_TOP_PROXY_TO_CORE.equals(dummy.getCoreOffset())) {
            return directAbove.above();
        }
        return directAbove;
    }
}
