package com.reinhardt.hbm.client;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.entity.NukeTorexEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Restores the 1.7.10 Torex shock-front camera and HUD shake on the client. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class LegacyNukeScreenShake {
    private static final int SHAKE_DURATION_MS = 1_500;
    private static final double SHOCK_FRONT_MAX_RANGE = 340.0D;
    private static long lastShakeStartedAt;
    private static long shakeStartedAt;
    private static boolean guiPosePushed;

    private LegacyNukeScreenShake() {
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (minecraft.level == null || player == null) {
            return;
        }

        AABB searchArea = player.getBoundingBox().inflate(SHOCK_FRONT_MAX_RANGE);
        long now = System.currentTimeMillis();
        for (NukeTorexEntity torex : minecraft.level.getEntitiesOfClass(NukeTorexEntity.class, searchArea)) {
            LegacyNukeScreenFlash.onTorexTick(torex);
            if (!torex.didPlaySound) {
                if (torex.tickCount >= 150) {
                    continue;
                }
                double frontRadius = (torex.tickCount * 1.5D + 1.0D) * 1.5D;
                if (player.distanceToSqr(torex) >= frontRadius * frontRadius) {
                    continue;
                }
                torex.didPlaySound = true;
            }

            if (!torex.didShake && now - lastShakeStartedAt > 1_000L) {
                torex.didShake = true;
                lastShakeStartedAt = now;
                shakeStartedAt = now;
                // The old renderer also fed the vanilla hurt tilt, so the
                // world camera shakes in addition to the original HUD offset.
                player.hurtTime = 15;
            }
        }
    }

    @SubscribeEvent
    public static void renderPre(RenderGuiEvent.Pre event) {
        guiPosePushed = false;
        if (shakeStartedAt == 0L) {
            return;
        }

        long now = System.currentTimeMillis();
        long elapsed = now - shakeStartedAt;
        if (elapsed < 0L || elapsed >= SHAKE_DURATION_MS) {
            return;
        }

        float intensity = (SHAKE_DURATION_MS - elapsed) / (float) SHAKE_DURATION_MS * 2.0F;
        float horizontal = Mth.clamp(Mth.sin(now * 0.02F), -0.7F, 0.7F) * 15.0F * intensity;
        float vertical = Mth.clamp(Mth.sin(now * 0.01F + 2.0F), -0.7F, 0.7F) * 3.0F * intensity;
        event.getGuiGraphics().pose().pushPose();
        event.getGuiGraphics().pose().translate(horizontal, vertical, 0.0F);
        guiPosePushed = true;
    }

    @SubscribeEvent
    public static void renderPost(RenderGuiEvent.Post event) {
        if (guiPosePushed) {
            event.getGuiGraphics().pose().popPose();
            guiPosePushed = false;
        }
    }
}
