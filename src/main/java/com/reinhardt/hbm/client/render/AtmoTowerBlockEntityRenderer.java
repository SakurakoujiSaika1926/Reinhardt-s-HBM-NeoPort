package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.block.AtmoTowerBlock;
import com.reinhardt.hbm.blockentity.AtmoTowerBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Dedicated renderer for the legacy Atmospheric Liquefaction Tower model. */
public final class AtmoTowerBlockEntityRenderer implements LongRangeBlockEntityRenderer<AtmoTowerBlockEntity> {
    private static final ModelResourceLocation TOWER = MachineModelRenderer.standalone("block/machine_atmo_tower_world");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public AtmoTowerBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(TOWER);
    }

    @Override
    public void render(AtmoTowerBlockEntity tower, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = tower.getBlockState();
        if (!state.hasProperty(AtmoTowerBlock.FACING)) {
            return;
        }
        poseStack.pushPose();
        AtmosphericCompressorBlockEntityRenderer.applyLegacyWorldPose(
                poseStack, state.getValue(AtmoTowerBlock.FACING));
        STATIC_MESHES.render(TOWER, poseStack, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AtmoTowerBlockEntity tower) {
        // Inherited unchanged from TileEntityDeuteriumTower in 1.7.10.
        return new AABB(tower.getBlockPos().getX() - 1.0D, tower.getBlockPos().getY(),
                tower.getBlockPos().getZ() - 1.0D, tower.getBlockPos().getX() + 2.0D,
                tower.getBlockPos().getY() + 10.0D, tower.getBlockPos().getZ() + 2.0D);
    }
}
