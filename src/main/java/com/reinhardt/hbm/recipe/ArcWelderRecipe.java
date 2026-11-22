package com.reinhardt.hbm.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public record ArcWelderRecipe(
        String group,
        int duration,
        long consumption,
        List<CountedIngredient> inputs,
        Optional<FluidIngredient> fluid,
        ItemStack result
) implements Recipe<ArcWelderRecipe.Input> {
    public ArcWelderRecipe {
        inputs = List.copyOf(inputs);
        fluid = fluid == null ? Optional.empty() : fluid;
    }

    @Override
    public boolean matches(Input input, Level level) {
        return matchesGroup(input.stacks(), this.inputs)
                && matchesFluid(input);
    }

    @Override
    public ItemStack assemble(Input input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        addIngredients(list, this.inputs);
        return list;
    }

    @Override
    public String getGroup() {
        return this.group;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return HbmRecipeTypes.ARC_WELDER_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return HbmRecipeTypes.ARC_WELDER.get();
    }

    public static boolean matchesGroup(List<ItemStack> stacks, List<CountedIngredient> ingredients) {
        return plannedConsumption(stacks, ingredients).isPresent();
    }

    /**
     * Returns the exact item count to take from each supplied slot for one
     * recipe cycle. Unlike the old one-stack-per-ingredient check, this
     * accepts an ingredient spread over several matching stacks. That is
     * important for automation: a pattern provider is free to split a large
     * order into normal 64-item stacks.
     *
     * <p>The small max-flow allocation also handles overlapping tags without
     * making slot order decide whether a valid recipe can run. Non-empty input
     * stacks must still match at least one declared ingredient, so unrelated
     * items cannot be silently accepted as recipe overflow.</p>
     */
    public static Optional<int[]> plannedConsumption(List<ItemStack> stacks, List<CountedIngredient> ingredients) {
        int stackCount = stacks.size();
        int ingredientCount = ingredients.size();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && ingredients.stream().noneMatch(ingredient -> ingredient.ingredient().test(stack))) {
                return Optional.empty();
            }
        }

        int source = 0;
        int ingredientStart = 1;
        int stackStart = ingredientStart + ingredientCount;
        int sink = stackStart + stackCount;
        List<List<FlowEdge>> network = new ArrayList<>(sink + 1);
        for (int node = 0; node <= sink; node++) {
            network.add(new ArrayList<>());
        }

        @SuppressWarnings("unchecked")
        List<FlowEdge>[] ingredientEdges = new List[ingredientCount];
        int required = 0;
        for (int ingredientIndex = 0; ingredientIndex < ingredientCount; ingredientIndex++) {
            CountedIngredient ingredient = ingredients.get(ingredientIndex);
            required += ingredient.count();
            addFlowEdge(network, source, ingredientStart + ingredientIndex, ingredient.count());
            ingredientEdges[ingredientIndex] = new ArrayList<>(stackCount);
            for (int stackIndex = 0; stackIndex < stackCount; stackIndex++) {
                ItemStack stack = stacks.get(stackIndex);
                if (!stack.isEmpty() && ingredient.ingredient().test(stack)) {
                    ingredientEdges[ingredientIndex].add(addFlowEdge(
                            network,
                            ingredientStart + ingredientIndex,
                            stackStart + stackIndex,
                            Math.min(ingredient.count(), stack.getCount())
                    ));
                } else {
                    ingredientEdges[ingredientIndex].add(null);
                }
            }
        }
        for (int stackIndex = 0; stackIndex < stackCount; stackIndex++) {
            addFlowEdge(network, stackStart + stackIndex, sink, Math.max(0, stacks.get(stackIndex).getCount()));
        }

        int fulfilled = 0;
        while (fulfilled < required) {
            int pushed = pushFlow(network, source, sink, required - fulfilled, new boolean[network.size()]);
            if (pushed <= 0) {
                return Optional.empty();
            }
            fulfilled += pushed;
        }

        int[] consumed = new int[stackCount];
        for (int ingredientIndex = 0; ingredientIndex < ingredientCount; ingredientIndex++) {
            for (int stackIndex = 0; stackIndex < stackCount; stackIndex++) {
                FlowEdge edge = ingredientEdges[ingredientIndex].get(stackIndex);
                if (edge != null) {
                    consumed[stackIndex] += edge.initialCapacity - edge.remainingCapacity;
                }
            }
        }
        return Optional.of(consumed);
    }

    private static FlowEdge addFlowEdge(List<List<FlowEdge>> network, int from, int to, int capacity) {
        List<FlowEdge> outgoing = network.get(from);
        List<FlowEdge> incoming = network.get(to);
        FlowEdge forward = new FlowEdge(to, incoming.size(), capacity, capacity);
        FlowEdge backward = new FlowEdge(from, outgoing.size(), 0, 0);
        outgoing.add(forward);
        incoming.add(backward);
        return forward;
    }

    private static int pushFlow(List<List<FlowEdge>> network, int node, int sink, int limit, boolean[] visited) {
        if (node == sink) {
            return limit;
        }
        visited[node] = true;
        for (FlowEdge edge : network.get(node)) {
            if (edge.remainingCapacity <= 0 || visited[edge.to]) {
                continue;
            }
            int pushed = pushFlow(network, edge.to, sink, Math.min(limit, edge.remainingCapacity), visited);
            if (pushed <= 0) {
                continue;
            }
            edge.remainingCapacity -= pushed;
            network.get(edge.to).get(edge.reverseIndex).remainingCapacity += pushed;
            return pushed;
        }
        return 0;
    }

    private static final class FlowEdge {
        private final int to;
        private final int reverseIndex;
        private final int initialCapacity;
        private int remainingCapacity;

        private FlowEdge(int to, int reverseIndex, int remainingCapacity, int initialCapacity) {
            this.to = to;
            this.reverseIndex = reverseIndex;
            this.remainingCapacity = remainingCapacity;
            this.initialCapacity = initialCapacity;
        }
    }

    private static void addIngredients(NonNullList<Ingredient> list, List<CountedIngredient> ingredients) {
        for (CountedIngredient ingredient : ingredients) {
            list.add(ingredient.ingredient());
        }
    }

    public record CountedIngredient(Ingredient ingredient, int count) {
        private static final Codec<CountedIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(CountedIngredient::ingredient),
                Codec.intRange(1, 64).fieldOf("count").forGetter(CountedIngredient::count)
        ).apply(instance, CountedIngredient::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, CountedIngredient> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public CountedIngredient decode(RegistryFriendlyByteBuf buffer) {
                Ingredient ingredient = Ingredient.CONTENTS_STREAM_CODEC.decode(buffer);
                int count = buffer.readVarInt();
                return new CountedIngredient(ingredient, count);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, CountedIngredient countedIngredient) {
                Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, countedIngredient.ingredient());
                buffer.writeVarInt(countedIngredient.count());
            }
        };
    }

    public record FluidIngredient(HbmFluidDefinition fluid, int amount) {
        private static final Codec<FluidIngredient> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("fluid").forGetter(stack -> stack.fluid().name()),
                Codec.intRange(1, 1_000_000).fieldOf("amount").forGetter(FluidIngredient::amount)
        ).apply(instance, FluidIngredient::fromName));

        private static final StreamCodec<RegistryFriendlyByteBuf, FluidIngredient> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public FluidIngredient decode(RegistryFriendlyByteBuf buffer) {
                return fromName(buffer.readUtf(), buffer.readVarInt());
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, FluidIngredient ingredient) {
                buffer.writeUtf(ingredient.fluid().name());
                buffer.writeVarInt(ingredient.amount());
            }
        };

        private static FluidIngredient fromName(String fluid, int amount) {
            return new FluidIngredient(HbmFluids.byName(fluid).orElse(HbmFluids.none()), amount);
        }
    }

    public record Input(
            List<ItemStack> stacks,
            HbmFluidDefinition fluid,
            int fluidAmount
    ) implements RecipeInput {
        @Override
        public ItemStack getItem(int index) {
            if (index < 0) {
                return ItemStack.EMPTY;
            }
            return index < this.stacks.size() ? this.stacks.get(index) : ItemStack.EMPTY;
        }

        @Override
        public int size() {
            return this.stacks.size();
        }
    }

    private boolean matchesFluid(Input input) {
        if (this.fluid.isEmpty()) {
            return true;
        }
        FluidIngredient ingredient = this.fluid.get();
        return input.fluid() == ingredient.fluid() && input.fluidAmount() >= ingredient.amount();
    }

    public static class Serializer implements RecipeSerializer<ArcWelderRecipe> {
        private static final MapCodec<ArcWelderRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ArcWelderRecipe::group),
                Codec.intRange(1, 1_000_000).fieldOf("duration").forGetter(ArcWelderRecipe::duration),
                Codec.LONG.fieldOf("consumption").forGetter(ArcWelderRecipe::consumption),
                CountedIngredient.CODEC.listOf().fieldOf("inputs").forGetter(ArcWelderRecipe::inputs),
                FluidIngredient.CODEC.optionalFieldOf("fluid").forGetter(ArcWelderRecipe::fluid),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ArcWelderRecipe::result)
        ).apply(instance, ArcWelderRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ArcWelderRecipe> STREAM_CODEC = new StreamCodec<>() {
            @Override
            public ArcWelderRecipe decode(RegistryFriendlyByteBuf buffer) {
                String group = buffer.readUtf();
                int duration = buffer.readVarInt();
                long consumption = buffer.readVarLong();
                List<CountedIngredient> inputs = readIngredients(buffer);
                Optional<FluidIngredient> fluid = buffer.readBoolean()
                        ? Optional.of(FluidIngredient.STREAM_CODEC.decode(buffer))
                        : Optional.empty();
                ItemStack result = ItemStack.STREAM_CODEC.decode(buffer);
                return new ArcWelderRecipe(group, duration, consumption, inputs, fluid, result);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf buffer, ArcWelderRecipe recipe) {
                buffer.writeUtf(recipe.group());
                buffer.writeVarInt(recipe.duration());
                buffer.writeVarLong(recipe.consumption());
                writeIngredients(buffer, recipe.inputs());
                buffer.writeBoolean(recipe.fluid().isPresent());
                recipe.fluid().ifPresent(ingredient -> FluidIngredient.STREAM_CODEC.encode(buffer, ingredient));
                ItemStack.STREAM_CODEC.encode(buffer, recipe.result());
            }
        };

        @Override
        public MapCodec<ArcWelderRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ArcWelderRecipe> streamCodec() {
            return STREAM_CODEC;
        }

        private static List<CountedIngredient> readIngredients(RegistryFriendlyByteBuf buffer) {
            int count = buffer.readVarInt();
            List<CountedIngredient> ingredients = new ArrayList<>(count);
            for (int index = 0; index < count; index++) {
                ingredients.add(CountedIngredient.STREAM_CODEC.decode(buffer));
            }
            return List.copyOf(ingredients);
        }

        private static void writeIngredients(RegistryFriendlyByteBuf buffer, List<CountedIngredient> ingredients) {
            buffer.writeVarInt(ingredients.size());
            for (CountedIngredient ingredient : ingredients) {
                CountedIngredient.STREAM_CODEC.encode(buffer, ingredient);
            }
        }
    }
}
