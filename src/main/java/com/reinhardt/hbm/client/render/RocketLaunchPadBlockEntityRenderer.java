package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import com.reinhardt.hbm.item.RideableRocketData;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Exact group, orientation, and dynamic-tower port of the old rocket-pad TESR. */
public final class RocketLaunchPadBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<RocketLaunchPadBlockEntity> {
    private static final ResourceLocation OBJ = ReinhardtsHBM.id("models/obj/machine/rocket_pad.obj");
    private static final ResourceLocation BASE_TEXTURE = ReinhardtsHBM.id("textures/models/legacy/rocket_pad.png");
    private static final ResourceLocation SUPPORT_TEXTURE = ReinhardtsHBM.id("textures/models/legacy/rocket_pad_support.png");
    private static final EntityObjMesh MODEL = EntityObjMesh.load(OBJ);
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public RocketLaunchPadBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(RocketLaunchPadBlockEntity pad, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = pad.getBlockState().getValue(LargeMachineBlock.FACING);
        // The controller sits inside invisible, light-blocking footprint cells.
        // Sample the open rocket channel above that footprint so the full-height
        // legacy OBJ receives the actual world light rather than the buried core's.
        int structureLight = pad.getLevel() == null ? packedLight
                : LevelRenderer.getLightColor(pad.getLevel(), pad.getBlockPos().above(3));
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(legacyRotation(facing)));

        MODEL.renderCachedGroup(STATIC_MESHES, "Base", BASE_TEXTURE, pose,
                structureLight, packedOverlay, 0xFFFFFFFF);

        if (pad.canSeeSky() && pad.towerHeight() >= 8) {
            MODEL.renderCachedGroup(STATIC_MESHES, "Tower_Base", SUPPORT_TEXTURE, pose,
                    structureLight, packedOverlay, 0xFFFFFFFF);
            for (int y = 8; y < pad.towerHeight() - 2; y += 3) {
                MODEL.renderCachedGroup(STATIC_MESHES, "Tower_Segment", SUPPORT_TEXTURE, pose,
                        structureLight, packedOverlay, 0xFFFFFFFF);
                pose.translate(0.0D, 3.0D, 0.0D);
            }
            pose.translate(0.0D, -3.0D, 0.0D);
            for (int y = 0; y < (pad.towerHeight() - 2) % 3; y++) {
                MODEL.renderCachedGroup(STATIC_MESHES, "Tower_Segment_Small", SUPPORT_TEXTURE, pose,
                        structureLight, packedOverlay, 0xFFFFFFFF);
                pose.translate(0.0D, 1.0D, 0.0D);
            }
            pose.translate(0.0D, -1.0D, 0.0D);
            MODEL.renderCachedGroup(STATIC_MESHES, "Tower_Cap", SUPPORT_TEXTURE, pose,
                    structureLight, packedOverlay, 0xFFFFFFFF);
        }

        RideableRocketData rocket = pad.rocketDataForRendering();
        if (rocket != null) {
            pose.pushPose();
            pose.translate(0.0D, 3.0D, 0.0D);
            MissileMultipartRenderer.renderRideableRocket(Blocks.IRON_BLOCK.defaultBlockState(), pose, buffers,
                    structureLight, OverlayTexture.NO_OVERLAY, rocket, false);
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(RocketLaunchPadBlockEntity pad) {
        var pos = pad.getBlockPos();
        double top = pos.getY() + Math.max(10.0D, pad.towerHeight() + 20.0D);
        return new AABB(pos.getX() - 7.0D, pos.getY(), pos.getZ() - 7.0D,
                pos.getX() + 8.0D, top, pos.getZ() + 8.0D);
    }

    private static float legacyRotation(Direction facing) {
        return switch (facing) {
            case EAST -> 0.0F;
            case NORTH -> 90.0F;
            case WEST -> 180.0F;
            case SOUTH -> 270.0F;
            case UP, DOWN -> throw new IllegalStateException("Rocket launch pad facing is vertical");
        };
    }
}
