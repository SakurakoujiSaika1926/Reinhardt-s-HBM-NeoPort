package com.reinhardt.hbm.client.curios;

import com.reinhardt.hbm.integration.curios.PortableCrateCuriosIntegration;
import com.reinhardt.hbm.integration.curios.PortableCrateStorage;
import com.reinhardt.hbm.network.PortableCrateOpenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.client.ICuriosScreen;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

public final class PortableCrateCuriosClientEvents {
    private static Screen trackedScreen;
    private static Button openButton;

    private PortableCrateCuriosClientEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(PortableCrateCuriosClientEvents::onScreenInit);
        NeoForge.EVENT_BUS.addListener(PortableCrateCuriosClientEvents::onScreenRenderPre);
    }

    private static void onScreenInit(ScreenEvent.Init.Post event) {
        trackedScreen = null;
        openButton = null;

        if (!(event.getScreen() instanceof AbstractContainerScreen<?> inventoryScreen)
                || !(event.getScreen() instanceof ICuriosScreen)
                || Minecraft.getInstance().player == null
                || inventoryScreen.getMenu() == Minecraft.getInstance().player.inventoryMenu) {
            return;
        }

        trackedScreen = inventoryScreen;
        openButton = Button.builder(Component.translatable("gui.reinhardtshbm.portable_crate.open"),
                        button -> PacketDistributor.sendToServer(new PortableCrateOpenPayload()))
                .bounds(0, 0, 28, 14)
                .build();
        positionOpenButton(inventoryScreen);
        event.addListener(openButton);
    }

    private static void onScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (event.getScreen() != trackedScreen || openButton == null
                || !(trackedScreen instanceof AbstractContainerScreen<?> inventoryScreen)) {
            return;
        }
        positionOpenButton(inventoryScreen);
        openButton.active = PortableCrateStorage.isCrate(equippedCrate());
    }

    private static void positionOpenButton(AbstractContainerScreen<?> screen) {
        int buttonX = screen.getGuiLeft() + screen.getXSize() + 6;
        if (buttonX + openButton.getWidth() + 4 > screen.width) {
            buttonX = Math.max(4, screen.getGuiLeft() - openButton.getWidth() - 6);
        }
        openButton.setPosition(buttonX, screen.getGuiTop() + 84);
    }

    private static IDynamicStackHandler crateHandler() {
        if (Minecraft.getInstance().player == null) {
            return null;
        }
        return CuriosApi.getCuriosInventory(Minecraft.getInstance().player)
                .flatMap(inventory -> inventory.getStacksHandler(PortableCrateCuriosIntegration.SLOT_ID))
                .map(stacks -> stacks.getStacks())
                .orElse(null);
    }

    private static ItemStack equippedCrate() {
        IDynamicStackHandler handler = crateHandler();
        return handler == null || handler.getSlots() <= 0 ? ItemStack.EMPTY : handler.getStackInSlot(0);
    }
}
