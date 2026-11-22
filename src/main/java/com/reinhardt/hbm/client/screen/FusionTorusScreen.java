package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.client.screen.widget.ClickAreaWidget;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.menu.FusionTorusMenu;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.util.HbmFluidTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Standalone GUI and menu screen for the fusion reactor vessel. */
public final class FusionTorusScreen extends AbstractContainerScreen<FusionTorusMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/reactors/gui_fusion_torus.png");
    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int LABEL_COLOR = 0x404040;

    public FusionTorusScreen(FusionTorusMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 230;
        this.imageHeight = 244;
        this.inventoryLabelX = 35;
        this.inventoryLabelY = 151;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 106 - this.font.width(this.title) / 2;
        addRenderableWidget(new ClickAreaWidget(
                this.leftPos + 43,
                this.topPos + 80,
                18,
                18,
                Component.translatable("gui.reinhardtshbm.fusion.select_recipe"),
                () -> {
                    playClick();
                    Minecraft.getInstance().setScreen(new FusionRecipeSelectorScreen(this, this.menu));
                }
        ));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderMachineTooltips(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        int power = this.menu.powerScaled(62);
        if (power > 0) {
            graphics.blit(TEXTURE, this.leftPos + 8, this.topPos + 80 - power, 230, 62 - power,
                    16, power, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        int progress = this.menu.progressScaled(70);
        if (progress > 0) {
            graphics.blit(TEXTURE, this.leftPos + 98, this.topPos + 81, 0, 244,
                    progress, 6, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        if (this.menu.didProcess()) {
            graphics.blit(TEXTURE, this.leftPos + 160, this.topPos + 115, 246, 14, 8, 8,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 170, this.topPos + 115, 246, 14, 8, 8,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 180, this.topPos + 115, 246, 14, 8, 8,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 87, this.topPos + 76, 249, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 92, this.topPos + 76, 249, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
        } else if (this.menu.selectedRecipeIndex() >= 0) {
            graphics.blit(TEXTURE, this.leftPos + 87, this.topPos + 76, 246, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 92, this.topPos + 76, 246, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }

        drawGauge(graphics, 52, 124, ratio(this.menu.klystronEnergy(), this.menu.selectedFusionIgnitionTemp()), 5, 2);
        drawGauge(graphics, 88, 124, ratio(this.menu.plasmaEnergy(), this.menu.selectedFusionOutputTemp()), 5, 2);
        drawGauge(graphics, 124, 124, this.menu.fuelConsumption() / 10_000.0D, 5, 2);
        graphics.renderItem(this.menu.recipeIcon(), this.leftPos + 44, this.topPos + 81);
        drawFluid(graphics, 44, 70, 16, 52, 0);
        drawFluid(graphics, 62, 70, 16, 52, 1);
        drawFluid(graphics, 80, 70, 16, 52, 2);
        drawFluid(graphics, 152, 70, 16, 52, 3);
        drawFluid(graphics, 188, 98, 16, 52, 4);
        drawFluid(graphics, 206, 98, 16, 52, 5);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawFittedTitle(graphics);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                LABEL_COLOR, false);
        int heat = this.menu.temperature();
        String label = heat + "K";
        graphics.drawString(this.font, label, 220 - this.font.width(label), 22,
                heat > 123 ? 0xAA0000 : 0x00AAAA, false);
        graphics.drawString(this.font, "/123K", 190, 32, 0x00AAAA, false);
    }

    private void drawFittedTitle(GuiGraphics graphics) {
        int width = this.font.width(this.title);
        int maxWidth = 130;
        if (width <= maxWidth) {
            graphics.drawString(this.font, this.title, 106 - width / 2, this.titleLabelY, LABEL_COLOR, false);
            return;
        }
        float scale = maxWidth / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(106, this.titleLabelY, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(this.font, this.title, -width / 2, 0, LABEL_COLOR, false);
        graphics.pose().popPose();
    }

    private void renderMachineTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot != null) {
            return;
        }
        if (inside(mouseX, mouseY, 43, 80, 18, 18)) {
            graphics.renderComponentTooltip(this.font,
                    List.of(Component.translatable("gui.reinhardtshbm.fusion.select_recipe")), mouseX, mouseY);
            return;
        }
        if (inside(mouseX, mouseY, 43, 115, 18, 18)) {
            long ignition = this.menu.selectedFusionIgnitionTemp();
            String value = this.menu.selectedRecipeIndex() < 0
                    ? "0KyU / 0KyU"
                    : HbmFluidTooltip.shortNumber(this.menu.klystronEnergy()) + "KyU / "
                    + HbmFluidTooltip.shortNumber(ignition) + "KyU";
            renderArrowTooltip(graphics, mouseX, mouseY, "-> ", ChatFormatting.GREEN, value);
            return;
        }
        if (inside(mouseX, mouseY, 79, 115, 18, 18)) {
            long output = this.menu.selectedFusionOutputTemp();
            String value = this.menu.selectedRecipeIndex() < 0
                    ? "0TU / 0TU"
                    : HbmFluidTooltip.shortNumber(this.menu.plasmaEnergy()) + "TU / "
                    + HbmFluidTooltip.shortNumber(output) + "TU";
            renderArrowTooltip(graphics, mouseX, mouseY, "<- ", ChatFormatting.RED, value);
            return;
        }
        if (inside(mouseX, mouseY, 115, 115, 18, 18)) {
            var lines = this.menu.selectedFusionRecipeId()
                    .flatMap(id -> this.menu.fusionRecipes().stream().filter(holder -> holder.id().equals(id)).findFirst())
                    .map(holder -> holder.value().inputFluids().stream()
                            .map(input -> Component.literal("-> ").withStyle(ChatFormatting.GREEN)
                                    .append(Component.literal((int) Math.ceil(input.amount()
                                            * (this.menu.fuelConsumption() / 10_000.0D)) + "mB/t "))
                                    .append(Component.translatable(input.fluid().translationKey())))
                            .map(line -> (Component) line)
                            .toList())
                    .filter(recipeLines -> !recipeLines.isEmpty())
                    .orElseGet(() -> List.of(Component.translatable("tooltip.reinhardtshbm.fusion.fuel_consumption")
                            .append(Component.literal(" " + this.menu.fuelConsumption() / 100 + "%"))));
            graphics.renderComponentTooltip(this.font, lines, mouseX, mouseY);
            return;
        }
        if (energyTooltip(graphics, mouseX, mouseY, 8, 18, 16, 62)) return;
        if (tankTooltip(graphics, mouseX, mouseY, 44, 18, 16, 52, 0)) return;
        if (tankTooltip(graphics, mouseX, mouseY, 62, 18, 16, 52, 1)) return;
        if (tankTooltip(graphics, mouseX, mouseY, 80, 18, 16, 52, 2)) return;
        if (tankTooltip(graphics, mouseX, mouseY, 152, 18, 16, 52, 3)) return;
        if (tankTooltip(graphics, mouseX, mouseY, 188, 46, 16, 52, 4)) return;
        tankTooltip(graphics, mouseX, mouseY, 206, 46, 16, 52, 5);
    }

    private boolean tankTooltip(GuiGraphics graphics, int mouseX, int mouseY, int x, int y,
                                int width, int height, int tank) {
        if (!inside(mouseX, mouseY, x, y, width, height)) {
            return false;
        }
        HbmFluidDefinition fluid = fluid(tank);
        graphics.renderComponentTooltip(this.font,
                HbmFluidTooltip.forTank(fluid, this.menu.tankAmount(tank), this.menu.tankCapacity(tank)), mouseX, mouseY);
        return true;
    }

    private boolean energyTooltip(GuiGraphics graphics, int mouseX, int mouseY, int x, int y,
                                  int width, int height) {
        if (!inside(mouseX, mouseY, x, y, width, height)) {
            return false;
        }
        graphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                "tooltip.reinhardtshbm.energy", this.menu.power(), this.menu.maxPower())), mouseX, mouseY);
        return true;
    }

    private void renderArrowTooltip(GuiGraphics graphics, int mouseX, int mouseY,
                                    String arrow, ChatFormatting color, String value) {
        Component line = Component.literal(arrow).withStyle(color).append(Component.literal(value));
        graphics.renderComponentTooltip(this.font, List.of(line), mouseX, mouseY);
    }

    private void drawFluid(GuiGraphics graphics, int x, int bottomY, int width, int height, int tank) {
        int scaled = this.menu.tankScaled(tank, height);
        HbmFluidDefinition fluid = fluid(tank);
        if (scaled <= 0 || fluid.isNone()) {
            return;
        }
        graphics.fill(this.leftPos + x, this.topPos + bottomY - scaled,
                this.leftPos + x + width, this.topPos + bottomY, 0xFF000000 | fluid.color());
        graphics.fill(this.leftPos + x, this.topPos + bottomY - scaled,
                this.leftPos + x + width, this.topPos + bottomY - scaled + 1, 0x66FFFFFF);
    }

    private HbmFluidDefinition fluid(int tank) {
        return HbmFluids.byOldId(this.menu.tankFluidId(tank)).orElse(HbmFluids.none());
    }

    private void drawGauge(GuiGraphics graphics, int centerX, int centerY, double value, int radius, int thickness) {
        double clamped = Math.max(0.0D, Math.min(1.0D, value));
        int width = (int) Math.round((radius * 2 + 1) * clamped);
        if (width <= 0) {
            return;
        }
        int left = this.leftPos + centerX - radius;
        int top = this.topPos + centerY - thickness / 2;
        graphics.fill(left, top, left + width, top + Math.max(1, thickness), 0xFFA00000);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        double left = this.leftPos + x;
        double top = this.topPos + y;
        return mouseX >= left && mouseX < left + width && mouseY > top && mouseY <= top + height;
    }

    private static double ratio(long value, long max) {
        return max <= 0L ? 0.0D : Math.min(1.0D, value / (double) max);
    }

    private void playClick() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
