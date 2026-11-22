package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.menu.ForcefieldMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** Pixel-for-pixel layout port of 1.7.10 GUIForceField. */
public final class ForcefieldScreen extends AbstractContainerScreen<ForcefieldMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/gui_field.png");

    public ForcefieldScreen(ForcefieldMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 168;
        this.inventoryLabelY = 74;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.imageWidth / 2 - this.font.width(this.title) / 2;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inside(mouseX, mouseY, 142, 34, 18, 18) && this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        this.renderTooltip(graphics, mouseX, mouseY);
        renderBarTooltips(graphics, mouseX, mouseY);
    }

    /**
     * 1.7.10 GUIForceField draws two hover readouts: the power bar
     * ({@code power/maxPower} with short numbers, suffix "HE") and the shield
     * bar ({@code health / maxHealth} with suffix "HP"). Neither used a
     * translation key, so both stay literal here.
     */
    private void renderBarTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (inside(mouseX, mouseY, 8, 17, 16, 52)) {
            long maxPower = Math.max(1L, HbmConfig.FORCEFIELD_MAX_POWER.get());
            graphics.renderTooltip(this.font, Component.literal(
                    shortNumber(this.menu.power()) + "/" + shortNumber(maxPower) + "HE"), mouseX, mouseY);
        } else if (inside(mouseX, mouseY, 62, 17, 16, 52)) {
            graphics.renderTooltip(this.font, Component.literal(
                    this.menu.health() + " / " + this.menu.maxHealth() + "HP"), mouseX, mouseY);
        }
    }

    /** Byte-for-byte port of 1.7.10 {@code BobMathUtil#getShortNumber}. */
    private static String shortNumber(long value) {
        double result;
        String suffix = "";
        long abs = Math.abs(value);
        if (abs >= 1_000_000_000_000_000_000L) {
            result = value / 1_000_000_000_000_000_000.0D;
            suffix = "E";
        } else if (abs >= 1_000_000_000_000_000L) {
            result = value / 1_000_000_000_000_000.0D;
            suffix = "P";
        } else if (abs >= 1_000_000_000_000L) {
            result = value / 1_000_000_000_000.0D;
            suffix = "T";
        } else if (abs >= 1_000_000_000L) {
            result = value / 1_000_000_000.0D;
            suffix = "G";
        } else if (abs >= 1_000_000L) {
            result = value / 1_000_000.0D;
            suffix = "M";
        } else if (abs >= 1_000L) {
            result = value / 1_000.0D;
            suffix = "k";
        } else {
            return Long.toString(value);
        }
        // A negative triple-digit value would be one character too long, so the
        // old helper keeps only one decimal in that case.
        if (result <= -100.0D) {
            result = Math.round(result * 10.0D) / 10.0D;
        } else {
            result = Math.round(result * 100.0D) / 100.0D;
        }
        return result + suffix;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight);
        // 1.7.10 scale: (power * 52) / maxPower, and maxPower is the config value.
        long maxPower = Math.max(1L, HbmConfig.FORCEFIELD_MAX_POWER.get());
        int energy = (int) Math.min(52L, this.menu.power() * 52L / maxPower);
        if (energy > 0) {
            graphics.blit(TEXTURE, this.leftPos + 8, this.topPos + 69 - energy, 176, 52 - energy, 16, energy);
        }
        int health = Math.min(52, this.menu.health() * 52 / this.menu.maxHealth());
        if (health > 0) {
            graphics.blit(TEXTURE, this.leftPos + 62, this.topPos + 69 - health, 192, 52 - health, 16, health);
        }
        if (this.menu.enabled()) {
            graphics.blit(TEXTURE, this.leftPos + 142, this.topPos + 34, 176, 52, 18, 18);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, 6, 0x404040, false);
        graphics.drawString(this.font, this.playerInventoryTitle, 8, this.inventoryLabelY, 0x404040, false);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= this.leftPos + x && mouseX < this.leftPos + x + width
                && mouseY >= this.topPos + y && mouseY < this.topPos + y + height;
    }
}
