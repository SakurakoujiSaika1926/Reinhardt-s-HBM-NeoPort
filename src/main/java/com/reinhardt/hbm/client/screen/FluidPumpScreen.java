package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.blockentity.FluidPumpBlockEntity;
import com.reinhardt.hbm.menu.FluidPumpMenu;
import com.reinhardt.hbm.network.FluidPumpControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/** Layout and deferred settings update match the latest 1.7.10 GUIPump. */
public final class FluidPumpScreen extends AbstractContainerScreen<FluidPumpMenu> {
    private EditBox throughput;
    private int pressure;
    private int priorityOrdinal;
    private boolean settingsSubmitted;

    public FluidPumpScreen(FluidPumpMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 300;
        this.imageHeight = 1;
        this.inventoryLabelY = Integer.MAX_VALUE;
        this.titleLabelY = Integer.MAX_VALUE;
        this.pressure = menu.pressure();
        this.priorityOrdinal = menu.priority().ordinal();
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = this.width / 2 - 150;
        this.throughput = new EditBox(this.font, this.leftPos, 100, 90, 20, Component.empty());
        this.throughput.setMaxLength(5);
        this.throughput.setValue(Integer.toString(this.menu.bufferSize()));
        addRenderableWidget(this.throughput);
        addRenderableWidget(Button.builder(pressureMessage(), button -> {
            this.pressure++;
            if (this.pressure > 5) {
                this.pressure = 0;
            }
            button.setMessage(pressureMessage());
        }).bounds(this.leftPos + 100, 100, 90, 20).build());
        addRenderableWidget(Button.builder(priorityMessage(), button -> {
            this.priorityOrdinal = (this.priorityOrdinal + 1) % FluidPumpBlockEntity.Priority.values().length;
            button.setMessage(priorityMessage());
        }).bounds(this.leftPos + 200, 100, 90, 20).build());
        setInitialFocus(this.throughput);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.fluid.throughput"),
                this.width / 2 - 150, 80, 0xA0A0A0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.fluid.throughput.limit",
                        String.format(Locale.ROOT, "%,d", FluidPumpBlockEntity.MAX_BUFFER_SIZE)),
                this.width / 2 - 150, 90, 0xA0A0A0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.fluid.pressure"),
                this.width / 2 - 50, 80, 0xA0A0A0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.fluid.priority"),
                this.width / 2 + 50, 80, 0xA0A0A0, false);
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
        boolean hasBufferSize = true;
        int bufferSize = 0;
        try {
            bufferSize = Integer.parseInt(this.throughput.getValue());
        } catch (NumberFormatException ignored) {
            hasBufferSize = false;
        }
        PacketDistributor.sendToServer(new FluidPumpControlPayload(
                this.menu.blockPos(), hasBufferSize, bufferSize, this.pressure, this.priorityOrdinal));
    }

    private Component pressureMessage() {
        return Component.translatable("info.reinhardtshbm.fluid.pressure", this.pressure);
    }

    private Component priorityMessage() {
        return Component.translatable(priorityKey(FluidPumpBlockEntity.Priority.values()[this.priorityOrdinal]));
    }

    /**
     * Static key per priority. Building the key with string concatenation would
     * add an audited dynamic translation family to the release gate for no
     * benefit, because the enum values are fixed.
     */
    private static String priorityKey(FluidPumpBlockEntity.Priority priority) {
        return switch (priority) {
            case LOWEST -> "gui.reinhardtshbm.fluid.priority.lowest";
            case LOW -> "gui.reinhardtshbm.fluid.priority.low";
            case NORMAL -> "gui.reinhardtshbm.fluid.priority.normal";
            case HIGH -> "gui.reinhardtshbm.fluid.priority.high";
            case HIGHEST -> "gui.reinhardtshbm.fluid.priority.highest";
        };
    }
}
