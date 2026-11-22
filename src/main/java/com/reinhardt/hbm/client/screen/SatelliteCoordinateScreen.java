package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacySatelliteCoordinateItem;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.network.SatelliteCoordinateActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Direct 176x126 port of 1.7.10's {@code GUIScreenSatCoord}. */
public final class SatelliteCoordinateScreen extends Screen {
    private static final ResourceLocation TEXTURE =
            ReinhardtsHBM.id("textures/gui/satellites/gui_sat_coord.png");
    private static final int WIDTH = 176;
    private static final int HEIGHT = 126;

    private final int frequency;
    private final boolean connected;
    private final InteractionHand hand;
    private int leftPos;
    private int topPos;
    private EditBox xField;
    private EditBox yField;
    private EditBox zField;

    private SatelliteCoordinateScreen(int frequency, boolean connected, boolean offhand) {
        super(Component.translatable("gui.reinhardtshbm.satellite_coordinate"));
        this.frequency = frequency;
        this.connected = connected;
        this.hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    public static void open(int frequency, boolean connected, boolean offhand) {
        Minecraft.getInstance().setScreen(new SatelliteCoordinateScreen(frequency, connected, offhand));
    }

    @Override
    protected void init() {
        this.leftPos = (this.width - WIDTH) / 2;
        this.topPos = (this.height - HEIGHT) / 2;
        this.xField = coordinateField(this.leftPos + 66, this.topPos + 21);
        this.yField = coordinateField(this.leftPos + 66, this.topPos + 56);
        this.zField = coordinateField(this.leftPos + 66, this.topPos + 92);
        addRenderableWidget(this.xField);
        addRenderableWidget(this.yField);
        addRenderableWidget(this.zField);
    }

    private EditBox coordinateField(int x, int y) {
        EditBox field = new EditBox(this.font, x, y, 48, 12, Component.empty());
        field.setTextColor(0xFFFFFFFF);
        field.setTextColorUneditable(0xFFFFFFFF);
        field.setBordered(false);
        field.setMaxLength(7);
        field.setFilter(SatelliteCoordinateScreen::validCoordinateText);
        field.setEditable(this.connected);
        field.active = this.connected;
        return field;
    }

    private static boolean validCoordinateText(String value) {
        return value.matches("-?[0-9]*(\\.[0-9]*)?");
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, WIDTH, HEIGHT, 256, 256);
        if (this.xField.isFocused()) {
            graphics.blit(TEXTURE, this.leftPos + 61, this.topPos + 16, 0, 126, 54, 18, 256, 256);
        }
        if (this.yField.isFocused()) {
            graphics.blit(TEXTURE, this.leftPos + 61, this.topPos + 52, 0, 126, 54, 18, 256, 256);
        }
        if (this.zField.isFocused()) {
            graphics.blit(TEXTURE, this.leftPos + 61, this.topPos + 88, 0, 126, 54, 18, 256, 256);
        }
        if (this.connected) {
            graphics.blit(TEXTURE, this.leftPos + 120, this.topPos + 17, 194, 0, 7, 7, 256, 256);
            graphics.blit(TEXTURE, this.leftPos + 120, this.topPos + 25, 194, 0, 7, 7, 256, 256);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render() calls this automatically. This compact handheld
        // panel intentionally renders directly over the world, like the
        // other HUD-style satellite controls, without the default blur/dim.
    }

    @Override
    protected void renderBlurredBackground(float partialTick) {
        // Keep the post-process blur disabled if another screen render path
        // invokes the dedicated blur hook directly.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.connected
                && mouseX >= this.leftPos + 133 && mouseX < this.leftPos + 151
                && mouseY >= this.topPos + 52 && mouseY < this.topPos + 70) {
            submit();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void submit() {
        Integer x = parseCoordinate(this.xField.getValue());
        Integer z = parseCoordinate(this.zField.getValue());
        Integer y = this.yField.getValue().isEmpty() ? null : parseCoordinate(this.yField.getValue());
        if (x == null || z == null || y == null && !this.yField.getValue().isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(new SatelliteCoordinateActionPayload(
                x, y == null ? -1 : y, z, y != null, this.frequency,
                this.hand == InteractionHand.OFF_HAND));
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
        this.onClose();
    }

    private static Integer parseCoordinate(String value) {
        try {
            double parsed = Double.parseDouble(value);
            if (!Double.isFinite(parsed) || parsed > 9_999_999 || parsed < -9_999_999) {
                return null;
            }
            return (int) parsed;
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
        if (!(held.getItem() instanceof LegacySatelliteCoordinateItem)
                || SatelliteChipItem.frequency(held) != this.frequency) {
            this.onClose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
