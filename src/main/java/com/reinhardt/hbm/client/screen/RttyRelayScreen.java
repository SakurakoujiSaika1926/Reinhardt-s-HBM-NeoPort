package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RadioTorchBlockEntity;
import com.reinhardt.hbm.client.screen.widget.SearchEditBox;
import com.reinhardt.hbm.menu.RttyRelayMenu;
import com.reinhardt.hbm.network.RttyRelayControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

public final class RttyRelayScreen extends AbstractContainerScreen<RttyRelayMenu> {
    private static final ResourceLocation TEXTURE =
            ReinhardtsHBM.id("textures/gui/machine/gui_rtty_relay.png");
    private static final int TEXTURE_SIZE = 256;

    private EditBox channel;
    private EditBox expression;
    private boolean polling;

    public RttyRelayScreen(RttyRelayMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 256;
        imageHeight = 78;
    }

    @Override
    protected void init() {
        super.init();
        RadioTorchBlockEntity relay = relay();
        polling = relay != null && relay.relayPolling();
        channel = textField(leftPos + 29, topPos + 21, 82, RadioTorchBlockEntity.CHANNEL_LIMIT,
                relay == null ? "" : relay.relayChannel());
        expression = textField(leftPos + 11, topPos + 57, 212, 100,
                relay == null ? "" : relay.relayExpression());
        addRenderableWidget(channel);
        addRenderableWidget(expression);
        titleLabelX = imageWidth / 2 - font.width(title) / 2;
    }

    private EditBox textField(int x, int y, int width, int maxLength, String value) {
        SearchEditBox field = new SearchEditBox(font, x, y, width, 14, Component.empty());
        field.setTextColor(0x00FF00);
        field.setTextColorUneditable(0x00FF00);
        field.setBordered(false);
        field.setMaxLength(maxLength);
        field.setValue(value);
        return field;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight,
                TEXTURE_SIZE, TEXTURE_SIZE);
        if (polling) {
            graphics.blit(TEXTURE, leftPos + 173, topPos + 17, 0, 78, 18, 18,
                    TEXTURE_SIZE, TEXTURE_SIZE);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, 6, 0x404040, false);
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (isHovering(173, 17, 18, 18, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font, List.of(Component.translatable(
                    polling ? "gui.reinhardtshbm.rtty.polling" : "gui.reinhardtshbm.rtty.state_change")),
                    mouseX, mouseY);
            return;
        }
        if (isHovering(209, 17, 18, 18, mouseX, mouseY)) {
            graphics.renderComponentTooltip(font,
                    List.of(Component.translatable("gui.reinhardtshbm.radio.save")), mouseX, mouseY);
            return;
        }
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isHovering(173, 17, 18, 18, mouseX, mouseY)) {
            polling = !polling;
            PacketDistributor.sendToServer(new RttyRelayControlPayload(menu.blockPos(),
                    RttyRelayControlPayload.ACTION_POLLING, polling, "", ""));
            click();
            return true;
        }
        if (button == 0 && isHovering(209, 17, 18, 18, mouseX, mouseY)) {
            PacketDistributor.sendToServer(new RttyRelayControlPayload(menu.blockPos(),
                    RttyRelayControlPayload.ACTION_SAVE, polling,
                    channel == null ? "" : channel.getValue(),
                    expression == null ? "" : expression.getValue()));
            click();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private RadioTorchBlockEntity relay() {
        return minecraft != null && minecraft.level != null
                && minecraft.level.getBlockEntity(menu.blockPos()) instanceof RadioTorchBlockEntity relay
                ? relay : null;
    }

    private void click() {
        if (minecraft != null) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
