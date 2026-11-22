package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.OrbitalStationLauncherBlockEntity;
import com.reinhardt.hbm.client.render.MissileMultipartRenderer;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.menu.OrbitalStationLauncherMenu;
import com.reinhardt.hbm.network.OrbitalStationLauncherControlPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/** Source-layout port of {@code GUIOrbitalStationLauncher}. */
public final class OrbitalStationLauncherScreen extends AbstractContainerScreen<OrbitalStationLauncherMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/gui_orbital_launcher.png");
    private static final int STAGE_UP_X = 17;
    private static final int STAGE_UP_Y = 34;
    private static final int STAGE_DOWN_X = 17;
    private static final int STAGE_DOWN_Y = 98;
    private static final int LAUNCH_X = 41;
    private static final int LAUNCH_Y = 12;

    public OrbitalStationLauncherScreen(OrbitalStationLauncherMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 192;
        imageHeight = 224;
        inventoryLabelY = 128;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (inside(mouseX, mouseY, LAUNCH_X, LAUNCH_Y, 18, 17)) {
            graphics.renderComponentTooltip(font, List.of(Component.literal("COMMIT TO LAUNCH")), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight, 256, 256);
        RideableRocketData rocket = menu.rocket();
        int stage = Math.max(menu.stageCount() - 1 - menu.currentStage(), -1);
        graphics.blit(TEXTURE, leftPos + 47, topPos + 39, imageWidth + 18 + (stage + 1) * 6, 0, 6, 8, 256, 256);
        if (menu.hasDockedRocket()) return;
        if (rocket != null) {
            graphics.enableScissor(leftPos + 65, topPos + 5, leftPos + 155, topPos + 111);
            MissileMultipartRenderer.renderGuiRideableRocket(graphics, leftPos + 112, topPos + 104, rocket);
            graphics.disableScissor();
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0xFF404040, false);
        if (menu.hasDockedRocket()) {
            graphics.drawString(font, "Ready for launch!", 74, 11, 0xFF00FF00, false);
            return;
        }
        RideableRocketData rocket = menu.rocket();
        if (rocket == null) return;
        int y = 104;
        for (int index = 0; index < OrbitalStationLauncherBlockEntity.TANK_COUNT; index++) {
            if (menu.tankFluid(index) == 0 || menu.tankCapacity(index) <= 0) continue;
            boolean full = menu.tankAmount(index) >= menu.tankCapacity(index);
            graphics.drawString(font, menu.tankAmount(index) + "/" + menu.tankCapacity(index) + "mB",
                    65, y, full ? 0xFF55FF55 : 0xFFFFFF55, false);
            y -= 8;
        }
        if (menu.solidFuelMax() > 0) {
            boolean full = menu.solidFuel() >= menu.solidFuelMax();
            graphics.drawString(font, menu.solidFuel() + "/" + menu.solidFuelMax() + "kg", 65, y,
                    full ? 0xFF55FF55 : 0xFFFFFF55, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && inside(mouseX, mouseY, STAGE_UP_X, STAGE_UP_Y, 18, 8)) {
            menu.setCurrentStage(menu.currentStage() - 1);
            clickSound();
            return true;
        }
        if (button == 0 && inside(mouseX, mouseY, STAGE_DOWN_X, STAGE_DOWN_Y, 18, 8)) {
            menu.setCurrentStage(Math.min(Math.min(4, menu.stageCount()), menu.currentStage() + 1));
            clickSound();
            return true;
        }
        if (button == 0 && menu.rocket() != null && inside(mouseX, mouseY, LAUNCH_X, LAUNCH_Y, 18, 17)) {
            PacketDistributor.sendToServer(new OrbitalStationLauncherControlPayload(menu.blockPos()));
            clickSound();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= leftPos + x && mouseX < leftPos + x + width
                && mouseY >= topPos + y && mouseY < topPos + y + height;
    }

    private void clickSound() {
        if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
