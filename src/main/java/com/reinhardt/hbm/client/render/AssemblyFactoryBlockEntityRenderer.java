package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.AssemblyFactoryBlock;
import com.reinhardt.hbm.blockentity.AssemblyFactoryBlockEntity;
import com.reinhardt.hbm.recipe.AssemblyMachineRecipe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

import java.util.List;

public class AssemblyFactoryBlockEntityRenderer implements LongRangeBlockEntityRenderer<AssemblyFactoryBlockEntity> {
    private static final ResourceLocation SPARKS = ReinhardtsHBM.id("textures/models/machines/assembly_factory_sparks.png");
    private static final ModelResourceLocation BASE = MachineModelRenderer.standalone("block/machine_assembly_factory_base");
    private static final ModelResourceLocation FRAME = MachineModelRenderer.standalone("block/machine_assembly_factory_frame");
    private static final ModelResourceLocation SLIDER_1 = MachineModelRenderer.standalone("block/machine_assembly_factory_slider1");
    private static final ModelResourceLocation SLIDER_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_slider2");
    private static final ModelResourceLocation SLIDER_3 = MachineModelRenderer.standalone("block/machine_assembly_factory_slider3");
    private static final ModelResourceLocation SLIDER_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_slider4");
    private static final ModelResourceLocation ARM_LOWER_1 = MachineModelRenderer.standalone("block/machine_assembly_factory_armlower1");
    private static final ModelResourceLocation ARM_LOWER_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_armlower2");
    private static final ModelResourceLocation ARM_LOWER_3 = MachineModelRenderer.standalone("block/machine_assembly_factory_armlower3");
    private static final ModelResourceLocation ARM_LOWER_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_armlower4");
    private static final ModelResourceLocation ARM_UPPER_1 = MachineModelRenderer.standalone("block/machine_assembly_factory_armupper1");
    private static final ModelResourceLocation ARM_UPPER_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_armupper2");
    private static final ModelResourceLocation ARM_UPPER_3 = MachineModelRenderer.standalone("block/machine_assembly_factory_armupper3");
    private static final ModelResourceLocation ARM_UPPER_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_armupper4");
    private static final ModelResourceLocation HEAD_1 = MachineModelRenderer.standalone("block/machine_assembly_factory_head1");
    private static final ModelResourceLocation HEAD_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_head2");
    private static final ModelResourceLocation HEAD_3 = MachineModelRenderer.standalone("block/machine_assembly_factory_head3");
    private static final ModelResourceLocation HEAD_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_head4");
    private static final ModelResourceLocation STRIKER_1 = MachineModelRenderer.standalone("block/machine_assembly_factory_striker1");
    private static final ModelResourceLocation STRIKER_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_striker2");
    private static final ModelResourceLocation STRIKER_3 = MachineModelRenderer.standalone("block/machine_assembly_factory_striker3");
    private static final ModelResourceLocation STRIKER_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_striker4");
    private static final ModelResourceLocation BLADE_2 = MachineModelRenderer.standalone("block/machine_assembly_factory_blade2");
    private static final ModelResourceLocation BLADE_4 = MachineModelRenderer.standalone("block/machine_assembly_factory_blade4");
    private static final StaticMachineVboCache STATIC_MESHES = new StaticMachineVboCache();
    private static final AABB[] LOCAL_BOUNDS = buildAssemblyFactoryBounds();
    private final double[] arm1 = new double[5];
    private final double[] arm2 = new double[5];
    private final double[] arm3 = new double[5];
    private final double[] arm4 = new double[5];

    public AssemblyFactoryBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
        AssemblyFactoryBlockEntity.setClientRecipeIconsSnapshotUpdater(
                AssemblyFactoryBlockEntityRenderer::updateRecipeIconsSnapshot);
    }

    static void invalidateRecipeIconSnapshotsAfterBake() {
        AssemblyFactoryBlockEntity.setClientRecipeIconsSnapshotUpdater(
                AssemblyFactoryBlockEntityRenderer::updateRecipeIconsSnapshot);
    }

    static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(BASE);
        event.register(FRAME);
        event.register(SLIDER_1);
        event.register(SLIDER_2);
        event.register(SLIDER_3);
        event.register(SLIDER_4);
        event.register(ARM_LOWER_1);
        event.register(ARM_LOWER_2);
        event.register(ARM_LOWER_3);
        event.register(ARM_LOWER_4);
        event.register(ARM_UPPER_1);
        event.register(ARM_UPPER_2);
        event.register(ARM_UPPER_3);
        event.register(ARM_UPPER_4);
        event.register(HEAD_1);
        event.register(HEAD_2);
        event.register(HEAD_3);
        event.register(HEAD_4);
        event.register(STRIKER_1);
        event.register(STRIKER_2);
        event.register(STRIKER_3);
        event.register(STRIKER_4);
        event.register(BLADE_2);
        event.register(BLADE_4);
    }

    @Override
    public void render(AssemblyFactoryBlockEntity factory, float partialTick, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        factory.updateClientAnimation();
        AssemblyFactoryBlockEntity.RecipeIconsRenderSnapshot recipeIcons = factory.recipeIconsRenderSnapshot();
        BlockState state = recipeIcons.state();
        Direction facing = assemblyFactoryFacing(state);

        poseStack.pushPose();
        applyAssemblyFactoryTransform(poseStack, facing);

        STATIC_MESHES.render(BASE, poseStack, state, packedLight, packedOverlay);
        if (factory.clientFrame()) {
            STATIC_MESHES.render(FRAME, poseStack, state, packedLight, packedOverlay);
        }

        double slide1 = factory.clientSlider(0, partialTick);
        double slide2 = factory.clientSlider(1, partialTick);
        factory.writeClientArmPositions(0, false, partialTick, this.arm1);
        factory.writeClientArmPositions(0, true, partialTick, this.arm2);
        factory.writeClientArmPositions(1, false, partialTick, this.arm3);
        factory.writeClientArmPositions(1, true, partialTick, this.arm4);

        renderStrikerOne(slide1, this.arm1, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderSawTwo(slide1, this.arm2, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderStrikerThree(slide2, this.arm3, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderSawFour(slide2, this.arm4, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderRecipeIcons(factory, recipeIcons, poseStack, bufferSource, packedLight, packedOverlay);
        renderSparks(factory, partialTick, slide1, slide2, this.arm2, this.arm4, poseStack, bufferSource, packedOverlay);

        poseStack.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(AssemblyFactoryBlockEntity blockEntity) {
        AssemblyFactoryBlockEntity.RecipeIconsRenderSnapshot snapshot = blockEntity.recipeIconsRenderSnapshot();
        Direction facing = assemblyFactoryFacing(snapshot.state());
        /* Face-used base/frame vertices fix X/Z at +/-2.5 and the floor at 0.
         * Exhausting every legal Arm target-to-target 15-degree step (including
         * partial-tick interpolation), both travel extrema, and the full saw
         * spin finds the exact top at striker1 vertex (.9375,2.875,-.0625):
         * 3.248497897074759 at state (10,25,-15). */
        AABB machineBounds = LOCAL_BOUNDS[facing.ordinal()].move(blockEntity.getBlockPos());
        return machineBounds.minmax(snapshot.bounds());
    }

    private static void renderStrikerOne(double slide, double[] arm, PoseStack poseStack, MultiBufferSource bufferSource, BlockState state, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D - slide, 0.0D, 0.0D);
        renderPart(SLIDER_1, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderHingedArm(arm, -1.0F, -0.9375F, ARM_LOWER_1, ARM_UPPER_1, HEAD_1, STRIKER_1, null, poseStack, bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderSawTwo(double slide, double[] arm, PoseStack poseStack, MultiBufferSource bufferSource, BlockState state, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(-0.5D + slide, 0.0D, 0.0D);
        renderPart(SLIDER_2, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderHingedArm(arm, 1.0F, 0.9375F, ARM_LOWER_2, ARM_UPPER_2, HEAD_2, STRIKER_2, BLADE_2, poseStack, bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderStrikerThree(double slide, double[] arm, PoseStack poseStack, MultiBufferSource bufferSource, BlockState state, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(-0.5D + slide, 0.0D, 0.0D);
        renderPart(SLIDER_3, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderHingedArm(arm, 1.0F, 0.9375F, ARM_LOWER_3, ARM_UPPER_3, HEAD_3, STRIKER_3, null, poseStack, bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderSawFour(double slide, double[] arm, PoseStack poseStack, MultiBufferSource bufferSource, BlockState state, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D - slide, 0.0D, 0.0D);
        renderPart(SLIDER_4, poseStack, bufferSource, state, packedLight, packedOverlay);
        renderHingedArm(arm, -1.0F, -0.9375F, ARM_LOWER_4, ARM_UPPER_4, HEAD_4, STRIKER_4, BLADE_4, poseStack, bufferSource, state, packedLight, packedOverlay);
        poseStack.popPose();
    }

    private static void renderHingedArm(
            double[] arm,
            float sign,
            float zPivot,
            ModelResourceLocation lower,
            ModelResourceLocation upper,
            ModelResourceLocation head,
            ModelResourceLocation striker,
            ModelResourceLocation blade,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            BlockState state,
            int packedLight,
            int packedOverlay
    ) {
        poseStack.translate(0.0D, 1.625D, zPivot);
        poseStack.mulPose(Axis.XP.rotationDegrees((float) (sign * arm[0])));
        poseStack.translate(0.0D, -1.625D, -zPivot);
        renderPart(lower, poseStack, bufferSource, state, packedLight, packedOverlay);

        poseStack.translate(0.0D, 2.375D, zPivot);
        poseStack.mulPose(Axis.XP.rotationDegrees((float) (sign * arm[1])));
        poseStack.translate(0.0D, -2.375D, -zPivot);
        renderPart(upper, poseStack, bufferSource, state, packedLight, packedOverlay);

        float headPivot = zPivot > 0.0F ? 0.4375F : -0.4375F;
        poseStack.translate(0.0D, 2.375D, headPivot);
        poseStack.mulPose(Axis.XP.rotationDegrees((float) (sign * arm[2])));
        poseStack.translate(0.0D, -2.375D, -headPivot);
        renderPart(head, poseStack, bufferSource, state, packedLight, packedOverlay);

        poseStack.translate(0.0D, arm[3], 0.0D);
        renderPart(striker, poseStack, bufferSource, state, packedLight, packedOverlay);

        if (blade != null) {
            poseStack.translate(0.0D, 1.625D, zPivot > 0.0F ? 0.3125D : -0.3125D);
            poseStack.mulPose(Axis.XP.rotationDegrees((float) (-sign * arm[4])));
            poseStack.translate(0.0D, -1.625D, zPivot > 0.0F ? -0.3125D : 0.3125D);
            renderPart(blade, poseStack, bufferSource, state, packedLight, packedOverlay);
        }
    }

    private static void renderRecipeIcons(AssemblyFactoryBlockEntity factory,
                                          AssemblyFactoryBlockEntity.RecipeIconsRenderSnapshot snapshot,
                                          PoseStack poseStack, MultiBufferSource bufferSource,
                                          int packedLight, int packedOverlay) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = factory.getLevel();
        if (minecraft.player == null || level == null) {
            return;
        }
        double distance = minecraft.player.distanceToSqr(
                factory.getBlockPos().getX() + 0.5D,
                factory.getBlockPos().getY() + 1.0D,
                factory.getBlockPos().getZ() + 0.5D
        );
        if (distance >= 35.0D * 35.0D) {
            return;
        }

        for (int module = 0; module < AssemblyFactoryBlockEntity.MODULE_COUNT; module++) {
            AssemblyFactoryBlockEntity.RecipeIcon icon = snapshot.icons().get(module);
            ItemStack stack = icon.renderedItem();
            if (stack.isEmpty() || !(icon.modelToken() instanceof net.minecraft.client.resources.model.BakedModel model)) {
                continue;
            }

            poseStack.pushPose();
            poseStack.translate(1.5D - module, 1.0625D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-90.0F));
            // RenderAssemblyFactory applied a 1.25x outer scale before the
            // old in-frame item renderer supplied its item-type scale.
            poseStack.scale(1.25F, 1.25F, 1.25F);
            LegacyItemFrameScale.apply(stack, model, poseStack);
            minecraft.getItemRenderer().render(stack, ItemDisplayContext.FIXED, false,
                    poseStack, bufferSource, packedLight, packedOverlay, model);
            poseStack.popPose();
        }
    }

    /** Main-thread model capture; SectionCompiler consumes only the immutable snapshot. */
    private static void updateRecipeIconsSnapshot(AssemblyFactoryBlockEntity factory) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread()) {
            minecraft.execute(factory::refreshClientRecipeIconsSnapshot);
            return;
        }
        Level level = factory.getLevel();
        if (level == null) {
            return;
        }

        List<ItemStack> sources = new java.util.ArrayList<>(AssemblyFactoryBlockEntity.MODULE_COUNT);
        for (int module = 0; module < AssemblyFactoryBlockEntity.MODULE_COUNT; module++) {
            RecipeHolder<AssemblyMachineRecipe> holder = factory.selectedRecipe(module, level).orElse(null);
            sources.add(holder == null ? ItemStack.EMPTY : holder.value().result().copyWithCount(1));
        }
        BlockState state = factory.getBlockState();
        long generation = com.reinhardt.hbm.recipe.MachineRecipeCache.generation();
        long revision = AssemblyFactoryBlockEntity.clientRecipeIconsSnapshotRevision();
        AssemblyFactoryBlockEntity.RecipeIconsRenderSnapshot previous = factory.recipeIconsRenderSnapshot();
        boolean sameGeometry = previous.revision() == revision
                && previous.recipeGeneration() == generation
                && previous.state() == state;
        for (int module = 0; sameGeometry && module < sources.size(); module++) {
            sameGeometry = ItemStack.isSameItemSameComponents(
                    previous.icons().get(module).sourceItem(), sources.get(module));
        }
        if (sameGeometry) {
            factory.publishClientRecipeIconsSnapshot(previous);
            return;
        }

        Direction facing = assemblyFactoryFacing(state);
        List<AssemblyFactoryBlockEntity.RecipeIcon> icons = new java.util.ArrayList<>(
                AssemblyFactoryBlockEntity.MODULE_COUNT);
        AABB iconBounds = null;
        for (int module = 0; module < AssemblyFactoryBlockEntity.MODULE_COUNT; module++) {
            PoseStack itemPose = new PoseStack();
            applyAssemblyFactoryTransform(itemPose, facing);
            itemPose.translate(1.5F - module, 1.0625F, 0.0F);
            itemPose.mulPose(Axis.YP.rotationDegrees(90.0F));
            itemPose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            itemPose.mulPose(Axis.ZP.rotationDegrees(-90.0F));
            itemPose.scale(0.85F, 0.85F, 0.85F);
            BakedItemGeometrySnapshot.Result geometry = BakedItemGeometrySnapshot.build(
                    sources.get(module), itemPose, factory.getBlockPos(), level);
            icons.add(new AssemblyFactoryBlockEntity.RecipeIcon(
                    geometry.sourceItem(), geometry.renderedItem(), geometry.modelToken()));
            if (!geometry.renderedItem().isEmpty()) {
                iconBounds = iconBounds == null ? geometry.bounds() : iconBounds.minmax(geometry.bounds());
            }
        }
        if (iconBounds == null) {
            double x = factory.getBlockPos().getX();
            double y = factory.getBlockPos().getY();
            double z = factory.getBlockPos().getZ();
            iconBounds = new AABB(x, y, z, x, y, z);
        }
        factory.publishClientRecipeIconsSnapshot(new AssemblyFactoryBlockEntity.RecipeIconsRenderSnapshot(
                state, icons, iconBounds, generation, revision));
    }

    private static void renderSparks(
            AssemblyFactoryBlockEntity factory,
            float partialTick,
            double slide1,
            double slide2,
            double[] arm2,
            double[] arm4,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedOverlay
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = factory.getLevel();
        if (minecraft.player == null || level == null) {
            return;
        }
        double distance = minecraft.player.distanceToSqr(
                factory.getBlockPos().getX() + 0.5D,
                factory.getBlockPos().getY() + 1.0D,
                factory.getBlockPos().getZ() + 0.5D
        );
        if (distance >= 35.0D * 35.0D) {
            return;
        }

        double uMin = ((level.getGameTime() / 10.0D) + partialTick) % 1.0D;
        double uMax = uMin + 1.0D;
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.entityTranslucent(SPARKS));
        if (arm2[3] <= -0.375D) {
            poseStack.pushPose();
            poseStack.translate(0.5D + slide1, 1.0625D, -arm2[2] / 45.0D);
            drawSparkBeam(poseStack, consumer, packedOverlay, 1.0D, uMin, uMax);
            poseStack.popPose();
        }
        if (arm4[3] <= -0.375D) {
            poseStack.pushPose();
            poseStack.translate(-0.5D - slide2, 1.0625D, arm4[2] / 45.0D);
            drawSparkBeam(poseStack, consumer, packedOverlay, -1.0D, uMin, uMax);
            poseStack.popPose();
        }
    }

    private static void drawSparkBeam(PoseStack poseStack, VertexConsumer consumer, int packedOverlay, double zSign, double uMin, double uMax) {
        PoseStack.Pose pose = poseStack.last();
        double wide = 0.1875D;
        double narrow = 0.0D;
        double length = 1.25D * zSign;
        double epsilon = 0.01D;
        sparkVertex(consumer, pose, -epsilon, -wide, length, uMin + 0.5D, 0.0D, 0);
        sparkVertex(consumer, pose, -epsilon, wide, length, uMin + 0.5D, 1.0D, 0);
        sparkVertex(consumer, pose, -epsilon, narrow, 0.0D, uMax + 0.5D, 1.0D, 255);
        sparkVertex(consumer, pose, -epsilon, -narrow, 0.0D, uMax + 0.5D, 0.0D, 255);

        sparkVertex(consumer, pose, epsilon, -wide, length, uMin, 1.0D, 0);
        sparkVertex(consumer, pose, epsilon, wide, length, uMin, 0.0D, 0);
        sparkVertex(consumer, pose, epsilon, narrow, 0.0D, uMax, 0.0D, 255);
        sparkVertex(consumer, pose, epsilon, -narrow, 0.0D, uMax, 1.0D, 255);
    }

    private static void sparkVertex(VertexConsumer consumer, PoseStack.Pose pose, double x, double y, double z, double u, double v, int alpha) {
        consumer.addVertex(pose, (float) x, (float) y, (float) z)
                .setColor(255, 255, 255, alpha)
                .setUv((float) u, (float) v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }

    private static void renderPart(ModelResourceLocation model, PoseStack poseStack, MultiBufferSource bufferSource, BlockState state, int packedLight, int packedOverlay) {
        STATIC_MESHES.render(model, poseStack, state, packedLight, packedOverlay);
    }

    private static AABB[] buildAssemblyFactoryBounds() {
        AABB[] bounds = new AABB[Direction.values().length];
        for (Direction facing : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            PoseStack poseStack = new PoseStack();
            applyAssemblyFactoryTransform(poseStack, facing);
            bounds[facing.ordinal()] = RenderBounds.transformedBox(
                    net.minecraft.core.BlockPos.ZERO, poseStack,
                    -2.5F, 0.0F, -2.5F, 2.5F, 3.248498F, 2.5F);
        }
        return bounds;
    }

    private static void applyAssemblyFactoryTransform(PoseStack poseStack, Direction facing) {
        poseStack.translate(0.5F, 0.0F, 0.5F);
        switch (facing) {
            case NORTH -> poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(90.0F));
            case SOUTH -> poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(270.0F));
            case WEST -> poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
            case EAST -> { }
            case UP, DOWN -> throw new IllegalArgumentException("Assembly factory facing must be horizontal: " + facing);
        }
    }

    private static Direction assemblyFactoryFacing(BlockState state) {
        if (!state.hasProperty(AssemblyFactoryBlock.FACING)) {
            throw new IllegalStateException("Assembly factory state is missing its owned facing property: " + state);
        }
        return state.getValue(AssemblyFactoryBlock.FACING);
    }
}
