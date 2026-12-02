package com.reinhardt.hbm.loot;

import com.reinhardt.hbm.item.BlowtorchItem;
import com.reinhardt.hbm.item.BlueprintFolderItem;
import com.reinhardt.hbm.item.BombCallerItem;
import com.reinhardt.hbm.item.HbmFluidContainerItem;
import com.reinhardt.hbm.item.LegacyConserveItem;
import com.reinhardt.hbm.item.LegacyVariantItem;
import com.reinhardt.hbm.item.RtgDepletedPelletItem;
import com.reinhardt.hbm.item.StampBookItem;
import com.reinhardt.hbm.item.StampItem;
import com.reinhardt.hbm.item.UniversalGrenadeItem;
import com.reinhardt.hbm.registry.HbmFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Shared construction rules for legacy loot stacks (variants, fluids, damage).
 * Kept in one place so both the visible DecoLoot piles and the data-driven loot
 * tables build identical stacks.
 */
public final class LegacyLootStacks {
    private LegacyLootStacks() {
    }

    public static ItemStack apply(ItemStack stack, @Nullable String variant, int damage) {
        if (stack.isEmpty()) {
            return stack;
        }
        Item item = stack.getItem();
        int count = stack.getCount();
        ItemStack result;
        if ("empty".equals(variant) && item instanceof BlowtorchItem) {
            result = BlowtorchItem.emptyStack(item);
        } else if ("reinhardtshbm:blueprint_folder".equals(BuiltInRegistries.ITEM.getKey(item).toString())
                && variant != null) {
            BlueprintFolderItem.Variant folderVariant = switch (variant) {
                case "discover" -> BlueprintFolderItem.Variant.DISCOVER;
                default -> BlueprintFolderItem.Variant.STANDARD;
            };
            result = BlueprintFolderItem.stackFor(folderVariant);
        } else if (variant != null && item instanceof LegacyConserveItem) {
            try {
                result = LegacyConserveItem.stackFor(item,
                        LegacyConserveItem.Variant.valueOf(variant.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                result = new ItemStack(item, count);
            }
        } else if (variant != null && item instanceof HbmFluidContainerItem fluidItem && fluidItem.isFilledContainer()) {
            // 1.7.10 stored the fluid as the old metadata value. The modern
            // container keeps that value in its fluid component; do not
            // silently turn a full canister into the default fluid.
            var fluid = HbmFluids.byName(variant);
            result = fluid.isPresent() ? fluidItem.filledStack(fluid.get()) : ItemStack.EMPTY;
        } else if (variant != null && item instanceof BombCallerItem) {
            try {
                result = BombCallerItem.stackFor(BombCallerItem.Type.valueOf(variant.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                result = new ItemStack(item, count);
            }
        } else if (variant != null && item instanceof UniversalGrenadeItem) {
            String[] parts = variant.split(":", -1);
            if (parts.length >= 3) {
                try {
                    UniversalGrenadeItem.Shell shell = UniversalGrenadeItem.Shell.valueOf(parts[0].toUpperCase(Locale.ROOT));
                    UniversalGrenadeItem.Filling filling = UniversalGrenadeItem.Filling.valueOf(parts[1].toUpperCase(Locale.ROOT));
                    UniversalGrenadeItem.Fuze fuze = UniversalGrenadeItem.Fuze.valueOf(parts[2].toUpperCase(Locale.ROOT));
                    UniversalGrenadeItem.Extra extra = parts.length > 3 && !parts[3].isBlank()
                            ? UniversalGrenadeItem.Extra.valueOf(parts[3].toUpperCase(Locale.ROOT)) : null;
                    result = UniversalGrenadeItem.make(shell, filling, fuze, extra);
                } catch (IllegalArgumentException ignored) {
                    result = new ItemStack(item, count);
                }
            } else {
                result = new ItemStack(item, count);
            }
        } else if (variant != null && item instanceof RtgDepletedPelletItem pellet) {
            result = RtgDepletedPelletItem.stackFor(pellet, variant);
        } else if (variant != null && item instanceof StampBookItem stampBook) {
            try {
                result = StampBookItem.stackFor(stampBook, StampItem.StampType.valueOf(variant.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                result = new ItemStack(item, count);
            }
        } else if (variant != null && item instanceof LegacyVariantItem) {
            result = LegacyVariantItem.stackFor(item, variant);
        } else {
            result = new ItemStack(item, count);
        }
        if (result.isEmpty()) {
            return result;
        }
        result.setCount(count);
        if (damage > 0) {
            result.setDamageValue(damage);
        }
        return result;
    }
}
