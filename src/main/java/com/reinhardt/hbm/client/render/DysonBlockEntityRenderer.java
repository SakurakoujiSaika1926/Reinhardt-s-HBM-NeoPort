package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.DysonConverterBlock;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.blockentity.DysonAnatmogenesisBlockEntity;
import com.reinhardt.hbm.blockentity.DysonHeConverterBlockEntity;
import com.reinhardt.hbm.blockentity.DysonLauncherBlockEntity;
import com.reinhardt.hbm.blockentity.DysonReceiverBlockEntity;
import com.reinhardt.hbm.blockentity.DysonTuConverterBlockEntity;
import com.reinhardt.hbm.registry.HbmBlocks;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.Set;

/**
 * Literal 1.7.10 Dyson OBJ render path.  The five machines deliberately share
 * one renderer because their old assets use the same coordinate convention:
 * one block core at the model origin and a forward axis along positive Z.
 */
public final class DysonBlockEntityRenderer<T extends BlockEntity> implements LongRangeBlockEntityRenderer<T> {
    public static final Set<String> ITEM_IDS = Set.of(
            "dyson_launcher", "dyson_receiver", "dyson_converter_tu",
            "dyson_converter_he", "dyson_converter_anatmogenesis"
    );

    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();

    private static final ResourceLocation LAUNCHER_TEXTURE = texture("dyson_spinlaunch");
    private static final ResourceLocation RECEIVER_TEXTURE = texture("dyson_receiver");
    private static final ResourceLocation TU_TEXTURE = texture("dyson_tu_converter");
    private static final ResourceLocation HE_TEXTURE = texture("dyson_he_converter");
    private static final ResourceLocation ANATMO_TEXTURE = texture("dyson_anatmogenesis");

    private static final EntityObjMesh LAUNCHER = mesh("dyson_spinlaunch");
    private static final EntityObjMesh RECEIVER = mesh("dyson_receiver");
    private static final EntityObjMesh TU = mesh("dyson_tu_converter");
    private static final EntityObjMesh HE = mesh("dyson_he_converter");
    private static final EntityObjMesh ANATMO = mesh("dyson_anatmogenesis");

    private static final AABB LAUNCHER_BOUNDS = new AABB(-10.0D, 0.0D, -10.0D, 11.0D, 17.1D, 11.0D);
    private static final AABB RECEIVER_BOUNDS = new AABB(-8.5D, 0.0D, -8.5D, 9.5D, 18.1D, 9.5D);
    private static final AABB CONVERTER_BOUNDS = new AABB(-7.0D, 0.0D, -7.0D, 8.0D, 6.0D, 8.0D);

    public DysonBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(T blockEntity, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource,
                       int packedLight, int packedOverlay) {
        if (blockEntity instanceof DysonLauncherBlockEntity launcher) {
            renderLauncher(launcher, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (blockEntity instanceof DysonReceiverBlockEntity receiver) {
            renderReceiver(receiver, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (blockEntity instanceof DysonTuConverterBlockEntity converter) {
            renderTu(converter.getBlockState(), poseStack, bufferSource, packedLight, packedOverlay);
        } else if (blockEntity instanceof DysonHeConverterBlockEntity converter) {
            renderHe(converter, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        } else if (blockEntity instanceof DysonAnatmogenesisBlockEntity converter) {
            renderAnatmogenesis(converter, partialTick, poseStack, bufferSource, packedLight, packedOverlay);
        }
    }

    @Override
    public AABB getRenderBoundingBox(T blockEntity) {
        BlockState state = blockEntity.getBlockState();
        AABB local = state.is(HbmBlocks.DYSON_LAUNCHER.get()) ? LAUNCHER_BOUNDS
                : state.is(HbmBlocks.DYSON_RECEIVER.get()) ? RECEIVER_BOUNDS : CONVERTER_BOUNDS;
        return local.move(blockEntity.getBlockPos());
    }

    public static void renderItem(String id, ItemDisplayContext context, PoseStack poseStack,
                                  MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        if (renderLegacyInventoryItem(id, context, poseStack, bufferSource, packedOverlay)) {
            return;
        }
        poseStack.pushPose();
        float scale = switch (id) {
            case "dyson_launcher" -> 0.050F;
            case "dyson_receiver" -> 0.060F;
            case "dyson_converter_anatmogenesis" -> 0.100F;
            default -> 0.135F;
        };
        if (context == ItemDisplayContext.GUI) {
            scale *= 1.25F;
            poseStack.mulPose(Axis.YP.rotationDegrees(28.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(25.0F));
        }
        poseStack.scale(scale, scale, scale);
        switch (id) {
            case "dyson_launcher" -> {
                poseStack.translate(0.0D, -8.5D, 0.0D);
                renderAll(LAUNCHER, LAUNCHER_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_receiver" -> {
                poseStack.translate(0.0D, -9.0D, 0.0D);
                renderAll(RECEIVER, RECEIVER_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_tu" -> {
                poseStack.translate(0.0D, -1.5D, 2.5D);
                renderAll(TU, TU_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_he" -> {
                poseStack.translate(0.0D, -1.5D, 0.0D);
                renderAll(HE, HE_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_anatmogenesis" -> {
                poseStack.translate(0.0D, -3.0D, 0.0D);
                renderAll(ANATMO, ANATMO_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            default -> throw new IllegalArgumentException("Unknown Dyson item renderer id: " + id);
        }
        poseStack.popPose();
    }

    /**
     * Port the literal 1.7.10 GUI item poses. ItemRenderBase supplies a shared
     * inventory camera, but each Dyson renderer has its own offset and scale;
     * do not substitute a guessed common pose for those per-item values.
     */
    private static boolean renderLegacyInventoryItem(String id, ItemDisplayContext context,
                                                       PoseStack poseStack, MultiBufferSource bufferSource,
                                                       int packedOverlay) {
        if (context != ItemDisplayContext.GUI) {
            return false;
        }

        poseStack.pushPose();
        // Exact GUI base from the legacy ItemRenderBase: translated to the
        // 16px item center, inverted, then viewed at the old -30/45 angles.
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(1.0F / 16.0F, -1.0F / 16.0F, 1.0F / 16.0F);
        poseStack.translate(0.0F, 2.0F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-30.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
        poseStack.scale(-1.0F, -1.0F, -1.0F);

        switch (id) {
            case "dyson_launcher" -> {
                // RenderDysonLauncher: translate(0,-2,0), scale(3), common scale .25.
                poseStack.translate(0.0F, -2.0F, 0.0F);
                poseStack.scale(3.0F, 3.0F, 3.0F);
                poseStack.scale(0.25F, 0.25F, 0.25F);
                renderAll(LAUNCHER, LAUNCHER_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_receiver" -> {
                // RenderDysonReceiver: translate(0,-4,0), scale(1.5), common scale .55.
                poseStack.translate(0.0F, -4.0F, 0.0F);
                poseStack.scale(1.5F, 1.5F, 1.5F);
                poseStack.scale(0.55F, 0.55F, 0.55F);
                renderAll(RECEIVER, RECEIVER_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_tu" -> {
                // RenderDysonConverterTU: translate(3,1,0), scale(3), common scale .55.
                poseStack.translate(3.0F, 1.0F, 0.0F);
                poseStack.scale(3.0F, 3.0F, 3.0F);
                poseStack.scale(0.55F, 0.55F, 0.55F);
                renderAll(TU, TU_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_he" -> {
                // RenderDysonConverterHE: translate(0,-1,0), scale(3), common scale .55.
                poseStack.translate(0.0F, -1.0F, 0.0F);
                poseStack.scale(3.0F, 3.0F, 3.0F);
                poseStack.scale(0.55F, 0.55F, 0.55F);
                renderAll(HE, HE_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            case "dyson_converter_anatmogenesis" -> {
                // RenderDysonConverterAnatmogenesis: translate(0,-2,0), scale(2.5), common scale .55.
                poseStack.translate(0.0F, -2.0F, 0.0F);
                poseStack.scale(2.5F, 2.5F, 2.5F);
                poseStack.scale(0.55F, 0.55F, 0.55F);
                renderAll(ANATMO, ANATMO_TEXTURE, poseStack, bufferSource, LightTexture.FULL_BRIGHT, packedOverlay);
            }
            default -> {
                poseStack.popPose();
                return false;
            }
        }
        poseStack.popPose();
        return true;
    }

    private static void renderLauncher(DysonLauncherBlockEntity launcher, float partialTick, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyFacing(poseStack, facing(launcher.getBlockState()));
        renderGroup(LAUNCHER, LAUNCHER_TEXTURE, "Launch", poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.pushPose();
        poseStack.translate(0.0F, 8.5F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(launcher.clientRotation(partialTick)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-45.0F));
        poseStack.translate(0.0F, -8.5F, 0.0F);
        renderGroup(LAUNCHER, LAUNCHER_TEXTURE, "The_Thing_That_Rotates", poseStack, bufferSource, packedLight, packedOverlay);
        if (launcher.swarmCount() > 0 && !launcher.spinningDown()) {
            renderGroup(LAUNCHER, LAUNCHER_TEXTURE, "Payload", poseStack, bufferSource, packedLight, packedOverlay);
        }
        poseStack.popPose();
        if (launcher.spinningDown()) {
            poseStack.pushPose();
            poseStack.translate(1.0F, 8.5F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.translate(launcher.clientPayloadTicks() * 0.5F, 0.0F, 0.0F);
            poseStack.mulPose(Axis.XP.rotationDegrees(-45.0F));
            poseStack.translate(0.0F, -8.5F, 0.0F);
            renderGroup(LAUNCHER, LAUNCHER_TEXTURE, "Payload", poseStack, bufferSource, packedLight, packedOverlay);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void renderReceiver(DysonReceiverBlockEntity receiver, float partialTick, PoseStack poseStack,
                                       MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyFacing(poseStack, facing(receiver.getBlockState()));
        renderGroup(RECEIVER, RECEIVER_TEXTURE, "DysonReceiver", poseStack, bufferSource, packedLight, packedOverlay);
        float rotation = receiver.receiving() && receiver.getLevel() != null
                ? receiver.getLevel().getGameTime() + partialTick : 0.0F;
        renderCounterRotatingCoils(RECEIVER, RECEIVER_TEXTURE, rotation, poseStack, bufferSource, packedLight, packedOverlay);
        if (receiver.receiving()) {
            renderBeam(receiver.beamLength(), receiver.getLevel() == null ? 0L : receiver.getLevel().getGameTime(),
                    poseStack, bufferSource);
        }
        poseStack.popPose();
    }

    private static void renderHe(DysonHeConverterBlockEntity converter, float partialTick, PoseStack poseStack,
                                 MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyFacing(poseStack, facing(converter.getBlockState()));
        renderGroup(HE, HE_TEXTURE, "HE_Converter", poseStack, bufferSource, packedLight, packedOverlay);
        float rotation = converter.converting() && converter.getLevel() != null
                ? converter.getLevel().getGameTime() + partialTick : 0.0F;
        renderCounterRotatingCoils(HE, HE_TEXTURE, rotation, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderTu(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource,
                                 int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyFacing(poseStack, facing(state));
        renderAll(TU, TU_TEXTURE, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderAnatmogenesis(DysonAnatmogenesisBlockEntity converter, float partialTick, PoseStack poseStack,
                                            MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        applyFacing(poseStack, facing(converter.getBlockState()));
        renderGroup(ANATMO, ANATMO_TEXTURE, "Anatmogenesis", poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.pushPose();
        if (converter.converting() && converter.getLevel() != null) {
            float time = converter.getLevel().getGameTime() + partialTick;
            poseStack.translate(0.0D, Math.sin(time * 0.1D) * 0.025D, 0.0D);
        }
        renderGroup(ANATMO, ANATMO_TEXTURE, "Coils", poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
        poseStack.popPose();
    }

    private static void renderCounterRotatingCoils(EntityObjMesh mesh, ResourceLocation texture, float rotation,
                                                    PoseStack poseStack, MultiBufferSource bufferSource,
                                                    int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.0F, 1.5F, 0.0F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(rotation));
        poseStack.translate(0.0F, -1.5F, 0.0F);
        renderGroup(mesh, texture, "Coil1", poseStack, bufferSource, packedLight, packedOverlay);
        renderGroup(mesh, texture, "Coil3", poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
        poseStack.pushPose();
        poseStack.translate(0.0F, 1.5F, 0.0F);
        poseStack.mulPose(Axis.ZN.rotationDegrees(rotation));
        poseStack.translate(0.0F, -1.5F, 0.0F);
        renderGroup(mesh, texture, "Coil2", poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    /** Equivalent of the old orange spiral plus random high-voltage beam. */
    private static void renderBeam(int length, long time, PoseStack poseStack, MultiBufferSource bufferSource) {
        if (length <= 0) {
            return;
        }
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lightning());
        int segments = Math.max(1, length * 2);
        for (int segment = 0; segment < segments; segment++) {
            float z0 = segment * 0.5F;
            float z1 = (segment + 1) * 0.5F;
            float phase = (float) ((time * 0.35D + segment * 0.9D) % (Math.PI * 2.0D));
            float x0 = (float) Math.sin(phase) * 0.22F;
            float y0 = 1.0F + (float) Math.cos(phase) * 0.22F;
            float x1 = (float) Math.sin(phase + 0.7D) * 0.22F;
            float y1 = 1.0F + (float) Math.cos(phase + 0.7D) * 0.22F;
            beamQuad(consumer, poseStack, x0 - 0.08F, y0, z0, x0 + 0.08F, y0, z0,
                    x1 + 0.08F, y1, z1, x1 - 0.08F, y1, z1, 255, 136, 0, 170);
            beamQuad(consumer, poseStack, 0.0F, 0.92F, z0, 0.0F, 1.08F, z0,
                    0.0F, 1.08F, z1, 0.0F, 0.92F, z1, 255, 210, 110, 120);
        }
    }

    private static void beamQuad(VertexConsumer consumer, PoseStack poseStack,
                                 float ax, float ay, float az, float bx, float by, float bz,
                                 float cx, float cy, float cz, float dx, float dy, float dz,
                                 int red, int green, int blue, int alpha) {
        consumer.addVertex(poseStack.last().pose(), ax, ay, az).setColor(red, green, blue, alpha);
        consumer.addVertex(poseStack.last().pose(), bx, by, bz).setColor(red, green, blue, alpha);
        consumer.addVertex(poseStack.last().pose(), cx, cy, cz).setColor(red, green, blue, alpha);
        consumer.addVertex(poseStack.last().pose(), dx, dy, dz).setColor(red, green, blue, alpha);
    }

    private static void renderAll(EntityObjMesh mesh, ResourceLocation texture, PoseStack poseStack,
                                  MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        mesh.renderCachedAll(STATIC_MESHES, texture, poseStack, packedLight, packedOverlay, 0xFFFFFFFF);
    }

    private static void renderGroup(EntityObjMesh mesh, ResourceLocation texture, String group, PoseStack poseStack,
                                    MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        mesh.renderCachedGroup(STATIC_MESHES, group, texture, poseStack, packedLight, packedOverlay, 0xFFFFFFFF);
    }

    private static ResourceLocation texture(String name) {
        return ReinhardtsHBM.id("textures/models/machines/" + name + ".png");
    }

    private static EntityObjMesh mesh(String name) {
        return EntityObjMesh.load(ReinhardtsHBM.id("models/obj/machines/" + name + ".obj"));
    }

    private static Direction facing(BlockState state) {
        if (!state.hasProperty(LargeMachineBlock.FACING)) {
            throw new IllegalStateException("Dyson renderer received a state without the owned FACING property: " + state);
        }
        return state.getValue(LargeMachineBlock.FACING);
    }

    /** Old BlockDummyable metadata mapping: NORTH=0, WEST=90, SOUTH=180, EAST=270. */
    private static void applyFacing(PoseStack poseStack, Direction facing) {
        poseStack.translate(0.5F, 0.0F, 0.5F);
        switch (facing) {
            case NORTH -> { }
            case WEST -> poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            case EAST -> poseStack.mulPose(Axis.YP.rotationDegrees(270.0F));
            case UP, DOWN -> throw new IllegalArgumentException("Dyson machines require horizontal facing");
        }
    }
}
