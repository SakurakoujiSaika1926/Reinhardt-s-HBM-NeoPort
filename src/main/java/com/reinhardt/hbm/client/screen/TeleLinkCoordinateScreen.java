package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.item.TeleLinkItem;
import com.reinhardt.hbm.network.TeleLinkCoordinateActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Compact direct-coordinate editor for TeleLinkers. */
public final class TeleLinkCoordinateScreen extends Screen {
    private static final int WIDTH = 214;
    private static final int HEIGHT = 142;
    private final int initialX;
    private final int initialY;
    private final int initialZ;
    private final String initialDimension;
    private final InteractionHand hand;
    private int leftPos;
    private int topPos;
    private EditBox xField;
    private EditBox yField;
    private EditBox zField;
    private EditBox dimensionField;

    private TeleLinkCoordinateScreen(int x, int y, int z, String dimension, boolean offhand) {
        super(Component.translatable("gui.reinhardtshbm.telelink_coordinate"));
        this.initialX = x;
        this.initialY = y;
        this.initialZ = z;
        this.initialDimension = dimension;
        this.hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public static void open(int x, int y, int z, String dimension, boolean offhand) {
        Minecraft.getInstance().setScreen(new TeleLinkCoordinateScreen(x, y, z, dimension, offhand));
    }

    @Override
    protected void init() {
        this.leftPos = (this.width - WIDTH) / 2;
        this.topPos = (this.height - HEIGHT) / 2;
        this.xField = coordinateField(this.leftPos + 58, this.topPos + 30, Integer.toString(this.initialX));
        this.yField = coordinateField(this.leftPos + 58, this.topPos + 51, Integer.toString(this.initialY));
        this.zField = coordinateField(this.leftPos + 58, this.topPos + 72, Integer.toString(this.initialZ));
        this.dimensionField = new EditBox(this.font, this.leftPos + 58, this.topPos + 93, 136, 16, Component.empty());
        this.dimensionField.setValue(this.initialDimension);
        this.dimensionField.setMaxLength(128);
        this.dimensionField.setFilter(value -> value.isEmpty() || ResourceLocation.tryParse(value) != null);
        addRenderableWidget(this.xField);
        addRenderableWidget(this.yField);
        addRenderableWidget(this.zField);
        addRenderableWidget(this.dimensionField);
        addRenderableWidget(Button.builder(Component.translatable("gui.reinhardtshbm.telelink_coordinate.save"), button -> submit())
                .bounds(this.leftPos + 117, this.topPos + 116, 77, 20).build());
        setInitialFocus(this.xField);
    }

    private EditBox coordinateField(int x, int y, String initialValue) {
        EditBox field = new EditBox(this.font, x, y, 136, 16, Component.empty());
        field.setValue(initialValue);
        field.setMaxLength(11);
        field.setFilter(value -> value.matches("-?[0-9]*"));
        return field;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(this.leftPos, this.topPos, this.leftPos + WIDTH, this.topPos + HEIGHT, 0xEE171717);
        graphics.fill(this.leftPos, this.topPos, this.leftPos + WIDTH, this.topPos + 1, 0xFF8A8A8A);
        graphics.fill(this.leftPos, this.topPos + HEIGHT - 1, this.leftPos + WIDTH, this.topPos + HEIGHT, 0xFF8A8A8A);
        graphics.fill(this.leftPos, this.topPos, this.leftPos + 1, this.topPos + HEIGHT, 0xFF8A8A8A);
        graphics.fill(this.leftPos + WIDTH - 1, this.topPos, this.leftPos + WIDTH, this.topPos + HEIGHT, 0xFF8A8A8A);
        graphics.drawCenteredString(this.font, this.title, this.leftPos + WIDTH / 2, this.topPos + 10, 0xFFFFFF);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.telelink_coordinate.x"), this.leftPos + 16, this.topPos + 34, 0xC0C0C0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.telelink_coordinate.y"), this.leftPos + 16, this.topPos + 55, 0xC0C0C0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.telelink_coordinate.z"), this.leftPos + 16, this.topPos + 76, 0xC0C0C0, false);
        graphics.drawString(this.font, Component.translatable("gui.reinhardtshbm.telelink_coordinate.dimension"), this.leftPos + 16, this.topPos + 97, 0xC0C0C0, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 257 || keyCode == 335) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void submit() {
        Integer x = parseCoordinate(this.xField.getValue());
        Integer y = parseCoordinate(this.yField.getValue());
        Integer z = parseCoordinate(this.zField.getValue());
        String dimension = this.dimensionField.getValue();
        if (x == null || y == null || z == null || ResourceLocation.tryParse(dimension) == null) {
            return;
        }
        PacketDistributor.sendToServer(new TeleLinkCoordinateActionPayload(x, y, z, dimension, this.hand == InteractionHand.OFF_HAND));
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        this.onClose();
    }

    private static Integer parseCoordinate(String value) {
        try {
            return value.isEmpty() ? null : Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.minecraft == null || this.minecraft.player == null) {
            return;
        }
        ItemStack held = this.minecraft.player.getItemInHand(this.hand);
        if (!(held.getItem() instanceof TeleLinkItem)) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
