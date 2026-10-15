package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/**
 * Converts the 1.7.10 {@code RenderItem.renderInFrame} size to the 1.21.1
 * {@code FIXED} item-transform basis.
 *
 * <p>The old renderer scaled flat items by {@code 0.5128205} when they were
 * embedded in a TESR.  Three-dimensional block items instead applied its
 * frame factor ({@code 1.25}) before the normal block-item factor
 * ({@code 0.25}).  Modern {@code minecraft:item/generated} uses unit FIXED
 * scale while {@code minecraft:block/block} uses {@code 0.5}; the conversion
 * factors below make those two paths physically equal to their old rendered
 * sizes.  This is deliberately a rendering-only compatibility layer: it does
 * not alter an item's authored JSON transforms.</p>
 */
final class LegacyItemFrameScale {
    static final float FLAT_ITEM_SCALE = 20.0F / 39.0F;
    static final float THREE_DIMENSIONAL_BLOCK_SCALE = 5.0F / 8.0F;

    private LegacyItemFrameScale() {
    }

    static void apply(ItemStack stack, BakedModel model, PoseStack poseStack) {
        float scale = scale(stack, model);
        poseStack.scale(scale, scale, scale);
    }

    static float scale(ItemStack stack, BakedModel model) {
        return stack.getItem() instanceof BlockItem && model.isGui3d()
                ? THREE_DIMENSIONAL_BLOCK_SCALE
                : FLAT_ITEM_SCALE;
    }
}
