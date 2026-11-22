package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.menu.TransporterRocketMenu;
import com.reinhardt.hbm.network.TransporterRocketControlPayload;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Pixel-for-pixel geometry port of {@code GUITransporterRocket}. */
public final class TransporterRocketScreen extends AbstractContainerScreen<TransporterRocketMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/machine/gui_transporter.png");
    private EditBox transporterName;
    private int lastThreshold = -1;
    private String lastName = "";

    public TransporterRocketScreen(TransporterRocketMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 230;
        imageHeight = 236;
        inventoryLabelX = 8;
        inventoryLabelY = 140;
    }

    @Override
    protected void init() {
        super.init();
        titleLabelX = imageWidth / 2 - font.width(title) / 2;
        titleLabelY = 5;
        transporterName = new EditBox(font, leftPos + 8, topPos + 12, 122, 12, Component.empty());
        transporterName.setTextColor(0x00FF00);
        transporterName.setTextColorUneditable(0x00FF00);
        transporterName.setBordered(false);
        transporterName.setMaxLength(64);
        if (lastName.isEmpty()) lastName = menu.transporterName();
        transporterName.setValue(lastName);
        transporterName.setResponder(ignored -> submit());
        addRenderableWidget(transporterName);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        for (int index = 0; index < 8; index++) {
            int x = index < 4 ? 8 + index * 18 : 98 + (index - 4) * 18;
            if (isHovering(x, 70, 16, 34, mouseX, mouseY)) tankTooltip(graphics, mouseX, mouseY, index);
        }
        for (int index = 0; index < 2; index++) {
            if (isHovering(188 + index * 18, 18, 16, 70, mouseX, mouseY)) tankTooltip(graphics, mouseX, mouseY, 8 + index);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        int sliderX = 100 + (int) (menu.thresholdExponent() * 6.78F);
        graphics.blit(TEXTURE, leftPos + sliderX, topPos + 122, imageWidth, 0, 4, 15, 256, 256);
        for (int index = 0; index < 8; index++) {
            int x = index < 4 ? 8 + index * 18 : 98 + (index - 4) * 18;
            drawTank(graphics, x, 70, 16, 34, index);
        }
        for (int index = 0; index < 2; index++) drawTank(graphics, 188 + index * 18, 18, 16, 70, 8 + index);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0xFF404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xFF404040, false);
        String multiplier = "x" + (menu.thresholdExponent() == 0 ? 0 : 1 << (menu.thresholdExponent() - 1));
        graphics.drawString(font, multiplier, 167 - font.width(multiplier), 12, 0xFFFFFFFF, true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inside(mouseX, mouseY, 98, 120, 74, 20)) {
            updateThreshold(mouseX);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0 && inside(mouseX, mouseY, 98, 120, 74, 20)) {
            updateThreshold(mouseX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    private void updateThreshold(double mouseX) {
        int threshold = Math.clamp((int) ((mouseX - (leftPos + 98)) / 6.78D), 0, 10);
        if (threshold != lastThreshold) {
            lastThreshold = threshold;
            PacketDistributor.sendToServer(new TransporterRocketControlPayload(menu.blockPos(), threshold,
                    transporterName == null ? lastName : transporterName.getValue()));
        }
    }

    private void submit() {
        String name = transporterName == null ? lastName : transporterName.getValue();
        if (!name.equals(lastName) || lastThreshold != menu.thresholdExponent()) {
            lastName = name;
            if (lastThreshold < 0) lastThreshold = menu.thresholdExponent();
            PacketDistributor.sendToServer(new TransporterRocketControlPayload(menu.blockPos(), lastThreshold, name));
        }
    }

    private void drawTank(GuiGraphics graphics, int x, int y, int width, int height, int tank) {
        int amount = menu.tankAmount(tank);
        int capacity = menu.tankCapacity(tank);
        HbmFluidDefinition fluid = HbmFluids.byOldId(menu.tankTypeId(tank)).orElse(HbmFluids.none());
        if (amount <= 0 || capacity <= 0 || fluid.isNone()) return;
        int filled = Math.max(1, amount * height / capacity);
        int colour = 0xFF000000 | fluid.color();
        graphics.fill(leftPos + x, topPos + y + height - filled, leftPos + x + width, topPos + y + height, colour);
    }

    private void tankTooltip(GuiGraphics graphics, int mouseX, int mouseY, int tank) {
        HbmFluidDefinition fluid = HbmFluids.byOldId(menu.tankTypeId(tank)).orElse(HbmFluids.none());
        Component name = fluid.isNone() ? Component.translatable("hbmfluid.none") : Component.translatable(fluid.translationKey());
        graphics.renderComponentTooltip(font, List.of(name,
                Component.literal(menu.tankAmount(tank) + "/" + menu.tankCapacity(tank) + " mB")), mouseX, mouseY);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width && mouseY >= topPos + y && mouseY < topPos + y + height;
    }
}
