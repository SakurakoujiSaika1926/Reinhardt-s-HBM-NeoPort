package com.reinhardt.hbm.client;

import com.reinhardt.hbm.ReinhardtsHBM;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Restores the 1.7.10 item/block "hold Shift for more information" fallback
 * for registered content whose description is stored in a legacy .desc key
 * but whose modern item class does not append a tooltip of its own.
 */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class LegacyItemDetailsTooltip {
    private static final String HOLD_SHIFT_KEY = "desc.reinhardtshbm.tooltip.hold_shift";
    private static final int MAX_INDEXED_LINES = 32;

    private LegacyItemDetailsTooltip() {
    }

    @SubscribeEvent
    public static void appendLegacyDetails(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null || !ReinhardtsHBM.MOD_ID.equals(id.getNamespace())) {
            return;
        }

        Language language = Language.getInstance();
        List<Component> details = detailsFor(id, language);
        if (details.isEmpty() || hasNativeDetails(event.getToolTip(), stack, id)) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        if (Screen.hasShiftDown()) {
            for (Component detail : details) {
                if (!containsText(tooltip, detail.getString())) {
                    tooltip.add(detail.copy().withStyle(ChatFormatting.YELLOW));
                }
            }
        } else if (!containsText(tooltip, language.getOrDefault(HOLD_SHIFT_KEY))) {
            tooltip.add(Component.translatable(HOLD_SHIFT_KEY)
                    .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }
    }

    private static List<Component> detailsFor(ResourceLocation id, Language language) {
        List<Component> details = new ArrayList<>();
        String itemBase = "item." + id.getNamespace() + "." + id.getPath() + ".desc";
        String blockBase = "block." + id.getNamespace() + "." + id.getPath() + ".desc";
        appendDescription(details, itemBase, language);
        if (details.isEmpty()) {
            appendDescription(details, blockBase, language);
        }
        return details;
    }

    private static void appendDescription(List<Component> target, String baseKey, Language language) {
        String description = language.getOrDefault(baseKey);
        if (!description.equals(baseKey)) {
            for (String line : description.split("\\$", -1)) {
                if (!line.isBlank()) {
                    target.add(Component.literal(line));
                }
            }
            return;
        }

        for (int line = 1; line <= MAX_INDEXED_LINES; line++) {
            String key = baseKey + "." + line;
            String text = language.getOrDefault(key);
            if (text.equals(key)) {
                if (line == 1) {
                    return;
                }
                break;
            }
            if (!text.isBlank()) {
                target.add(Component.literal(text));
            }
        }
    }

    private static boolean hasNativeDetails(List<Component> tooltip, ItemStack stack, ResourceLocation id) {
        if (tooltip.size() <= 1) {
            return false;
        }

        Set<String> titleLines = new HashSet<>();
        titleLines.add(normalize(stack.getHoverName().getString()));
        titleLines.add(normalize(Component.translatable("item." + id.getNamespace() + "." + id.getPath()).getString()));
        titleLines.add(normalize(Component.translatable("block." + id.getNamespace() + "." + id.getPath()).getString()));
        String holdShift = normalize(Component.translatable(HOLD_SHIFT_KEY).getString());

        for (int line = 1; line < tooltip.size(); line++) {
            String text = normalize(tooltip.get(line).getString());
            if (!text.isBlank() && !titleLines.contains(text) && !holdShift.equals(text)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsText(List<Component> tooltip, String text) {
        String normalized = normalize(text);
        for (Component line : tooltip) {
            if (normalize(line.getString()).equals(normalized)) {
                return true;
            }
        }
        return false;
    }

    private static String normalize(String text) {
        return text.replaceAll("(?i)§[0-9A-FK-OR]", "").trim().toLowerCase(Locale.ROOT);
    }
}
