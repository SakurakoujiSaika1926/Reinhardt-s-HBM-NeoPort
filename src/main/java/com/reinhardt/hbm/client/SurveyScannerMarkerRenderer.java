package com.reinhardt.hbm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.network.SurveyMarkersPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** Renders the temporary survey marks used by the 1.7.10 bedrock scanner. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class SurveyScannerMarkerRenderer {
    private static final long MARKER_LIFETIME_MILLIS = 15_000L;
    private static final double MARKER_MAX_DISTANCE = 300.0D;
    private static final double LABEL_MAX_DISTANCE_SQUARED = 100.0D;
    private static final float LABEL_SCALE = 0.026666668F;
    private static final RenderType THROUGH_WALL_LINES = RenderType.create(
            "reinhardtshbm_survey_scanner_markers",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.LINES,
            256,
            false,
            false,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.RENDERTYPE_LINES_SHADER)
                    .setTextureState(RenderStateShard.NO_TEXTURE)
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .createCompositeState(false)
    );

    private static final Map<BlockPos, ActiveMarker> MARKERS = new HashMap<>();
    private static ClientLevel activeLevel;

    private SurveyScannerMarkerRenderer() {
    }

    public static void accept(List<SurveyMarkersPayload.Marker> markers) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        if (activeLevel != level) {
            MARKERS.clear();
            activeLevel = level;
        }
        long expiresAt = System.currentTimeMillis() + MARKER_LIFETIME_MILLIS;
        for (SurveyMarkersPayload.Marker marker : markers) {
            MARKERS.put(marker.pos().immutable(), new ActiveMarker(marker.color(), marker.label(), expiresAt));
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Player player = minecraft.player;
        if (level == null || player == null) {
            MARKERS.clear();
            activeLevel = null;
            return;
        }
        if (activeLevel != level) {
            MARKERS.clear();
            activeLevel = level;
            return;
        }
        if (MARKERS.isEmpty()) {
            return;
        }

        long now = System.currentTimeMillis();
        List<Map.Entry<BlockPos, ActiveMarker>> visible = new ArrayList<>(MARKERS.size());
        Iterator<Map.Entry<BlockPos, ActiveMarker>> iterator = MARKERS.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, ActiveMarker> entry = iterator.next();
            BlockPos pos = entry.getKey();
            if (now >= entry.getValue().expiresAt()
                    || player.distanceToSqr(Vec3.atCenterOf(pos)) > MARKER_MAX_DISTANCE * MARKER_MAX_DISTANCE) {
                iterator.remove();
            } else {
                visible.add(entry);
            }
        }
        if (visible.isEmpty()) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(THROUGH_WALL_LINES);
        for (Map.Entry<BlockPos, ActiveMarker> entry : visible) {
            float red = ((entry.getValue().color() >> 16) & 0xFF) / 255.0F;
            float green = ((entry.getValue().color() >> 8) & 0xFF) / 255.0F;
            float blue = (entry.getValue().color() & 0xFF) / 255.0F;
            LevelRenderer.renderLineBox(pose, lines, new AABB(entry.getKey()), red, green, blue, 1.0F);
        }
        buffers.endBatch(THROUGH_WALL_LINES);
        pose.popPose();

        renderLabels(minecraft, player, event.getCamera().rotation(), camera, visible, pose, buffers);
        buffers.endBatch();
    }

    private static void renderLabels(Minecraft minecraft, Player player, org.joml.Quaternionf cameraRotation,
                                     Vec3 camera, List<Map.Entry<BlockPos, ActiveMarker>> markers,
                                     PoseStack pose, MultiBufferSource.BufferSource buffers) {
        Font font = minecraft.font;
        Vec3 playerPosition = player.position();
        Vec3 look = player.getLookAngle();
        for (Map.Entry<BlockPos, ActiveMarker> entry : markers) {
            BlockPos pos = entry.getKey();
            Vec3 center = Vec3.atCenterOf(pos);
            Vec3 toMarker = center.subtract(playerPosition);
            double distanceSquared = toMarker.lengthSqr();
            if (distanceSquared > LABEL_MAX_DISTANCE_SQUARED) {
                continue;
            }

            String label = entry.getValue().label();
            double distance = Math.sqrt(distanceSquared);
            if (distance > 0.0D) {
                Vec3 direction = toMarker.scale(1.0D / distance);
                if (Math.abs(look.x - direction.x) + Math.abs(look.y - direction.y)
                        + Math.abs(look.z - direction.z) < 0.15D) {
                    label += " " + (int) distance + "m";
                }
            }

            pose.pushPose();
            pose.translate(center.x - camera.x, center.y + 1.0D - camera.y, center.z - camera.z);
            pose.mulPose(cameraRotation);
            pose.scale(-LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);
            font.drawInBatch(Component.literal(label), -font.width(label) / 2.0F, 0.0F,
                    0xFF000000 | entry.getValue().color(), true, pose.last().pose(), buffers,
                    Font.DisplayMode.SEE_THROUGH, 0x40000000, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    private record ActiveMarker(int color, String label, long expiresAt) {
    }
}
