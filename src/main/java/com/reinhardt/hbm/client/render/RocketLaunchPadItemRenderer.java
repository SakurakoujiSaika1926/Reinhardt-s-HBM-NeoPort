package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** Literal OBJ-and-texture item port of {@code RenderLaunchPadRocket#getRenderer}. */
public final class RocketLaunchPadItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation OBJ = ReinhardtsHBM.id("models/obj/machine/rocket_pad.obj");
    private static final ResourceLocation BASE_TEXTURE = ReinhardtsHBM.id("textures/models/legacy/rocket_pad.png");
    private static final ResourceLocation SUPPORT_TEXTURE = ReinhardtsHBM.id("textures/models/legacy/rocket_pad_support.png");
    private static final EntityObjMesh MODEL = EntityObjMesh.load(OBJ);

    public RocketLaunchPadItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack pose,
                             MultiBufferSource buffers, int packedLight, int packedOverlay) {
        pose.pushPose();
        applyItemBase(context, pose);
        if (context == ItemDisplayContext.GUI) {
            pose.translate(0.0D, -2.0D, 0.0D);
            pose.scale(1.25F, 1.25F, 1.25F);
        }
        pose.scale(0.55F, 0.55F, 0.55F);

        VertexConsumer base = buffers.getBuffer(RenderType.entityCutoutNoCull(BASE_TEXTURE));
        MODEL.renderGroup("Base", pose, base, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        VertexConsumer support = buffers.getBuffer(RenderType.entityCutoutNoCull(SUPPORT_TEXTURE));
        MODEL.renderGroup("Tower_Base", pose, support, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        MODEL.renderGroup("Tower_Segment", pose, support, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        MODEL.renderGroup("Tower_Segment_Small", pose, support, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        MODEL.renderGroup("Tower_Cap", pose, support, packedLight, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF);
        pose.popPose();
    }

    private static void applyItemBase(ItemDisplayContext context, PoseStack pose) {
        if (context == ItemDisplayContext.GUI) {
            pose.mulPose(Axis.XP.rotationDegrees(30.0F));
            pose.mulPose(Axis.YP.rotationDegrees(225.0F));
            pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
            pose.translate(0.0F, 11.3F, -11.3F);
            return;
        }
        if (context == ItemDisplayContext.GROUND) {
            pose.scale(1.5F, 1.5F, 1.5F);
        } else {
            pose.translate(0.5D, 0.25D, 0.0D);
        }
        pose.scale(0.25F, 0.25F, 0.25F);
        if (context != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
            pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        }
    }
}
