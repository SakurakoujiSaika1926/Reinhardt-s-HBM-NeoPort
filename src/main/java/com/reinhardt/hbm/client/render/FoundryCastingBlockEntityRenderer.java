package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.FoundryCastingBlockEntity;
import com.reinhardt.hbm.foundry.FoundryMaterial;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.List;

public class FoundryCastingBlockEntityRenderer implements BlockEntityRenderer<FoundryCastingBlockEntity> {
    private static final ResourceLocation LAVA_GRAY = ReinhardtsHBM.id("textures/models/machines/lava_gray.png");
    private static final float MOLD_HEIGHT = 0.13F;
    private static final float SHALLOW_OUTPUT_HEIGHT = 0.25F;
    private static final float DEEP_OUTPUT_HEIGHT = 0.875F;
    /** Legacy RenderFoundry draws displayed stacks at exactly 12/16 of a block. */
    private static final float CONTENT_FOOTPRINT = 12.0F / 16.0F;

    public FoundryCastingBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(FoundryCastingBlockEntity casting, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        renderContents(casting, poseStack, bufferSource, packedLight, packedOverlay);

        FoundryMaterial material = casting.material();
        int capacity = casting.getCapacity();
        if (material == null || casting.amount() <= 0 || capacity <= 0) {
            return;
        }

        double level = (casting.getMoldSize() == 0 ? 0.125D : 0.125D)
                + casting.amount() * (casting.getMoldSize() == 0 ? 0.25D : 0.75D) / capacity;
        int color = 0xFF000000 | material.moltenColor();
        // The legacy renderer tints a grayscale lava texture.  Using the already-orange
        // lava texture here multiplies every material toward orange and destroys the
        // material's actual molten colour.
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(LAVA_GRAY));
        PoseStack.Pose pose = poseStack.last();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        vertex(consumer, pose, 0.125F, (float) level, 0.125F, 0.0F, 0.0F, r, g, b, packedOverlay);
        vertex(consumer, pose, 0.125F, (float) level, 0.875F, 0.0F, 1.0F, r, g, b, packedOverlay);
        vertex(consumer, pose, 0.875F, (float) level, 0.875F, 1.0F, 1.0F, r, g, b, packedOverlay);
        vertex(consumer, pose, 0.875F, (float) level, 0.125F, 1.0F, 0.0F, r, g, b, packedOverlay);
    }

    @Override
    public AABB getRenderBoundingBox(FoundryCastingBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos());
    }

    /** Restores the two content layers rendered by the 1.7.10 foundry TESR. */
    private static void renderContents(FoundryCastingBlockEntity casting, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        ItemStack mold = casting.getItem(FoundryCastingBlockEntity.MOLD_SLOT);
        if (!mold.isEmpty()) {
            renderFlatItem(mold, MOLD_HEIGHT, casting, poseStack, bufferSource, packedLight, packedOverlay);
        }

        ItemStack output = casting.getItem(FoundryCastingBlockEntity.OUTPUT_SLOT);
        if (output.isEmpty()) {
            return;
        }
        float height = casting.getMoldSize() == 0 ? SHALLOW_OUTPUT_HEIGHT : DEEP_OUTPUT_HEIGHT;
        if (!(output.getItem() instanceof BlockItem) || !renderBlockOutputTop(output, height, casting,
                poseStack, bufferSource, packedLight, packedOverlay)) {
            renderFlatItem(output, height, casting, poseStack, bufferSource, packedLight, packedOverlay);
        }
    }

    private static void renderFlatItem(ItemStack stack, float height, FoundryCastingBlockEntity casting,
                                       PoseStack poseStack, MultiBufferSource bufferSource,
                                       int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getItemRenderer().getModel(stack, casting.getLevel(), null, 0);
        TextureAtlasSprite sprite = model.getParticleIcon(ModelData.EMPTY);
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        int color = minecraft.getItemColors().getColor(stack, 0);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        float min = (1.0F - CONTENT_FOOTPRINT) * 0.5F;
        float max = 1.0F - min;
        float y = height + 0.001F;
        PoseStack.Pose pose = poseStack.last();

        // RenderFoundry used renderItemIntoGUI and rotated that flat icon onto
        // the casting surface. Drawing the sprite directly keeps that legacy
        // path and avoids applying the unrelated FIXED display transform.
        vertex(consumer, pose, min, y, min, sprite.getU0(), sprite.getV1(), r, g, b, 255, packedLight, packedOverlay);
        vertex(consumer, pose, min, y, max, sprite.getU1(), sprite.getV1(), r, g, b, 255, packedLight, packedOverlay);
        vertex(consumer, pose, max, y, max, sprite.getU1(), sprite.getV0(), r, g, b, 255, packedLight, packedOverlay);
        vertex(consumer, pose, max, y, min, sprite.getU0(), sprite.getV0(), r, g, b, 255, packedLight, packedOverlay);
    }

    /**
     * Legacy block outputs were represented by their translucent top face rather
     * than by a whole miniature block.  This keeps a cast block inside the walls.
     */
    private static boolean renderBlockOutputTop(ItemStack stack, float height, FoundryCastingBlockEntity casting,
                                                PoseStack poseStack, MultiBufferSource bufferSource,
                                                int packedLight, int packedOverlay) {
        if (!(stack.getItem() instanceof BlockItem blockItem)) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        BlockState state = blockItem.getBlock().defaultBlockState();
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        RandomSource random = RandomSource.create(42L);
        List<BakedQuad> topQuads = model.getQuads(state, Direction.UP, random, ModelData.EMPTY, null);
        if (topQuads.isEmpty()) {
            random.setSeed(42L);
            topQuads = model.getQuads(state, null, random, ModelData.EMPTY, null).stream()
                    .filter(quad -> quad.getDirection() == Direction.UP)
                    .toList();
        }
        if (topQuads.isEmpty()) {
            return false;
        }

        TextureAtlasSprite sprite = topQuads.getFirst().getSprite();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose pose = poseStack.last();
        float y = height + 0.001F;
        vertex(consumer, pose, 0.125F, y, 0.125F, sprite.getU0(), sprite.getV1(),
                255, 255, 255, 77, packedLight, packedOverlay);
        vertex(consumer, pose, 0.125F, y, 0.875F, sprite.getU1(), sprite.getV1(),
                255, 255, 255, 77, packedLight, packedOverlay);
        vertex(consumer, pose, 0.875F, y, 0.875F, sprite.getU1(), sprite.getV0(),
                255, 255, 255, 77, packedLight, packedOverlay);
        vertex(consumer, pose, 0.875F, y, 0.125F, sprite.getU0(), sprite.getV0(),
                255, 255, 255, 77, packedLight, packedOverlay);
        return true;
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int r, int g, int b, int packedOverlay) {
        vertex(consumer, pose, x, y, z, u, v, r, g, b, 255, LightTexture.FULL_BRIGHT, packedOverlay);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z,
                               float u, float v, int r, int g, int b, int a,
                               int packedLight, int packedOverlay) {
        consumer.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(packedOverlay)
                .setLight(packedLight)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
