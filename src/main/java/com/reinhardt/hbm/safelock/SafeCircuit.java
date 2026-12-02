package com.reinhardt.hbm.safelock;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 保险箱解谜的状态、随机生成与判定。
 *
 * <p>玩法参考《终末地》的「源石回路单元」修复：</p>
 * <ul>
 *   <li>右侧元件栏提供若干多格拼块，玩家把它们拖入中央网格；</li>
 *   <li>拼块之间不能重叠，网格中的锁定方块既不能移动也不能被压住；</li>
 *   <li>网格左侧与上方显示每行/每列必须填满的格数，必须完全相等；</li>
 *   <li>所有拼块都放入网格且行/列计数全部匹配即完成。</li>
 * </ul>
 *
 * <p>每个拼块保存形状编号、锚点格索引（-1 表示仍在元件栏）与旋转。</p>
 */
public final class SafeCircuit {
    /** 网络动作。 */
    public static final int ACTION_PLACE = 0;
    public static final int ACTION_MOVE = 1;
    public static final int ACTION_ROTATE = 2;
    public static final int ACTION_RETURN = 3;

    /** 拼块仍在元件栏。 */
    public static final int NO_CELL = -1;

    /** 基础形状，使用归一化的 (x, y) 对表示。 */
    private static final int[][] BASE_SHAPES = {
            {0, 0},                          // 0 单格
            {0, 0, 1, 0},                    // 1 二连
            {0, 0, 1, 0, 2, 0},              // 2 三连
            {0, 0, 0, 1, 1, 1},              // 3 L 形三格
            {0, 0, 1, 0, 0, 1, 1, 1},        // 4 方块
            {0, 0, 1, 0, 2, 0, 3, 0},        // 5 四连
            {0, 0, 0, 1, 0, 2, 1, 2},        // 6 L 形四格
            {1, 0, 1, 1, 1, 2, 0, 2},        // 7 J 形四格
            {0, 0, 1, 0, 2, 0, 1, 1},        // 8 T 形四格
            {1, 0, 2, 0, 0, 1, 1, 1},        // 9 S 形四格
            {0, 0, 1, 0, 1, 1, 2, 1}         // 10 Z 形四格
    };

    public static final int SHAPE_COUNT = BASE_SHAPES.length;

    private static final int[][][] ROTATIONS = new int[SHAPE_COUNT][][];
    private static final int[][] ROT_WIDTH = new int[SHAPE_COUNT][];
    private static final int[][] ROT_HEIGHT = new int[SHAPE_COUNT][];
    private static final int[] ROT_COUNT = new int[SHAPE_COUNT];
    /** 镜像后的 (形状, 旋转)：[左右镜像/上下镜像][形状][旋转]。 */
    private static final int[][][] MIRROR_VERTICAL = new int[SHAPE_COUNT][][];
    private static final int[][][] MIRROR_HORIZONTAL = new int[SHAPE_COUNT][][];

    static {
        for (int shape = 0; shape < SHAPE_COUNT; shape++) {
            List<int[]> unique = new ArrayList<>();
            Set<String> signatures = new HashSet<>();
            int[] cells = BASE_SHAPES[shape];
            for (int turn = 0; turn < 4; turn++) {
                int count = cells.length / 2;
                int[] rotated = new int[cells.length];
                int minX = Integer.MAX_VALUE;
                int minY = Integer.MAX_VALUE;
                for (int index = 0; index < count; index++) {
                    int x = cells[index * 2];
                    int y = cells[index * 2 + 1];
                    int nx = -y;
                    int ny = x;
                    rotated[index * 2] = nx;
                    rotated[index * 2 + 1] = ny;
                    minX = Math.min(minX, nx);
                    minY = Math.min(minY, ny);
                }
                for (int index = 0; index < count; index++) {
                    rotated[index * 2] -= minX;
                    rotated[index * 2 + 1] -= minY;
                }
                String signature = signature(rotated);
                if (signatures.add(signature)) {
                    unique.add(rotated);
                }
                cells = rotated;
            }
            int rotations = unique.size();
            ROTATIONS[shape] = unique.toArray(new int[rotations][]);
            ROT_WIDTH[shape] = new int[rotations];
            ROT_HEIGHT[shape] = new int[rotations];
            ROT_COUNT[shape] = rotations;
            for (int rot = 0; rot < rotations; rot++) {
                int width = 0;
                int height = 0;
                int[] offsets = ROTATIONS[shape][rot];
                for (int index = 0; index < offsets.length / 2; index++) {
                    width = Math.max(width, offsets[index * 2] + 1);
                    height = Math.max(height, offsets[index * 2 + 1] + 1);
                }
                ROT_WIDTH[shape][rot] = width;
                ROT_HEIGHT[shape][rot] = height;
            }
        }

        // 建立镜像查找表，供对称谜题生成使用（形状集合在左右/上下镜像下封闭）。
        Map<String, int[]> lookup = new HashMap<>();
        for (int shape = 0; shape < SHAPE_COUNT; shape++) {
            for (int rot = 0; rot < ROT_COUNT[shape]; rot++) {
                lookup.putIfAbsent(signature(ROTATIONS[shape][rot]), new int[]{shape, rot});
            }
        }
        for (int shape = 0; shape < SHAPE_COUNT; shape++) {
            MIRROR_VERTICAL[shape] = new int[ROT_COUNT[shape]][];
            MIRROR_HORIZONTAL[shape] = new int[ROT_COUNT[shape]][];
            for (int rot = 0; rot < ROT_COUNT[shape]; rot++) {
                int[] offsets = ROTATIONS[shape][rot];
                int width = ROT_WIDTH[shape][rot];
                int height = ROT_HEIGHT[shape][rot];
                int[] vertical = new int[offsets.length];
                int[] horizontal = new int[offsets.length];
                for (int index = 0; index < offsets.length / 2; index++) {
                    int x = offsets[index * 2];
                    int y = offsets[index * 2 + 1];
                    vertical[index * 2] = width - 1 - x;
                    vertical[index * 2 + 1] = y;
                    horizontal[index * 2] = x;
                    horizontal[index * 2 + 1] = height - 1 - y;
                }
                MIRROR_VERTICAL[shape][rot] = lookup.getOrDefault(signature(vertical), new int[]{shape, rot});
                MIRROR_HORIZONTAL[shape][rot] = lookup.getOrDefault(signature(horizontal), new int[]{shape, rot});
            }
        }
    }

    private SafeCircuit() {
    }

    private static String signature(int[] cells) {
        int count = cells.length / 2;
        int[] keys = new int[count];
        for (int index = 0; index < count; index++) {
            keys[index] = (cells[index * 2] << 4) | cells[index * 2 + 1];
        }
        Arrays.sort(keys);
        StringBuilder builder = new StringBuilder();
        for (int key : keys) {
            builder.append(key).append(',');
        }
        return builder.toString();
    }

    public static int rotationCount(int shape) {
        return shape >= 0 && shape < SHAPE_COUNT ? ROT_COUNT[shape] : 1;
    }

    /** 返回该形状在指定旋转下的 (x, y) 偏移对。 */
    public static int[] rotationCells(int shape, int rotation) {
        if (shape < 0 || shape >= SHAPE_COUNT) {
            return BASE_SHAPES[0];
        }
        return ROTATIONS[shape][Math.floorMod(rotation, ROT_COUNT[shape])];
    }

    public static int rotationWidth(int shape, int rotation) {
        if (shape < 0 || shape >= SHAPE_COUNT) {
            return 1;
        }
        return ROT_WIDTH[shape][Math.floorMod(rotation, ROT_COUNT[shape])];
    }

    public static int rotationHeight(int shape, int rotation) {
        if (shape < 0 || shape >= SHAPE_COUNT) {
            return 1;
        }
        return ROT_HEIGHT[shape][Math.floorMod(rotation, ROT_COUNT[shape])];
    }

    public static int cellCount(int shape) {
        return shape >= 0 && shape < SHAPE_COUNT ? BASE_SHAPES[shape].length / 2 : 0;
    }

    public record State(int size, int[] rowRequired, int[] colRequired, byte[] locked,
                        int[] pieceShape, int[] pieceCell, byte[] pieceRot) {
        public State copy() {
            return new State(size, rowRequired.clone(), colRequired.clone(), locked.clone(),
                    pieceShape.clone(), pieceCell.clone(), pieceRot.clone());
        }

        public static void write(RegistryFriendlyByteBuf buffer, State state) {
            buffer.writeVarInt(state.size);
            for (int value : state.rowRequired) {
                buffer.writeVarInt(value);
            }
            for (int value : state.colRequired) {
                buffer.writeVarInt(value);
            }
            buffer.writeByteArray(state.locked);
            buffer.writeVarInt(state.pieceShape.length);
            for (int index = 0; index < state.pieceShape.length; index++) {
                buffer.writeVarInt(state.pieceShape[index]);
                buffer.writeVarInt(state.pieceCell[index]);
                buffer.writeVarInt(state.pieceRot[index] & 3);
            }
        }

        public static State read(RegistryFriendlyByteBuf buffer) {
            int size = buffer.readVarInt();
            int[] rowRequired = new int[size];
            for (int index = 0; index < size; index++) {
                rowRequired[index] = buffer.readVarInt();
            }
            int[] colRequired = new int[size];
            for (int index = 0; index < size; index++) {
                colRequired[index] = buffer.readVarInt();
            }
            byte[] locked = buffer.readByteArray();
            int pieces = buffer.readVarInt();
            int[] pieceShape = new int[pieces];
            int[] pieceCell = new int[pieces];
            byte[] pieceRot = new byte[pieces];
            for (int index = 0; index < pieces; index++) {
                pieceShape[index] = buffer.readVarInt();
                pieceCell[index] = buffer.readVarInt();
                pieceRot[index] = (byte) buffer.readVarInt();
            }
            return new State(size, rowRequired, colRequired, locked, pieceShape, pieceCell, pieceRot);
        }
    }

    public static boolean validCell(State state, int cell) {
        return cell >= 0 && cell < state.locked().length;
    }

    public static boolean isLocked(State state, int cell) {
        return validCell(state, cell) && state.locked()[cell] != 0;
    }

    /** 该拼块占据的格子索引；锚点越界时对应格子会小于 0 或超出范围。 */
    public static int[] cellsFor(State state, int shape, int anchor, int rotation) {
        int size = state.size();
        int[] offsets = rotationCells(shape, rotation);
        int[] cells = new int[offsets.length / 2];
        int anchorX = anchor % size;
        int anchorY = anchor / size;
        for (int index = 0; index < cells.length; index++) {
            cells[index] = (anchorY + offsets[index * 2 + 1]) * size + anchorX + offsets[index * 2];
        }
        return cells;
    }

    /** 计算已占用格（锁定块 + 指定拼块以外的已放置拼块）。 */
    private static boolean[] occupancy(State state, int ignorePiece) {
        int cells = state.locked().length;
        boolean[] occupied = new boolean[cells];
        for (int cell = 0; cell < cells; cell++) {
            if (state.locked()[cell] != 0) {
                occupied[cell] = true;
            }
        }
        for (int piece = 0; piece < state.pieceCell().length; piece++) {
            if (piece == ignorePiece || state.pieceCell()[piece] < 0) {
                continue;
            }
            for (int cell : cellsFor(state, state.pieceShape()[piece],
                    state.pieceCell()[piece], state.pieceRot()[piece])) {
                if (cell >= 0 && cell < cells) {
                    occupied[cell] = true;
                }
            }
        }
        return occupied;
    }

    public static boolean canPlace(State state, int piece, int anchor, int rotation) {
        if (piece < 0 || piece >= state.pieceShape().length || anchor < 0) {
            return false;
        }
        int size = state.size();
        int anchorX = anchor % size;
        int anchorY = anchor / size;
        if (anchorX < 0 || anchorY < 0 || anchorX >= size || anchorY >= size) {
            return false;
        }
        boolean[] occupied = occupancy(state, piece);
        int[] offsets = rotationCells(state.pieceShape()[piece], rotation);
        for (int index = 0; index < offsets.length / 2; index++) {
            int x = anchorX + offsets[index * 2];
            int y = anchorY + offsets[index * 2 + 1];
            if (x < 0 || y < 0 || x >= size || y >= size) {
                return false;
            }
            int cell = y * size + x;
            if (state.locked()[cell] != 0 || occupied[cell]) {
                return false;
            }
        }
        return true;
    }

    public static boolean place(State state, int piece, int anchor, int rotation) {
        if (!canPlace(state, piece, anchor, rotation)) {
            return false;
        }
        state.pieceCell()[piece] = anchor;
        state.pieceRot()[piece] = (byte) Math.floorMod(rotation, rotationCount(state.pieceShape()[piece]));
        return true;
    }

    public static boolean rotatePiece(State state, int piece) {
        if (piece < 0 || piece >= state.pieceCell().length || state.pieceCell()[piece] < 0) {
            return false;
        }
        int shape = state.pieceShape()[piece];
        int next = (state.pieceRot()[piece] + 1) % rotationCount(shape);
        if (!canPlace(state, piece, state.pieceCell()[piece], next)) {
            return false;
        }
        state.pieceRot()[piece] = (byte) next;
        return true;
    }

    /** 把拼块收回元件栏。 */
    public static boolean returnPiece(State state, int piece) {
        if (piece < 0 || piece >= state.pieceCell().length || state.pieceCell()[piece] < 0) {
            return false;
        }
        state.pieceCell()[piece] = NO_CELL;
        state.pieceRot()[piece] = 0;
        return true;
    }

    public static int[] rowFilled(State state) {
        int size = state.size();
        int[] rows = new int[size];
        for (int cell = 0; cell < state.locked().length; cell++) {
            if (state.locked()[cell] != 0) {
                rows[cell / size]++;
            }
        }
        for (int piece = 0; piece < state.pieceCell().length; piece++) {
            if (state.pieceCell()[piece] < 0) {
                continue;
            }
            for (int cell : cellsFor(state, state.pieceShape()[piece],
                    state.pieceCell()[piece], state.pieceRot()[piece])) {
                if (cell >= 0 && cell < state.locked().length) {
                    rows[cell / size]++;
                }
            }
        }
        return rows;
    }

    public static int[] colFilled(State state) {
        int size = state.size();
        int[] cols = new int[size];
        for (int cell = 0; cell < state.locked().length; cell++) {
            if (state.locked()[cell] != 0) {
                cols[cell % size]++;
            }
        }
        for (int piece = 0; piece < state.pieceCell().length; piece++) {
            if (state.pieceCell()[piece] < 0) {
                continue;
            }
            for (int cell : cellsFor(state, state.pieceShape()[piece],
                    state.pieceCell()[piece], state.pieceRot()[piece])) {
                if (cell >= 0 && cell < state.locked().length) {
                    cols[cell % size]++;
                }
            }
        }
        return cols;
    }

    public static boolean solved(State state) {
        for (int piece = 0; piece < state.pieceCell().length; piece++) {
            if (state.pieceCell()[piece] < 0) {
                return false;
            }
        }
        int[] rows = rowFilled(state);
        int[] cols = colFilled(state);
        for (int index = 0; index < state.size(); index++) {
            if (rows[index] != state.rowRequired()[index]) {
                return false;
            }
            if (cols[index] != state.colRequired()[index]) {
                return false;
            }
        }
        return true;
    }

    /** 返回该格所属的已放置拼块编号，没有则返回 -1。 */
    public static int pieceAt(State state, int cell) {
        if (!validCell(state, cell)) {
            return -1;
        }
        for (int piece = 0; piece < state.pieceCell().length; piece++) {
            if (state.pieceCell()[piece] < 0) {
                continue;
            }
            for (int occupied : cellsFor(state, state.pieceShape()[piece],
                    state.pieceCell()[piece], state.pieceRot()[piece])) {
                if (occupied == cell) {
                    return piece;
                }
            }
        }
        return -1;
    }

    public static State generate(RandomSource random, SafeLockRules rules) {
        int size = Math.max(5, Math.min(9, rules.size()));
        int min = Math.max(2, rules.minPalette());
        int max = Math.max(min, rules.maxPalette());
        int locked = Math.max(0, Math.min(max, rules.lockedPieces()));
        int shapeTier = Math.max(1, Math.min(3, rules.shapeTier()));
        for (int attempt = 0; attempt < 80; attempt++) {
            int palette = min + (max > min ? random.nextInt(max - min + 1) : 0);
            State state = build(random, size, palette, locked, shapeTier);
            if (state != null) {
                return state;
            }
        }
        // 生成连续失败时逐级降级，保证始终返回一个可完成的谜题。
        for (int attempt = 0; attempt < 40; attempt++) {
            State state = build(random, size, 2, Math.min(1, locked), shapeTier);
            if (state != null) {
                return state;
            }
        }
        return fallback(size);
    }

    /** 难度分级：等级越低，拼块形状越简单。 */
    private static int[] allowedShapes(int shapeTier) {
        if (shapeTier <= 1) {
            return new int[]{1, 2, 3, 4};
        }
        if (shapeTier == 2) {
            return new int[]{1, 2, 3, 4, 5, 6, 7, 8};
        }
        return new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
    }

    private static State build(RandomSource random, int size, int paletteCount, int lockedCount, int shapeTier) {
        int cells = size * size;
        int totalPieces = paletteCount + lockedCount;
        if (paletteCount < 2 || totalPieces < 3) {
            return null;
        }
        int maxCells = Math.max(totalPieces * 2, cells * 4 / 5);

        int[] shapes = allowedShapes(shapeTier);
        // 终末地风格：完成后的整体图形要么左右对称，要么上下对称。
        boolean vertical = random.nextBoolean();
        List<int[]> pieces = new ArrayList<>();
        boolean[] region = new boolean[cells];

        boolean seeded = false;
        for (int attempt = 0; attempt < 80 && !seeded; attempt++) {
            int shape = shapes[random.nextInt(shapes.length)];
            int rot = random.nextInt(rotationCount(shape));
            int width = rotationWidth(shape, rot);
            int height = rotationHeight(shape, rot);
            int x = clamp((size - width) / 2 + random.nextInt(3) - 1, 0, size - width);
            int y = clamp((size - height) / 2 + random.nextInt(3) - 1, 0, size - height);
            int anchor = y * size + x;
            if (!pairFits(region, size, shape, anchor, rot, vertical)) {
                continue;
            }
            addPair(pieces, region, size, shape, anchor, rot, vertical);
            seeded = true;
        }
        if (!seeded) {
            return null;
        }

        int guard = 0;
        while (pieces.size() < totalPieces && guard++ < 400) {
            List<int[]> candidates = new ArrayList<>();
            Set<Long> seen = new HashSet<>();
            int covered = coveredCells(region);
            for (int cell = 0; cell < cells; cell++) {
                if (region[cell] || !touches(region, size, cell)) {
                    continue;
                }
                int cx = cell % size;
                int cy = cell / size;
                for (int shape : shapes) {
                    int sizeCells = cellCount(shape);
                    if (covered + sizeCells > maxCells) {
                        continue;
                    }
                    for (int rot = 0; rot < rotationCount(shape); rot++) {
                        int[] offsets = rotationCells(shape, rot);
                        int width = rotationWidth(shape, rot);
                        int height = rotationHeight(shape, rot);
                        for (int offset = 0; offset < offsets.length / 2; offset++) {
                            int anchorX = cx - offsets[offset * 2];
                            int anchorY = cy - offsets[offset * 2 + 1];
                            if (anchorX < 0 || anchorY < 0
                                    || anchorX + width > size || anchorY + height > size) {
                                continue;
                            }
                            long key = shape | ((long) (anchorY * size + anchorX) << 5) | ((long) rot << 12);
                            if (!seen.add(key)
                                    || !pairFits(region, size, shape, anchorY * size + anchorX, rot, vertical)) {
                                continue;
                            }
                            candidates.add(new int[]{shape, anchorY * size + anchorX, rot});
                            if (candidates.size() >= 4096) {
                                break;
                            }
                        }
                    }
                }
            }
            if (candidates.isEmpty()) {
                return null;
            }
            int[] pick = candidates.get(random.nextInt(candidates.size()));
            addPair(pieces, region, size, pick[0], pick[1], pick[2], vertical);
        }
        if (pieces.size() < 3) {
            return null;
        }
        if (!symmetric(region, size, vertical)) {
            return null;
        }

        // 锁定块同样必须成对锁定，否则锁定区域会破坏整体对称。
        List<Integer> pairReps = new ArrayList<>();
        List<Integer> singleReps = new ArrayList<>();
        for (int piece = 0; piece < pieces.size(); piece++) {
            int partner = mirrorPartner(pieces, size, piece, vertical);
            if (partner < piece) {
                continue;
            }
            if (partner == piece) {
                singleReps.add(piece);
            } else {
                pairReps.add(piece);
            }
        }
        shuffle(pairReps, random);
        shuffle(singleReps, random);
        boolean[] lockedPiece = new boolean[pieces.size()];
        int target = Math.min(lockedCount, pieces.size() - 2);
        int lockedNow = 0;
        if ((target & 1) == 1 && !singleReps.isEmpty()) {
            lockedPiece[singleReps.get(0)] = true;
            lockedNow = 1;
        }
        for (int rep : pairReps) {
            if (lockedNow + 2 > target) {
                break;
            }
            int partner = mirrorPartner(pieces, size, rep, vertical);
            lockedPiece[rep] = true;
            lockedPiece[partner] = true;
            lockedNow += 2;
        }

        byte[] locked = new byte[cells];
        int[] rowRequired = new int[size];
        int[] colRequired = new int[size];
        List<int[]> palettePieces = new ArrayList<>();
        for (int piece = 0; piece < pieces.size(); piece++) {
            int[] data = pieces.get(piece);
            for (int cell : cellsForRaw(size, data[0], data[1], data[2])) {
                if (lockedPiece[piece]) {
                    locked[cell] = 1;
                }
                rowRequired[cell / size]++;
                colRequired[cell % size]++;
            }
            if (!lockedPiece[piece]) {
                palettePieces.add(data);
            }
        }
        if (palettePieces.size() < 2) {
            return null;
        }
        if (!symmetric(locked, size, vertical)) {
            return null;
        }

        int[] pieceShape = new int[palettePieces.size()];
        int[] pieceCell = new int[palettePieces.size()];
        byte[] pieceRot = new byte[palettePieces.size()];
        for (int piece = 0; piece < palettePieces.size(); piece++) {
            pieceShape[piece] = palettePieces.get(piece)[0];
            pieceCell[piece] = NO_CELL;
            pieceRot[piece] = 0;
        }

        State state = new State(size, rowRequired, colRequired, locked, pieceShape, pieceCell, pieceRot);
        // 用与玩家操作完全相同的放置规则回放一遍标准解，确保谜题必然有解。
        State solution = state.copy();
        for (int piece = 0; piece < palettePieces.size(); piece++) {
            int[] data = palettePieces.get(piece);
            if (!place(solution, piece, data[1], data[2])) {
                return null;
            }
        }
        return solved(solution) ? state : null;
    }

    /** 成对加入一块拼块及其镜像；镜像与自身重合时只加入一次。 */
    private static void addPair(List<int[]> pieces, boolean[] region, int size,
                                int shape, int anchor, int rot, boolean vertical) {
        int[] own = cellsForRaw(size, shape, anchor, rot);
        int[] mirroredShape = mirrorShape(vertical, shape, rot);
        int mirroredAnchor = mirrorAnchor(size, shape, anchor, rot, vertical);
        int[] other = cellsForRaw(size, mirroredShape[0], mirroredAnchor, mirroredShape[1]);
        pieces.add(new int[]{shape, anchor, rot});
        markRegion(region, size, shape, anchor, rot);
        if (!sameCells(own, other)) {
            pieces.add(new int[]{mirroredShape[0], mirroredAnchor, mirroredShape[1]});
            markRegion(region, size, mirroredShape[0], mirroredAnchor, mirroredShape[1]);
        }
    }

    /** 检查拼块及其镜像能否同时放入当前区域。 */
    private static boolean pairFits(boolean[] region, int size, int shape, int anchor, int rot, boolean vertical) {
        int[] own = cellsForRaw(size, shape, anchor, rot);
        for (int cell : own) {
            if (cell < 0 || cell >= region.length || region[cell]) {
                return false;
            }
        }
        int[] mirroredShape = mirrorShape(vertical, shape, rot);
        int mirroredAnchor = mirrorAnchor(size, shape, anchor, rot, vertical);
        int[] other = cellsForRaw(size, mirroredShape[0], mirroredAnchor, mirroredShape[1]);
        if (sameCells(own, other)) {
            return true;
        }
        for (int cell : other) {
            if (cell < 0 || cell >= region.length || region[cell]) {
                return false;
            }
        }
        for (int cell : own) {
            for (int mirror : other) {
                if (cell == mirror) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int[] mirrorShape(boolean vertical, int shape, int rot) {
        int rotation = Math.floorMod(rot, rotationCount(shape));
        return (vertical ? MIRROR_VERTICAL : MIRROR_HORIZONTAL)[shape][rotation];
    }

    private static int mirrorAnchor(int size, int shape, int anchor, int rot, boolean vertical) {
        int anchorX = anchor % size;
        int anchorY = anchor / size;
        int width = rotationWidth(shape, rot);
        int height = rotationHeight(shape, rot);
        int mirroredX = vertical ? size - anchorX - width : anchorX;
        int mirroredY = vertical ? anchorY : size - anchorY - height;
        return mirroredY * size + mirroredX;
    }

    private static int mirrorPartner(List<int[]> pieces, int size, int index, boolean vertical) {
        int[] data = pieces.get(index);
        int[] mirroredShape = mirrorShape(vertical, data[0], data[2]);
        int mirroredAnchor = mirrorAnchor(size, data[0], data[1], data[2], vertical);
        int[] target = cellsForRaw(size, mirroredShape[0], mirroredAnchor, mirroredShape[1]);
        for (int other = 0; other < pieces.size(); other++) {
            int[] candidate = pieces.get(other);
            if (sameCells(target, cellsForRaw(size, candidate[0], candidate[1], candidate[2]))) {
                return other;
            }
        }
        return index;
    }

    private static boolean sameCells(int[] first, int[] second) {
        if (first.length != second.length) {
            return false;
        }
        int[] a = first.clone();
        int[] b = second.clone();
        Arrays.sort(a);
        Arrays.sort(b);
        return Arrays.equals(a, b);
    }

    private static void shuffle(List<Integer> values, RandomSource random) {
        for (int index = values.size() - 1; index > 0; index--) {
            int swap = random.nextInt(index + 1);
            Integer value = values.get(index);
            values.set(index, values.get(swap));
            values.set(swap, value);
        }
    }

    private static boolean symmetric(boolean[] region, int size, boolean vertical) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int mirrorX = vertical ? size - 1 - x : x;
                int mirrorY = vertical ? y : size - 1 - y;
                if (region[y * size + x] != region[mirrorY * size + mirrorX]) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean symmetric(byte[] region, int size, boolean vertical) {
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int mirrorX = vertical ? size - 1 - x : x;
                int mirrorY = vertical ? y : size - 1 - y;
                if ((region[y * size + x] != 0) != (region[mirrorY * size + mirrorX] != 0)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int[] cellsForRaw(int size, int shape, int anchor, int rotation) {
        int[] offsets = rotationCells(shape, rotation);
        int[] cells = new int[offsets.length / 2];
        int anchorX = anchor % size;
        int anchorY = anchor / size;
        for (int index = 0; index < cells.length; index++) {
            cells[index] = (anchorY + offsets[index * 2 + 1]) * size + anchorX + offsets[index * 2];
        }
        return cells;
    }

    private static void markRegion(boolean[] region, int size, int shape, int anchor, int rotation) {
        for (int cell : cellsForRaw(size, shape, anchor, rotation)) {
            region[cell] = true;
        }
    }

    private static int coveredCells(boolean[] region) {
        int covered = 0;
        for (boolean filled : region) {
            if (filled) {
                covered++;
            }
        }
        return covered;
    }

    private static boolean touches(boolean[] region, int size, int cell) {
        int x = cell % size;
        int y = cell / size;
        if (x > 0 && region[cell - 1]) {
            return true;
        }
        if (x < size - 1 && region[cell + 1]) {
            return true;
        }
        if (y > 0 && region[cell - size]) {
            return true;
        }
        return y < size - 1 && region[cell + size];
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static State emptyState() {
        return fallback(5);
    }

    private static State fallback(int size) {
        int cells = size * size;
        int[] rowRequired = new int[size];
        int[] colRequired = new int[size];
        if (size % 2 == 1) {
            // 奇数网格用中心单格，天然左右/上下对称。
            int center = size / 2;
            rowRequired[center] = 1;
            colRequired[center] = 1;
            return new State(size, rowRequired, colRequired, new byte[cells],
                    new int[]{0}, new int[]{NO_CELL}, new byte[]{0});
        }
        // 偶数网格用居中的 2×2 方块。
        int low = size / 2 - 1;
        for (int offset = 0; offset < 2; offset++) {
            rowRequired[low + offset] = 2;
            colRequired[low + offset] = 2;
        }
        return new State(size, rowRequired, colRequired, new byte[cells],
                new int[]{4}, new int[]{NO_CELL}, new byte[]{0});
    }
}
