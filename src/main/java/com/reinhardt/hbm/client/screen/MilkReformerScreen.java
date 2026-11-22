package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.MilkReformerBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.menu.MilkReformerMenu;
import com.reinhardt.hbm.util.HbmFluidTooltip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;

import java.util.List;

/** GUI layout adapted from the legacy dairy reformer. */
public class MilkReformerScreen extends AbstractContainerScreen<MilkReformerMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/processing/gui_milk_reformer.png");
    private static final int TEX_W = 256;
    private static final int TEX_H = 256;

    public MilkReformerScreen(MilkReformerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 238;
        this.titleLabelY = -1000;
        this.inventoryLabelY = this.imageHeight - 96 + 2;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, TEX_W, TEX_H);

        int milk = this.menu.milkInputAmount();
        if (milk > 0) {
            int fill = Math.min(30, milk * 30 / 1_000);
            graphics.fill(this.leftPos + 50, this.topPos + 62 + 30 - fill,
                    this.leftPos + 55, this.topPos + 92, 0xFFCFCFCF);
        }

        int energy = this.menu.energyScaled(63);
        if (energy > 0) {
            graphics.blit(TEXTURE, this.leftPos + 98, this.topPos + 13, 176, 6, energy, 6, TEX_W, TEX_H);
        }

        drawFluid(graphics, 101, 63, 3, 10, this.menu.emilkAmount(), this.menu.emilk());
        drawFluid(graphics, 128, 63, 3, 10, this.menu.cmilkAmount(), this.menu.cmilk());
        drawFluid(graphics, 155, 63, 3, 10, this.menu.creamAmount(), this.menu.cream());
    }

    @Override
    protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (isHovering(98, 13, 63, 6, mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                    "tooltip.reinhardtshbm.energy", this.menu.energy(), MilkReformerBlockEntity.MAX_POWER)), mouseX, mouseY);
            return;
        }
        if (isHovering(45, 62, 16, 30, mouseX, mouseY) && this.menu.milkInputAmount() > 0) {
            graphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                    "tooltip.reinhardtshbm.milk_reformer.input", this.menu.milkInputAmount())), mouseX, mouseY);
            return;
        }
        if (renderFluidTooltip(graphics, mouseX, mouseY, 101, this.menu.emilkAmount(), this.menu.emilk())) return;
        if (renderFluidTooltip(graphics, mouseX, mouseY, 128, this.menu.cmilkAmount(), this.menu.cmilk())) return;
        if (renderFluidTooltip(graphics, mouseX, mouseY, 155, this.menu.creamAmount(), this.menu.cream())) return;
        super.renderTooltip(graphics, mouseX, mouseY);
    }

    private boolean renderFluidTooltip(GuiGraphics graphics, int mouseX, int mouseY,
                                       int x, int amount, HbmFluidDefinition fluid) {
        if (!isHovering(x - 5, 58, 13, 22, mouseX, mouseY)) {
            return false;
        }
        graphics.renderComponentTooltip(this.font,
                HbmFluidTooltip.forTank(fluid, amount, MilkReformerBlockEntity.OUTPUT_TANK_CAPACITY), mouseX, mouseY);
        return true;
    }

    private void drawFluid(GuiGraphics graphics, int x, int y, int width, int height,
                           int amount, HbmFluidDefinition fluid) {
        if (amount <= 0 || fluid.isNone()) {
            return;
        }
        int fill = Math.min(height, (int) ((long) amount * height / MilkReformerBlockEntity.OUTPUT_TANK_CAPACITY));
        int color = 0xFF000000 | fluid.color();
        graphics.fill(this.leftPos + x, this.topPos + y + height - fill,
                this.leftPos + x + width, this.topPos + y + height, color);
    }
}
