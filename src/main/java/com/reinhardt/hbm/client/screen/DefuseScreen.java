package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.menu.DefuseMenu;
import com.reinhardt.hbm.network.DefuseInputPayload;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;

/**
 * 绝地潜兵风格的拆弹终端：显示方向序列与 10 秒倒计时，
 * 使用游戏内方向键位（默认 WASD）输入，按错立即引爆，超时自动退出。
 */
public final class DefuseScreen extends AbstractContainerScreen<DefuseMenu> {
    private static final int BACKGROUND = 0xF00A1410;
    private static final int BORDER = 0xFF1F5A45;
    private static final int DONE = 0xFF2FBF8F;
    private static final int TEXT = 0xFF9FB8AC;
    private static final int ARROW_SIZE = 33;
    private static final int ARROW_HALF = ARROW_SIZE / 2;
    /** [方向][状态 0=已完成 1=当前 2=未输入] 的 33×33 PNG 素材。 */
    private static final ResourceLocation[][] ARROWS = new ResourceLocation[4][3];

    static {
        String[] directions = {"up", "down", "left", "right"};
        String[] states = {"done", "current", "pending"};
        for (int direction = 0; direction < directions.length; direction++) {
            for (int state = 0; state < states.length; state++) {
                ARROWS[direction][state] = ReinhardtsHBM.id(
                        "textures/gui/defuse/arrow_" + directions[direction] + "_" + states[state] + ".png");
            }
        }
    }

    public DefuseScreen(DefuseMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 340;
        this.imageHeight = 160;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int step = menu.step();
        int[] sequence = menu.sequence();
        int length = sequence.length;

        graphics.drawString(font, title, leftPos + 12, topPos + 12, DONE);

        int spacing = 40;
        int centerY = topPos + 62;
        int startX = leftPos + imageWidth / 2 - ((length - 1) * spacing) / 2;
        for (int index = 0; index < length; index++) {
            int state = index < step ? 0 : index == step ? 1 : 2;
            graphics.blit(ARROWS[sequence[index] & 3][state],
                    startX + index * spacing - ARROW_HALF, centerY - ARROW_HALF,
                    0, 0, ARROW_SIZE, ARROW_SIZE, ARROW_SIZE, ARROW_SIZE);
        }

        float seconds = Math.max(0.0F, menu.remainingTicks() / 20.0F);
        graphics.drawString(font, Component.translatable("gui.reinhardtshbm.defuse.time",
                String.format(Locale.ROOT, "%.1f", seconds)), leftPos + 12, topPos + 92, TEXT);

        int barX = leftPos + 12;
        int barY = topPos + 108;
        int barWidth = imageWidth - 24;
        graphics.fill(barX, barY, barX + barWidth, barY + 8, 0xFF1A2620);
        float ratio = Math.min(1.0F, menu.remainingTicks() / 200.0F);
        int fillColor = ratio > 0.5F ? 0xFF2FBF8F : ratio > 0.25F ? 0xFFD8B93A : 0xFFD8432F;
        graphics.fill(barX, barY, barX + Math.round(barWidth * ratio), barY + 8, fillColor);

        graphics.drawString(font, Component.translatable("gui.reinhardtshbm.defuse.cancel"),
                leftPos + 12, topPos + 132, TEXT);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // 终端界面全部内容在 render 中自绘。
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos - 1, topPos - 1, leftPos + imageWidth + 1, topPos + imageHeight + 1, BORDER);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACKGROUND);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Options options = minecraft.options;
        int direction;
        if (options.keyUp.matches(keyCode, scanCode)) {
            direction = 0;
        } else if (options.keyDown.matches(keyCode, scanCode)) {
            direction = 1;
        } else if (options.keyLeft.matches(keyCode, scanCode)) {
            direction = 2;
        } else if (options.keyRight.matches(keyCode, scanCode)) {
            direction = 3;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        PacketDistributor.sendToServer(new DefuseInputPayload(menu.getPos(), direction));
        return true;
    }
}
