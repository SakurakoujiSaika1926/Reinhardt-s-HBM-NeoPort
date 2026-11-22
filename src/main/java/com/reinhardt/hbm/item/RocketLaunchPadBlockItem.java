package com.reinhardt.hbm.item;

import com.reinhardt.hbm.client.render.RocketLaunchPadItemRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

/** Old six-block placement offset with the original OBJ inventory model. */
public final class RocketLaunchPadBlockItem extends LegacyOffsetBlockItem {
    public RocketLaunchPadBlockItem(Block block, Item.Properties properties) {
        super(block, properties, 6, true);
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            private final RocketLaunchPadItemRenderer renderer = new RocketLaunchPadItemRenderer();

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return this.renderer;
            }
        });
    }
}
