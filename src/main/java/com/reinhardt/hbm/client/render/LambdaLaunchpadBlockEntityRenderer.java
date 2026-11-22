package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LambdaLaunchpadBlock;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.LambdaLaunchpadBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** Dedicated grouped renderer; no generic machine rotation is used. */
public final class LambdaLaunchpadBlockEntityRenderer
        implements LongRangeBlockEntityRenderer<LambdaLaunchpadBlockEntity> {
    private static final ResourceLocation PAD_OBJ =
            ReinhardtsHBM.id("models/obj/machine/launchpad_lambda.obj");
    private static final ResourceLocation ROCKET_OBJ =
            ReinhardtsHBM.id("models/obj/entity/lambda_rocket.obj");
    private static final ResourceLocation PAD_TEXTURE =
            ReinhardtsHBM.id("textures/models/legacy/launchpad_lambda.png");
    private static final ResourceLocation ROCKET_TEXTURE =
            ReinhardtsHBM.id("textures/models/legacy/lambda_rocket.png");
    private static final EntityObjMesh PAD = EntityObjMesh.load(PAD_OBJ);
    private static final EntityObjMesh ROCKET = EntityObjMesh.load(ROCKET_OBJ);
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    public LambdaLaunchpadBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(LambdaLaunchpadBlockEntity launchpad, float partialTick, PoseStack pose,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        Direction facing = launchpad.getBlockState().getValue(LargeMachineBlock.FACING);
        float rotation = LambdaLaunchpadBlock.legacyRotation(facing);
        float doors = launchpad.renderPosition(LambdaLaunchpadBlockEntity.INDEX_DOORS, partialTick);
        float erector = launchpad.renderPosition(LambdaLaunchpadBlockEntity.INDEX_ERECTOR, partialTick) - 25.0F;
        float rotor = launchpad.renderPosition(LambdaLaunchpadBlockEntity.INDEX_ROTOR, partialTick);
        float clamps = launchpad.renderPosition(LambdaLaunchpadBlockEntity.INDEX_CLAMPS, partialTick);
        float pistons = launchpad.renderPosition(LambdaLaunchpadBlockEntity.INDEX_PISTONS, partialTick);
        boolean renderRocket = launchpad.erecting() || launchpad.erected();
        boolean rocketFixed = launchpad.erected();

        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(rotation));

        if (rocketFixed) {
            pose.pushPose();
            pose.translate(0.0D, 2.0D, 0.0D);
            pose.mulPose(Axis.YP.rotationDegrees(-rotation));
            ROCKET.renderCachedAll(STATIC_MESHES, ROCKET_TEXTURE, pose,
                    packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
            pose.popPose();
        }

        group("Silo", pose, packedLight, packedOverlay);
        pose.pushPose();
        pose.translate(0.0D, 0.0D, doors);
        group("DoorLeft", pose, packedLight, packedOverlay);
        pose.popPose();
        pose.pushPose();
        pose.translate(0.0D, 0.0D, -doors);
        group("DoorRight", pose, packedLight, packedOverlay);
        pose.popPose();

        pose.translate(0.0D, erector, 0.0D);
        group("Erector", pose, packedLight, packedOverlay);
        pose.translate(0.0D, 13.25D, 0.0D);
        pose.mulPose(Axis.XP.rotationDegrees(rotor));
        pose.translate(0.0D, -13.25D, 0.0D);
        group("Rotor", pose, packedLight, packedOverlay);

        renderClampPair(pose, packedLight, packedOverlay,
                3.5D, 19.75D, -clamps, pistons, "PivotUpper1", "ClampUpper1");
        renderClampPair(pose, packedLight, packedOverlay,
                3.5D, 6.75D, clamps, pistons, "PivotLower1", "ClampLower1");
        renderClampPair(pose, packedLight, packedOverlay,
                -3.5D, 19.75D, clamps, -pistons, "PivotUpper2", "ClampUpper2");
        renderClampPair(pose, packedLight, packedOverlay,
                -3.5D, 6.75D, -clamps, -pistons, "PivotLower2", "ClampLower2");

        if (renderRocket && !rocketFixed) {
            pose.translate(0.0D, 2.0D, 0.0D);
            pose.mulPose(Axis.YP.rotationDegrees(-rotation));
            ROCKET.renderCachedAll(STATIC_MESHES, ROCKET_TEXTURE, pose,
                    packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        }
        pose.popPose();
    }

    private static void renderClampPair(PoseStack pose, int light, int overlay,
                                        double pivotX, double pivotY, float rotation,
                                        float piston, String pivotGroup, String clampGroup) {
        pose.pushPose();
        pose.translate(pivotX, pivotY, 0.0D);
        pose.mulPose(Axis.ZP.rotationDegrees(rotation));
        pose.translate(-pivotX, -pivotY, 0.0D);
        group(pivotGroup, pose, light, overlay);
        pose.translate(piston, 0.0D, 0.0D);
        group(clampGroup, pose, light, overlay);
        pose.popPose();
    }

    private static void group(String group, PoseStack pose, int light, int overlay) {
        PAD.renderCachedGroup(STATIC_MESHES, group, PAD_TEXTURE, pose, light, overlay, 0xFFFFFFFF);
    }

    @Override
    public AABB getRenderBoundingBox(LambdaLaunchpadBlockEntity launchpad) {
        var pos = launchpad.getBlockPos();
        return new AABB(pos.getX() - 7.0D, pos.getY(), pos.getZ() - 7.0D,
                pos.getX() + 8.0D, pos.getY() + 30.0D, pos.getZ() + 8.0D);
    }
}
