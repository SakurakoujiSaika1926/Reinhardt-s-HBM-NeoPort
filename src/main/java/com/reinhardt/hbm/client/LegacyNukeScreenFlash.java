package com.reinhardt.hbm.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmClientConfig;
import com.reinhardt.hbm.entity.NukeTorexEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Restores the 1.7.10 additive white HUD flash at the start of a nuclear Torex. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class LegacyNukeScreenFlash {
    private static final long FLASH_DURATION_MS = 5_000L;
    private static final long FLASH_COOLDOWN_MS = 1_000L;
    private static final RenderType ADDITIVE_FLASH = RenderType.create(
            "reinhardtshbm_nuke_screen_flash",
            DefaultVertexFormat.POSITION_COLOR,
            VertexFormat.Mode.QUADS,
            256,
            false,
            true,
            RenderType.CompositeState.builder()
                    .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setDepthTestState(RenderStateShard.NO_DEPTH_TEST)
                    .setCullState(RenderStateShard.NO_CULL)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setOutputState(RenderStateShard.MAIN_TARGET)
                    .createCompositeState(false)
    );

    private static long lastFlashStartedAt;
    private static long flashStartedAt;

    private LegacyNukeScreenFlash() {
    }

    /** Called from the shared tracked-Torex tick scan used by screen shake. */
    public static void onTorexTick(NukeTorexEntity torex) {
        if (torex.tickCount < 10) {
            startFlashWithLegacyCooldown();
        }
    }

    private static void startFlashWithLegacyCooldown() {
        long now = System.currentTimeMillis();
        if (now - lastFlashStartedAt <= FLASH_COOLDOWN_MS) {
            return;
        }
        lastFlashStartedAt = now;
        flashStartedAt = now;
    }

    @SubscribeEvent
    public static void renderBeforeCrosshair(RenderGuiLayerEvent.Pre event) {
        if (!VanillaGuiLayers.CROSSHAIR.equals(event.getName())
                || flashStartedAt == 0L
                || !HbmClientConfig.ENABLE_NUKE_HUD_FLASH.get()) {
            return;
        }

        long remaining = FLASH_DURATION_MS - (System.currentTimeMillis() - flashStartedAt);
        if (remaining <= 0L) {
            return;
        }

        int alpha = Math.min(255, (int) (remaining * 255.0D / FLASH_DURATION_MS));
        if (alpha <= 0) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        event.getGuiGraphics().fill(ADDITIVE_FLASH,
                0, 0,
                minecraft.getWindow().getGuiScaledWidth(), minecraft.getWindow().getGuiScaledHeight(),
                (alpha << 24) | 0x00FFFFFF);
    }
}
