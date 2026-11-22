package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacyManualDesignatorItem;
import com.reinhardt.hbm.network.ManualDesignatorActionPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Pixel-accurate 176x178 port of 1.7.10's GUIScreenDesignator. */
public final class ManualDesignatorScreen extends Screen {
    private static final ResourceLocation TEXTURE =
            ReinhardtsHBM.id("textures/gui/gui_designator.png");
    private static final int GUI_WIDTH = 176;
    private static final int GUI_HEIGHT = 178;
    private static final int[] STEPS = {1, 5, 10, 50, 100};

    private final List<DesignatorButton> buttons = new ArrayList<>(22);
    private int left;
    private int top;
    private int shownX;
    private int shownZ;

    private ManualDesignatorScreen() {
        super(Component.translatable("item.reinhardtshbm.designator_manual"));
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new ManualDesignatorScreen());
    }

    @Override
    protected void init() {
        this.left = (this.width - GUI_WIDTH) / 2;
        this.top = (this.height - GUI_HEIGHT) / 2;
        this.buttons.clear();
        addStepButtons(0, 0, 26);
        addStepButtons(1, 0, 62);
        addButton(133, 44, 10, 2, 0, 0, "Set coord to current X position...");
        addStepButtons(0, 1, 98);
        addStepButtons(1, 1, 134);
        addButton(133, 116, 10, 2, 1, 0, "Set coord to current Z position...");

        ItemStack held = mainHandStack();
        if (!held.isEmpty()) {
            CompoundTag data = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            this.shownX = data.getInt("xCoord");
            this.shownZ = data.getInt("zCoord");
        } else {
            this.shownX = 0;
            this.shownZ = 0;
        }
    }

    private void addStepButtons(int operator, int reference, int y) {
        for (int index = 0; index < STEPS.length; index++) {
            int icon = operator == 0 ? index : index + 5;
            addButton(25 + index * 27, y, icon, operator, reference, STEPS[index], null);
        }
    }

    private void addButton(int x, int y, int icon, int operator, int reference, int value, String tooltip) {
        this.buttons.add(new DesignatorButton(
                this.left + x, this.top + y, icon, operator, reference, value, tooltip));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.blit(TEXTURE, this.left, this.top, 0, 0, GUI_WIDTH, GUI_HEIGHT, 256, 256);
        for (DesignatorButton button : this.buttons) {
            boolean hovered = button.contains(mouseX, mouseY);
            graphics.blit(TEXTURE, button.x(), button.y(), hovered ? 194 : 176,
                    button.icon() * 18, 18, 18, 256, 256);
        }

        String x = "X: " + this.shownX;
        String z = "Z: " + this.shownZ;
        graphics.drawString(this.font, x, this.left + (GUI_WIDTH - this.font.width(x)) / 2,
                this.top + 50, 0x404040, true);
        graphics.drawString(this.font, z, this.left + (GUI_WIDTH - this.font.width(z)) / 2,
                this.top + 122, 0x404040, true);

        for (DesignatorButton button : this.buttons) {
            if (button.contains(mouseX, mouseY) && button.tooltip() != null) {
                graphics.renderTooltip(this.font, Component.literal(button.tooltip()), mouseX, mouseY);
                break;
            }
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // 1.7.10 darkened the world behind this panel without a post-process blur.
        graphics.fill(0, 0, this.width, this.height, 0x80000000);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
        for (DesignatorButton button : this.buttons) {
            if (button.contains(mouseX, mouseY)) {
                apply(button);
                return true;
            }
        }
        return false;
    }

    private void apply(DesignatorButton button) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return;

        if (button.operator() == 2) {
            int coordinate = (int) Math.round(button.reference() == 0
                    ? minecraft.player.getX() : minecraft.player.getZ());
            if (button.reference() == 0) this.shownX = coordinate;
            else this.shownZ = coordinate;
        } else {
            int delta = button.operator() == 0 ? button.value() : -button.value();
            if (button.reference() == 0) this.shownX += delta;
            else this.shownZ += delta;
        }

        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        PacketDistributor.sendToServer(new ManualDesignatorActionPayload(
                button.operator(), button.value(), button.reference()));
    }

    private ItemStack mainHandStack() {
        return this.minecraft != null && this.minecraft.player != null
                ? this.minecraft.player.getMainHandItem() : ItemStack.EMPTY;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.minecraft == null || this.minecraft.player == null
                || !(this.minecraft.player.getMainHandItem().getItem() instanceof LegacyManualDesignatorItem)) {
            this.onClose();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_E) {
            this.onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record DesignatorButton(int x, int y, int icon, int operator, int reference,
                                    int value, String tooltip) {
        private boolean contains(double mouseX, double mouseY) {
            return mouseX >= this.x && mouseX < this.x + 18
                    && mouseY >= this.y && mouseY < this.y + 18;
        }
    }
}
