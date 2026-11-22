package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.OrbitalStationComputerBlockEntity;
import com.reinhardt.hbm.menu.OrbitalStationComputerMenu;
import com.reinhardt.hbm.network.OrbitalStationComputerControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Pixel-for-pixel layout port of GUIOrbitalStationComputer (198×135). */
public final class OrbitalStationComputerScreen extends AbstractContainerScreen<OrbitalStationComputerMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/machine/gui_ship_computer.png");
    private EditBox stationName;

    public OrbitalStationComputerScreen(OrbitalStationComputerMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 198;
        this.imageHeight = 135;
    }

    @Override
    protected void init() {
        super.init();
        this.stationName = new EditBox(this.font, this.leftPos + 52, this.topPos + 26, 136, 12, Component.empty());
        this.stationName.setTextColor(0xFFFFFF);
        this.stationName.setTextColorUneditable(0xDDDDDD);
        this.stationName.setBordered(false);
        this.stationName.setMaxLength(32);
        this.stationName.setValue(computer() == null ? "" : computer().stationName());
        this.stationName.setResponder(value -> PacketDistributor.sendToServer(
                new OrbitalStationComputerControlPayload(menu.blockPos(),
                        OrbitalStationComputerControlPayload.SET_NAME, value)));
        this.stationName.setFocused(true);
        setInitialFocus(this.stationName);
        addRenderableWidget(this.stationName);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        OrbitalStationComputerBlockEntity computer = computer();
        if (computer != null && computer.gravityEnabled()) {
            graphics.blit(TEXTURE, leftPos + 36, topPos + 84, imageWidth, 0, 29, 5, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The original GUI's information is all baked into gui_ship_computer.png.
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (mouseX >= leftPos + 36 && mouseX < leftPos + 65
                && mouseY >= topPos + 84 && mouseY < topPos + 89) {
            OrbitalStationComputerBlockEntity computer = computer();
            boolean enabled = computer == null || !computer.gravityEnabled();
            PacketDistributor.sendToServer(new OrbitalStationComputerControlPayload(menu.blockPos(),
                    OrbitalStationComputerControlPayload.SET_GRAVITY, Boolean.toString(enabled)));
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private OrbitalStationComputerBlockEntity computer() {
        if (minecraft == null || minecraft.level == null) return null;
        return minecraft.level.getBlockEntity(menu.blockPos()) instanceof OrbitalStationComputerBlockEntity computer
                ? computer : null;
    }
}
