package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

public class BedrockOreItem extends Item {
    private static final String GRADE = "grade";
    private static final String TYPE = "type";
    private static final String BODY = "body";

    public BedrockOreItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Grade grade = gradeOf(stack);
        CelestialBedrockOres.Definition definition = definitionOf(stack);
        if (definition != null) {
            Component type = Component.translatable("item.reinhardtshbm.bedrock_ore_new.type."
                    + definition.suffix() + ".name");
            return Component.translatable(
                    "item.reinhardtshbm.bedrock_ore_new.grade." + grade.id() + ".name", type
            ).append(" (").append(Component.translatable("body." + definition.body().id())).append(")");
        }
        Type type = typeOf(stack);
        return Component.translatable(
                "item.reinhardtshbm.bedrock_ore_new.grade." + grade.id() + ".name",
                Component.translatable("item.reinhardtshbm.bedrock_ore_new.type." + type.id() + ".name")
        );
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (Trait trait : gradeOf(stack).traits()) {
            tooltip.add(Component.translatable("item.reinhardtshbm.bedrock_ore_new.trait." + trait.id())
                    .withStyle(trait.color()));
        }
        CelestialBedrockOres.Definition definition = definitionOf(stack);
        if (definition != null && gradeOf(stack) == Grade.BASE) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.bedrock_ore_new.outputs"));
            appendOutput(tooltip, "primary", definition.primary());
            appendOutput(tooltip, "sulfuric", definition.acid());
            appendOutput(tooltip, "solvent", definition.solvent());
            appendOutput(tooltip, "rad", definition.rad());
        }
    }

    public void addCreativeVariants(CreativeModeTab.Output output) {
        // The non-space 1.7.10 creative tab exposed every processing grade of
        // each of its six global ore fractions. Space-only body variants stay
        // represented by their base item, as in the space-travel branch.
        for (Type type : Type.values()) {
            for (Grade grade : Grade.values()) {
                output.accept(stackFor(HbmItems.BEDROCK_ORE_NEW, grade, type));
            }
        }
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions()) {
            if (definition.body() != CelestialBedrockOres.Body.KERBIN) {
                output.accept(stackFor(HbmItems.BEDROCK_ORE_NEW, Grade.BASE, definition));
            }
        }
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, Grade grade, Type type) {
        return stackFor(item, grade, type, 1);
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, Grade grade, Type type, int count) {
        ItemStack stack = new ItemStack(item.get(), count);
        CompoundTag tag = new CompoundTag();
        tag.putString(GRADE, grade.id());
        tag.putString(TYPE, type.id());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(grade.ordinal() * Type.values().length + type.ordinal()));
        return stack;
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, Grade grade,
                                     CelestialBedrockOres.Definition definition) {
        return stackFor(item, grade, definition, 1);
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, Grade grade,
                                     CelestialBedrockOres.Definition definition, int count) {
        if (definition == null) {
            throw new IllegalArgumentException("Celestial bedrock-ore definition must not be null");
        }
        ItemStack stack = new ItemStack(item.get(), count);
        CompoundTag tag = new CompoundTag();
        tag.putString(GRADE, grade.id());
        tag.putString(TYPE, definition.suffix());
        tag.putString(BODY, definition.body().id());
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(grade.ordinal() * CelestialBedrockOres.definitions().size() + definition.index()));
        return stack;
    }

    public static Grade gradeOf(ItemStack stack) {
        return Grade.byId(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(GRADE));
    }

    public static Type typeOf(ItemStack stack) {
        return Type.byId(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getString(TYPE));
    }

    public static CelestialBedrockOres.Body bodyOf(ItemStack stack) {
        return CelestialBedrockOres.Body.byId(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getString(BODY));
    }

    /**
     * Resolves the literal 1.7.10 definition carried by a stack. A stack
     * without a body is a pre-port generic stack and deliberately remains on
     * the legacy six-type route for save compatibility.
     */
    public static CelestialBedrockOres.Definition definitionOf(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(BODY)) {
            return null;
        }
        return CelestialBedrockOres.definition(CelestialBedrockOres.Body.byId(tag.getString(BODY)), tag.getString(TYPE));
    }

    private static void appendOutput(List<Component> tooltip, String fraction, CelestialBedrockOres.Output output) {
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.bedrock_ore_new.output." + fraction,
                output.amount(), Component.translatable("item.reinhardtshbm.bedrock_ore_fragment_" + output.material()))
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    public enum Type {
        LIGHT_METAL("light"),
        HEAVY_METAL("heavy"),
        RARE_EARTH("rare"),
        ACTINIDE("actinide"),
        NON_METAL("nonmetal"),
        CRYSTALLINE("crystal");

        private final String id;

        Type(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }

        public static Type byId(String id) {
            if (id != null && !id.isBlank()) {
                for (Type type : values()) {
                    if (type.id.equals(id) || type.name().equalsIgnoreCase(id)) {
                        return type;
                    }
                }
            }
            return LIGHT_METAL;
        }
    }

    public enum Trait {
        ROASTED(ChatFormatting.YELLOW),
        ARC(ChatFormatting.GOLD),
        WASHED(ChatFormatting.AQUA),
        CENTRIFUGED(ChatFormatting.BLUE),
        SULFURIC(ChatFormatting.GOLD),
        SOLVENT(ChatFormatting.WHITE),
        RAD(ChatFormatting.GREEN);

        private final ChatFormatting color;

        Trait(ChatFormatting color) {
            this.color = color;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public ChatFormatting color() {
            return this.color;
        }
    }

    public enum Grade {
        BASE("base"),
        BASE_ROASTED("base_roasted", Trait.ROASTED),
        BASE_WASHED("base_washed", Trait.WASHED),
        PRIMARY("primary", Trait.CENTRIFUGED),
        PRIMARY_ROASTED("primary_roasted", Trait.ROASTED),
        PRIMARY_SULFURIC("primary_sulfuric", Trait.SULFURIC),
        PRIMARY_NOSULFURIC("primary_nosulfuric", Trait.CENTRIFUGED, Trait.SULFURIC),
        PRIMARY_SOLVENT("primary_solvent", Trait.SOLVENT),
        PRIMARY_NOSOLVENT("primary_nosolvent", Trait.CENTRIFUGED, Trait.SOLVENT),
        PRIMARY_RAD("primary_rad", Trait.RAD),
        PRIMARY_NORAD("primary_norad", Trait.CENTRIFUGED, Trait.RAD),
        PRIMARY_FIRST("primary_first", Trait.CENTRIFUGED),
        PRIMARY_SECOND("primary_second", Trait.CENTRIFUGED),
        CRUMBS("crumbs", Trait.CENTRIFUGED),
        SULFURIC_BYPRODUCT("sulfuric_byproduct", Trait.CENTRIFUGED, Trait.SULFURIC),
        SULFURIC_ROASTED("sulfuric_roasted", Trait.ROASTED, Trait.SULFURIC),
        SULFURIC_ARC("sulfuric_arc", Trait.ARC, Trait.SULFURIC),
        SULFURIC_WASHED("sulfuric_washed", Trait.WASHED, Trait.SULFURIC),
        SOLVENT_BYPRODUCT("solvent_byproduct", Trait.CENTRIFUGED, Trait.SOLVENT),
        SOLVENT_ROASTED("solvent_roasted", Trait.ROASTED, Trait.SOLVENT),
        SOLVENT_ARC("solvent_arc", Trait.ARC, Trait.SOLVENT),
        SOLVENT_WASHED("solvent_washed", Trait.WASHED, Trait.SOLVENT),
        RAD_BYPRODUCT("rad_byproduct", Trait.CENTRIFUGED, Trait.RAD),
        RAD_ROASTED("rad_roasted", Trait.ROASTED, Trait.RAD),
        RAD_ARC("rad_arc", Trait.ARC, Trait.RAD),
        RAD_WASHED("rad_washed", Trait.WASHED, Trait.RAD);

        private final String id;
        private final List<Trait> traits;

        Grade(String id, Trait... traits) {
            this.id = id;
            this.traits = List.of(traits);
        }

        public String id() {
            return this.id;
        }

        public List<Trait> traits() {
            return this.traits;
        }

        public static Grade byId(String id) {
            if (id != null && !id.isBlank()) {
                for (Grade grade : values()) {
                    if (grade.id.equals(id) || grade.name().equalsIgnoreCase(id)) {
                        return grade;
                    }
                }
            }
            return BASE;
        }
    }
}
