package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.LauncherBlockEntity;
import com.reinhardt.hbm.item.MissilePartItem;
import com.reinhardt.hbm.item.RideableRocketData;
import com.reinhardt.hbm.item.SatelliteChipItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import org.joml.AxisAngle4f;
import org.joml.Quaternionf;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Exact OBJ grouping and transforms from MissilePart, MissilePronter and GUIMachineMissileAssembly. */
public final class MissileMultipartRenderer {
    private static final Map<String, Geometry> PARTS = new LinkedHashMap<>();

    static {
        part(1.0F, 1.0F, "mp_thruster_10_kerosene");
        part(0.5F, 1.0F, "mp_thruster_10_solid", "mp_thruster_10_xenon", "mp_thruster_15_solid", "mp_thruster_15_solid_hexdecuple", "mp_thruster_20_solid_multi", "mp_thruster_20_solid_multier");
        part(1.5F, 1.5F, "mp_thruster_15_kerosene", "mp_thruster_15_hydrogen");
        part(1.0F, 1.5F, "mp_thruster_15_kerosene_dual", "mp_thruster_15_kerosene_triple", "mp_thruster_15_hydrogen_dual");
        part(2.0F, 2.0F,
                "mp_thruster_15_balefire_short",
                // MissilePart#registerAllParts gives every regular 20-size
                // liquid engine a 2-block model height.  The older port
                // accidentally used the hydrazine dimensions for the
                // kerolox engine, which made a VAB rocket and its flight
                // entity disagree vertically.
                "mp_thruster_20_kerosene", "mp_thruster_20_kerosene_dual", "mp_thruster_20_kerosene_triple",
                "mp_thruster_20_methalox", "mp_thruster_20_methalox_dual", "mp_thruster_20_methalox_triple",
                "mp_thruster_20_hydrogen", "mp_thruster_20_hydrogen_dual", "mp_thruster_20_hydrogen_triple");
        part(3.0F, 2.5F,
                "mp_thruster_15_balefire", "mp_thruster_15_balefire_large", "mp_thruster_15_balefire_large_rad",
                "mp_thruster_20_hydrazine");
        part(1.0F, 1.75F, "mp_thruster_20_solid");

        part(0.0F, 2.0F, "mp_stability_10_flat", "mp_stability_10_space");
        part(0.0F, 3.0F, "mp_stability_10_cruise", "mp_stability_15_flat", "mp_stability_15_thin", "mp_stability_15_soyuz", "mp_s_20");

        part(4.0F, 3.0F,
                "mp_fuselage_10_kerosene", "mp_fuselage_10_kerosene_camo", "mp_fuselage_10_kerosene_desert", "mp_fuselage_10_kerosene_sky", "mp_fuselage_10_kerosene_insulation", "mp_fuselage_10_kerosene_flames", "mp_fuselage_10_kerosene_sleek", "mp_fuselage_10_kerosene_metal", "mp_fuselage_10_kerosene_taint",
                "mp_fuselage_10_solid", "mp_fuselage_10_solid_flames", "mp_fuselage_10_solid_insulation", "mp_fuselage_10_solid_sleek", "mp_fuselage_10_solid_soviet_glory", "mp_fuselage_10_solid_cathedral", "mp_fuselage_10_solid_moonlit", "mp_fuselage_10_solid_battery", "mp_fuselage_10_solid_duracell", "mp_fuselage_10_xenon", "mp_fuselage_10_xenon_bhole");
        part(7.0F, 5.0F,
                "mp_fuselage_10_long_kerosene", "mp_fuselage_10_long_kerosene_camo", "mp_fuselage_10_long_kerosene_desert", "mp_fuselage_10_long_kerosene_sky", "mp_fuselage_10_long_kerosene_flames", "mp_fuselage_10_long_kerosene_insulation", "mp_fuselage_10_long_kerosene_sleek", "mp_fuselage_10_long_kerosene_metal", "mp_fuselage_10_long_kerosene_dash", "mp_fuselage_10_long_kerosene_taint", "mp_fuselage_10_long_kerosene_vap",
                "mp_fuselage_10_long_solid", "mp_fuselage_10_long_solid_flames", "mp_fuselage_10_long_solid_insulation", "mp_fuselage_10_long_solid_sleek", "mp_fuselage_10_long_solid_soviet_glory", "mp_fuselage_10_long_solid_bullet", "mp_fuselage_10_long_solid_silvermoonlight");
        part(9.0F, 5.5F, "mp_fuselage_10_15_kerosene", "mp_fuselage_10_15_solid", "mp_fuselage_10_15_hydrogen", "mp_fuselage_10_15_balefire");
        part(10.0F, 6.0F,
                "mp_fuselage_15_kerosene", "mp_fuselage_15_kerosene_camo", "mp_fuselage_15_kerosene_desert", "mp_fuselage_15_kerosene_sky", "mp_fuselage_15_kerosene_insulation", "mp_fuselage_15_kerosene_metal", "mp_fuselage_15_kerosene_decorated", "mp_fuselage_15_kerosene_steampunk", "mp_fuselage_15_kerosene_polite", "mp_fuselage_15_kerosene_blackjack", "mp_fuselage_15_kerosene_lambda", "mp_fuselage_15_kerosene_minuteman", "mp_fuselage_15_kerosene_pip", "mp_fuselage_15_kerosene_taint", "mp_fuselage_15_kerosene_yuck",
                "mp_fuselage_15_solid", "mp_fuselage_15_solid_insulation", "mp_fuselage_15_solid_desh", "mp_fuselage_15_solid_soviet_glory", "mp_fuselage_15_solid_soviet_stank", "mp_fuselage_15_solid_faust", "mp_fuselage_15_solid_silvermoonlight", "mp_fuselage_15_solid_snowy", "mp_fuselage_15_solid_panorama", "mp_fuselage_15_solid_roses", "mp_fuselage_15_solid_mimi", "mp_fuselage_15_hydrogen", "mp_fuselage_15_hydrogen_cathedral", "mp_fuselage_15_balefire");
        part(16.0F, 10.0F, "mp_fuselage_15_20_kerosene", "mp_fuselage_15_20_kerosene_magnusson", "mp_fuselage_15_20_solid");

        part(2.0F, 1.5F, "mp_warhead_10_he", "mp_warhead_10_nuclear", "mp_warhead_15_he", "mp_warhead_15_incendiary");
        part(2.5F, 2.0F, "mp_warhead_10_incendiary", "mp_warhead_10_nuclear_large");
        part(0.5F, 1.0F, "mp_warhead_10_buster");
        part(2.25F, 1.5F, "mp_warhead_10_taint", "mp_warhead_10_cloud");
        part(3.5F, 2.0F, "mp_warhead_15_nuclear", "mp_warhead_15_nuclear_shark", "mp_warhead_15_nuclear_mimi");
        part(2.25F, 7.5F, "mp_warhead_15_boxcar");
        part(3.0F, 2.0F, "mp_warhead_15_n2");
        part(2.75F, 2.0F, "mp_warhead_15_balefire");
        part(2.25F, 2.0F, "mp_warhead_15_turbine");

        // The space-grade parts are rendered by MissilePronter#prontRocket,
        // not by the ordinary missile silo. Keep their source model heights
        // here so the VAB renderer and visual stage geometry share one table.
        part(12.0F, 8.0F, "rp_f_20_12");
        part(6.0F, 4.5F, "rp_f_20_6");
        part(3.0F, 2.5F, "rp_f_20_3");
        part(1.0F, 1.5F, "rp_f_20_1");
        part(10.0F, 8.0F, "mp_fuselage_20_hydrazine");
        part(2.4F, 3.0F, "rp_l_20");
        part(3.5F, 2.25F, "rp_c_20");
        part(7.0F, 5.0F, "rp_sc_20");
        part(3.0F, 2.25F, "rp_pod_20");
    }

    private MissileMultipartRenderer() {
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        PARTS.keySet().forEach(id -> event.register(model(id)));
    }

    public static float height(ItemStack warhead, ItemStack fuselage, ItemStack thruster) {
        return geometry(warhead).height() + geometry(fuselage).height() + geometry(thruster).height();
    }

    static float partHeight(String id) {
        Geometry geometry = PARTS.get(id);
        return geometry == null ? 0.0F : geometry.height();
    }

    static float partHeight(ItemStack stack) {
        return geometry(stack).height();
    }

    static Set<String> partIds() {
        return Set.copyOf(PARTS.keySet());
    }

    public static void render(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                              int packedOverlay, ItemStack warhead, ItemStack fuselage, ItemStack fins, ItemStack thruster) {
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, thruster);
        poseStack.translate(0.0F, geometry(thruster).height(), 0.0F);
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, fins);
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, fuselage);
        poseStack.translate(0.0F, geometry(fuselage).height(), 0.0F);
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, warhead);
    }

    static void render(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight,
                       int packedOverlay, LauncherBlockEntity.MissileRenderData missile) {
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, missile.thrusterId());
        poseStack.translate(0.0F, missile.thrusterHeight(), 0.0F);
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, missile.finsId());
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, missile.fuselageId());
        poseStack.translate(0.0F, missile.fuselageHeight(), 0.0F);
        renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, missile.warheadId());
    }

    /**
     * Direct hierarchy port of MissilePronter#prontRocket for a static
     * assembled rocket. The caller supplies the VAB's pre-launch vertical
     * offset; this method only joins individual rocket stages and payload.
     */
    public static void renderRideableRocket(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource,
                                            int packedLight, int packedOverlay, RideableRocketData rocket,
                                            boolean deployed) {
        for (RideableRocketData.Stage stage : rocket.stages()) {
            int stack = stackCount(stage);
            int cluster = clusterCount(stage);
            if (deployed && partHeight(stage.fins()) > partHeight(stage.thruster())) {
                poseStack.translate(0.0D, partHeight(stage.fins()) - partHeight(stage.thruster()), 0.0D);
            }

            for (int clusterIndex = 0; clusterIndex < cluster; clusterIndex++) {
                poseStack.pushPose();
                if (clusterIndex > 0) {
                    float spin = (float) clusterIndex / (float) (cluster - 1);
                    poseStack.mulPose(Axis.YP.rotationDegrees(360.0F * spin));
                    poseStack.translate(partRadius(stage.fuselage(), stage.thruster()), 0.0D, 0.0D);
                }
                renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, stage.thruster());
                poseStack.translate(0.0D, partHeight(stage.thruster()), 0.0D);
                renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, stage.fins());
                for (int fuselage = 0; fuselage < stack; fuselage++) {
                    renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, stage.fuselage());
                    poseStack.translate(0.0D, partHeight(stage.fuselage()), 0.0D);
                }
                poseStack.popPose();
            }

            poseStack.translate(0.0D, partHeight(stage.thruster()), 0.0D);
            poseStack.translate(0.0D, partHeight(stage.fuselage()) * stack, 0.0D);
            deployed = false;
        }

        ItemStack capsule = rocket.capsule();
        if (capsule.getItem() instanceof SatelliteChipItem) {
            // Every 1.7.10 satellite payload used the station-core fairing.
            renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, "rp_sc_20");
        } else {
            renderPart(state, poseStack, bufferSource, packedLight, packedOverlay, capsule);
        }
    }

    /** RocketStage#getStack. */
    public static int stackCount(RideableRocketData.Stage stage) {
        return Math.max(stage.fuselageCount() / stage.thrusterCount(), 1);
    }

    /** RocketStage#getCluster. */
    private static int clusterCount(RideableRocketData.Stage stage) {
        return Math.max(stage.fuselageCount() / stackCount(stage), 1);
    }

    private static float partRadius(ItemStack fuselage, ItemStack thruster) {
        MissilePartItem.Definition fuselageDefinition = MissilePartItem.definition(fuselage);
        if (fuselageDefinition != null) return sizeRadius(fuselageDefinition.bottom());
        MissilePartItem.Definition thrusterDefinition = MissilePartItem.definition(thruster);
        return thrusterDefinition == null ? 0.0F : sizeRadius(thrusterDefinition.top());
    }

    private static float sizeRadius(MissilePartItem.Size size) {
        return switch (size) {
            case SIZE_10 -> 1.0F;
            case SIZE_15 -> 1.5F;
            case SIZE_20 -> 2.0F;
            case ANY, NONE -> 0.0F;
        };
    }

    /** Direct matrix port of GUIMachineMissileAssembly's rotating OBJ preview. */
    public static void renderGui(GuiGraphics graphics, int centerX, int centerY, BlockState state,
                                 ItemStack warhead, ItemStack fuselage, ItemStack fins, ItemStack thruster) {
        float height = height(warhead, fuselage, thruster);
        if (height <= 0.0F) {
            return;
        }
        PoseStack poseStack = graphics.pose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float scale = 144.0F / Math.max(height, 6.0F);
        poseStack.pushPose();
        poseStack.translate(centerX, centerY, 100.0F);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians((System.currentTimeMillis() / 10L) % 360L), 0.0F, -1.0F, 0.0F)));
        poseStack.translate(height * scale / 2.0F, 0.0F, 0.0F);
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(90.0F), 1.0F, 0.0F, 0.0F)));
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(-90.0F), 0.0F, 0.0F, 1.0F)));
        poseStack.scale(-1.0F, -1.0F, -1.0F);
        render(state, poseStack, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, warhead, fuselage, fins, thruster);
        buffers.endBatch();
        poseStack.popPose();
    }

    /**
     * Direct counterpart of {@code MissilePronter.prontRocket} in the old
     * orbit-rocket launch-pad GUI.  Keeping it here ensures the preview and
     * the world entity share the exact same stage hierarchy.
     */
    public static void renderGuiRideableRocket(GuiGraphics graphics, int centerX, int centerY,
                                               RideableRocketData rocket) {
        float height = (float) rocket.height();
        if (height <= 0.0F) return;
        PoseStack poseStack = graphics.pose();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        float scale = 86.0F / Math.max(height, 6.0F);
        poseStack.pushPose();
        poseStack.translate(centerX, centerY, 100.0F);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f(
                (float) Math.toRadians((System.currentTimeMillis() / 10L) % 360L),
                0.0F, -1.0F, 0.0F)));
        poseStack.translate(height * scale / 2.0F, 0.0F, 0.0F);
        poseStack.scale(scale, scale, scale);
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(90.0F), 1.0F, 0.0F, 0.0F)));
        poseStack.mulPose(new Quaternionf(new AxisAngle4f((float) Math.toRadians(-90.0F), 0.0F, 0.0F, 1.0F)));
        poseStack.scale(-1.0F, -1.0F, -1.0F);
        renderRideableRocket(Blocks.AIR.defaultBlockState(), poseStack, buffers,
                LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, rocket, false);
        buffers.endBatch();
        poseStack.popPose();
    }

    private static Geometry geometry(ItemStack stack) {
        if (stack.isEmpty()) {
            return Geometry.EMPTY;
        }
        return PARTS.getOrDefault(BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath(), Geometry.EMPTY);
    }

    private static void renderPart(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource,
                                   int packedLight, int packedOverlay, ItemStack stack) {
        if (!stack.isEmpty()) {
            String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            if (PARTS.containsKey(id)) {
                MachineModelRenderer.renderUnculled(MachineModelRenderer.model(model(id)), poseStack, bufferSource, state, packedLight, packedOverlay);
            }
        }
    }

    private static void renderPart(BlockState state, PoseStack poseStack, MultiBufferSource bufferSource,
                                   int packedLight, int packedOverlay, String id) {
        if (PARTS.containsKey(id)) {
            MachineModelRenderer.renderUnculled(MachineModelRenderer.model(model(id)), poseStack, bufferSource,
                    state, packedLight, packedOverlay);
        }
    }

    static ModelResourceLocation model(String id) {
        return ModelResourceLocation.standalone(ReinhardtsHBM.id("block/missile_parts/" + id));
    }

    private static void part(float height, float guiHeight, String... ids) {
        for (String id : ids) {
            PARTS.put(id, new Geometry(height, guiHeight));
        }
    }

    private record Geometry(float height, float guiHeight) {
        private static final Geometry EMPTY = new Geometry(0.0F, 0.0F);
    }
}
