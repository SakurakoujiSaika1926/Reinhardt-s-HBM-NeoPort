package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.menu.RocketAssemblyMenu;
import com.reinhardt.hbm.network.RocketAssemblyControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/** Source-layout port of GUIMachineRocketAssembly's layered construction UI. */
public final class RocketAssemblyScreen extends AbstractContainerScreen<RocketAssemblyMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/gui_rocket_assembly.png");
    private static final int STAGE_UP_X = 17;
    private static final int STAGE_UP_Y = 34;
    private static final int STAGE_DOWN_X = 17;
    private static final int STAGE_DOWN_Y = 98;
    private static final int ACTION_X = 41;
    private static final int ACTION_Y = 62;

    public RocketAssemblyScreen(RocketAssemblyMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 192;
        this.imageHeight = 224;
        this.inventoryLabelY = 128;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.imageWidth / 2 - this.font.width(this.title) / 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
        int stage = Math.max(this.menu.stageCount() - 1 - this.menu.currentStage(), -1);
        graphics.blit(TEXTURE, this.leftPos + 47, this.topPos + 39,
                this.imageWidth + 18 + (stage + 1) * 6, 0, 6, 8, 256, 256);
        if (this.menu.canConstruct()) {
            graphics.blit(TEXTURE, this.leftPos + ACTION_X, this.topPos + ACTION_Y,
                    this.imageWidth + 18, 8, 18, 18, 256, 256);
        } else if (this.menu.canDeconstruct()) {
            graphics.blit(TEXTURE, this.leftPos + 39, this.topPos + 52,
                    this.imageWidth + 36, 8, 20, 38, 256, 256);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, 6, 0xFF404040, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0xFF404040, false);
        graphics.drawString(this.font,
                Component.translatable("gui.reinhardtshbm.rocket_assembly.stage", this.menu.currentStage() + 1),
                65, 6, 0xFFFFFFFF, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inside(mouseX, mouseY, STAGE_UP_X, STAGE_UP_Y, 18, 8)) {
            this.menu.setCurrentStage(this.menu.currentStage() - 1);
            clickSound();
            return true;
        }
        if (button == 0 && inside(mouseX, mouseY, STAGE_DOWN_X, STAGE_DOWN_Y, 18, 8)) {
            int maxStage = Math.min(4, this.menu.stageCount());
            this.menu.setCurrentStage(Math.min(maxStage, this.menu.currentStage() + 1));
            clickSound();
            return true;
        }
        if (button == 0 && inside(mouseX, mouseY, ACTION_X, ACTION_Y, 18, 18)) {
            if (this.menu.canConstruct()) {
                PacketDistributor.sendToServer(new RocketAssemblyControlPayload(
                        this.menu.blockPos(), RocketAssemblyControlPayload.Action.CONSTRUCT));
                clickSound();
                return true;
            }
            if (this.menu.canDeconstruct()) {
                PacketDistributor.sendToServer(new RocketAssemblyControlPayload(
                        this.menu.blockPos(), RocketAssemblyControlPayload.Action.DECONSTRUCT));
                clickSound();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= this.leftPos + x && mouseX < this.leftPos + x + width
                && mouseY >= this.topPos + y && mouseY < this.topPos + y + height;
    }

    private void clickSound() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}
