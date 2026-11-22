package com.reinhardt.hbm.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.item.FluidIconItem;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

/** One bucket-volume of NeoForge's native minecraft:milk fluid becomes the three dairy streams. */
public record MilkReformerRecipe(
        String group,
        SizedFluidIngredient input,
        FluidOutput emilk,
        FluidOutput cmilk,
        FluidOutput cream,
        int duration,
        int power
) implements Recipe<MilkReformerRecipe.Input> {
    @Override
    public boolean matches(Input input, Level level) {
        return this.input.test(input.fluid());
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return FluidIconItem.forFluid(this.emilk.fluid());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return FluidIconItem.forFluid(this.emilk.fluid());
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.create();
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.MILK_REFORMER_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return HbmRecipeTypes.MILK_REFORMER.get();
    }

    public record Input(FluidStack fluid) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public int size() {
            return 0;
        }
    }

    public record FluidOutput(HbmFluidDefinition fluid, int amount) {
        public static final Codec<FluidOutput> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("fluid").forGetter(output -> output.fluid().name()),
                Codec.intRange(1, 1_000_000).fieldOf("amount").forGetter(FluidOutput::amount)
        ).apply(instance, FluidOutput::fromName));

        public static final StreamCodec<RegistryFriendlyByteBuf, FluidOutput> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public FluidOutput decode(RegistryFriendlyByteBuf buffer) {
                return fromName(buffer.readUtf(), buffer.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, FluidOutput output) {
                buffer.writeUtf(output.fluid().name());
                buffer.writeVarInt(output.amount());
            }
        };

        private static FluidOutput fromName(String fluid, int amount) {
            return new FluidOutput(HbmFluids.byName(fluid).orElse(HbmFluids.none()), amount);
        }
    }

    public static class Serializer implements RecipeSerializer<MilkReformerRecipe> {
        private static final MapCodec<MilkReformerRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(MilkReformerRecipe::group),
                SizedFluidIngredient.FLAT_CODEC.fieldOf("input").forGetter(MilkReformerRecipe::input),
                FluidOutput.CODEC.fieldOf("emilk").forGetter(MilkReformerRecipe::emilk),
                FluidOutput.CODEC.fieldOf("cmilk").forGetter(MilkReformerRecipe::cmilk),
                FluidOutput.CODEC.fieldOf("cream").forGetter(MilkReformerRecipe::cream),
                Codec.intRange(1, 20_000).fieldOf("duration").forGetter(MilkReformerRecipe::duration),
                Codec.intRange(1, 1_000_000).fieldOf("power").forGetter(MilkReformerRecipe::power)
        ).apply(instance, MilkReformerRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, MilkReformerRecipe> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public MilkReformerRecipe decode(RegistryFriendlyByteBuf buffer) {
                String group = buffer.readUtf();
                SizedFluidIngredient input = SizedFluidIngredient.STREAM_CODEC.decode(buffer);
                FluidOutput emilk = FluidOutput.STREAM_CODEC.decode(buffer);
                FluidOutput cmilk = FluidOutput.STREAM_CODEC.decode(buffer);
                FluidOutput cream = FluidOutput.STREAM_CODEC.decode(buffer);
                return new MilkReformerRecipe(group, input, emilk, cmilk, cream,
                        buffer.readVarInt(), buffer.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, MilkReformerRecipe recipe) {
                buffer.writeUtf(recipe.group());
                SizedFluidIngredient.STREAM_CODEC.encode(buffer, recipe.input());
                FluidOutput.STREAM_CODEC.encode(buffer, recipe.emilk());
                FluidOutput.STREAM_CODEC.encode(buffer, recipe.cmilk());
                FluidOutput.STREAM_CODEC.encode(buffer, recipe.cream());
                buffer.writeVarInt(recipe.duration());
                buffer.writeVarInt(recipe.power());
            }
        };

        @Override
        public MapCodec<MilkReformerRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, MilkReformerRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
