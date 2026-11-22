package com.reinhardt.hbm.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

import java.util.Locale;

/**
 * Flattened replacement for 1.7.10 {@code BlockOre}'s celestial metadata.
 *
 * <p>The old block stored the host body in metadata and rendered its ore
 * overlay in a second pass over that body's stone texture.  Keeping this as a
 * block-state property, rather than baking the ore into an ordinary stone
 * texture, preserves both the mined item identity and the visual geology of
 * celestial ore veins.</p>
 */
public class CelestialOreBlock extends Block {
    public static final EnumProperty<HostRock> HOST_ROCK = EnumProperty.create("host_rock", HostRock.class);

    public CelestialOreBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HOST_ROCK, HostRock.OVERWORLD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HOST_ROCK);
    }

    /** Returns the supplied state with the exact legacy planet backing selected. */
    public static BlockState withHostRock(BlockState state, HostRock hostRock) {
        if (state.getBlock() instanceof CelestialOreBlock) {
            return state.setValue(HOST_ROCK, hostRock);
        }
        return state;
    }

    public enum HostRock implements StringRepresentable {
        OVERWORLD,
        MUN,
        MINMUS,
        DUNA,
        MOHO,
        DRES,
        EVE,
        IKE,
        LAYTHE,
        TEKTO;

        public static HostRock fromProfile(String profile) {
            return switch (profile.toLowerCase(Locale.ROOT)) {
                case "mun", "moon" -> MUN;
                case "minmus" -> MINMUS;
                case "duna" -> DUNA;
                case "moho" -> MOHO;
                case "dres" -> DRES;
                case "eve" -> EVE;
                case "ike" -> IKE;
                case "laythe" -> LAYTHE;
                case "tekto" -> TEKTO;
                default -> OVERWORLD;
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
