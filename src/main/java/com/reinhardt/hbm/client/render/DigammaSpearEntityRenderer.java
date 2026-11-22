package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.reinhardt.hbm.entity.DigammaSpearEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

import java.util.Random;

public class DigammaSpearEntityRenderer extends EntityRenderer<DigammaSpearEntity> {
    private static final ModelResourceLocation LANCE = MachineModelRenderer.standalone("entity/digamma_spear");
    private static final BlockState RENDER_STATE = Blocks.BEACON.defaultBlockState();
    /** Old RenderSpear's untextured, normally alpha-blended white lance pass. */
    private static final RenderType CHARGING_LANCE = positionColorType(
            "reinhardtshbm_digamma_charging_lance", VertexFormat.Mode.QUADS,
            RenderStateShard.TRANSLUCENT_TRANSPARENCY, RenderStateShard.COLOR_DEPTH_WRITE);
    /** Old RenderSpear#renderFlash: additive, non-depth-writing triangular rays. */
    private static final RenderType CHARGING_FLASH = positionColorType(
            "reinhardtshbm_digamma_charging_flash", VertexFormat.Mode.TRIANGLES,
            RenderStateShard.LIGHTNING_TRANSPARENCY, RenderStateShard.COLOR_WRITE);
    private static final int FLASH_RAY_COUNT = 64;
    // The server removes the spear when the grounded counter first exceeds 100.
    // Account for the last synchronised render at tick 101 rather than clipping it.
    private static final double MAX_FLASH_INTENSITY = 101.0D / 200.0D;
    private static final EntityObjMesh BOUNDS_MODEL = EntityObjMesh.load(
            com.reinhardt.hbm.ReinhardtsHBM.id("models/obj/weapons/lance.obj"));
    private static final AABB LOCAL_VISUAL_BOUNDS = localVisualBounds();

    public DigammaSpearEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(LANCE);
    }

    @Override
    public void render(DigammaSpearEntity spear, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 15.0D, 0.0D);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(180.0D), 1.0F, 0.0F, 0.0F)));
        poseStack.scale(2.0F, 2.0F, 2.0F);
        MachineModelRenderer.renderUnculled(
                MachineModelRenderer.model(LANCE),
                poseStack,
                bufferSource,
                RENDER_STATE,
                0xF000F0,
                0
        );
        int ticksInGround = spear.ticksInGround();
        if (ticksInGround > 0) {
            // These two passes are the substantial part of the original
            // digamma meltdown charge-up. They were absent from the port, so
            // the effect incorrectly remained a static lance for all 100 ticks.
            float occupancy = Math.min((ticksInGround + partialTick) / 100.0F, 1.0F);
            MachineModelRenderer.emitUnculledTinted(
                    MachineModelRenderer.model(LANCE), poseStack, bufferSource.getBuffer(CHARGING_LANCE),
                    RENDER_STATE, LightTexture.FULL_BRIGHT, 0, argb(occupancy, 255, 255, 255));
            renderFlash((ticksInGround + partialTick) / 200.0D, poseStack,
                    bufferSource.getBuffer(CHARGING_FLASH));
        }
        poseStack.popPose();
        super.render(spear, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(DigammaSpearEntity entity, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(entity,
                EntityRenderBounds.moveToEntity(LOCAL_VISUAL_BOUNDS, entity),
                entity.getBoundingBox(),
                frustum, cameraX, cameraY, cameraZ);
    }

    @Override
    public ResourceLocation getTextureLocation(DigammaSpearEntity entity) {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
    }

    private static AABB localVisualBounds() {
        PoseStack poseStack = new PoseStack();
        poseStack.translate(0.0D, 15.0D, 0.0D);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f(
                (float) Math.toRadians(180.0D), 1.0F, 0.0F, 0.0F)));
        poseStack.scale(2.0F, 2.0F, 2.0F);
        EntityRenderBounds.FloatBuilder bounds = new EntityRenderBounds.FloatBuilder();
        BOUNDS_MODEL.includeAllFacePositions(poseStack, bounds);
        // RenderSpear scales each ray by 2.0 * 0.2 after placing the lance at
        // y=15. All five incremental random rotations preserve this radius.
        double scale = MAX_FLASH_INTENSITY * MAX_FLASH_INTENSITY * 25.0D;
        double rayHeight = 35.0D * scale;
        double rayRadius = 5.0D * scale;
        double flashRadius = Math.nextUp(Math.hypot(rayHeight, rayRadius) * 0.4D);
        return bounds.buildLocal().minmax(EntityRenderBounds.radius(0.0D, 15.0D, 0.0D, flashRadius));
    }

    /** Literal {@code RenderSpear#renderFlash} geometry and deterministic seed. */
    private static void renderFlash(double intensity, PoseStack poseStack, VertexConsumer consumer) {
        poseStack.pushPose();
        poseStack.scale(0.2F, 0.2F, 0.2F);

        Random random = new Random(432L);
        float scale = (float) (intensity * intensity * 25.0D);
        int innerAlpha = Math.max(0, Math.min(255, (int) Math.round(intensity * intensity * 2.0D * 255.0D)));
        for (int index = 0; index < FLASH_RAY_COUNT; index++) {
            // RenderSpear intentionally accumulates these rotations instead of
            // resetting its matrix for each ray. Preserve that quirk exactly.
            poseStack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(random.nextFloat() * 360.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(random.nextFloat() * 360.0F));

            float vertex1 = (random.nextFloat() * 20.0F + 5.0F + 10.0F) * scale;
            float vertex2 = (random.nextFloat() * 2.0F + 1.0F + 2.0F) * scale;
            emitFlashFan(consumer, poseStack.last(), vertex1, vertex2, innerAlpha);
        }
        poseStack.popPose();
    }

    /** Converts the old five-vertex GL_TRIANGLE_FAN into three explicit triangles. */
    private static void emitFlashFan(VertexConsumer consumer, PoseStack.Pose pose,
                                     float vertex1, float vertex2, int innerAlpha) {
        float leftX = -0.866F * vertex2;
        float rightX = 0.866F * vertex2;
        float backZ = -0.5F * vertex2;
        vertex(consumer, pose, 0.0F, 0.0F, 0.0F, innerAlpha);
        vertex(consumer, pose, leftX, vertex1, backZ, 0);
        vertex(consumer, pose, rightX, vertex1, backZ, 0);
        vertex(consumer, pose, 0.0F, 0.0F, 0.0F, innerAlpha);
        vertex(consumer, pose, rightX, vertex1, backZ, 0);
        vertex(consumer, pose, 0.0F, vertex1, vertex2, 0);
        vertex(consumer, pose, 0.0F, 0.0F, 0.0F, innerAlpha);
        vertex(consumer, pose, 0.0F, vertex1, vertex2, 0);
        vertex(consumer, pose, leftX, vertex1, backZ, 0);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, int alpha) {
        consumer.addVertex(pose, x, y, z).setColor(255, 153, 153, alpha);
    }

    private static int argb(float alpha, int red, int green, int blue) {
        int alphaByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0F)));
        return alphaByte << 24 | red << 16 | green << 8 | blue;
    }

    private static RenderType positionColorType(
            String name, VertexFormat.Mode mode,
            RenderStateShard.TransparencyStateShard transparency,
            RenderStateShard.WriteMaskStateShard writeMask) {
        return RenderType.create(
                name,
                DefaultVertexFormat.POSITION_COLOR,
                mode,
                4096,
                false,
                true,
                RenderType.CompositeState.builder()
                        .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
                        .setTextureState(RenderStateShard.NO_TEXTURE)
                        .setTransparencyState(transparency)
                        .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                        .setWriteMaskState(writeMask)
                        .setOutputState(RenderStateShard.MAIN_TARGET)
                        .createCompositeState(false));
    }
}
