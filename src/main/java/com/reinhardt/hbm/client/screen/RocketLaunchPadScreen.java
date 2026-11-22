package com.reinhardt.hbm.client.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.RocketLaunchPadBlockEntity;
import com.reinhardt.hbm.client.render.MissileMultipartRenderer;
import com.reinhardt.hbm.menu.RocketLaunchPadMenu;
import com.reinhardt.hbm.network.RocketLaunchPadControlPayload;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** Literal 188×236 layout of 1.7.10 {@code GUILaunchPadRocket}. */
public final class RocketLaunchPadScreen extends AbstractContainerScreen<RocketLaunchPadMenu> {
    private static final ResourceLocation TEXTURE =
            ReinhardtsHBM.id("textures/gui/gui_launchpad_rocket.png");
    private static final int LAUNCH_X = 56;
    private static final int LAUNCH_Y = 20;

    public RocketLaunchPadScreen(RocketLaunchPadMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 188;
        this.imageHeight = 236;
        this.inventoryLabelX = 14;
        this.inventoryLabelY = 140;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = this.imageWidth / 2 - this.font.width(this.title) / 2;
        this.titleLabelY = 5;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(LAUNCH_X, LAUNCH_Y, 18, 17, mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font,
                    List.of(Component.literal("COMMIT TO LAUNCH")), mouseX, mouseY);
        }
        if (isHovering(167, 36, 16, 52, mouseX, mouseY)) {
            graphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                    "tooltip.reinhardtshbm.energy", this.menu.energy(), RocketLaunchPadBlockEntity.MAX_POWER)),
                    mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, this.leftPos, this.topPos, 0, 0, this.imageWidth, this.imageHeight, 256, 256);
        int power = (int) Math.min(52L, this.menu.energy() * 52L / RocketLaunchPadBlockEntity.MAX_POWER);
        if (power > 0) {
            graphics.blit(TEXTURE, this.leftPos + 167, this.topPos + 36 + 52 - power,
                    this.imageWidth, 8 + 52 - power, 16, power, 256, 256);
        }

        if (this.menu.rocket() != null) {
            graphics.blit(TEXTURE, this.leftPos + 59, this.topPos + 43,
                    this.imageWidth + (this.canLaunchDisplay() ? 12 : 0), 0, 12, 8, 256, 256);
            graphics.blit(TEXTURE, this.leftPos + 172, this.topPos + 23,
                    this.imageWidth + 16 + (this.menu.energy() >= RocketLaunchPadBlockEntity.LAUNCH_COST ? 0 : 6),
                    8, 6, 8, 256, 256);
            graphics.enableScissor(this.leftPos + 97, this.topPos + 18,
                    this.leftPos + 147, this.topPos + 124);
            MissileMultipartRenderer.renderGuiRideableRocket(graphics, this.leftPos + 122, this.topPos + 119,
                    this.menu.rocket());
            graphics.disableScissor();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        graphics.drawString(this.font, this.playerInventoryTitle,
                this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
        int y = 66;
        for (Issue issue : issues()) {
            graphics.drawString(this.font, issue.text(), 6, y, issue.color(), false);
            y += 8;
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && this.menu.rocket() != null && inside(mouseX, mouseY, LAUNCH_X, LAUNCH_Y, 18, 17)) {
            PacketDistributor.sendToServer(new RocketLaunchPadControlPayload(this.menu.blockPos()));
            if (this.minecraft != null) {
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean canLaunchDisplay() {
        if (!this.menu.canSeeSky() || this.menu.energy() < RocketLaunchPadBlockEntity.LAUNCH_COST) return false;
        for (int index = 0; index < RocketLaunchPadBlockEntity.TANK_COUNT; index++) {
            if (this.menu.tankFluidId(index) != 0 && this.menu.tankAmount(index) < this.menu.tankCapacity(index)) return false;
        }
        return this.menu.solidFuel() >= this.menu.solidFuelMax();
    }

    private List<Issue> issues() {
        if (this.menu.rocket() == null) return List.of();
        List<Issue> issues = new ArrayList<>();
        if (!this.menu.canSeeSky()) issues.add(new Issue("Pad is obstructed", 0xFFFF5555));
        if (this.menu.energy() < RocketLaunchPadBlockEntity.LAUNCH_COST) {
            issues.add(new Issue("Insufficient power", 0xFFFF5555));
        }
        for (int index = 0; index < RocketLaunchPadBlockEntity.TANK_COUNT; index++) {
            int fluid = this.menu.tankFluidId(index);
            int capacity = this.menu.tankCapacity(index);
            if (fluid == 0 || capacity <= 0) continue;
            int amount = this.menu.tankAmount(index);
            String name = "Fuel " + (index + 1);
            issues.add(new Issue(amount + "/" + capacity + "mB " + name,
                    amount < capacity ? 0xFFFFFF55 : 0xFF55FF55));
        }
        if (this.menu.solidFuelMax() > 0) {
            int amount = this.menu.solidFuel();
            issues.add(new Issue(amount + "/" + this.menu.solidFuelMax() + "kg Solid Fuel",
                    amount < this.menu.solidFuelMax() ? 0xFFFFFF55 : 0xFF55FF55));
        }
        return issues;
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= this.leftPos + x && mouseX < this.leftPos + x + width
                && mouseY >= this.topPos + y && mouseY < this.topPos + y + height;
    }

    private record Issue(String text, int color) { }
}
