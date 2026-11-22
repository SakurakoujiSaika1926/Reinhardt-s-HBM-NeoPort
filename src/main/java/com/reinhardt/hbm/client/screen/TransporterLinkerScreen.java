package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.item.TransporterLinkerItem;
import com.reinhardt.hbm.network.TransporterLinkerActionPayload;
import com.reinhardt.hbm.network.TransporterLinkerOpenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * Modern screen for the old transporter's five-row searchable linker list.
 * The entries come from the server after its legacy loaded-target filtering;
 * the client only chooses a row and cannot manufacture destinations.
 */
public final class TransporterLinkerScreen extends Screen {
    private static final int WIDTH = 218;
    private static final int HEIGHT = 201;
    private static final int ROWS = 5;
    private final TransporterLinkerOpenPayload payload;
    private final List<TransporterLinkerOpenPayload.Entry> visible = new ArrayList<>();
    private int left;
    private int top;
    private int page;
    private EditBox search;

    private TransporterLinkerScreen(TransporterLinkerOpenPayload payload) {
        super(Component.translatable("gui.reinhardtshbm.transporter_linker"));
        this.payload = payload;
    }

    public static void open(TransporterLinkerOpenPayload payload) {
        Minecraft.getInstance().setScreen(new TransporterLinkerScreen(payload));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        search = new EditBox(font, left + 11, top + 24, WIDTH - 22, 16, Component.empty());
        search.setMaxLength(64);
        search.setResponder(ignored -> { page = 0; rebuildVisible(); });
        addRenderableWidget(search);
        rebuildVisible();
        addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            if (page > 0) page--;
        }).bounds(left + 10, top + 171, 20, 18).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            if ((page + 1) * ROWS < visible.size()) page++;
        }).bounds(left + WIDTH - 30, top + 171, 20, 18).build());
        setInitialFocus(search);
    }

    private void rebuildVisible() {
        visible.clear();
        String needle = search == null ? "" : search.getValue().strip().toLowerCase(java.util.Locale.ROOT);
        for (TransporterLinkerOpenPayload.Entry entry : payload.entries()) {
            String label = entry.name() + " " + entry.dimension() + " " + entry.x() + " " + entry.y() + " " + entry.z();
            if (needle.isEmpty() || label.toLowerCase(java.util.Locale.ROOT).contains(needle)) visible.add(entry);
        }
        int maximum = Math.max(0, (visible.size() - 1) / ROWS);
        page = Math.min(page, maximum);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xEE1A1A1A);
        graphics.fill(left, top, left + WIDTH, top + 1, 0xFFAAAAAA);
        graphics.fill(left, top + HEIGHT - 1, left + WIDTH, top + HEIGHT, 0xFFAAAAAA);
        graphics.fill(left, top, left + 1, top + HEIGHT, 0xFFAAAAAA);
        graphics.fill(left + WIDTH - 1, top, left + WIDTH, top + HEIGHT, 0xFFAAAAAA);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 7, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("gui.reinhardtshbm.transporter_linker.search"), left + 11, top + 44,
                0xB0B0B0, false);

        int start = page * ROWS;
        for (int row = 0; row < ROWS; row++) {
            int y = top + 61 + row * 21;
            int index = start + row;
            boolean hover = mouseX >= left + 10 && mouseX < left + WIDTH - 10 && mouseY >= y && mouseY < y + 19;
            graphics.fill(left + 10, y, left + WIDTH - 10, y + 19, hover ? 0xFF444444 : 0xFF2A2A2A);
            if (index >= visible.size()) continue;
            TransporterLinkerOpenPayload.Entry entry = visible.get(index);
            int colour = entry.linked() ? 0xFF55FF55 : 0xFFE0E0E0;
            graphics.drawString(font, entry.name(), left + 14, y + 3, colour, false);
            graphics.drawString(font, entry.dimension() + "  " + entry.x() + ", " + entry.y() + ", " + entry.z(),
                    left + 14, y + 11, 0xFFAAAAAA, false);
        }
        int pages = Math.max(1, (visible.size() + ROWS - 1) / ROWS);
        graphics.drawCenteredString(font, Component.literal((page + 1) + "/" + pages), left + WIDTH / 2, top + 176, 0xD0D0D0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= left + 10 && mouseX < left + WIDTH - 10 && mouseY >= top + 61 && mouseY < top + 61 + ROWS * 21) {
            int row = ((int) mouseY - (top + 61)) / 21;
            int index = page * ROWS + row;
            if (index < visible.size()) {
                TransporterLinkerOpenPayload.Entry entry = visible.get(index);
                PacketDistributor.sendToServer(new TransporterLinkerActionPayload(
                        payload.sourceX(), payload.sourceY(), payload.sourceZ(), entry.dimension(),
                        entry.x(), entry.y(), entry.z(), entry.linked()));
                if (minecraft != null) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                onClose();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void tick() {
        super.tick();
        if (minecraft == null || minecraft.player == null) return;
        if (!(minecraft.player.getMainHandItem().getItem() instanceof TransporterLinkerItem)
                && !(minecraft.player.getOffhandItem().getItem() instanceof TransporterLinkerItem)) onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
