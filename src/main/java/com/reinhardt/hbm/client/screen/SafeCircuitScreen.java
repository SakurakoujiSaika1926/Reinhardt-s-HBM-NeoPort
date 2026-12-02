package com.reinhardt.hbm.client.screen;

import com.reinhardt.hbm.menu.SafeCircuitMenu;
import com.reinhardt.hbm.network.SafeCircuitActionPayload;
import com.reinhardt.hbm.safelock.SafeCircuit;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * 终末地式拼块修复界面：右侧元件栏拖入网格、旋转拼块、按行/列计数对齐。
 */
public final class SafeCircuitScreen extends AbstractContainerScreen<SafeCircuitMenu> {
    private static final int CELL = 26;
    private static final int PADDING = 12;
    private static final int TITLE_HEIGHT = 16;
    private static final int NUM_SPACE = 42;
    private static final int GRID_LEFT = PADDING + NUM_SPACE;
    private static final int GRID_TOP = PADDING + TITLE_HEIGHT + NUM_SPACE;
    private static final int PALETTE_GAP = 14;
    private static final int SLOT = 52;
    private static final int SLOT_GAP = 6;
    private static final int PALETTE_COLS = 2;

    private static final int MARK_ROW_W = 3;
    private static final int MARK_ROW_H = 9;
    private static final int MARK_COL_W = 9;
    private static final int MARK_COL_H = 3;
    private static final int MARK_GAP = 2;

    private static final int PANEL_COLOR = 0xF0121418;
    private static final int GRID_COLOR = 0xFF0B0D10;
    private static final int CELL_EMPTY = 0xFF1B1F26;
    private static final int CELL_BORDER = 0xFF2B323C;
    private static final int LOCKED_FILL = 0xFF34383C;
    private static final int LOCKED_EDGE = 0xFF6E767E;
    private static final int LOCK_COLOR = 0xFFAEB6BE;
    private static final int TITLE_COLOR = 0xFFE7E7E7;
    private static final int REQ_COLOR = 0xFF4DE8D0;
    private static final int REQ_HOLLOW = 0xFF2E8F84;
    private static final int REQ_ERROR = 0xFFE2685C;
    private static final int SLOT_BG = 0xFF191D24;
    private static final int SLOT_BORDER = 0xFF3A414D;
    private static final int SLOT_HOVER = 0xFF3EE0C4;
    private static final int PIECE_EDGE = 0xFF2AA38F;
    private static final int PIECE_FILL = 0xFF3EE0C4;
    private static final int GHOST_OK = 0xBB3EE0C4;
    private static final int GHOST_BAD = 0xBBE2685C;

    private final int gridPixels;
    private final int paletteLeft;
    private final int paletteWidth;

    private int dragPiece = -1;
    private int dragRot;
    private int dragFromCell = -1;
    private int dragFromRot;
    private int lastMouseX;
    private int lastMouseY;

    public SafeCircuitScreen(SafeCircuitMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.gridPixels = menu.getSize() * CELL;
        this.paletteWidth = PALETTE_COLS * SLOT + (PALETTE_COLS - 1) * SLOT_GAP;
        this.paletteLeft = GRID_LEFT + gridPixels + PALETTE_GAP;
        int paletteRows = (menu.pieceCount() + PALETTE_COLS - 1) / PALETTE_COLS;
        int paletteHeight = Math.max(0, paletteRows * (SLOT + SLOT_GAP) - SLOT_GAP);

        imageWidth = paletteLeft + paletteWidth + PADDING;
        imageHeight = Math.max(GRID_TOP + gridPixels, GRID_TOP + paletteHeight) + PADDING;
        inventoryLabelY = 10000;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        lastMouseX = mouseX;
        lastMouseY = mouseY;
        // AbstractContainerScreen 只对 renderLabels 做平移，renderBg 需要自行对齐。
        graphics.pose().pushPose();
        graphics.pose().translate((float) leftPos, (float) topPos, 0.0F);
        graphics.fill(0, 0, imageWidth, imageHeight, PANEL_COLOR);

        drawGrid(graphics);
        drawRequirements(graphics);
        drawPalette(graphics, mouseX - leftPos, mouseY - topPos);

        if (dragPiece >= 0) {
            drawGhost(graphics, mouseX, mouseY);
        }
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawCenteredString(font, title, imageWidth / 2, 4, TITLE_COLOR);
    }

    private void drawGrid(GuiGraphics graphics) {
        int size = menu.getSize();
        graphics.fill(GRID_LEFT - 2, GRID_TOP - 2, GRID_LEFT + gridPixels + 2, GRID_TOP + gridPixels + 2, GRID_COLOR);
        for (int index = 0; index < size * size; index++) {
            int left = GRID_LEFT + (index % size) * CELL;
            int top = GRID_TOP + (index / size) * CELL;
            if (menu.isLocked(index)) {
                graphics.fill(left + 1, top + 1, left + CELL - 1, top + CELL - 1, LOCKED_FILL);
                drawLock(graphics, left, top);
            } else if (menu.pieceAt(index) >= 0) {
                // 拼块内部不画分割线，整块连续填充。
                graphics.fill(left, top, left + CELL, top + CELL, PIECE_FILL);
            } else {
                graphics.fill(left + 1, top + 1, left + CELL - 1, top + CELL - 1, CELL_EMPTY);
            }
            if (menu.isLocked(index) || menu.pieceAt(index) < 0) {
                graphics.fill(left, top, left + CELL, top + 1, CELL_BORDER);
                graphics.fill(left, top, left + 1, top + CELL, CELL_BORDER);
            }
        }
        drawPieceOutlines(graphics, size);
    }

    /** 只在拼块外轮廓描边，让相邻拼块之间有明显分割。 */
    private void drawPieceOutlines(GuiGraphics graphics, int size) {
        int thickness = 2;
        for (int index = 0; index < size * size; index++) {
            int piece = menu.pieceAt(index);
            if (piece < 0) {
                continue;
            }
            int x = index % size;
            int y = index / size;
            int left = GRID_LEFT + x * CELL;
            int top = GRID_TOP + y * CELL;
            if (y == 0 || menu.pieceAt(index - size) != piece) {
                graphics.fill(left, top, left + CELL, top + thickness, PIECE_EDGE);
            }
            if (y == size - 1 || menu.pieceAt(index + size) != piece) {
                graphics.fill(left, top + CELL - thickness, left + CELL, top + CELL, PIECE_EDGE);
            }
            if (x == 0 || menu.pieceAt(index - 1) != piece) {
                graphics.fill(left, top, left + thickness, top + CELL, PIECE_EDGE);
            }
            if (x == size - 1 || menu.pieceAt(index + 1) != piece) {
                graphics.fill(left + CELL - thickness, top, left + CELL, top + CELL, PIECE_EDGE);
            }
        }
    }

    private void drawLock(GuiGraphics graphics, int left, int top) {
        int centerX = left + CELL / 2;
        int centerY = top + CELL / 2;
        graphics.fill(centerX - 5, centerY - 3, centerX + 5, centerY + 6, LOCK_COLOR);
        graphics.fill(centerX - 3, centerY - 8, centerX + 3, centerY - 4, LOCKED_EDGE);
        graphics.fill(centerX - 3, centerY - 8, centerX - 2, centerY - 2, LOCKED_EDGE);
        graphics.fill(centerX + 2, centerY - 8, centerX + 3, centerY - 2, LOCKED_EDGE);
        graphics.fill(centerX - 1, centerY, centerX + 1, centerY + 3, LOCKED_FILL);
    }

    private void drawRequirements(GuiGraphics graphics) {
        int size = menu.getSize();
        int[] rowFilled = SafeCircuit.rowFilled(menu.state());
        int[] colFilled = SafeCircuit.colFilled(menu.state());
        for (int row = 0; row < size; row++) {
            int required = Math.min(menu.rowRequired(row), size);
            int filled = rowFilled[row];
            if (required <= 0) {
                continue;
            }
            int startX = GRID_LEFT - 6 - marksSpan(required, MARK_ROW_W);
            int top = GRID_TOP + row * CELL + (CELL - MARK_ROW_H) / 2;
            for (int mark = 0; mark < required; mark++) {
                int x = startX + mark * (MARK_ROW_W + MARK_GAP);
                drawRequirementMark(graphics, x, top, MARK_ROW_W, MARK_ROW_H, mark < filled, filled > required);
            }
        }
        for (int col = 0; col < size; col++) {
            int required = Math.min(menu.colRequired(col), size);
            int filled = colFilled[col];
            if (required <= 0) {
                continue;
            }
            int startY = GRID_TOP - 6 - marksSpan(required, MARK_COL_H);
            int left = GRID_LEFT + col * CELL + (CELL - MARK_COL_W) / 2;
            for (int mark = 0; mark < required; mark++) {
                int y = startY + mark * (MARK_COL_H + MARK_GAP);
                drawRequirementMark(graphics, left, y, MARK_COL_W, MARK_COL_H, mark < filled, filled > required);
            }
        }
    }

    /** 已填够的格为实心，未达到的格为空心；超出需求时整组报错。 */
    private void drawRequirementMark(GuiGraphics graphics, int x, int y, int width, int height,
                                     boolean solid, boolean error) {
        if (error) {
            graphics.fill(x, y, x + width, y + height, REQ_ERROR);
        } else if (solid) {
            graphics.fill(x, y, x + width, y + height, REQ_COLOR);
        } else {
            graphics.renderOutline(x, y, width, height, REQ_HOLLOW);
        }
    }

    private static int marksSpan(int count, int thickness) {
        return count * thickness + Math.max(0, count - 1) * MARK_GAP;
    }

    private void drawPalette(GuiGraphics graphics, int mouseX, int mouseY) {
        for (int piece = 0; piece < menu.pieceCount(); piece++) {
            if (menu.pieceCell(piece) >= 0) {
                continue;
            }
            int slot = paletteSlotOf(piece);
            if (slot < 0) {
                continue;
            }
            int x = paletteLeft + (slot % PALETTE_COLS) * (SLOT + SLOT_GAP);
            int y = GRID_TOP + (slot / PALETTE_COLS) * (SLOT + SLOT_GAP);
            graphics.fill(x, y, x + SLOT, y + SLOT, SLOT_BG);
            boolean hover = mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT;
            int border = hover ? SLOT_HOVER : SLOT_BORDER;
            graphics.fill(x, y, x + SLOT, y + 1, border);
            graphics.fill(x, y + SLOT - 1, x + SLOT, y + SLOT, border);
            graphics.fill(x, y, x + 1, y + SLOT, border);
            graphics.fill(x + SLOT - 1, y, x + SLOT, y + SLOT, border);
            if (piece != dragPiece) {
                drawPiecePreview(graphics, piece, x, y, SLOT);
            }
        }
    }

    private void drawPiecePreview(GuiGraphics graphics, int piece, int left, int top, int size) {
        int shape = menu.pieceShape(piece);
        int rotation = menu.pieceRot(piece);
        int width = SafeCircuit.rotationWidth(shape, rotation);
        int height = SafeCircuit.rotationHeight(shape, rotation);
        int cell = Math.max(6, Math.min(14, Math.min((size - 10) / width, (size - 10) / height)));
        int originX = left + (size - width * cell) / 2;
        int originY = top + (size - height * cell) / 2;
        int[] offsets = SafeCircuit.rotationCells(shape, rotation);
        for (int index = 0; index < offsets.length / 2; index++) {
            int x = originX + offsets[index * 2] * cell;
            int y = originY + offsets[index * 2 + 1] * cell;
            graphics.fill(x, y, x + cell, y + cell, PIECE_FILL);
        }
    }

    private void drawGhost(GuiGraphics graphics, int mouseX, int mouseY) {
        int anchor = anchorAt(mouseX, mouseY, dragPiece, dragRot);
        if (anchor < 0) {
            return;
        }
        boolean valid = menu.canPlaceLocal(dragPiece, anchor, dragRot);
        int color = valid ? GHOST_OK : GHOST_BAD;
        int size = menu.getSize();
        for (int cell : SafeCircuit.cellsFor(menu.state(), menu.pieceShape(dragPiece), anchor, dragRot)) {
            if (cell < 0 || cell >= size * size) {
                continue;
            }
            int left = GRID_LEFT + (cell % size) * CELL;
            int top = GRID_TOP + (cell / size) * CELL;
            graphics.fill(left, top, left + CELL, top + CELL, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 1) {
            if (dragPiece >= 0) {
                dragRot = (dragRot + 1) % SafeCircuit.rotationCount(menu.pieceShape(dragPiece));
            } else {
                int cell = cellAt(mouseX, mouseY);
                if (cell >= 0) {
                    int piece = menu.pieceAt(cell);
                    if (piece >= 0 && menu.rotateLocal(piece)) {
                        sendAction(SafeCircuit.ACTION_ROTATE, piece, 0, 0);
                    }
                }
            }
            return true;
        }
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        int slotPiece = palettePieceAt(mouseX, mouseY);
        if (slotPiece >= 0) {
            dragPiece = slotPiece;
            dragRot = menu.pieceRot(slotPiece);
            dragFromCell = -1;
            dragFromRot = dragRot;
            return true;
        }

        int cell = cellAt(mouseX, mouseY);
        if (cell >= 0 && dragPiece < 0) {
            int piece = menu.pieceAt(cell);
            if (piece >= 0) {
                dragRot = menu.pieceRot(piece);
                dragFromRot = dragRot;
                dragFromCell = menu.pieceCell(piece);
                menu.returnLocal(piece);
                dragPiece = piece;
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button != 0 || dragPiece < 0) {
            return super.mouseReleased(mouseX, mouseY, button);
        }
        int piece = dragPiece;
        int rotation = dragRot;
        int fromCell = dragFromCell;
        int fromRot = dragFromRot;
        dragPiece = -1;

        if (insidePalette(mouseX, mouseY)) {
            if (fromCell >= 0) {
                sendAction(SafeCircuit.ACTION_RETURN, piece, 0, 0);
            }
            return true;
        }

        int anchor = anchorAt(mouseX, mouseY, piece, rotation);
        if (anchor >= 0 && menu.canPlaceLocal(piece, anchor, rotation)) {
            if (menu.placeLocal(piece, anchor, rotation)) {
                sendAction(SafeCircuit.ACTION_PLACE, piece, anchor, rotation);
            }
        } else if (fromCell >= 0) {
            menu.placeLocal(piece, fromCell, fromRot);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_R) {
            if (dragPiece >= 0) {
                dragRot = (dragRot + 1) % SafeCircuit.rotationCount(menu.pieceShape(dragPiece));
            } else {
                int cell = cellAt(lastMouseX, lastMouseY);
                if (cell >= 0) {
                    int piece = menu.pieceAt(cell);
                    if (piece >= 0 && menu.rotateLocal(piece)) {
                        sendAction(SafeCircuit.ACTION_ROTATE, piece, 0, 0);
                    }
                }
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void sendAction(int action, int piece, int anchor, int rotation) {
        PacketDistributor.sendToServer(
                new SafeCircuitActionPayload(menu.getPos(), action, piece, anchor, rotation, 0));
    }

    /** 命中网格格子。 */
    private int cellAt(double mouseX, double mouseY) {
        int size = menu.getSize();
        double offsetX = mouseX - leftPos - GRID_LEFT;
        double offsetY = mouseY - topPos - GRID_TOP;
        if (offsetX < 0 || offsetY < 0) {
            return -1;
        }
        int x = (int) (offsetX / CELL);
        int y = (int) (offsetY / CELL);
        if (x >= size || y >= size) {
            return -1;
        }
        return y * size + x;
    }

    /** 以光标为拼块中心计算锚点，越界返回 -1。 */
    private int anchorAt(double mouseX, double mouseY, int piece, int rotation) {
        int size = menu.getSize();
        int shape = menu.pieceShape(piece);
        double offsetX = mouseX - leftPos - GRID_LEFT;
        double offsetY = mouseY - topPos - GRID_TOP;
        int cursorX = (int) Math.floor(offsetX / CELL);
        int cursorY = (int) Math.floor(offsetY / CELL);
        int width = SafeCircuit.rotationWidth(shape, rotation);
        int height = SafeCircuit.rotationHeight(shape, rotation);
        int anchorX = cursorX - (width - 1) / 2;
        int anchorY = cursorY - (height - 1) / 2;
        if (anchorX < 0 || anchorY < 0 || anchorX >= size || anchorY >= size) {
            return -1;
        }
        return anchorY * size + anchorX;
    }

    /** 元件栏中该拼块所在的槽位序号，不在栏中返回 -1。 */
    private int paletteSlotOf(int piece) {
        int slot = 0;
        for (int index = 0; index < menu.pieceCount(); index++) {
            if (index == piece) {
                return slot;
            }
            if (menu.pieceCell(index) < 0) {
                slot++;
            }
        }
        return -1;
    }

    private int palettePieceAt(double mouseX, double mouseY) {
        double offsetX = mouseX - leftPos - paletteLeft;
        double offsetY = mouseY - topPos - GRID_TOP;
        if (offsetX < 0 || offsetY < 0) {
            return -1;
        }
        int col = (int) (offsetX / (SLOT + SLOT_GAP));
        int row = (int) (offsetY / (SLOT + SLOT_GAP));
        if (col >= PALETTE_COLS) {
            return -1;
        }
        int slot = row * PALETTE_COLS + col;
        int seen = 0;
        for (int piece = 0; piece < menu.pieceCount(); piece++) {
            if (menu.pieceCell(piece) >= 0) {
                continue;
            }
            if (seen == slot) {
                return piece;
            }
            seen++;
        }
        return -1;
    }

    private boolean insidePalette(double mouseX, double mouseY) {
        double offsetX = mouseX - leftPos - paletteLeft;
        double offsetY = mouseY - topPos - GRID_TOP;
        int paletteHeight = imageHeight - GRID_TOP - PADDING;
        return offsetX >= 0 && offsetX < paletteWidth && offsetY >= 0 && offsetY < paletteHeight;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
