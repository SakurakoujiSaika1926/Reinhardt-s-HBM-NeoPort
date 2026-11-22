package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.BedrockOreBlockEntity;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Restores the legacy random, color-tinted overlay over the vanilla bedrock texture. */
public final class BedrockOreBlockEntityRenderer implements BlockEntityRenderer<BedrockOreBlockEntity> {
    private static final float SURFACE_OFFSET = 0.0005F;

    public BedrockOreBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(BedrockOreBlockEntity ore, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        BlockState state = ore.getBlockState();
        if (state.is(HbmBlocks.ORE_BEDROCK_COLTAN.get())) {
            return;
        }

        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(ReinhardtsHBM.id("block/ore_random_" + (Math.floorMod(ore.shape(), 10) + 1)));
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose pose = poseStack.last();
        int color = ore.color();
        float red = ((color >>> 16) & 0xFF) / 255.0F;
        float green = ((color >>> 8) & 0xFF) / 255.0F;
        float blue = (color & 0xFF) / 255.0F;

        for (Direction face : Direction.values()) {
            renderFace(consumer, pose, sprite, face, red, green, blue, packedLight, packedOverlay);
        }
    }

    private static void renderFace(VertexConsumer consumer, PoseStack.Pose pose, TextureAtlasSprite sprite,
                                   Direction face, float red, float green, float blue,
                                   int packedLight, int packedOverlay) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float e = SURFACE_OFFSET;
        switch (face) {
            case NORTH -> {
                vertex(consumer, pose, 0, 0, -e, u0, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, 0, -e, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, 1, -e, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 0, 1, -e, u0, v0, red, green, blue, face, packedLight, packedOverlay);
            }
            case SOUTH -> {
                vertex(consumer, pose, 1, 0, 1 + e, u0, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 0, 0, 1 + e, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 0, 1, 1 + e, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, 1, 1 + e, u0, v0, red, green, blue, face, packedLight, packedOverlay);
            }
            case WEST -> {
                vertex(consumer, pose, -e, 0, 1, u0, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, -e, 0, 0, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, -e, 1, 0, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, -e, 1, 1, u0, v0, red, green, blue, face, packedLight, packedOverlay);
            }
            case EAST -> {
                vertex(consumer, pose, 1 + e, 0, 0, u0, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1 + e, 0, 1, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1 + e, 1, 1, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1 + e, 1, 0, u0, v0, red, green, blue, face, packedLight, packedOverlay);
            }
            case DOWN -> {
                vertex(consumer, pose, 0, -e, 0, u0, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, -e, 0, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, -e, 1, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 0, -e, 1, u0, v1, red, green, blue, face, packedLight, packedOverlay);
            }
            case UP -> {
                vertex(consumer, pose, 0, 1 + e, 1, u0, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, 1 + e, 1, u1, v1, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 1, 1 + e, 0, u1, v0, red, green, blue, face, packedLight, packedOverlay);
                vertex(consumer, pose, 0, 1 + e, 0, u0, v0, red, green, blue, face, packedLight, packedOverlay);
            }
        }
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose,
                               float x, float y, float z, float u, float v,
                               float red, float green, float blue, Direction face,
                               int packedLight, int packedOverlay) {
        consumer.addVertex(pose, x, y, z)
                .setColor(red, green, blue, 1.0F)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, face.getStepX(), face.getStepY(), face.getStepZ());
    }
}
