package com.reinhardt.hbm.client.screen;

import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.ParticleAcceleratorBlock;
import com.reinhardt.hbm.blockentity.ParticleAcceleratorBlockEntity;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.item.PACoilItem;
import com.reinhardt.hbm.menu.ParticleAcceleratorMenu;
import com.reinhardt.hbm.network.ParticleAcceleratorControlPayload;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.util.HbmFluidTooltip;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Locale;

public class ParticleAcceleratorScreen extends AbstractContainerScreen<ParticleAcceleratorMenu> {
    private static final int TEX_W = 256;
    private static final int TEX_H = 256;
    private static final int DIPOLE_POWER_BAR_X = 184;
    private EditBox thresholdBox;

    public ParticleAcceleratorScreen(ParticleAcceleratorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 204;
        this.inventoryLabelY = 111;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE
                ? this.imageWidth / 2 - this.font.width(this.title) / 2 - 9
                : 8;
        if (this.menu.kind() == ParticleAcceleratorBlock.Kind.SOURCE) {
            addRenderableWidget(Button.builder(Component.literal("X"), button -> send(ParticleAcceleratorControlPayload.CANCEL, 0))
                    .bounds(this.leftPos + 152, this.topPos + 72, 16, 16)
                    .build());
        } else if (this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE) {
            this.thresholdBox = new EditBox(this.font, this.leftPos + 47, this.topPos + 77, 66, 8, Component.translatable("gui.reinhardtshbm.pa_dipole.threshold"));
            this.thresholdBox.setTextColor(0x00FF00);
            this.thresholdBox.setTextColorUneditable(0x00FF00);
            this.thresholdBox.setBordered(false);
            this.thresholdBox.setFilter(text -> text.isEmpty() || text.chars().allMatch(Character::isDigit));
            this.thresholdBox.setMaxLength(9);
            this.thresholdBox.setValue(Integer.toString(this.menu.threshold()));
            this.thresholdBox.setResponder(this::onThresholdChanged);
            addRenderableWidget(this.thresholdBox);
        }
    }

    @Override
    public void containerTick() {
        super.containerTick();
        if (this.thresholdBox != null && !this.thresholdBox.isFocused()) {
            this.thresholdBox.setValue(Integer.toString(this.menu.threshold()));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE) {
            if (insideLegacyControl(mouseX, mouseY, 29)) {
                sendDipoleControl(ParticleAcceleratorControlPayload.CYCLE_LOWER);
                return true;
            }
            if (insideLegacyControl(mouseX, mouseY, 43)) {
                sendDipoleControl(ParticleAcceleratorControlPayload.CYCLE_UPPER);
                return true;
            }
            if (insideLegacyControl(mouseX, mouseY, 57)) {
                sendDipoleControl(ParticleAcceleratorControlPayload.CYCLE_REDSTONE);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        super.render(guiGraphics, mouseX, mouseY, partialTick);
        renderTooltip(guiGraphics, mouseX, mouseY);

        if (this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE) {
            if (insideLegacyControl(mouseX, mouseY, 29)) {
                renderDipoleOrientationTooltip(guiGraphics, mouseX, mouseY, this.menu.dirLower());
            } else if (insideLegacyControl(mouseX, mouseY, 43)) {
                renderDipoleOrientationTooltip(guiGraphics, mouseX, mouseY, this.menu.dirUpper());
            } else if (insideLegacyControl(mouseX, mouseY, 57)) {
                renderDipoleOrientationTooltip(guiGraphics, mouseX, mouseY, this.menu.dirRedstone());
            } else if (isHovering(8, 18, 16, 52, mouseX, mouseY)) {
                guiGraphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                        "tooltip.reinhardtshbm.energy", this.menu.power(), this.menu.maxPower())), mouseX, mouseY);
            } else if (isHovering(134, 36, 16, 52, mouseX, mouseY)) {
                guiGraphics.renderComponentTooltip(this.font, HbmFluidTooltip.forTank(fluid("perfluoromethyl_cold"), this.menu.coldAmount(), this.menu.coolantCapacity()), mouseX, mouseY);
            } else if (isHovering(152, 36, 16, 52, mouseX, mouseY)) {
                guiGraphics.renderComponentTooltip(this.font, HbmFluidTooltip.forTank(fluid("perfluoromethyl"), this.menu.hotAmount(), this.menu.coolantCapacity()), mouseX, mouseY);
            }
        } else if (isHovering(152, 18, 16, 52, mouseX, mouseY)) {
            guiGraphics.renderComponentTooltip(this.font, List.of(Component.translatable("tooltip.reinhardtshbm.energy", this.menu.power(), this.menu.maxPower())), mouseX, mouseY);
        } else if (isHovering(132, 18, 8, 52, mouseX, mouseY)) {
            guiGraphics.renderComponentTooltip(this.font, List.of(Component.translatable("tooltip.reinhardtshbm.temperature_kelvin", String.format(Locale.US, "%.1f", this.menu.temperature()))), mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        super.renderLabels(guiGraphics, mouseX, mouseY);
        if (this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE) {
            guiGraphics.drawString(this.font, Component.literal("/123K"), 136, 22, 0x55FFFF, false);
            int heat = (int) Math.ceil(this.menu.temperature());
            String temperature = heat + "K";
            guiGraphics.drawString(this.font, temperature, 166 - this.font.width(temperature), 12,
                    heat > 123 ? 0xFF5555 : 0x55FFFF, false);
        }
    }

    @Override
    protected void renderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY) {
        ResourceLocation texture = texture(this.menu.kind());
        guiGraphics.blit(texture, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, TEX_W, TEX_H);
        if (this.menu.kind() == ParticleAcceleratorBlock.Kind.DIPOLE) {
            renderDipole(guiGraphics, texture);
            return;
        }

        int power = this.menu.powerScaled(52);
        if (power > 0) {
            guiGraphics.fill(this.leftPos + 153, this.topPos + 70 - power, this.leftPos + 167, this.topPos + 70, 0xFFB00020);
        }
        int cold = this.menu.tankScaled(this.menu.coldAmount(), 52);
        if (cold > 0) {
            guiGraphics.fill(this.leftPos + 132, this.topPos + 70 - cold, this.leftPos + 136, this.topPos + 70, 0xFF80E8FF);
        }
        int hot = this.menu.tankScaled(this.menu.hotAmount(), 52);
        if (hot > 0) {
            guiGraphics.fill(this.leftPos + 138, this.topPos + 70 - hot, this.leftPos + 142, this.topPos + 70, 0xFFFF8040);
        }
    }

    private void renderDipole(GuiGraphics graphics, ResourceLocation texture) {
        int power = this.menu.powerScaled(52);
        if (power > 0) {
            graphics.blit(texture,
                    this.leftPos + 8, this.topPos + 70 - power,
                    DIPOLE_POWER_BAR_X, 52 - power,
                    16, power, TEX_W, TEX_H);
        }

        ItemStack coilStack = this.menu.getSlot(ParticleAcceleratorBlockEntity.INPUT_A_SLOT).getItem();
        if (coilStack.getItem() instanceof PACoilItem coil) {
            int[] previewUv = switch (coil.variantId()) {
                case "niobium" -> new int[]{228, 96};
                case "bscco" -> new int[]{200, 124};
                case "chlorophyte" -> new int[]{228, 124};
                default -> new int[]{200, 96};
            };
            graphics.blit(texture, this.leftPos + 83, this.topPos + 20,
                    previewUv[0], previewUv[1], 28, 28, TEX_W, TEX_H);
        }

        drawFluidTank(graphics, 134, 88, this.menu.coldAmount(), "perfluoromethyl_cold");
        drawFluidTank(graphics, 152, 88, this.menu.hotAmount(), "perfluoromethyl");

        boolean cool = this.menu.temperature() <= 123.0F;
        boolean hasCoil = this.menu.getSlot(ParticleAcceleratorBlockEntity.INPUT_A_SLOT).getItem().getItem() instanceof PACoilItem;
        boolean hasPower = this.menu.power() >= ParticleAcceleratorBlockEntity.MAGNET_USAGE;
        if (cool) graphics.blit(texture, this.leftPos + 93, this.topPos + 54, 176, 8, 8, 8, TEX_W, TEX_H);
        if (hasCoil) graphics.blit(texture, this.leftPos + 103, this.topPos + 54, 176, 8, 8, 8, TEX_W, TEX_H);
        if (hasPower) graphics.blit(texture, this.leftPos + 83, this.topPos + 54, 176, 8, 8, 8, TEX_W, TEX_H);

        float playerYaw = Minecraft.getInstance().player == null ? 0.0F : Minecraft.getInstance().player.getYRot();
        drawDirectionLine(graphics, 68, 35, 0xFF8080FF, 180.0F);
        drawDirectionLine(graphics, 68, 35, 0xFFFF0000, playerYaw - this.menu.dirLower() * 90.0F);
        drawDirectionLine(graphics, 68, 49, 0xFF8080FF, 180.0F);
        drawDirectionLine(graphics, 68, 49, 0xFFFF0000, playerYaw - this.menu.dirUpper() * 90.0F);
        drawDirectionLine(graphics, 68, 63, 0xFF8080FF, 180.0F);
        drawDirectionLine(graphics, 68, 63, 0xFFFF0000, playerYaw - this.menu.dirRedstone() * 90.0F);
    }

    private void drawFluidTank(GuiGraphics graphics, int x, int bottom, int amount, String fluidName) {
        int remaining = this.menu.tankScaled(amount, 52);
        if (remaining <= 0) {
            return;
        }
        ResourceLocation texture = ReinhardtsHBM.id("textures/gui/fluids/" + fluidName + ".png");
        int y = bottom;
        while (remaining > 0) {
            int tileHeight = Math.min(16, remaining);
            y -= tileHeight;
            graphics.blit(texture, this.leftPos + x, this.topPos + y, 0, 16 - tileHeight,
                    16, tileHeight, 16, 16);
            remaining -= tileHeight;
        }
    }

    private void drawDirectionLine(GuiGraphics graphics, int x, int y, int color, float yaw) {
        graphics.pose().pushPose();
        graphics.pose().translate(this.leftPos + x, this.topPos + y, 0.0F);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(-yaw));
        graphics.fill(-1, 0, 2, 6, color);
        graphics.pose().popPose();
    }

    private boolean insideLegacyControl(double mouseX, double mouseY, int y) {
        return this.leftPos + 62 <= mouseX
                && this.leftPos + 74 > mouseX
                && this.topPos + y < mouseY
                && this.topPos + y + 12 >= mouseY;
    }

    private void onThresholdChanged(String value) {
        String normalized = value;
        if (normalized.isEmpty()) {
            normalized = "0";
        } else if (normalized.length() > 1 && normalized.charAt(0) == '0') {
            normalized = normalized.substring(1);
        }
        if (!normalized.equals(value)) {
            this.thresholdBox.setValue(normalized);
            return;
        }
        int threshold;
        try {
            threshold = Integer.parseInt(normalized);
        } catch (NumberFormatException ignored) {
            threshold = 999_999_999;
        }
        send(ParticleAcceleratorControlPayload.SET_THRESHOLD, threshold);
    }

    private void sendDipoleControl(int action) {
        send(action, 0);
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }

    private void renderDipoleOrientationTooltip(GuiGraphics graphics, int mouseX, int mouseY, int direction) {
        graphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.reinhardtshbm.pa_dipole.player_orientation").withStyle(ChatFormatting.BLUE),
                Component.translatable("gui.reinhardtshbm.pa_dipole.output_orientation").withStyle(ChatFormatting.RED),
                Component.translatable("gui.reinhardtshbm.direction." + this.menu.directionName(direction))
                        .withStyle(ChatFormatting.RED)), mouseX, mouseY);
    }

    private static HbmFluidDefinition fluid(String name) {
        return HbmFluids.byName(name).orElse(HbmFluids.none());
    }

    private static ResourceLocation texture(ParticleAcceleratorBlock.Kind kind) {
        String name = switch (kind) {
            case RFC -> "gui_rfc";
            case QUADRUPOLE -> "gui_quadrupole";
            case DIPOLE -> "gui_dipole";
            case DETECTOR -> "gui_detector";
            default -> "gui_source";
        };
        return ReinhardtsHBM.id("textures/gui/particleaccelerator/" + name + ".png");
    }

    private void send(int action, int value) {
        PacketDistributor.sendToServer(new ParticleAcceleratorControlPayload(this.menu.blockPos(), action, value));
    }
}
