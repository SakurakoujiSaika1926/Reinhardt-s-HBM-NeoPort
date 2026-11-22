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

public record AlkylationRecipe(
        String group,
        FluidAmount input,
        FluidAmount reagent,
        FluidAmount output1,
        FluidAmount output2,
        int power
) implements Recipe<AlkylationRecipe.Input> {
    public static final int CRAFT_POWER = 4_000;

    public AlkylationRecipe {
        power = Math.max(1, power);
    }

    @Override
    public boolean matches(Input value, Level level) {
        return value.inputFluid() == input.fluid() && value.inputAmount() >= input.amount()
                && (reagent.amount() == 0 || (value.reagentFluid() == reagent.fluid()
                && value.reagentAmount() >= reagent.amount()));
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.create();
    }

    @Override
    public String getGroup() {
        return group;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.ALKYLATION_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return HbmRecipeTypes.ALKYLATION.get();
    }

    public ItemStack displayIcon() {
        return FluidIconItem.forFluid(input.fluid());
    }

    public record Input(HbmFluidDefinition inputFluid, int inputAmount,
                        HbmFluidDefinition reagentFluid, int reagentAmount) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public int size() {
            return 0;
        }
    }

    public record FluidAmount(HbmFluidDefinition fluid, int amount) {
        private static final Codec<FluidAmount> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("fluid").forGetter(value -> value.fluid().name()),
                Codec.intRange(0, 1_000_000).fieldOf("amount").forGetter(FluidAmount::amount)
        ).apply(instance, FluidAmount::fromName));

        private static final StreamCodec<RegistryFriendlyByteBuf, FluidAmount> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public FluidAmount decode(RegistryFriendlyByteBuf buffer) {
                return fromName(buffer.readUtf(), buffer.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, FluidAmount value) {
                buffer.writeUtf(value.fluid().name());
                buffer.writeVarInt(value.amount());
            }
        };

        private static FluidAmount fromName(String name, int amount) {
            return new FluidAmount(HbmFluids.byName(name).orElse(HbmFluids.none()), amount);
        }
    }

    public static class Serializer implements RecipeSerializer<AlkylationRecipe> {
        private static final MapCodec<AlkylationRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(AlkylationRecipe::group),
                FluidAmount.CODEC.fieldOf("input").forGetter(AlkylationRecipe::input),
                FluidAmount.CODEC.fieldOf("reagent").forGetter(AlkylationRecipe::reagent),
                FluidAmount.CODEC.fieldOf("output1").forGetter(AlkylationRecipe::output1),
                FluidAmount.CODEC.fieldOf("output2").forGetter(AlkylationRecipe::output2),
                Codec.intRange(1, 1_000_000).optionalFieldOf("power", CRAFT_POWER).forGetter(AlkylationRecipe::power)
        ).apply(instance, AlkylationRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, AlkylationRecipe> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public AlkylationRecipe decode(RegistryFriendlyByteBuf buffer) {
                String group = buffer.readUtf();
                FluidAmount input = FluidAmount.STREAM_CODEC.decode(buffer);
                FluidAmount reagent = FluidAmount.STREAM_CODEC.decode(buffer);
                FluidAmount output1 = FluidAmount.STREAM_CODEC.decode(buffer);
                FluidAmount output2 = FluidAmount.STREAM_CODEC.decode(buffer);
                return new AlkylationRecipe(group, input, reagent, output1, output2, buffer.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, AlkylationRecipe recipe) {
                buffer.writeUtf(recipe.group());
                FluidAmount.STREAM_CODEC.encode(buffer, recipe.input());
                FluidAmount.STREAM_CODEC.encode(buffer, recipe.reagent());
                FluidAmount.STREAM_CODEC.encode(buffer, recipe.output1());
                FluidAmount.STREAM_CODEC.encode(buffer, recipe.output2());
                buffer.writeVarInt(recipe.power());
            }
        };

        @Override
        public MapCodec<AlkylationRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, AlkylationRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
