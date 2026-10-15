package com.reinhardt.hbm.item;

import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.util.LegacyNoiseGeneratorPerlin;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

public class BedrockOreBaseItem extends Item {
    private static final String PREFIX = "ore_";

    public BedrockOreBaseItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
            double amount = getOreAmount(stack, type);
            tooltip.add(Component.translatable(
                    "tooltip.reinhardtshbm.bedrock_ore_base.amount",
                    Component.translatable("item.reinhardtshbm.bedrock_ore_new.type." + type.id() + ".name"),
                    formatAmount(amount),
                    Component.translatable(densityKey(amount)).withStyle(densityColor(amount))
            ));
        }
    }

    public void addCreativeVariants(CreativeModeTab.Output output) {
        ItemStack stack = new ItemStack(this);
        setOreAmount(stack, 0, 0, 1.0D);
        output.accept(stack);
    }

    public static ItemStack stackFor(Supplier<? extends Item> item, int x, int z, double multiplier) {
        ItemStack stack = new ItemStack(item.get());
        setOreAmount(stack, x, z, multiplier);
        return stack;
    }

    public static void setOreAmount(ItemStack stack, int x, int z, double multiplier) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
            tag.putDouble(key(type), getOreLevel(x, z, type) * multiplier);
        }
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public static double getOreAmount(ItemStack stack, BedrockOreItem.Type type) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getDouble(key(type));
    }

    public static double getAverageOreLevel(int x, int z) {
        double total = 0.0D;
        for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
            total += getOreLevel(x, z, type);
        }
        return total / BedrockOreItem.Type.values().length;
    }

    public static double getOreLevel(int x, int z, BedrockOreItem.Type type) {
        double scale = 0.01D;
        double common = CommonNoiseHolder.LEVEL.noise(x * scale, z * scale);
        double ore = CommonNoiseHolder.ORE[type.ordinal()].noise(x * scale, z * scale);
        return Mth.clamp(Math.abs(common * ore) * 0.05D, 0.0D, 2.0D);
    }

    private static String key(BedrockOreItem.Type type) {
        return PREFIX + type.id();
    }

    private static String formatAmount(double amount) {
        return String.format(Locale.ROOT, "%.2f", amount);
    }

    private static String densityKey(double amount) {
        if (amount > 1.5D) {
            return "tooltip.reinhardtshbm.bedrock_ore_base.density.very_high";
        }
        if (amount > 1.0D) {
            return "tooltip.reinhardtshbm.bedrock_ore_base.density.high";
        }
        if (amount > 0.75D) {
            return "tooltip.reinhardtshbm.bedrock_ore_base.density.medium";
        }
        if (amount > 0.25D) {
            return "tooltip.reinhardtshbm.bedrock_ore_base.density.low";
        }
        return "tooltip.reinhardtshbm.bedrock_ore_base.density.trace";
    }

    private static ChatFormatting densityColor(double amount) {
        if (amount > 1.5D) {
            return ChatFormatting.LIGHT_PURPLE;
        }
        if (amount > 1.0D) {
            return ChatFormatting.GREEN;
        }
        if (amount > 0.75D) {
            return ChatFormatting.YELLOW;
        }
        if (amount > 0.25D) {
            return ChatFormatting.GOLD;
        }
        return ChatFormatting.DARK_GRAY;
    }

    private static final class CommonNoiseHolder {
        private static final LegacyNoiseGeneratorPerlin LEVEL = new LegacyNoiseGeneratorPerlin(new Random(2114043L), 4);
        private static final LegacyNoiseGeneratorPerlin[] ORE = oreNoise();

        private static LegacyNoiseGeneratorPerlin[] oreNoise() {
            LegacyNoiseGeneratorPerlin[] noise = new LegacyNoiseGeneratorPerlin[BedrockOreItem.Type.values().length];
            for (BedrockOreItem.Type type : BedrockOreItem.Type.values()) {
                noise[type.ordinal()] = new LegacyNoiseGeneratorPerlin(new Random(2082127L + type.ordinal()), 4);
            }
            return noise;
        }
    }
}
