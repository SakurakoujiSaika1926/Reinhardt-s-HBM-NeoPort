package com.reinhardt.hbm.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/** Raw celestial bedrock deposit, with the source body's composition embedded in NBT. */
public class BedrockOreBaseItem extends Item {
    private static final String PREFIX = "ore_";
    private static final String BODY = "body";
    private static final PreviewCoordinate PREVIEW_COORDINATE = new PreviewCoordinate(0, 0);

    public BedrockOreBaseItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CelestialBedrockOres.Body body = bodyOf(stack);
        // Mainline 1.7.10 always showed its six global fractions, including
        // zeroes for an untagged creative prototype.
        if (!stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(BODY)
                || hasLegacyOreData(stack)) {
            for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
                double amount = getLegacyOreAmount(stack, type);
                tooltip.add(Component.translatable("tooltip.reinhardtshbm.bedrock_ore_base.amount",
                        Component.translatable("item.reinhardtshbm.bedrock_ore_new.type." + type.id() + ".name"),
                        formatLegacyAmount(amount),
                        Component.translatable(legacyDensityKey(amount)).withStyle(legacyDensityColor(amount))));
            }
            return;
        }
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.bedrock_ore_base.mined_on",
                Component.translatable("body." + body.id())).withStyle(ChatFormatting.GRAY));
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions(body)) {
            double amount = getOreAmount(stack, definition);
            tooltip.add(Component.translatable(
                    "tooltip.reinhardtshbm.bedrock_ore_base.amount",
                    Component.translatable("item.reinhardtshbm.bedrock_ore_new.type." + definition.suffix() + ".name"),
                    formatAmount(amount),
                    Component.translatable(densityKey(amount)).withStyle(densityColor(amount))
            ));
        }
    }

    public void addCreativeVariants(CreativeModeTab.Output output) {
        // The source creative tab had one sample for every non-orbital body.
        for (CelestialBedrockOres.Body body : CelestialBedrockOres.Body.values()) {
            output.accept(previewStack(() -> this, body));
        }
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, Level level, int x, int z, double multiplier) {
        return stackFor(item, worldSeed(level), CelestialBedrockOres.bodyFor(level), x, z, multiplier);
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, long worldSeed, CelestialBedrockOres.Body body,
                                     int x, int z, double multiplier) {
        ItemStack stack = new ItemStack(item.get());
        setOreAmount(stack, worldSeed, body, x, z, multiplier);
        return stack;
    }

    /** A deterministic, fully populated stack for creative tabs and JEI. */
    public static ItemStack previewStack(Supplier<? extends Item> item) {
        return previewStack(item, CelestialBedrockOres.Body.KERBIN);
    }

    public static ItemStack previewStack(Supplier<? extends Item> item, CelestialBedrockOres.Body body) {
        return stackFor(item, 0L, body, PREVIEW_COORDINATE.x(), PREVIEW_COORDINATE.z(), 1.0D);
    }

    public static void setOreAmount(ItemStack stack, Level level, int x, int z, double multiplier) {
        setOreAmount(stack, worldSeed(level), CelestialBedrockOres.bodyFor(level), x, z, multiplier);
    }

    public static void setOreAmount(ItemStack stack, long worldSeed, CelestialBedrockOres.Body body,
                                    int x, int z, double multiplier) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (body == CelestialBedrockOres.Body.KERBIN) {
            tag.remove(BODY);
            for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
                String legacyKey = type.id();
                tag.putDouble(legacyKey, LegacyBedrockOreData.amount(x, z, type) * multiplier);
                // Remove values written by the early space-data port so a re-mined stack has only
                // the original six-channel format and cannot be mistaken for a four-channel body.
                tag.remove(key(type));
            }
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            return;
        }
        tag.putString(BODY, body.id());
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions(body)) {
            tag.putDouble(key(definition), CelestialBedrockOres.oreLevel(worldSeed, body, x, z, definition) * multiplier);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static CelestialBedrockOres.Body bodyOf(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return CelestialBedrockOres.Body.byId(tag.getString(BODY));
    }

    public static double getOreAmount(ItemStack stack, CelestialBedrockOres.Definition definition) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getDouble(key(definition));
    }

    /**
     * Reads the six-fraction format shipped by the early NeoForge port.  It
     * must remain readable: deposits already mined in existing worlds carry
     * these keys and must not be silently emptied when processed.
     */
    public static double getLegacyOreAmount(ItemStack stack, BedrockOreItem.Type type) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(type.id()) ? tag.getDouble(type.id()) : tag.getDouble(key(type));
    }

    /** Whether this is an actual excavated deposit rather than a naked item prototype. */
    public static boolean hasOreData(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(BODY)) {
            return hasLegacyOreData(tag);
        }
        for (CelestialBedrockOres.Definition definition : CelestialBedrockOres.definitions(bodyOf(stack))) {
            if (!tag.contains(key(definition))) {
                return false;
            }
        }
        return true;
    }

    /** True only for the body-tagged composition introduced by space dimensions. */
    public static boolean hasBodyTag(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().contains(BODY);
    }

    public static boolean hasLegacyOreData(ItemStack stack) {
        return hasLegacyOreData(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag());
    }

    private static boolean hasLegacyOreData(CompoundTag tag) {
        if (tag.contains(BODY)) {
            return false;
        }
        for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
            if (!tag.contains(type.id()) && !tag.contains(key(type))) {
                return false;
            }
        }
        return true;
    }

    public static double getAverageOreLevel(Level level, int x, int z) {
        CelestialBedrockOres.Body body = CelestialBedrockOres.bodyFor(level);
        if (body == CelestialBedrockOres.Body.KERBIN) {
            return LegacyBedrockOreData.average(x, z);
        }
        return CelestialBedrockOres.averageOreLevel(worldSeed(level), body, x, z);
    }

    /** Compatibility entry point for the overworld-only bedrock feature. */
    public static double getAverageOreLevel(int x, int z) {
        return LegacyBedrockOreData.average(x, z);
    }

    private static String key(CelestialBedrockOres.Definition definition) {
        return PREFIX + definition.suffix();
    }

    private static String key(BedrockOreItem.Type type) {
        return PREFIX + type.id();
    }

    private static long worldSeed(Level level) {
        return level.getServer() == null ? 0L : level.getServer().getWorldData().worldGenOptions().seed();
    }

    private static String formatAmount(double amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }

    private static String densityKey(double amount) {
        if (amount > 1.5D) return "tooltip.reinhardtshbm.bedrock_ore_base.density.very_high";
        if (amount > 1.0D) return "tooltip.reinhardtshbm.bedrock_ore_base.density.high";
        if (amount > 0.75D) return "tooltip.reinhardtshbm.bedrock_ore_base.density.medium";
        if (amount > 0.25D) return "tooltip.reinhardtshbm.bedrock_ore_base.density.low";
        return "tooltip.reinhardtshbm.bedrock_ore_base.density.trace";
    }

    private static String legacyDensityKey(double amount) {
        if (amount <= 0.1D) return "message.reinhardtshbm.ore_density_scanner.very_poor";
        if (amount <= 0.35D) return "message.reinhardtshbm.ore_density_scanner.poor";
        if (amount <= 0.75D) return "message.reinhardtshbm.ore_density_scanner.low";
        if (amount >= 1.9D) return "message.reinhardtshbm.ore_density_scanner.excellent";
        if (amount >= 1.65D) return "message.reinhardtshbm.ore_density_scanner.very_high";
        if (amount >= 1.25D) return "message.reinhardtshbm.ore_density_scanner.high";
        return "message.reinhardtshbm.ore_density_scanner.moderate";
    }

    private static ChatFormatting legacyDensityColor(double amount) {
        if (amount <= 0.1D) return ChatFormatting.DARK_RED;
        if (amount <= 0.35D) return ChatFormatting.RED;
        if (amount <= 0.75D) return ChatFormatting.GOLD;
        if (amount > 2.0D) return ChatFormatting.LIGHT_PURPLE;
        if (amount >= 1.9D) return ChatFormatting.AQUA;
        if (amount >= 1.65D) return ChatFormatting.BLUE;
        if (amount >= 1.25D) return ChatFormatting.GREEN;
        return ChatFormatting.YELLOW;
    }

    private static String formatLegacyAmount(double amount) {
        return Double.toString(Math.floor(amount * 100.0D) / 100.0D);
    }

    private static ChatFormatting densityColor(double amount) {
        if (amount > 1.5D) return ChatFormatting.LIGHT_PURPLE;
        if (amount > 1.0D) return ChatFormatting.GREEN;
        if (amount > 0.75D) return ChatFormatting.YELLOW;
        if (amount > 0.25D) return ChatFormatting.GOLD;
        return ChatFormatting.DARK_GRAY;
    }

    private record PreviewCoordinate(int x, int z) {
    }
}
