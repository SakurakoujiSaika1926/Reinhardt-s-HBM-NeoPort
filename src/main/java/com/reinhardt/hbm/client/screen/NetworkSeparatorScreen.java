package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.menu.NetworkSeparatorMenu;
import com.reinhardt.hbm.network.NetworkSeparatorControlPayload;
import com.reinhardt.hbm.power.PowerEndpoint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Layout and control positions match the latest 1.7.10 GUIDiode. */
public final class NetworkSeparatorScreen extends AbstractContainerScreen<NetworkSeparatorMenu> {
    private static final int CONTROL_ROW_X_OFFSET = -150;
    private EditBox throughput;
    private int priorityOrdinal;
    private boolean settingsSubmitted;

    public NetworkSeparatorScreen(NetworkSeparatorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 300;
        this.imageHeight = 1;
        this.inventoryLabelY = Integer.MAX_VALUE;
        this.titleLabelY = Integer.MAX_VALUE;
        this.priorityOrdinal = menu.priorityOrdinal();
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = this.width / 2 + CONTROL_ROW_X_OFFSET;
        this.throughput = new EditBox(this.font, this.leftPos, 100, 90, 20, Component.empty());
        this.throughput.setMaxLength(11);
        this.throughput.setValue(Long.toString(this.menu.configuredLimit()));
        addRenderableWidget(this.throughput);
        addRenderableWidget(Button.builder(priorityMessage(), button -> {
            this.priorityOrdinal = (this.priorityOrdinal + 1) % PowerEndpoint.ConnectionPriority.VALUES.length;
            button.setMessage(priorityMessage());
        }).bounds(this.leftPos + 170, 100, 90, 20).build());
        setInitialFocus(this.throughput);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(this.font, "Throughput:", this.width / 2 - 150, 80, 0xA0A0A0, false);
        graphics.drawString(this.font, "(max. 10,000,000,000 HE)", this.width / 2 - 150, 90, 0xA0A0A0, false);
        graphics.drawString(this.font, "Priority:", this.width / 2 + 20, 80, 0xA0A0A0, false);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        submitSettings();
        super.onClose();
    }

    @Override
    public void removed() {
        submitSettings();
        super.removed();
    }

    private void submitSettings() {
        if (this.settingsSubmitted) {
            return;
        }
        this.settingsSubmitted = true;
        if (this.throughput == null) {
            return;
        }
        boolean hasLimit = true;
        long limit = 0L;
        try {
            limit = Long.parseLong(this.throughput.getValue());
        } catch (NumberFormatException ignored) {
            hasLimit = false;
        }
        PacketDistributor.sendToServer(new NetworkSeparatorControlPayload(
                this.menu.blockPos(), hasLimit, limit, this.priorityOrdinal));
    }

    private Component priorityMessage() {
        return Component.literal(PowerEndpoint.ConnectionPriority.VALUES[this.priorityOrdinal].name());
    }
}
