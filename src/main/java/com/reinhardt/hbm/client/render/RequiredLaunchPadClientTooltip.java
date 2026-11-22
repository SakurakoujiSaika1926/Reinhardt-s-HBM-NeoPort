package com.reinhardt.hbm.client.render;

import com.reinhardt.hbm.item.RequiredLaunchPadTooltip;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Renders a small launch-pad item icon and translated name as one tooltip row. */
public final class RequiredLaunchPadClientTooltip implements ClientTooltipComponent {
    private final Component label;
    private final java.util.List<ItemStack> launchDevices;

    public RequiredLaunchPadClientTooltip(RequiredLaunchPadTooltip tooltip) {
        this.label = tooltip.label();
        this.launchDevices = tooltip.launchDevices().stream().map(ItemStack::copy).toList();
    }

    @Override
    public int getHeight() {
        return this.launchDevices.size() * 20;
    }

    @Override
    public int getWidth(Font font) {
        int labelWidth = font.width(this.label);
        return this.launchDevices.stream()
                .mapToInt(device -> labelWidth + 4 + 16 + 4 + font.width(device.getHoverName()))
                .max().orElse(labelWidth);
    }

    @Override
    public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
        int labelWidth = font.width(this.label);
        for (int i = 0; i < this.launchDevices.size(); i++) {
            int rowY = y + i * 20;
            if (i == 0) {
                graphics.drawString(font, this.label, x, rowY + 5, 0xAAAAAA, false);
            }
            ItemStack device = this.launchDevices.get(i);
            int iconX = x + labelWidth + 4;
            graphics.renderItem(device, iconX, rowY + 1);
            graphics.drawString(font, device.getHoverName(), iconX + 20, rowY + 5, 0xFFFFFF, false);
        }
    }
}
