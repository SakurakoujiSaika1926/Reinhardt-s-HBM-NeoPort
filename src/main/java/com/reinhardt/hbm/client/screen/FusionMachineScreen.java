package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.FusionMachineBlock;
import com.reinhardt.hbm.blockentity.FusionMachineBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.menu.FusionMachineMenu;
import com.reinhardt.hbm.network.FusionMachineControlPayload;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.util.HbmFluidTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Screen for the remaining fusion components, such as the klystron and breeder. */
public final class FusionMachineScreen extends AbstractContainerScreen<FusionMachineMenu> {
    private static final ResourceLocation KLYSTRON_TEXTURE = ReinhardtsHBM.id("textures/gui/reactors/gui_fusion_klystron.png");
    private static final ResourceLocation BREEDER_TEXTURE = ReinhardtsHBM.id("textures/gui/reactors/gui_fusion_breeder.png");
    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;
    private static final int LABEL_COLOR = 0x404040;

    @Nullable
    private EditBox klystronTarget;

    public FusionMachineScreen(FusionMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        if (menu.kind() == FusionMachineBlock.Kind.KLYSTRON) {
            this.imageWidth = 194;
            this.imageHeight = 200;
        } else {
            this.imageWidth = 176;
            this.imageHeight = 200;
        }
        this.inventoryLabelX = 35;
        this.inventoryLabelY = 107;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON
                ? 115 - this.font.width(this.title) / 2
                : this.imageWidth / 2 - this.font.width(this.title) / 2;
        if (this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON) {
            this.klystronTarget = new EditBox(this.font, this.leftPos + 84, this.topPos + 22, 102, 12, Component.empty());
            this.klystronTarget.setBordered(false);
            this.klystronTarget.setTextColor(0x00FF00);
            this.klystronTarget.setTextColorUneditable(0x00FF00);
            this.klystronTarget.setMaxLength(12);
            this.klystronTarget.setFilter(value -> value.isEmpty() || value.chars().allMatch(Character::isDigit));
            this.klystronTarget.setValue(Long.toString(this.menu.outputTarget()));
            this.klystronTarget.setResponder(this::sendKlystronTarget);
            this.addWidget(this.klystronTarget);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (this.klystronTarget != null && this.klystronTarget.mouseClicked(mouseX, mouseY, button)) {
            this.setFocused(this.klystronTarget);
            return true;
        }
        return handled;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.klystronTarget != null && this.klystronTarget.isFocused()
                && this.klystronTarget.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.klystronTarget != null && this.klystronTarget.isFocused()
                && this.klystronTarget.charTyped(codePoint, modifiers)) {
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (this.klystronTarget != null) {
            this.klystronTarget.render(graphics, mouseX, mouseY, partialTick);
        }
        renderTooltip(graphics, mouseX, mouseY);
        renderMachineTooltips(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if (this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON) {
            renderKlystron(graphics);
        } else if (this.menu.kind() == FusionMachineBlock.Kind.BREEDER) {
            renderBreeder(graphics);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawFittedTitle(graphics);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                LABEL_COLOR, false);
        if (this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON) {
            String result = "= " + HbmFluidTooltip.shortNumber(this.menu.outputTarget()) + "KyU";
            if (this.menu.outputTarget() == FusionMachineBlockEntity.KLYSTRON_MAX_OUTPUT) {
                result += " (max)";
            }
            graphics.drawString(this.font, result, 183 - this.font.width(result), 40, 0x00FF00, false);
        }
    }

    private void drawFittedTitle(GuiGraphics graphics) {
        int centerX = this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON ? 115 : this.imageWidth / 2;
        int maxWidth = this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON ? 150 : 136;
        int width = this.font.width(this.title);
        if (width <= maxWidth) {
            graphics.drawString(this.font, this.title, centerX - width / 2, this.titleLabelY, LABEL_COLOR, false);
            return;
        }
        float scale = maxWidth / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, this.titleLabelY, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(this.font, this.title, -width / 2, 0, LABEL_COLOR, false);
        graphics.pose().popPose();
    }

    private void renderKlystron(GuiGraphics graphics) {
        graphics.blit(KLYSTRON_TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        int power = this.menu.powerScaled(52);
        if (power > 0) {
            graphics.blit(KLYSTRON_TEXTURE, this.leftPos + 8, this.topPos + 70 - power, 194, 52 - power,
                    16, power, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        double outputGauge = ratio(this.menu.output(), this.menu.outputTarget());
        double airGauge = ratio(this.menu.tankAmount(0), this.menu.tankCapacity(0));
        double powerGauge = ratio(this.menu.power(), this.menu.maxPower());
        if (powerGauge > 0.0D) {
            graphics.blit(KLYSTRON_TEXTURE, this.leftPos + 160, this.topPos + 71, 210,
                    this.menu.output() > 0 ? 8 : 0, 8, 8, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        if (airGauge > 0.0D) {
            graphics.blit(KLYSTRON_TEXTURE, this.leftPos + 170, this.topPos + 71, 210,
                    this.menu.output() > 0 ? 8 : 0, 8, 8, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        if (this.menu.output() > 0) {
            graphics.blit(KLYSTRON_TEXTURE, this.leftPos + 180, this.topPos + 71, 210,
                    this.menu.output() >= this.menu.outputTarget() ? 8 : 0, 8, 8, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        drawGauge(graphics, 52, 80, outputGauge, 5, 2);
        drawGauge(graphics, 88, 80, airGauge, 5, 2);
        drawGauge(graphics, 124, 80, powerGauge, 5, 2);
    }

    private void renderBreeder(GuiGraphics graphics) {
        graphics.blit(BREEDER_TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight,
                TEXTURE_WIDTH, TEXTURE_HEIGHT);
        int progress = this.menu.progressScaled(42);
        if (progress > 0) {
            graphics.blit(BREEDER_TEXTURE, this.leftPos + 67, this.topPos + 48, 176, 0,
                    progress, 10, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        double gauge = 1.0D - Math.pow(Math.E,
                -this.menu.neutronEnergy() * 10.0D / FusionMachineBlockEntity.BREEDER_CAPACITY);
        drawGauge(graphics, 88, 32, gauge, 5, 2);
        drawFluid(graphics, 26, 70, 16, 52, 0);
        drawFluid(graphics, 134, 70, 16, 52, 1);
    }

    private void renderMachineTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot != null) {
            return;
        }
        if (this.menu.kind() == FusionMachineBlock.Kind.KLYSTRON) {
            if (energyTooltip(graphics, mouseX, mouseY, 8, 18, 16, 52)
                    || tankTooltip(graphics, mouseX, mouseY, 76, 71, 18, 18, 0)
                    || klystronGaugeTooltips(graphics, mouseX, mouseY)) {
                return;
            }
        } else if (this.menu.kind() == FusionMachineBlock.Kind.BREEDER) {
            tankTooltip(graphics, mouseX, mouseY, 26, 18, 16, 52, 0);
            tankTooltip(graphics, mouseX, mouseY, 134, 18, 16, 52, 1);
        }
    }

    private boolean klystronGaugeTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (inside(mouseX, mouseY, 43, 71, 18, 18)) {
            String value = HbmFluidTooltip.shortNumber(this.menu.output()) + "KyU / "
                    + HbmFluidTooltip.shortNumber(this.menu.outputTarget()) + "KyU";
            renderArrowTooltip(graphics, mouseX, mouseY, "<- ", ChatFormatting.RED, value);
            return true;
        }
        if (inside(mouseX, mouseY, 115, 71, 18, 18)) {
            String value = HbmFluidTooltip.shortNumber(this.menu.output()) + "HE / "
                    + HbmFluidTooltip.shortNumber(this.menu.outputTarget()) + "HE";
            renderArrowTooltip(graphics, mouseX, mouseY, "-> ", ChatFormatting.GREEN, value);
            return true;
        }
        return false;
    }

    private void renderArrowTooltip(GuiGraphics graphics, int mouseX, int mouseY,
                                    String arrow, ChatFormatting color, String value) {
        Component line = Component.literal(arrow).withStyle(color).append(Component.literal(value));
        graphics.renderComponentTooltip(this.font, List.of(line), mouseX, mouseY);
    }

    private boolean tankTooltip(GuiGraphics graphics, int mouseX, int mouseY, int x, int y,
                                int width, int height, int tank) {
        if (!inside(mouseX, mouseY, x, y, width, height)) {
            return false;
        }
        HbmFluidDefinition fluid = HbmFluids.byOldId(this.menu.tankFluidId(tank)).orElse(HbmFluids.none());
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

    private void drawFluid(GuiGraphics graphics, int x, int bottomY, int width, int height, int tank) {
        int scaled = this.menu.tankScaled(tank, height);
        HbmFluidDefinition fluid = HbmFluids.byOldId(this.menu.tankFluidId(tank)).orElse(HbmFluids.none());
        if (scaled <= 0 || fluid.isNone()) {
            return;
        }
        graphics.fill(this.leftPos + x, this.topPos + bottomY - scaled,
                this.leftPos + x + width, this.topPos + bottomY, 0xFF000000 | fluid.color());
        graphics.fill(this.leftPos + x, this.topPos + bottomY - scaled,
                this.leftPos + x + width, this.topPos + bottomY - scaled + 1, 0x66FFFFFF);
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

    private void sendKlystronTarget(String value) {
        long target = 0L;
        if (!value.isBlank()) {
            try {
                target = Long.parseLong(value);
            } catch (NumberFormatException ignored) {
                target = FusionMachineBlockEntity.KLYSTRON_MAX_OUTPUT;
            }
        }
        PacketDistributor.sendToServer(new FusionMachineControlPayload(
                this.menu.blockPos(), FusionMachineControlPayload.ACTION_SET_KLYSTRON_TARGET, target));
    }
}
