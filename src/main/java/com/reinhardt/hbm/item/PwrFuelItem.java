package com.reinhardt.hbm.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

public class PwrFuelItem extends LegacyVariantItem {
    private static final String LIFE_TAG = "life";

    public static final List<Fuel> FUELS = List.of(
            new Fuel("meu", 5.0D, FunctionType.LOG_600_DIV_2500, 1_000_000_000D),
            new Fuel("heu233", 7.5D, FunctionType.SQRT_25, 1_000_000_000D),
            new Fuel("heu235", 7.5D, FunctionType.SQRT_22_5, 1_000_000_000D),
            new Fuel("men", 7.5D, FunctionType.LOG_675_DIV_2500, 1_000_000_000D),
            new Fuel("hen237", 7.5D, FunctionType.SQRT_27_5, 1_000_000_000D),
            new Fuel("mox", 7.5D, FunctionType.LOG_600_DIV_2500, 1_000_000_000D),
            new Fuel("mep", 7.5D, FunctionType.LOG_675_DIV_2500, 1_000_000_000D),
            new Fuel("hep239", 10.0D, FunctionType.SQRT_22_5, 1_000_000_000D),
            new Fuel("hep241", 10.0D, FunctionType.SQRT_25, 1_000_000_000D),
            new Fuel("mea", 7.5D, FunctionType.LOG_750_DIV_2500, 1_000_000_000D),
            new Fuel("hea242", 10.0D, FunctionType.SQRT_25, 1_000_000_000D),
            new Fuel("hes326", 12.5D, FunctionType.SQRT_27_5, 1_000_000_000D),
            new Fuel("hes327", 12.5D, FunctionType.SQRT_30, 1_000_000_000D),
            // The 1.7.10 EnumPWRFuel constructor accepted a yield argument
            // for these two entries but never assigned it; their effective
            // runtime lifetime was therefore the enum field's 1_000_000_000
            // default, just like the other PWR fuels.
            new Fuel("bfb_am_mix", 2.5D, FunctionType.SQRT_15, 1_000_000_000D),
            new Fuel("bfb_pu241", 2.5D, FunctionType.SQRT_15, 1_000_000_000D)
    );

    public PwrFuelItem(Properties properties) {
        this(properties, "pwr_fuel");
    }

    public PwrFuelItem(Properties properties, String baseId) {
        // All three legacy PWR fuel-state items (fresh, hot and depleted)
        // inherited ItemEnumMulti's normal 64-item stack limit.  Restricting
        // the shared modern implementation to one made the controller output
        // fill after a single hot rod; its original full-output behavior then
        // continued consuming loaded fuel without an item result.
        super(properties, baseId, LegacyVariantItem.variants(FUELS.stream().map(Fuel::id).toArray(String[]::new)));
    }

    public Fuel fuel(ItemStack stack) {
        String id = variant(stack).id();
        for (Fuel fuel : FUELS) {
            if (fuel.id().equals(id)) {
                return fuel;
            }
        }
        return FUELS.getFirst();
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return life(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        Fuel fuel = fuel(stack);
        return Math.min(13, Math.round(13.0F * life(stack) / Math.max(1.0F, (float) fuel.yield())));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x5fd14f;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        Fuel fuel = fuel(stack);
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.pwr_fuel.heat", fuel.heatEmission()).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.reinhardtshbm.pwr_fuel.function", fuel.function().label()).withStyle(ChatFormatting.YELLOW));
        // ItemPWRFuel in 1.7.10 exposed both the curve and its risk class.
        // PWR currently only has logarithmic and square-root curves, which
        // were both marked medium-risk by the legacy implementation.
        tooltip.add(Component.translatable(
                "tooltip.reinhardtshbm.pwr_fuel.type",
                Component.translatable(fuel.function().dangerLabel())
        ).withStyle(ChatFormatting.YELLOW));
        super.appendHoverText(stack, context, tooltip, flag);
    }

    public static int fuelIndex(ItemStack stack) {
        if (!(stack.getItem() instanceof PwrFuelItem item)) {
            return -1;
        }
        String id = item.variant(stack).id();
        for (int index = 0; index < FUELS.size(); index++) {
            if (FUELS.get(index).id().equals(id)) {
                return index;
            }
        }
        return -1;
    }

    public static ItemStack stackForFuel(net.minecraft.world.level.ItemLike item, int fuelIndex) {
        return LegacyVariantItem.stackFor(item.asItem(), FUELS.get(Math.max(0, Math.min(FUELS.size() - 1, fuelIndex))).id());
    }

    public static int life(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getInt(LIFE_TAG);
    }

    public static void setLife(ItemStack stack, int life) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        tag.putInt(LIFE_TAG, Math.max(0, life));
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    public record Fuel(String id, double heatEmission, FunctionType function, double yield) {
    }

    /**
     * Exact {@code BobMathUtil.squirt} behavior from the 1.7.10 PWR fuel
     * functions.  It only materially differs from {@link Math#sqrt(double)}
     * near zero flux, which is precisely where reactor start-up is balanced.
     */
    private static double legacySquirt(double flux) {
        double x = Math.max(0.0D, flux);
        return Math.sqrt(x + 1.0D / ((x + 2.0D) * (x + 2.0D))) - 1.0D / (x + 2.0D);
    }

    /** Exact {@code FunctionLogarithmic(level).withDiv(2500)} behavior. */
    private static double legacyLogarithmic(double flux, double level) {
        return Math.log10(Math.max(0.0D, flux) / 2_500.0D + 1.0D) * level;
    }

    public enum FunctionType {
        LOG_600_DIV_2500("log10(1 + x / 2500) * 600", "tooltip.reinhardtshbm.pwr_fuel.type.medium_logarithmic") {
            @Override
            public double output(double flux) {
                return legacyLogarithmic(flux, 600.0D);
            }
        },
        LOG_675_DIV_2500("log10(1 + x / 2500) * 675", "tooltip.reinhardtshbm.pwr_fuel.type.medium_logarithmic") {
            @Override
            public double output(double flux) {
                return legacyLogarithmic(flux, 675.0D);
            }
        },
        LOG_750_DIV_2500("log10(1 + x / 2500) * 750", "tooltip.reinhardtshbm.pwr_fuel.type.medium_logarithmic") {
            @Override
            public double output(double flux) {
                return legacyLogarithmic(flux, 750.0D);
            }
        },
        SQRT_15("sqrt x15", "tooltip.reinhardtshbm.pwr_fuel.type.medium_square_root") {
            @Override
            public double output(double flux) {
                return legacySquirt(flux) * 15.0D;
            }
        },
        SQRT_22_5("sqrt x22.5", "tooltip.reinhardtshbm.pwr_fuel.type.medium_square_root") {
            @Override
            public double output(double flux) {
                return legacySquirt(flux) * 22.5D;
            }
        },
        SQRT_25("sqrt x25", "tooltip.reinhardtshbm.pwr_fuel.type.medium_square_root") {
            @Override
            public double output(double flux) {
                return legacySquirt(flux) * 25.0D;
            }
        },
        SQRT_27_5("sqrt x27.5", "tooltip.reinhardtshbm.pwr_fuel.type.medium_square_root") {
            @Override
            public double output(double flux) {
                return legacySquirt(flux) * 27.5D;
            }
        },
        SQRT_30("sqrt x30", "tooltip.reinhardtshbm.pwr_fuel.type.medium_square_root") {
            @Override
            public double output(double flux) {
                return legacySquirt(flux) * 30.0D;
            }
        };

        private final String label;
        private final String dangerLabel;

        FunctionType(String label, String dangerLabel) {
            this.label = label;
            this.dangerLabel = dangerLabel;
        }

        public String label() {
            return label;
        }

        public String dangerLabel() {
            return dangerLabel;
        }

        public abstract double output(double flux);
    }
}
