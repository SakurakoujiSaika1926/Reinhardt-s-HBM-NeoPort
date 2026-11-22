package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.LegacyMoonCowEntity;
import net.minecraft.client.model.CowModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

/** Source texture plus the translucent boron-glass helmet layer. */
public final class LegacyMoonCowEntityRenderer
        extends MobRenderer<LegacyMoonCowEntity, CowModel<LegacyMoonCowEntity>> {
    private static final ResourceLocation COW_TEXTURE = ReinhardtsHBM.id("textures/entity/moon_cow.png");
    private static final ResourceLocation HELMET_TEXTURE = ReinhardtsHBM.id("textures/block/glass_boron.png");

    public LegacyMoonCowEntityRenderer(EntityRendererProvider.Context context) {
        super(context, new CowModel<>(context.bakeLayer(ModelLayers.COW)), 0.7F);
        addLayer(new HelmetLayer(this, new LegacyMoonCowHelmetModel(context.bakeLayer(LegacyMoonCowHelmetModel.LAYER))));
    }

    @Override
    public ResourceLocation getTextureLocation(LegacyMoonCowEntity entity) {
        return COW_TEXTURE;
    }

    @Override
    public boolean shouldRender(LegacyMoonCowEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                entity, visualBounds(entity), frustum, cameraX, cameraY, cameraZ);
    }

    /**
     * The one-pixel-expanded helmet is X=-5..5, Y=-5..5, Z=-7..3 around the
     * vanilla cow head pivot (0,4,-8), in sixteenth-block units. It therefore
     * remains inside the cow collision box plus Minecraft's standard 0.5
     * culling margin used by {@link EntityRenderBounds}.
     */
    private static AABB visualBounds(LegacyMoonCowEntity entity) {
        return entity.getBoundingBox();
    }

    private static final class HelmetLayer
            extends RenderLayer<LegacyMoonCowEntity, CowModel<LegacyMoonCowEntity>> {
        private final LegacyMoonCowHelmetModel helmet;

        private HelmetLayer(RenderLayerParent<LegacyMoonCowEntity, CowModel<LegacyMoonCowEntity>> parent,
                            LegacyMoonCowHelmetModel helmet) {
            super(parent);
            this.helmet = helmet;
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffers, int packedLight,
                           LegacyMoonCowEntity entity, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            helmet.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            helmet.renderToBuffer(poseStack, buffers.getBuffer(RenderType.entityTranslucent(HELMET_TEXTURE)),
                    packedLight, LivingEntityRenderer.getOverlayCoords(entity, 0.0F), -1);
        }
    }
}
