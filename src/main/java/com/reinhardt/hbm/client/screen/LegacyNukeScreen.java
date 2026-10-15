package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.LegacyNukeDefinition;
import com.reinhardt.hbm.menu.LegacyNukeMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.Locale;

/** Exact 1.7.10 bomb schematics, including their component-state overlays. */
public final class LegacyNukeScreen extends AbstractContainerScreen<LegacyNukeMenu> {
    private static final ResourceLocation IVY_MIKE_OVERLAY =
            ReinhardtsHBM.id("textures/gui/weapon/ivymikeschematic.png");
    private EditBox balefireTimer;
    private boolean updatingTimer;

    public LegacyNukeScreen(LegacyNukeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        LegacyNukeDefinition definition = menu.definition();
        this.imageWidth = definition == LegacyNukeDefinition.TSAR ? 256 : 176;
        this.imageHeight = definition.guiHeight();
        this.inventoryLabelX = definition == LegacyNukeDefinition.TSAR ? 48 : 8;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.imageWidth / 2 - this.font.width(this.title) / 2;
        if (menu.definition() == LegacyNukeDefinition.BALEFIRE) {
            this.balefireTimer = new EditBox(this.font, this.leftPos + 94, this.topPos + 40,
                    29, 12, Component.translatable("gui.reinhardtshbm.nuke_fstbmb.timer"));
            this.balefireTimer.setTextColor(0xFF0000);
            this.balefireTimer.setTextColorUneditable(0x800000);
            this.balefireTimer.setBordered(false);
            this.balefireTimer.setMaxLength(3);
            this.balefireTimer.setFilter(value -> value.isEmpty() || value.chars().allMatch(Character::isDigit));
            setTimerText(menu.balefireTimer() / 20);
            this.balefireTimer.setResponder(this::sendTimerValue);
            addRenderableWidget(this.balefireTimer);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (balefireTimer != null && !balefireTimer.isFocused()) {
            int seconds = Math.max(1, Math.min(999, menu.balefireTimer() / 20));
            if (!balefireTimer.getValue().equals(Integer.toString(seconds))) {
                setTimerText(seconds);
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (menu.definition() == LegacyNukeDefinition.CUSTOM) {
            renderCustomPayloadTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (menu.definition() == LegacyNukeDefinition.BALEFIRE && !menu.balefireStarted()
                && mouseX >= leftPos + 142 && mouseX < leftPos + 160
                && mouseY >= topPos + 35 && mouseY < topPos + 53) {
            if (minecraft != null && minecraft.gameMode != null) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        ResourceLocation texture = texture(menu.definition());
        graphics.blit(texture, this.leftPos, this.topPos, 0.0F, 0.0F,
                this.imageWidth, this.imageHeight, 256, 256);
        switch (menu.definition()) {
            case GADGET, MAN -> renderImplosionAssembly(graphics);
            case MIKE -> renderMikeOverlays(graphics);
            case TSAR -> renderTsarOverlays(graphics);
            case FLEIJA -> renderFleijaOverlays(graphics);
            case SOLINIUM -> renderSoliniumOverlays(graphics);
            case N2 -> renderN2Overlay(graphics);
            case CUSTOM -> renderCustomOverlay(graphics);
            case BALEFIRE -> renderBalefireOverlays(graphics);
            case PROTOTYPE -> { }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 4210752, false);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                4210752, false);
        if (menu.definition() == LegacyNukeDefinition.BALEFIRE && menu.balefireBatteryType() > 0) {
            int totalSeconds = Math.max(0, menu.balefireTimer() / 20);
            String value = String.format(Locale.ROOT, "%02d:%02d", totalSeconds / 60, totalSeconds % 60);
            graphics.drawString(font, value, 69 - font.width(value) / 2, 92, 0xFF0000, false);
        }
    }

    private void renderImplosionAssembly(GuiGraphics graphics) {
        if (menu.slotHasExpectedItem(1)) blitSelf(graphics, 82, 19, 176, 0, 24, 24);
        if (menu.slotHasExpectedItem(2)) blitSelf(graphics, 106, 19, 200, 0, 24, 24);
        if (menu.slotHasExpectedItem(3)) blitSelf(graphics, 82, 43, 176, 24, 24, 24);
        if (menu.slotHasExpectedItem(4)) blitSelf(graphics, 106, 43, 200, 24, 24, 24);
        if (menu.isReady()) blitSelf(graphics, 134, 35, 176, 48, 16, 16);
    }

    private void renderMikeOverlays(GuiGraphics graphics) {
        if (menu.isReady() && !menu.isFilled()) blitSelf(graphics, 5, 35, 177, 1, 16, 16);
        if (menu.isFilled()) blitSelf(graphics, 5, 35, 177, 19, 16, 16);
        if (menu.slotHasExpectedItem(5)) blitSelf(graphics, 75, 25, 176, 49, 80, 36);
        if (menu.slotHasExpectedItem(6)) blitSelf(graphics, 79, 30, 180, 88, 58, 26);
        if (menu.slotHasExpectedItem(7)) blitSelf(graphics, 140, 30, 240, 88, 12, 26);
        renderLensQuadrants(graphics, 24, 20);
    }

    private void renderTsarOverlays(GuiGraphics graphics) {
        if (menu.isFilled()) {
            blitMike(graphics, 18, 50, 176, 18, 16, 16);
        } else if (menu.isReady()) {
            blitMike(graphics, 18, 50, 176, 0, 16, 16);
        }
        renderLensQuadrants(graphics, 40, 36);
        if (menu.slotHasExpectedItem(5)) blitMike(graphics, 91, 41, 176, 220, 80, 36);
    }

    private void renderLensQuadrants(GuiGraphics graphics, int baseX, int baseY) {
        for (int slot = 0; slot < 4; slot++) {
            if (!menu.slotHasExpectedItem(slot)) continue;
            switch (slot) {
                case 0 -> blitMike(graphics, baseX, baseY, 209, 1, 23, 23);
                case 2 -> blitMike(graphics, baseX + 23, baseY, 232, 1, 23, 23);
                case 1 -> blitMike(graphics, baseX, baseY + 23, 209, 24, 23, 23);
                case 3 -> blitMike(graphics, baseX + 23, baseY + 23, 232, 24, 23, 23);
                default -> { }
            }
        }
    }

    private void renderFleijaOverlays(GuiGraphics graphics) {
        if (menu.slotHasExpectedItem(0)) blitSelf(graphics, 7, 88, 176, 0, 30, 20);
        if (menu.slotHasExpectedItem(1)) blitSelf(graphics, 139, 88, 206, 0, 30, 20);
        if (menu.slotHasExpectedItem(2)) blitSelf(graphics, 57, 77, 176, 62, 18, 14);
        if (menu.slotHasExpectedItem(3)) blitSelf(graphics, 57, 91, 176, 76, 18, 14);
        if (menu.slotHasExpectedItem(4)) blitSelf(graphics, 57, 105, 176, 90, 18, 14);
        if (menu.slotHasExpectedItem(5)) blitSelf(graphics, 85, 77, 176, 20, 18, 15);
        if (menu.slotHasExpectedItem(6)) blitSelf(graphics, 103, 77, 194, 20, 18, 15);
        if (menu.slotHasExpectedItem(7)) blitSelf(graphics, 85, 92, 176, 35, 18, 12);
        if (menu.slotHasExpectedItem(8)) blitSelf(graphics, 103, 92, 194, 35, 18, 12);
        if (menu.slotHasExpectedItem(9)) blitSelf(graphics, 85, 104, 176, 47, 18, 15);
        if (menu.slotHasExpectedItem(10)) blitSelf(graphics, 103, 104, 194, 47, 18, 15);
    }

    private void renderSoliniumOverlays(GuiGraphics graphics) {
        int[][] overlays = {
                {24, 84, 0, 222, 22, 14}, {46, 84, 22, 222, 18, 14},
                {76, 84, 52, 222, 18, 14}, {94, 84, 70, 222, 22, 14},
                {64, 84, 40, 222, 12, 28}, {24, 98, 0, 236, 22, 14},
                {46, 98, 22, 236, 18, 14}, {76, 98, 52, 236, 18, 14},
                {94, 98, 70, 236, 22, 14}
        };
        for (int slot = 0; slot < overlays.length; slot++) {
            if (menu.slotHasExpectedItem(slot)) {
                int[] o = overlays[slot];
                blitSelf(graphics, o[0], o[1], o[2], o[3], o[4], o[5]);
            }
        }
        if (menu.isReady()) blitSelf(graphics, 134, 90, 176, 0, 16, 16);
    }

    private void renderN2Overlay(GuiGraphics graphics) {
        int count = 0;
        for (int slot = 0; slot < 12; slot++) if (menu.slotHasExpectedItem(slot)) count++;
        if (count > 0) blitSelf(graphics, 35, 120 - 6 * count, 176, 0, 34, 6 * count);
    }

    private void renderCustomOverlay(GuiGraphics graphics) {
        if (menu.payloadEuph() > 0) blitSelf(graphics, 142, 89, 176, 108, 18, 18);
        else if (menu.payloadSchrab() > 0) blitSelf(graphics, 106, 89, 176, 90, 18, 18);
        else if (menu.payloadAmat() > 0) blitSelf(graphics, 70, 89, 176, 54, 18, 18);
        else if (menu.payloadHydro() > 0) blitSelf(graphics, 52, 89, 176, 36, 18, 18);
        else if (menu.payloadNuke() > 0) blitSelf(graphics, 34, 89, 176, 18, 18, 18);
        else if (menu.payloadTnt() > 0) blitSelf(graphics, 16, 89, 176, 0, 18, 18);
        if (menu.payloadDirty() > 0 && menu.payloadNuke() > 0
                && menu.payloadAmat() == 0 && menu.payloadSchrab() == 0 && menu.payloadEuph() == 0) {
            blitSelf(graphics, 88, 89, 176, 72, 18, 18);
        }
    }

    private void renderBalefireOverlays(GuiGraphics graphics) {
        if (menu.slotHasExpectedItem(0)) blitSelf(graphics, 19, 90, 176, 0, 30, 16);
        if (menu.balefireBatteryType() == 1) blitSelf(graphics, 88, 93, 176, 16, 18, 10);
        if (menu.balefireBatteryType() == 2) blitSelf(graphics, 88, 93, 194, 16, 18, 10);
        if (menu.balefireStarted()) blitSelf(graphics, 142, 35, 176, 26, 18, 18);
    }

    private void renderCustomPayloadTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int relativeX = mouseX - leftPos;
        int relativeY = mouseY - topPos;
        if (relativeY < 89 || relativeY >= 107) return;
        int index = (relativeX - 16) / 18;
        if (relativeX < 16 || index < 0 || index > 7 || index == 6) return;
        List<Component> tooltip = switch (index) {
            case 0 -> payloadTooltip("Conventional explosives", menu.payloadTnt(), 150,
                    "N² behavior starts at level 75");
            case 1 -> payloadTooltip("Nuclear", menu.payloadNuke(), 200,
                    "Requires TNT level 16; adds fallout");
            case 2 -> payloadTooltip("Thermonuclear", menu.payloadHydro(), 350,
                    "Requires nuclear level 100; salted fallout ×0.25");
            case 3 -> payloadTooltip("Antimatter / Balefire", menu.payloadAmat(), 350,
                    "Requires nuclear level 50");
            case 4 -> payloadTooltip("Salted", menu.payloadDirty(), 100,
                    "Extends nuclear and thermonuclear fallout");
            case 5 -> payloadTooltip("Schrabidium", menu.payloadSchrab(), 250,
                    "Requires nuclear level 50; subject to field suppression");
            case 7 -> List.of(Component.literal("Ice cream / Euphemium").withStyle(ChatFormatting.YELLOW),
                    Component.literal("Level " + format(menu.payloadEuph())));
            default -> List.of();
        };
        if (!tooltip.isEmpty()) graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
    }

    private static List<Component> payloadTooltip(String name, float value, int cap, String rule) {
        return List.of(
                Component.literal(name + " (Level " + format(value) + ")").withStyle(ChatFormatting.YELLOW),
                Component.literal("Cap: " + cap),
                Component.literal(rule).withStyle(ChatFormatting.GRAY));
    }

    private static String format(float value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private void sendTimerValue(String text) {
        if (updatingTimer || text.isEmpty() || minecraft == null || minecraft.gameMode == null) return;
        try {
            int seconds = Math.max(1, Math.min(999, Integer.parseInt(text)));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 1_000 + seconds);
        } catch (NumberFormatException ignored) {
        }
    }

    private void setTimerText(int seconds) {
        if (balefireTimer == null) return;
        updatingTimer = true;
        balefireTimer.setValue(Integer.toString(Math.max(1, Math.min(999, seconds))));
        updatingTimer = false;
    }

    private static ResourceLocation texture(LegacyNukeDefinition definition) {
        String name = switch (definition) {
            case GADGET -> "gadgetschematic";
            case MAN -> "fatmanschematic";
            case MIKE -> "ivymikeschematic";
            case TSAR -> "tsarbombaschematic";
            case FLEIJA -> "fleijaschematic";
            case PROTOTYPE -> "gui_prototype";
            case SOLINIUM -> "soliniumschematic";
            case N2 -> "n2schematic";
            case CUSTOM -> "gunbombschematic";
            case BALEFIRE -> "fstbmbschematic";
        };
        return ReinhardtsHBM.id("textures/gui/weapon/" + name + ".png");
    }

    private void blitSelf(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(texture(menu.definition()), leftPos + x, topPos + y, (float) u, (float) v,
                width, height, 256, 256);
    }

    private void blitMike(GuiGraphics graphics, int x, int y, int u, int v, int width, int height) {
        graphics.blit(IVY_MIKE_OVERLAY, leftPos + x, topPos + y, (float) u, (float) v,
                width, height, 256, 256);
    }
}
