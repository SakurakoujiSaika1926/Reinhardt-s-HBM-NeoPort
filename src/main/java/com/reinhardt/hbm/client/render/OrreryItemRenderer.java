package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Exact ItemRenderBase transform plus RenderOrrery's Kerbol-only inventory view. */
public final class OrreryItemRenderer extends BlockEntityWithoutLevelRenderer {
    public OrreryItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        if (context == ItemDisplayContext.GUI) {
            // ItemRenderBase#renderItem INVENTORY.
            poseStack.mulPose(Axis.XP.rotationDegrees(30.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(225.0F));
            poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
            poseStack.translate(0.0F, 11.3F, -11.3F);
            // RenderOrrery#getRenderer#renderInventory.
            poseStack.translate(0.0F, 3.0F, 0.0F);
            poseStack.scale(6.0F, 6.0F, 6.0F);
        } else {
            if (context == ItemDisplayContext.GROUND) {
                poseStack.scale(1.5F, 1.5F, 1.5F);
            } else {
                poseStack.translate(0.5F, 0.25F, 0.0F);
            }
            poseStack.scale(0.25F, 0.25F, 0.25F);
            // Old ItemRenderBase rotates every non-EQUIPPED context.
            if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                    && context != ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            }
        }
        OrreryBlockEntityRenderer.renderTexturedCube(poseStack, bufferSource, packedLight, packedOverlay,
                OrreryBlockEntityRenderer.KERBOL, 0.375F, 0.625F);
        poseStack.popPose();
    }
}
