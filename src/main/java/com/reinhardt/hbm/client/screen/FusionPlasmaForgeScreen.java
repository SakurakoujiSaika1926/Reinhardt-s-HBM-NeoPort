package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.FusionMachineBlockEntity;
import com.reinhardt.hbm.client.screen.widget.ClickAreaWidget;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.menu.FusionPlasmaForgeMenu;
import com.reinhardt.hbm.recipe.PlasmaForgeRecipe;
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
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

import java.util.List;

/** Standalone GUI and menu screen for the plasma forge. */
public final class FusionPlasmaForgeScreen extends AbstractContainerScreen<FusionPlasmaForgeMenu> {
    private static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/reactors/gui_fusion_plasmaforge.png");
    private static final int TEXTURE_WIDTH = 256;
    private static final int TEXTURE_HEIGHT = 256;
    private static final float GHOST_ALPHA = 0.20F;
    private static final int LABEL_COLOR = 0x404040;

    public FusionPlasmaForgeScreen(FusionPlasmaForgeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 244;
        this.inventoryLabelX = 8;
        this.inventoryLabelY = 150;
    }

    @Override
    protected void init() {
        super.init();
        this.titleLabelX = 70 - this.font.width(this.title) / 2;
        addRenderableWidget(new ClickAreaWidget(
                this.leftPos + 7,
                this.topPos + 80,
                18,
                18,
                Component.translatable("gui.recipe.setRecipe"),
                () -> {
                    playClick();
                    Minecraft.getInstance().setScreen(new PlasmaForgeRecipeSelectorScreen(this, this.menu));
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
            graphics.blit(TEXTURE, this.leftPos + 152, this.topPos + 80 - power, 176, 62 - power,
                    16, power, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        if (this.menu.progress() > 0) {
            graphics.blit(TEXTURE, this.leftPos + 62, this.topPos + 81, 176, 62,
                    this.menu.progressScaled(70), 16, TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        if (this.menu.didProcess()) {
            graphics.blit(TEXTURE, this.leftPos + 51, this.topPos + 76, 195, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
            graphics.blit(TEXTURE, this.leftPos + 56, this.topPos + 76, 195, 0, 3, 6,
                    TEXTURE_WIDTH, TEXTURE_HEIGHT);
        }
        drawGauge(graphics, 34, 124, ratio(this.menu.plasmaEnergy(), this.menu.selectedPlasmaForgeIgnitionTemp()), 5, 2);
        drawGauge(graphics, 70, 124, this.menu.booster() / (double) this.menu.maxBooster(), 5, 2);
        graphics.renderItem(this.menu.recipeIcon(), this.leftPos + 8, this.topPos + 81);
        renderRecipeGhosts(graphics);
        drawFluid(graphics, 80, 70, 16, 52, 0);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        drawFittedTitle(graphics);
        graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
                LABEL_COLOR, false);
    }

    private void drawFittedTitle(GuiGraphics graphics) {
        int width = this.font.width(this.title);
        int maxWidth = 126;
        if (width <= maxWidth) {
            graphics.drawString(this.font, this.title, 70 - width / 2, this.titleLabelY, LABEL_COLOR, false);
            return;
        }
        float scale = maxWidth / (float) width;
        graphics.pose().pushPose();
        graphics.pose().translate(70, this.titleLabelY, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(this.font, this.title, -width / 2, 0, LABEL_COLOR, false);
        graphics.pose().popPose();
    }

    private void renderRecipeGhosts(GuiGraphics graphics) {
        RecipeHolder<PlasmaForgeRecipe> holder = this.menu.selectedPlasmaForgeRecipe().orElse(null);
        if (holder == null) {
            return;
        }
        List<PlasmaForgeRecipe.CountedIngredient> inputs = holder.value().inputItems();
        for (int index = 0; index < inputs.size(); index++) {
            int slotIndex = FusionMachineBlockEntity.PLASMA_INPUT_START + index;
            if (slotIndex >= this.menu.slots.size()) {
                break;
            }
            Slot slot = this.menu.slots.get(slotIndex);
            if (slot.hasItem()) {
                continue;
            }
            ItemStack ghost = PlasmaForgeRecipeSelectorScreen.displayIngredient(inputs.get(index));
            GhostItemRenderer.render(graphics, ghost, this.leftPos + slot.x, this.topPos + slot.y, GHOST_ALPHA);
        }
    }

    private void renderMachineTooltips(GuiGraphics graphics, int mouseX, int mouseY) {
        if (this.hoveredSlot != null) {
            return;
        }
        if (inside(mouseX, mouseY, 7, 80, 18, 18)) {
            RecipeHolder<PlasmaForgeRecipe> holder = this.menu.selectedPlasmaForgeRecipe().orElse(null);
            if (holder == null) {
                graphics.renderComponentTooltip(this.font,
                        List.of(Component.translatable("gui.recipe.setRecipe").withStyle(ChatFormatting.YELLOW)), mouseX, mouseY);
            } else {
                graphics.renderComponentTooltip(this.font, PlasmaForgeRecipeSelectorScreen.describeRecipe(holder), mouseX, mouseY);
            }
            return;
        }
        if (energyTooltip(graphics, mouseX, mouseY)) return;
        if (tankTooltip(graphics, mouseX, mouseY)) return;
        if (inside(mouseX, mouseY, 25, 115, 18, 18)) {
            String value = HbmFluidTooltip.shortNumber(this.menu.plasmaEnergy()) + " TU / "
                    + HbmFluidTooltip.shortNumber(this.menu.selectedPlasmaForgeIgnitionTemp()) + " TU";
            graphics.renderComponentTooltip(this.font, List.of(Component.literal(value)), mouseX, mouseY);
        }
    }

    private boolean energyTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!inside(mouseX, mouseY, 152, 18, 16, 62)) {
            return false;
        }
        graphics.renderComponentTooltip(this.font, List.of(Component.translatable(
                "tooltip.reinhardtshbm.energy", this.menu.power(), this.menu.maxPower())), mouseX, mouseY);
        return true;
    }

    private boolean tankTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!inside(mouseX, mouseY, 80, 18, 16, 52)) {
            return false;
        }
        HbmFluidDefinition fluid = fluid(0);
        graphics.renderComponentTooltip(this.font,
                HbmFluidTooltip.forTank(fluid, this.menu.tankAmount(0), this.menu.tankCapacity(0)), mouseX, mouseY);
        return true;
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
