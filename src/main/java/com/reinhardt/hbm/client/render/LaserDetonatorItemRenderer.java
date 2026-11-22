package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.Random;

/** Modern rendering of the updated 1.7.10 laser detonator OBJ and its animated beam. */
public final class LaserDetonatorItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ModelResourceLocation MAIN = MachineModelRenderer.standalone("weapons/detonator_laser");
    private static final ModelResourceLocation LIGHTS = MachineModelRenderer.standalone("weapons/detonator_laser_lights");

    public LaserDetonatorItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(MAIN);
        event.register(LIGHTS);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyLegacyTransform(context, poseStack);

        var state = Blocks.IRON_BLOCK.defaultBlockState();
        BakedModel mainModel = MachineModelRenderer.model(MAIN);
        MachineModelRenderer.renderUnculled(mainModel, poseStack, bufferSource, state, packedLight, packedOverlay);

        BakedModel lightModel = MachineModelRenderer.model(LIGHTS);
        MachineModelRenderer.renderUnculledTinted(lightModel, poseStack, bufferSource, state,
                LightTexture.FULL_BRIGHT, packedOverlay, 0xFFFF0000);
        renderLaserBeam(poseStack, bufferSource);
        renderScreenText(poseStack, bufferSource);
        poseStack.popPose();
    }

    private static void applyLegacyTransform(ItemDisplayContext context, PoseStack poseStack) {
        switch (context) {
            case GUI -> {
                poseStack.scale(3.5F, 3.5F, -3.5F);
                poseStack.translate(1.5F, 2.75F, 0.0F);
                poseStack.mulPose(Axis.XP.rotationDegrees(180.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-45.0F));
            }
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND -> {
                poseStack.scale(0.25F, 0.25F, 0.25F);
                poseStack.mulPose(Axis.YP.rotationDegrees(80.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-20.0F));
                poseStack.translate(1.0F, 0.5F, 3.0F);
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                poseStack.scale(-0.125F, -0.125F, -0.125F);
                poseStack.mulPose(Axis.YP.rotationDegrees(85.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(145.0F));
                poseStack.translate(-0.5F, -1.0F, 6.5F);
            }
            case GROUND -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
                poseStack.scale(0.25F, 0.25F, 0.25F);
            }
            case FIXED, HEAD, NONE -> {
                poseStack.scale(0.125F, 0.125F, 0.125F);
                poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
            }
        }
    }

    private static void renderLaserBeam(PoseStack poseStack, MultiBufferSource bufferSource) {
        poseStack.pushPose();
        float pixel = 1.0F / 16.0F;
        poseStack.translate(0.5626F, pixel * 18.0F, -pixel * 14.0F);

        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lightning());
        PoseStack.Pose pose = poseStack.last();
        int segments = 32;
        double width = pixel * 8.0D;
        double segmentLength = width / segments;
        double time = System.currentTimeMillis() / -100.0D;
        double amplitude = 0.075D;

        for (int index = 0; index < segments; index++) {
            double startWave = Math.sin(index * 0.5D + time) * amplitude;
            double endWave = Math.sin((index + 1) * 0.5D + time) * amplitude;
            double startZ = segmentLength * index;
            double endZ = segmentLength * (index + 1);
            beamVertex(consumer, pose, 0.0F, (float) (-pixel * 0.25D + endWave), (float) endZ);
            beamVertex(consumer, pose, 0.0F, (float) (pixel * 0.25D + endWave), (float) endZ);
            beamVertex(consumer, pose, 0.0F, (float) (pixel * 0.25D + startWave), (float) startZ);
            beamVertex(consumer, pose, 0.0F, (float) (-pixel * 0.25D + startWave), (float) startZ);
        }

        poseStack.popPose();
    }

    private static void beamVertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z) {
        consumer.addVertex(pose, x, y, z)
                .setColor(255, 255, 0, 255)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 1.0F, 0.0F, 0.0F);
    }

    private static void renderScreenText(PoseStack poseStack, MultiBufferSource bufferSource) {
        Font font = Minecraft.getInstance().font;
        Random random = new Random(System.currentTimeMillis() / 500L);
        poseStack.pushPose();
        poseStack.translate(0.5625F, 1.3125F, 0.875F);
        poseStack.scale(0.01F, -0.01F, 0.01F);
        poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        poseStack.translate(3.0F, -2.0F, 0.2F);
        for (int row = 0; row < 3; row++) {
            String digits = Integer.toString(random.nextInt(900_000) + 100_000);
            font.drawInBatch(Component.literal(digits), 0.0F, 0.0F, 0xFFFF0000,
                    false, poseStack.last().pose(), bufferSource, Font.DisplayMode.NORMAL,
                    0, LightTexture.FULL_BRIGHT);
            poseStack.translate(0.0F, 12.5F, 0.0F);
        }
        poseStack.popPose();
    }
}
