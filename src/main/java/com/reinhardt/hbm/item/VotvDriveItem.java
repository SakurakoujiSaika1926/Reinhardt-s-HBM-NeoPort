package com.reinhardt.hbm.item;

import com.reinhardt.hbm.worldgen.dimension.orbit.OrbitalStationSavedData;
import com.reinhardt.hbm.worldgen.dimension.LegacySolarSystem;
import com.reinhardt.hbm.entity.RideableRocketEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The latest 1.7.10 {@code ItemVOTVdrive} was a one-stack navigation disk.
 *
 * <p>Its old metadata body index is represented by the persistent
 * {@code body} string instead of an unrelated set of flat item ids.  The NBT
 * field names ({@code x}, {@code z}, {@code Processed}, {@code stationName},
 * {@code sDim}, and {@code sHas}) deliberately match the source item so saved
 * drives remain inspectable and the orbital-station chain has one canonical
 * data format.</p>
 */
public final class VotvDriveItem extends Item {
    private static final String BODY = "body";
    private static final String X = "x";
    private static final String Z = "z";
    private static final String PROCESSED = "Processed";
    private static final String STATION_NAME = "stationName";
    private static final String STATION_DIMENSION = "sDim";
    private static final String STATION_EXISTS = "sHas";

    public VotvDriveItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public ItemStack getDefaultInstance() {
        ItemStack stack = new ItemStack(this);
        setDestination(stack, OrbitalStationSavedData.CelestialBodyId.KERBIN, 1, 1);
        setProcessed(stack, true);
        return stack;
    }

    public static boolean isDrive(ItemStack stack) {
        return stack.getItem() instanceof VotvDriveItem;
    }

    public static Destination destination(ItemStack stack) {
        CompoundTag tag = data(stack);
        return new Destination(
                OrbitalStationSavedData.CelestialBodyId.fromSerializedName(tag.getString(BODY)),
                tag.getInt(X), tag.getInt(Z)
        );
    }

    public static void setDestination(ItemStack stack, OrbitalStationSavedData.CelestialBodyId body, int x, int z) {
        mutate(stack, tag -> {
            tag.putString(BODY, body.serializedName());
            tag.putInt(X, x);
            tag.putInt(Z, z);
        });
    }

    public static boolean processed(ItemStack stack) {
        return data(stack).getBoolean(PROCESSED);
    }

    public static void setProcessed(ItemStack stack, boolean processed) {
        mutate(stack, tag -> tag.putBoolean(PROCESSED, processed));
    }

    /** Source-compatible client-information cache populated by an orbital port. */
    public static void setStationName(ItemStack stack, String name) {
        mutate(stack, tag -> tag.putString(STATION_NAME, name == null ? "" : name));
    }

    /**
     * Exact old {@code ItemVOTVdrive#getTarget} semantics.  Orbit drives do
     * not merely target the generic orbit dimension: they target a grid-cell
     * reservation and inherit its current orbiting body.  The cache fields are
     * written only when the server resolves that reservation, just as the old
     * item did for the client tooltip.
     */
    public static Target target(ItemStack stack, ServerLevel level) {
        if (!isDrive(stack)) {
            return new Target(null, false, false);
        }
        Destination destination = destination(stack);
        if (destination.body() != OrbitalStationSavedData.CelestialBodyId.ORBIT) {
            return new Target(destination.body(), false, true);
        }

        OrbitalStationSavedData data = OrbitalStationSavedData.get(level);
        OrbitalStationSavedData.CelestialBodyId currentBody = LegacySolarSystem.forLevel(level)
                .map(profile -> OrbitalStationSavedData.CelestialBodyId.fromSerializedName(profile.name()))
                .orElse(OrbitalStationSavedData.CelestialBodyId.KERBIN);
        OrbitalStationSavedData.Station station = data.stationAtGrid(destination.x(), destination.z());
        if (station == null) {
            station = data.addStation(destination.x(), destination.z(), currentBody);
        }
        if (!station.hasStation()) {
            station.setOrbiting(currentBody);
            data.setDirty();
        }

        OrbitalStationSavedData.Station resolved = station;
        mutate(stack, tag -> {
            tag.putString(STATION_NAME, resolved.name());
            // Keep the original field names and an ordinal-compatible numeric
            // cache.  Destination resolution never trusts this client cache.
            tag.putInt(STATION_DIMENSION, resolved.orbiting().ordinal());
            tag.putBoolean(STATION_EXISTS, resolved.hasStation());
        });
        return new Target(station.orbiting(), true, station.hasStation());
    }

    /**
     * Old ItemVOTVdrive right-clicked a mounted EntityRideableRocket to begin
     * the ascent.  Keep that invocation on the drive itself instead of
     * turning a boarded capsule into an automatic launch.
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player.getVehicle() instanceof RideableRocketEntity rocket
                && ItemStack.isSameItemSameComponents(stack, rocket.driveStack())) {
            rocket.requestLaunch(player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /**
     * Old ItemVOTVdrive#onItemUse: on the selected planetary surface, clicking
     * a block records exact landing coordinates and marks the drive processed.
     * The orbital drop-pod recall branch is intentionally not simulated here;
     * this port has no corresponding station-side pod recall state to call.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        ItemStack stack = context.getItemInHand();
        Destination destination = destination(stack);
        if (destination.body() == OrbitalStationSavedData.CelestialBodyId.ORBIT
                || LegacySolarSystem.forLevel(context.getLevel())
                .map(profile -> OrbitalStationSavedData.CelestialBodyId.fromSerializedName(profile.name()))
                .filter(destination.body()::equals).isEmpty()) {
            return InteractionResult.PASS;
        }

        if (!context.getLevel().isClientSide) {
            setDestination(stack, destination.body(), context.getClickedPos().getX(), context.getClickedPos().getZ());
            setProcessed(stack, true);
            Player player = context.getPlayer();
            if (player != null) {
                player.displayClientMessage(Component.translatable(
                        "message.reinhardtshbm.hard_drive_full.coordinates",
                        context.getClickedPos().getX(), context.getClickedPos().getZ()), true);
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        Destination destination = destination(stack);
        if (destination.body() == OrbitalStationSavedData.CelestialBodyId.ORBIT) {
            String stationName = data(stack).getString(STATION_NAME);
            tooltip.add(Component.translatable("item.reinhardtshbm.hard_drive_full.destination",
                            Component.translatable("body.reinhardtshbm.orbit"))
                    .withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("item.reinhardtshbm.hard_drive_full.station",
                    stationName.isBlank() ? stationIdentifier(destination.x(), destination.z()) : stationName));
        } else {
            tooltip.add(Component.translatable("item.reinhardtshbm.hard_drive_full.destination",
                            Component.translatable("body.reinhardtshbm." + destination.body().serializedName()))
                    .withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable(processed(stack)
                        ? "item.reinhardtshbm.hard_drive_full.processed"
                        : "item.reinhardtshbm.hard_drive_full.unprocessed")
                .withStyle(processed(stack) ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        tooltip.add(Component.literal(destination.x() + ", " + destination.z())
                .withStyle(ChatFormatting.GRAY));
    }

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    private static void mutate(ItemStack stack, java.util.function.Consumer<CompoundTag> mutation) {
        CompoundTag tag = data(stack);
        mutation.accept(tag);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
    }

    /** Exact 1.7.10 {@code ChunkCoordIntPair#hashCode} presentation format. */
    private static String stationIdentifier(int gridX, int gridZ) {
        int hash = gridX * 1664525 + gridZ;
        return "0x" + Integer.toHexString(hash).toUpperCase(java.util.Locale.ROOT);
    }

    public record Destination(OrbitalStationSavedData.CelestialBodyId body, int x, int z) {
    }

    public record Target(@Nullable OrbitalStationSavedData.CelestialBodyId body,
                         boolean inOrbit, boolean valid) {
    }
}
