package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.NukeTorexEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;

public class NukeTorexEntityRenderer extends EntityRenderer<NukeTorexEntity> {
    private static final ResourceLocation CLOUDLET = ReinhardtsHBM.id("textures/particle/particle_base.png");
    private static final ResourceLocation FLASH = ReinhardtsHBM.id("textures/particle/flare.png");
    private static final RenderType CLOUDLET_TYPE = RenderType.entityTranslucent(CLOUDLET);
    /*
     * RenderTorex.flashWrapper used SRC_ALPHA, ONE and disabled depth writes.
     * flare.png deliberately has a black background, which is invisible with
     * that additive blend equation.  entityTranslucentEmissive instead uses
     * ordinary alpha blending, turning the background into an enormous opaque
     * dark billboard during the opening flash.
     */
    private static final RenderType FLASH_TYPE = RenderType.create(
            "reinhardtshbm_nuke_torex_flash",
            DefaultVertexFormat.NEW_ENTITY,
            VertexFormat.Mode.QUADS,
            1536,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_ENTITY_TRANSLUCENT_EMISSIVE_SHADER)
                    .setTextureState(new RenderStateShard.TextureStateShard(FLASH, false, false))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.LEQUAL_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false)
    );
    private final Map<NukeTorexEntity, FlashGeometry> flashGeometry = new WeakHashMap<>();
    private final Map<NukeTorexEntity, SortCache> sortedCloudlets = new WeakHashMap<>();
    private final Map<NukeTorexEntity, BoundsCache> visualBounds = new WeakHashMap<>();

    public NukeTorexEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(NukeTorexEntity cloud, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        BillboardBasis billboardBasis = billboardBasis();
        renderCloudlets(cloud, partialTick, poseStack, bufferSource, billboardBasis);
        if (cloud.tickCount < 101) {
            renderFlash(cloud, partialTick, poseStack, bufferSource, billboardBasis);
        }
        poseStack.popPose();
        super.render(cloud, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public boolean shouldRender(NukeTorexEntity cloud, Frustum frustum,
                                double cameraX, double cameraY, double cameraZ) {
        return EntityRenderBounds.shouldRender(
                cloud, visualBounds(cloud), frustum, cameraX, cameraY, cameraZ);
    }

    /** Bounds every camera-facing cloudlet and opening-flash quad actually submitted this frame. */
    private AABB visualBounds(NukeTorexEntity cloud) {
        BoundsCache cached = this.visualBounds.get(cloud);
        if (cached != null && cached.tickCount() == cloud.tickCount
                && cached.cloudletCount() == cloud.cloudlets.size()) {
            return cached.bounds();
        }
        BoundsAccumulator bounds = new BoundsAccumulator();
        bounds.includeBox(cloud.getBoundingBox());
        for (NukeTorexEntity.Cloudlet cloudlet : cloud.cloudlets) {
            double extent = billboardSweepExtent(cloudlet.renderScale());
            double scale = cloudlet.type == NukeTorexEntity.TorexType.SHOCK ? 1.0D : cloud.getScale();
            double previousX = (cloudlet.prevPosX - cloud.getX()) * scale + cloud.getX();
            double previousY = (cloudlet.prevPosY - cloud.getY()) * scale + cloud.getY();
            double previousZ = (cloudlet.prevPosZ - cloud.getZ()) * scale + cloud.getZ();
            double currentX = (cloudlet.posX - cloud.getX()) * scale + cloud.getX();
            double currentY = (cloudlet.posY - cloud.getY()) * scale + cloud.getY();
            double currentZ = (cloudlet.posZ - cloud.getZ()) * scale + cloud.getZ();
            bounds.includeBillboard(previousX, previousY, previousZ, extent);
            bounds.includeBillboard(currentX, currentY, currentZ, extent);
        }
        if (cloud.tickCount < 101) {
            FlashGeometry geometry = flashGeometry(cloud);
            double extent = billboardSweepExtent((float) (25.0D * cloud.rollerSize));
            for (int i = 0; i < geometry.positions().length; i += 3) {
                bounds.includeBillboard(
                        cloud.getX() + geometry.positions()[i],
                        cloud.getY() + geometry.positions()[i + 1],
                        cloud.getZ() + geometry.positions()[i + 2], extent);
            }
        }
        AABB result = bounds.build();
        this.visualBounds.put(cloud, new BoundsCache(cloud.tickCount, cloud.cloudlets.size(), result));
        return result;
    }

    /** Maximum corner radius of a camera-rotated square billboard, with float-math slack. */
    private static double billboardSweepExtent(float scale) {
        double unitRoundoff = 0x1.0p-24;
        double gamma64 = 64.0D * unitRoundoff / (1.0D - 64.0D * unitRoundoff);
        return Math.nextUp(Math.sqrt(2.0D) * Math.abs((double) scale) * (1.0D + gamma64));
    }

    private void renderCloudlets(NukeTorexEntity cloud, float partialTick, PoseStack poseStack,
                                 MultiBufferSource bufferSource, BillboardBasis billboardBasis) {
        VertexConsumer consumer = bufferSource.getBuffer(CLOUDLET_TYPE);
        PoseStack.Pose pose = poseStack.last();
        Player player = Minecraft.getInstance().player;
        SortCache cache = sortedCloudlets(cloud, player);
        for (int index = 0; index < cache.count; index++) {
            NukeTorexEntity.Cloudlet cloudlet = cloud.cloudlets.get(cache.order[index]);
            renderCloudlet(cloud, pose, consumer, cloudlet, partialTick, billboardBasis);
        }
    }

    private SortCache sortedCloudlets(NukeTorexEntity cloud, Player player) {
        int stride = renderStride(cloud, player);
        SortCache cache = this.sortedCloudlets.computeIfAbsent(cloud, ignored -> new SortCache());
        double cameraX = player == null ? cloud.getX() : player.getX();
        double cameraY = player == null ? cloud.getY() : player.getY();
        double cameraZ = player == null ? cloud.getZ() : player.getZ();
        double dx = cameraX - cache.cameraX;
        double dy = cameraY - cache.cameraY;
        double dz = cameraZ - cache.cameraZ;
        boolean cameraMoved = dx * dx + dy * dy + dz * dz >= 0.0625D;
        int cloudletCount = cloud.cloudlets.size();
        if (cache.tickCount == cloud.tickCount && cache.cloudletCount == cloudletCount
                && cache.stride == stride && !cameraMoved) {
            return cache;
        }

        if (cache.order.length != cloudletCount) cache.order = new Integer[cloudletCount];
        cache.count = 0;
        int mask = stride - 1;
        for (int index = 0; index < cloudletCount; index++) {
            if ((cloud.cloudlets.get(index).renderIndex & mask) == 0) {
                cache.order[cache.count++] = index;
            }
        }
        cache.cameraX = cameraX;
        cache.cameraY = cameraY;
        cache.cameraZ = cameraZ;
        cache.tickCount = cloud.tickCount;
        cache.cloudletCount = cloudletCount;
        cache.stride = stride;
        if (player != null) {
            Arrays.sort(cache.order, 0, cache.count, (first, second) ->
                    Double.compare(cloudletDistanceSqr(cloud.cloudlets.get(second), cache),
                            cloudletDistanceSqr(cloud.cloudlets.get(first), cache)));
        }
        return cache;
    }

    private double cloudletDistanceSqr(NukeTorexEntity.Cloudlet cloudlet, SortCache cache) {
        double x = cache.cameraX - cloudlet.posX;
        double y = cache.cameraY - cloudlet.posY;
        double z = cache.cameraZ - cloudlet.posZ;
        return x * x + y * y + z * z;
    }

    private int renderStride(NukeTorexEntity cloud, Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        int stride = switch (minecraft.options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 2;
            case MINIMAL -> 4;
        };
        int renderBudget = switch (minecraft.options.particles().get()) {
            case ALL -> 2_048;
            case DECREASED -> 1_024;
            case MINIMAL -> 512;
        };
        if (player != null) {
            double distanceSqr = player.distanceToSqr(cloud.getX(), cloud.getY(), cloud.getZ());
            if (distanceSqr > 512.0D * 512.0D) {
                stride = Math.max(stride, 8);
                renderBudget = Math.max(64, renderBudget / 8);
            } else if (distanceSqr > 256.0D * 256.0D) {
                stride = Math.max(stride, 4);
                renderBudget = Math.max(128, renderBudget / 4);
            } else if (distanceSqr > 128.0D * 128.0D) {
                stride = Math.max(stride, 2);
                renderBudget = Math.max(256, renderBudget / 2);
            }
        }

        // A single nuclear cloud used to submit tens of thousands of translucent
        // billboards every frame. Keep a deterministic, evenly distributed sample
        // before sorting so both vertex work and alpha overdraw have a hard ceiling.
        int cloudletCount = cloud.cloudlets.size();
        while (cloudletCount / stride > renderBudget && stride < (1 << 30)) {
            stride <<= 1;
        }
        return stride;
    }

    private void renderFlash(NukeTorexEntity cloud, float partialTick, PoseStack poseStack,
                             MultiBufferSource bufferSource, BillboardBasis billboardBasis) {
        VertexConsumer consumer = bufferSource.getBuffer(FLASH_TYPE);
        PoseStack.Pose pose = poseStack.last();
        double age = Math.min(cloud.tickCount + partialTick, 100.0D);
        float alpha = (float) ((100.0D - age) / 100.0D);
        FlashGeometry geometry = flashGeometry(cloud);
        for (int i = 0; i < 3; i++) {
            int offset = i * 3;
            renderBillboard(pose, consumer,
                    geometry.positions()[offset], geometry.positions()[offset + 1], geometry.positions()[offset + 2],
                    (float) (25.0D * cloud.rollerSize), 1.0F, 1.0F, 1.0F, alpha, billboardBasis);
        }
    }

    private void renderCloudlet(NukeTorexEntity cloud, PoseStack.Pose pose, VertexConsumer consumer,
                                NukeTorexEntity.Cloudlet cloudlet, float partialTick,
                                BillboardBasis billboardBasis) {
        float alpha = cloudlet.alpha();
        if (alpha <= 0.0F) {
            return;
        }
        float scale = cloudlet.renderScale();
        float brightness = cloudlet.type == NukeTorexEntity.TorexType.CONDENSATION ? 0.9F : 0.75F * cloudlet.colorMod;
        double scaleFactor = cloudlet.type == NukeTorexEntity.TorexType.SHOCK ? 1.0D : cloud.getScale();
        double baseX = net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevPosX, cloudlet.posX);
        double baseY = net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevPosY, cloudlet.posY);
        double baseZ = net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevPosZ, cloudlet.posZ);
        double x = (baseX - cloud.getX()) * scaleFactor;
        double y = (baseY - cloud.getY()) * scaleFactor;
        double z = (baseZ - cloud.getZ()) * scaleFactor;
        float red;
        float green;
        float blue;
        if (cloudlet.type == NukeTorexEntity.TorexType.CONDENSATION) {
            red = brightness;
            green = brightness;
            blue = brightness;
        } else {
            double greying = cloud.greying() + (cloudlet.type == NukeTorexEntity.TorexType.RING ? 1.0D : 0.0D);
            red = (float) (net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevColor.x, cloudlet.color.x) * greying) * brightness;
            green = (float) (net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevColor.y, cloudlet.color.y) * greying) * brightness;
            blue = (float) (net.minecraft.util.Mth.lerp(partialTick, cloudlet.prevColor.z, cloudlet.color.z) * greying) * brightness;
        }
        renderBillboard(
                pose,
                consumer,
                x, y, z,
                scale,
                red, green, blue,
                alpha,
                billboardBasis
        );
    }

    private FlashGeometry flashGeometry(NukeTorexEntity cloud) {
        FlashGeometry previous = this.flashGeometry.get(cloud);
        if (previous != null
                && Double.doubleToLongBits(previous.rollerSize()) == Double.doubleToLongBits(cloud.rollerSize)
                && Double.doubleToLongBits(previous.coreHeight()) == Double.doubleToLongBits(cloud.coreHeight)) {
            return previous;
        }
        Random random = new Random(cloud.getId());
        double[] positions = new double[9];
        for (int i = 0; i < 3; i++) {
            int offset = i * 3;
            positions[offset] = random.nextGaussian() * 0.5D * cloud.rollerSize;
            positions[offset + 1] = random.nextGaussian() * 0.5D * cloud.rollerSize + cloud.coreHeight;
            positions[offset + 2] = random.nextGaussian() * 0.5D * cloud.rollerSize;
        }
        FlashGeometry next = new FlashGeometry(cloud.rollerSize, cloud.coreHeight, positions);
        this.flashGeometry.put(cloud, next);
        return next;
    }

    private void renderBillboard(PoseStack.Pose pose, VertexConsumer consumer,
                                 double x, double y, double z,
                                 float scale, float red, float green, float blue, float alpha,
                                 BillboardBasis basis) {
        float m00 = basis.m00();
        float m01 = basis.m01();
        float m10 = basis.m10();
        float m11 = basis.m11();
        float m20 = basis.m20();
        float m21 = basis.m21();
        float c0x = Math.fma(m00, -scale, Math.fma(m01, -scale, 0.0F));
        float c0y = Math.fma(m10, -scale, Math.fma(m11, -scale, 0.0F));
        float c0z = Math.fma(m20, -scale, Math.fma(m21, -scale, 0.0F));
        float c1x = Math.fma(m00, -scale, Math.fma(m01, scale, 0.0F));
        float c1y = Math.fma(m10, -scale, Math.fma(m11, scale, 0.0F));
        float c1z = Math.fma(m20, -scale, Math.fma(m21, scale, 0.0F));
        float c2x = Math.fma(m00, scale, Math.fma(m01, scale, 0.0F));
        float c2y = Math.fma(m10, scale, Math.fma(m11, scale, 0.0F));
        float c2z = Math.fma(m20, scale, Math.fma(m21, scale, 0.0F));
        float c3x = Math.fma(m00, scale, Math.fma(m01, -scale, 0.0F));
        float c3y = Math.fma(m10, scale, Math.fma(m11, -scale, 0.0F));
        float c3z = Math.fma(m20, scale, Math.fma(m21, -scale, 0.0F));
        vertex(consumer, pose, x + c0x, y + c0y, z + c0z,
                red, green, blue, alpha, 1.0F, 1.0F);
        vertex(consumer, pose, x + c1x, y + c1y, z + c1z,
                red, green, blue, alpha, 1.0F, 0.0F);
        vertex(consumer, pose, x + c2x, y + c2y, z + c2z,
                red, green, blue, alpha, 0.0F, 0.0F);
        vertex(consumer, pose, x + c3x, y + c3y, z + c3z,
                red, green, blue, alpha, 0.0F, 1.0F);
    }

    private void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                        double x, double y, double z,
                        float red, float green, float blue, float alpha, float u, float v) {
        Matrix4f matrix = pose.pose();
        consumer.addVertex(matrix, (float) x, (float) y, (float) z)
                .setColor(clampColor(red), clampColor(green), clampColor(blue), clampColor(alpha))
                .setUv(u, v)
                .setOverlay(0)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private int clampColor(float value) {
        return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
    }

    private BillboardBasis billboardBasis() {
        Quaternionf camera = Minecraft.getInstance().gameRenderer.getMainCamera().rotation();
        float qx = camera.x();
        float qy = camera.y();
        float qz = camera.z();
        float qw = camera.w();
        float xx = qx * qx;
        float yy = qy * qy;
        float zz = qz * qz;
        float ww = qw * qw;
        float xy = qx * qy;
        float xz = qx * qz;
        float yz = qy * qz;
        float xw = qx * qw;
        float zw = qz * qw;
        float yw = qy * qw;
        float inverseNorm = 1.0F / (xx + yy + zz + ww);
        return new BillboardBasis(
                (xx - yy - zz + ww) * inverseNorm,
                2.0F * (xy - zw) * inverseNorm,
                2.0F * (xy + zw) * inverseNorm,
                (yy - xx - zz + ww) * inverseNorm,
                2.0F * (xz - yw) * inverseNorm,
                2.0F * (yz + xw) * inverseNorm);
    }

    @Override
    public ResourceLocation getTextureLocation(NukeTorexEntity entity) {
        return CLOUDLET;
    }

    private record FlashGeometry(double rollerSize, double coreHeight, double[] positions) {
    }

    private record BillboardBasis(float m00, float m01, float m10, float m11, float m20, float m21) {
    }

    private record BoundsCache(int tickCount, int cloudletCount, AABB bounds) {
    }

    private static final class SortCache {
        private Integer[] order = new Integer[0];
        private int count;
        private int tickCount = Integer.MIN_VALUE;
        private int cloudletCount = -1;
        private int stride = -1;
        private double cameraX = Double.NaN;
        private double cameraY = Double.NaN;
        private double cameraZ = Double.NaN;
    }

    private static final class BoundsAccumulator {
        private double minX = Double.POSITIVE_INFINITY;
        private double minY = Double.POSITIVE_INFINITY;
        private double minZ = Double.POSITIVE_INFINITY;
        private double maxX = Double.NEGATIVE_INFINITY;
        private double maxY = Double.NEGATIVE_INFINITY;
        private double maxZ = Double.NEGATIVE_INFINITY;

        private void includeBox(AABB box) {
            this.minX = Math.min(this.minX, box.minX);
            this.minY = Math.min(this.minY, box.minY);
            this.minZ = Math.min(this.minZ, box.minZ);
            this.maxX = Math.max(this.maxX, box.maxX);
            this.maxY = Math.max(this.maxY, box.maxY);
            this.maxZ = Math.max(this.maxZ, box.maxZ);
        }

        private void includeBillboard(double x, double y, double z, double extent) {
            this.minX = Math.min(this.minX, x - extent);
            this.minY = Math.min(this.minY, y - extent);
            this.minZ = Math.min(this.minZ, z - extent);
            this.maxX = Math.max(this.maxX, x + extent);
            this.maxY = Math.max(this.maxY, y + extent);
            this.maxZ = Math.max(this.maxZ, z + extent);
        }

        private AABB build() {
            return new AABB(this.minX, this.minY, this.minZ, this.maxX, this.maxY, this.maxZ);
        }
    }
}
