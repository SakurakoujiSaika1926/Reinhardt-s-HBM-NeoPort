package com.reinhardt.hbm.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 1.7.10 ItemHot port. Heat is intentionally item-local rather than a shared
 * material value: heated outputs may be stacked with cold outputs in modern
 * inventories, so each stack keeps its own remaining heat counter.
 */
public class LegacyHotItem extends Item {
    public static final String HEAT_TAG = "heat";
    public static final String GRADE_TAG = "grade";

    private final int baseHeat;
    private final boolean dusted;

    public LegacyHotItem(Properties properties, int baseHeat, boolean dusted) {
        super(properties);
        this.baseHeat = baseHeat;
        this.dusted = dusted;
    }

    public boolean usesGrades() {
        return this.dusted;
    }

    public int maxHeat(ItemStack stack) {
        if (!this.dusted) {
            return this.baseHeat;
        }
        // The old ItemHotDusted used metadata as the forged grade.
        return Math.max(0, this.baseHeat - grade(stack) * 10);
    }

    public static int grade(ItemStack stack) {
        if (!(stack.getItem() instanceof LegacyHotItem hot) || !hot.dusted) {
            return 0;
        }
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag.contains(GRADE_TAG)) {
            return Math.clamp(tag.getInt(GRADE_TAG), 0, 9);
        }
        // Compatibility with early port builds which attempted to keep the
        // 1.7.10 metadata grade in vanilla durability damage.
        return Math.clamp(stack.getDamageValue(), 0, 9);
    }

    public static ItemStack withGrade(ItemStack stack, int grade) {
        if (!(stack.getItem() instanceof LegacyHotItem hot) || !hot.dusted) {
            return stack;
        }
        int normalized = Math.clamp(grade, 0, 9);
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (normalized == 0) {
            tag.remove(GRADE_TAG);
        } else {
            tag.putInt(GRADE_TAG, normalized);
        }
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
        return stack;
    }

    public int heat(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(HEAT_TAG);
    }

    public double heatFraction(ItemStack stack) {
        int max = maxHeat(stack);
        return max <= 0 ? 0.0D : Math.clamp((double) heat(stack) / max, 0.0D, 1.0D);
    }

    public static ItemStack heatUp(ItemStack stack) {
        if (stack.getItem() instanceof LegacyHotItem hot) {
            hot.setHeat(stack, hot.maxHeat(stack));
        }
        return stack;
    }

    public static ItemStack heatUp(ItemStack stack, double fraction) {
        if (stack.getItem() instanceof LegacyHotItem hot) {
            hot.setHeat(stack, (int) (hot.maxHeat(stack) * fraction));
        }
        return stack;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slotId, boolean selected) {
        if (!level.isClientSide) {
            int heat = heat(stack);
            if (heat > 0) {
                setHeat(stack, heat - 1);
            }
        }
        super.inventoryTick(stack, level, entity, slotId, selected);
    }

    public void setHeat(ItemStack stack, int heat) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (heat <= 0) {
            tag.remove(HEAT_TAG);
            stack.remove(DataComponents.CUSTOM_MODEL_DATA);
        } else {
            tag.putInt(HEAT_TAG, Math.min(heat, maxHeat(stack)));
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1));
        }
        if (tag.isEmpty()) {
            stack.remove(DataComponents.CUSTOM_DATA);
        } else {
            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (this.dusted) {
            tooltip.add(Component.translatable("tooltip.reinhardtshbm.hot_dusted.forged", grade(stack)));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
