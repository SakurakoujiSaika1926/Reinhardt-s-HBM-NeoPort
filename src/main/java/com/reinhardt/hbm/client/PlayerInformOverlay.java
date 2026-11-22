package com.reinhardt.hbm.client;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.network.PlayerInformPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class PlayerInformOverlay {
    private static final Map<Integer, Line> LINES = new HashMap<>();

    private PlayerInformOverlay() {
    }

    public static void accept(PlayerInformPayload payload) {
        Component message = payload.translated()
                ? Component.translatable(payload.message(), payload.args().stream()
                        .map(arg -> arg.startsWith("@") ? Component.translatable(arg.substring(1)) : arg)
                        .toArray())
                : Component.literal(payload.message());
        int lifetimeMillis = payload.lifetimeMillis() > 0 ? payload.lifetimeMillis() : 1_000;
        LINES.put(payload.line(), new Line(message, payload.color(), System.currentTimeMillis(), lifetimeMillis));
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || LINES.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        LINES.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
        if (LINES.isEmpty()) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = minecraft.font;
        List<Map.Entry<Integer, Line>> lines = new ArrayList<>(LINES.entrySet());
        lines.sort(Comparator
                .comparingInt((Map.Entry<Integer, Line> entry) -> entry.getValue().lifetimeMillis())
                .thenComparingInt(Map.Entry::getKey));

        int x = 15;
        int y = 15;
        int widest = 0;
        for (Map.Entry<Integer, Line> entry : lines) {
            widest = Math.max(widest, font.width(entry.getValue().message()));
        }
        graphics.fill(x - 5, y - 5, x + widest + 5, y + lines.size() * 10 + 2, 0x80404040);

        for (int index = 0; index < lines.size(); index++) {
            Line line = lines.get(index).getValue();
            int elapsed = (int) (now - line.startedAtMillis());
            int alpha = Math.max(Math.min(510 * (line.lifetimeMillis() - elapsed) / line.lifetimeMillis(), 255), 5);
            int color = (alpha << 24) | (line.color() & 0xFFFFFF);
            graphics.drawString(font, line.message(), x, y + index * 10, color, false);
        }
    }

    private record Line(Component message, int color, long startedAtMillis, int lifetimeMillis) {
        private long expiresAt() {
            return startedAtMillis + lifetimeMillis;
        }
    }
}
