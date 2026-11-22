package com.reinhardt.hbm.integration.jei;

import com.reinhardt.hbm.ReinhardtsHBM;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.ISlottedWidgetFactory;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;

/**
 * Exact layout rules used by the 1.7.10 {@code NEIUniversalHandler}.
 *
 * <p>This is deliberately limited to the old common recipe sheet. Categories with
 * their own legacy NEI sheet keep their own layout instead of being forced through
 * this class. Keeping the rules here prevents a background-only conversion, where
 * the old panel is shown but recipe slots remain at modern machine-GUI coordinates.</p>
 */
final class LegacyNeiPanel {
    static final ResourceLocation TEXTURE = ReinhardtsHBM.id("textures/gui/nei/gui_nei.png");

    private LegacyNeiPanel() {
    }

    static IDrawable background(IGuiHelper helper) {
        return helper.createDrawable(TEXTURE, 5, 11, 166, 65);
    }

    static IRecipeLayoutBuilder universal(IRecipeLayoutBuilder delegate, int inputCount, int outputCount) {
        return new PositionedBuilder(delegate, inputCount, outputCount, false);
    }

    static IRecipeLayoutBuilder generic(IRecipeLayoutBuilder delegate, int inputCount, int outputCount) {
        return new PositionedBuilder(delegate, inputCount, outputCount, true);
    }

    static void addMachine(IRecipeLayoutBuilder builder, ItemStack machine) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 75, 31).addItemStack(machine);
    }

    static void addBlueprintMachine(IRecipeLayoutBuilder builder, ItemStack machine, java.util.List<ItemStack> blueprints) {
        addBlueprintUsage(builder, blueprints);
        builder.addSlot(RecipeIngredientRole.CATALYST, 75, 10).addItemStacks(blueprints);
        builder.addSlot(RecipeIngredientRole.CATALYST, 75, 38).addItemStack(machine);
    }

    static void addBlueprintUsage(IRecipeLayoutBuilder builder, java.util.List<ItemStack> blueprints) {
        if (blueprints.isEmpty()) {
            return;
        }
        var usage = builder.addInvisibleIngredients(RecipeIngredientRole.INPUT);
        for (ItemStack blueprint : blueprints) {
            usage.addItemStack(blueprint.copy());
        }
    }

    static void drawUniversal(GuiGraphics graphics, int inputCount, int outputCount) {
        drawSlots(graphics, inputPositions(inputCount, false));
        drawSlots(graphics, outputPositions(outputCount));
        graphics.blit(TEXTURE, 74, 14, 59, 87, 18, 36, 256, 256);
    }

    static void drawGeneric(GuiGraphics graphics, int inputCount, int outputCount, boolean hasBlueprint) {
        drawSlots(graphics, inputPositions(inputCount, true));
        drawSlots(graphics, outputPositions(outputCount));
        graphics.blit(TEXTURE, 74, hasBlueprint ? 7 : 14, hasBlueprint ? 77 : 59, 87,
                18, hasBlueprint ? 50 : 36, 256, 256);
    }

    private static void drawSlots(GuiGraphics graphics, int[][] positions) {
        for (int[] position : positions) {
            graphics.blit(TEXTURE, position[0] - 1, position[1] - 1, 5, 87, 18, 18, 256, 256);
        }
    }

    private static int[][] inputPositions(int count, boolean generic) {
        if (!generic) {
            return switch (count) {
                case 1 -> positions(new int[][]{{48, 24}});
                case 2 -> positions(new int[][]{{48, 24}, {30, 24}});
                case 3 -> positions(new int[][]{{48, 24}, {30, 24}, {12, 24}});
                case 4 -> positions(new int[][]{{48, 15}, {30, 15}, {48, 33}, {30, 33}});
                case 5 -> positions(new int[][]{{48, 15}, {30, 15}, {12, 24}, {48, 33}, {30, 33}});
                case 6 -> positions(new int[][]{{48, 15}, {30, 15}, {12, 15}, {48, 33}, {30, 33}, {12, 33}});
                case 7 -> positions(new int[][]{{48, 6}, {30, 15}, {12, 15}, {48, 24}, {30, 33}, {12, 33}, {48, 42}});
                case 8 -> positions(new int[][]{{48, 6}, {30, 6}, {12, 15}, {48, 24}, {30, 24}, {12, 33}, {48, 42}, {30, 42}});
                case 9 -> positions(new int[][]{{48, 6}, {30, 6}, {12, 6}, {48, 24}, {30, 24}, {12, 24}, {48, 42}, {30, 42}, {12, 42}});
                default -> gridPositions(count, 0, 0, 4);
            };
        }

        return switch (count) {
            case 1 -> positions(new int[][]{{48, 24}});
            case 2 -> positions(new int[][]{{30, 24}, {48, 24}});
            case 3 -> positions(new int[][]{{12, 24}, {30, 24}, {48, 24}});
            case 4 -> positions(new int[][]{{30, 15}, {48, 15}, {30, 33}, {48, 33}});
            case 5 -> positions(new int[][]{{12, 15}, {30, 15}, {48, 15}, {12, 33}, {30, 33}});
            case 6 -> positions(new int[][]{{12, 15}, {30, 15}, {48, 15}, {12, 33}, {30, 33}, {48, 33}});
            default -> {
                int cols = (count + 2) / 3;
                int[][] result = new int[count][2];
                for (int i = 0; i < count; i++) {
                    result[i][0] = 12 + (i % cols) * 18 - (cols == 4 ? 18 : 0);
                    result[i][1] = 6 + (i / cols) * 18;
                }
                yield result;
            }
        };
    }

    private static int[][] outputPositions(int count) {
        return switch (count) {
            case 1 -> positions(new int[][]{{102, 24}});
            case 2 -> positions(new int[][]{{102, 24}, {120, 24}});
            case 3 -> positions(new int[][]{{102, 24}, {120, 24}, {138, 24}});
            case 4 -> positions(new int[][]{{102, 15}, {120, 15}, {102, 33}, {120, 33}});
            case 5 -> positions(new int[][]{{102, 15}, {120, 15}, {102, 33}, {120, 33}, {138, 24}});
            case 6 -> positions(new int[][]{{102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42}});
            case 7 -> positions(new int[][]{{102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42}, {138, 24}});
            case 8 -> positions(new int[][]{{102, 6}, {120, 6}, {102, 24}, {120, 24}, {102, 42}, {120, 42}, {138, 24}, {138, 42}});
            default -> gridPositions(count, 0, 0, 4);
        };
    }

    private static int[][] positions(int[][] positions) {
        return positions;
    }

    private static int[][] gridPositions(int count, int startX, int startY, int columns) {
        int[][] result = new int[count][2];
        for (int i = 0; i < count; i++) {
            result[i][0] = startX + (i % columns) * 18;
            result[i][1] = startY + (i / columns) * 18;
        }
        return result;
    }

    private static final class PositionedBuilder implements IRecipeLayoutBuilder {
        private final IRecipeLayoutBuilder delegate;
        private final int[][] inputs;
        private final int[][] outputs;
        private int inputIndex;
        private int outputIndex;

        private PositionedBuilder(IRecipeLayoutBuilder delegate, int inputCount, int outputCount, boolean generic) {
            this.delegate = delegate;
            this.inputs = inputPositions(inputCount, generic);
            this.outputs = outputPositions(outputCount);
        }

        @Override
        public IRecipeSlotBuilder addInputSlot(int ignoredX, int ignoredY) {
            return addInputSlot();
        }

        @Override
        public IRecipeSlotBuilder addInputSlot() {
            return slot(RecipeIngredientRole.INPUT, nextInput());
        }

        @Override
        public IRecipeSlotBuilder addOutputSlot(int ignoredX, int ignoredY) {
            return addOutputSlot();
        }

        @Override
        public IRecipeSlotBuilder addOutputSlot() {
            return slot(RecipeIngredientRole.OUTPUT, nextOutput());
        }

        @Override
        public IRecipeSlotBuilder addSlot(RecipeIngredientRole role, int ignoredX, int ignoredY) {
            return switch (role) {
                case INPUT, CATALYST -> slot(role, nextInput());
                case OUTPUT -> slot(role, nextOutput());
                default -> delegate.addSlot(role, ignoredX, ignoredY);
            };
        }

        @Override
        public IRecipeSlotBuilder addSlot(RecipeIngredientRole role) {
            return switch (role) {
                case INPUT, CATALYST -> slot(role, nextInput());
                case OUTPUT -> slot(role, nextOutput());
                default -> delegate.addSlot(role);
            };
        }

        @Override
        public IRecipeSlotBuilder addSlotToWidget(RecipeIngredientRole role, ISlottedWidgetFactory<?> factory) {
            return delegate.addSlotToWidget(role, factory);
        }

        @Override
        public IIngredientAcceptor<?> addInvisibleIngredients(RecipeIngredientRole role) {
            return delegate.addInvisibleIngredients(role);
        }

        @Override
        public void moveRecipeTransferButton(int x, int y) {
            delegate.moveRecipeTransferButton(x, y);
        }

        @Override
        public void setShapeless() {
            delegate.setShapeless();
        }

        @Override
        public void setShapeless(int x, int y) {
            delegate.setShapeless(x, y);
        }

        @Override
        public void createFocusLink(IIngredientAcceptor<?>... ingredients) {
            delegate.createFocusLink(ingredients);
        }

        @Override
        public void createFocusLink(Collection<? extends IIngredientAcceptor<?>> ingredients) {
            delegate.createFocusLink(ingredients);
        }

        private IRecipeSlotBuilder slot(RecipeIngredientRole role, int[] position) {
            return delegate.addSlot(role, position[0], position[1]);
        }

        private int[] nextInput() {
            if (inputIndex >= inputs.length) {
                throw new IllegalStateException("Legacy NEI input layout received more slots than its recipe declares");
            }
            return inputs[inputIndex++];
        }

        private int[] nextOutput() {
            if (outputIndex >= outputs.length) {
                throw new IllegalStateException("Legacy NEI output layout received more slots than its recipe declares");
            }
            return outputs[outputIndex++];
        }
    }
}
