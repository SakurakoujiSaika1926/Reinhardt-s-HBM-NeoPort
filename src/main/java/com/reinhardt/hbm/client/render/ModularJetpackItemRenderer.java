package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Renders the original multi-texture modular jetpack OBJ when held or shown as an item. */
public final class ModularJetpackItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final EntityObjMesh MODEL = EntityObjMesh.load(
            ReinhardtsHBM.id("models/obj/armor/jetpack_modular.obj")
    );
    private static final ResourceLocation BASE = texture("jetpack_base");
    private static final ResourceLocation TANK = texture("jetpack_tank");
    private static final ResourceLocation THRUSTER = texture("jetpack_thruster");
    private static final ResourceLocation WINGS = texture("jetpack_wings");

    public ModularJetpackItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyItemPose(context, poseStack);
        renderGroup("Base", BASE, poseStack, bufferSource, packedLight, packedOverlay);
        renderGroup("Tank", TANK, poseStack, bufferSource, packedLight, packedOverlay);
        renderGroup("Thrusters", THRUSTER, poseStack, bufferSource, packedLight, packedOverlay);
        renderGroup("WingLeft", WINGS, poseStack, bufferSource, packedLight, packedOverlay);
        renderGroup("WingRight", WINGS, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void applyItemPose(ItemDisplayContext context, PoseStack poseStack) {
        if (context == ItemDisplayContext.GUI) {
            // ItemRenderBase: inventory translation, -30/45 degree turn,
            // inversion, then JetpackModular's additional (5, -12, 0) offset.
            poseStack.translate(8.0F / 16.0F, 10.0F / 16.0F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-30.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
            poseStack.scale(-1.0F / 16.0F, -1.0F / 16.0F, -1.0F / 16.0F);
            poseStack.translate(5.0F, -12.0F, 0.0F);
            return;
        }

        boolean entityItem = context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED;
        if (entityItem) {
            poseStack.scale(1.5F, 1.5F, 1.5F);
        } else {
            poseStack.translate(0.5F, 0.25F, 0.0F);
        }

        poseStack.scale(0.25F, 0.25F, 0.25F);
        boolean equippedThirdPerson = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (!equippedThirdPerson) {
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
        // ModelRendererObj receives raw pixel-space OBJ vertices; these two
        // quarter scales reproduce the old ItemRenderBase + renderNonInv pose.
        poseStack.scale(0.25F, 0.25F, 0.25F);
        poseStack.translate(0.0F, -12.0F, 5.0F);
    }

    private static void renderGroup(String group, ResourceLocation texture, PoseStack poseStack,
                                    MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        MODEL.renderGroup(group, poseStack, bufferSource.getBuffer(RenderType.entityCutoutNoCull(texture)),
                packedLight, packedOverlay, 0xFFFFFFFF);
    }

    private static ResourceLocation texture(String name) {
        return ReinhardtsHBM.id("textures/models/jetpack/" + name + ".png");
    }
}
