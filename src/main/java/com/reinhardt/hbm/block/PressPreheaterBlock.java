package com.reinhardt.hbm.block;

import net.minecraft.world.level.block.Block;

/**
 * Single-block burner press preheater. The 1.7.10 block had no directional
 * state or multi-block footprint; the adjacent burner press detects this
 * block directly and increases its acceleration.
 */
public final class PressPreheaterBlock extends Block {
    public PressPreheaterBlock(Properties properties) {
        super(properties);
    }
}
