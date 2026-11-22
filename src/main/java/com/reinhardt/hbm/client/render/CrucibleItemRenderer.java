package com.reinhardt.hbm.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.item.LegacyCrucibleItem;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.Util;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/** 1.7.10 ItemRenderCrucible transforms, split into the original OBJ parts. */
@EventBusSubscriber(modid = ReinhardtsHBM.MOD_ID, value = Dist.CLIENT)
public final class CrucibleItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ModelResourceLocation HILT = MachineModelRenderer.standalone("weapons/crucible_hilt");
    private static final ModelResourceLocation GUARD_LEFT = MachineModelRenderer.standalone("weapons/crucible_guard_left");
    private static final ModelResourceLocation GUARD_RIGHT = MachineModelRenderer.standalone("weapons/crucible_guard_right");
    private static final ModelResourceLocation BLADE = MachineModelRenderer.standalone("weapons/crucible_blade");
    private static final FirstPersonAnimation FIRST_PERSON_ANIMATION = new FirstPersonAnimation();

    public CrucibleItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        event.register(HILT);
        event.register(GUARD_LEFT);
        event.register(GUARD_RIGHT);
        event.register(BLADE);
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        // First person is intercepted before ItemInHandRenderer applies its
        // 1.21 transform chain.  Rendering it here would already include that
        // chain plus ItemRenderer's (-0.5, -0.5, -0.5) model centering pass.
        if (context.firstPerson()) {
            return;
        }
        poseStack.pushPose();
        boolean charged = LegacyCrucibleItem.isCharged(stack);
        boolean fullBrightBlade = switch (context) {
            case GUI -> {
                restoreLegacyNonFirstPersonOrigin(poseStack);
                // ItemRenderCrucible#INVENTORY translates in model-space
                // coordinates, where +Y is up.  The old icon origin is at
                // (0, 0); BEWLR's is centered, so convert (2, 14) by
                // subtracting the 8-pixel center on both axes.  Keep the Y
                // sign: treating it as screen-space Y-down placed the whole
                // sword below the slot.
                poseStack.translate(-6.0F / 16.0F, 6.0F / 16.0F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(-135.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                poseStack.scale(1.5F / 16.0F, 1.5F / 16.0F, 1.5F / 16.0F);
                yield false;
            }
            case GROUND -> {
                restoreLegacyNonFirstPersonOrigin(poseStack);
                // ItemRenderCrucible#ENTITY, then its intentional fall-through
                // into EQUIPPED.
                poseStack.translate(-0.75F, 0.6F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(-45.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(45.0F));
                poseStack.translate(0.75F, -0.4F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                poseStack.scale(0.15F, 0.15F, 0.15F);
                yield true;
            }
            case THIRD_PERSON_LEFT_HAND, THIRD_PERSON_RIGHT_HAND -> {
                restoreLegacyNonFirstPersonOrigin(poseStack);
                // ForgeHooksClient#renderEquippedItem wrapped every old
                // EQUIPPED custom renderer in this shared transform before
                // dispatching ItemRenderCrucible#EQUIPPED.
                float hand = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? -1.0F : 1.0F;
                applyLegacyEquippedBaseTransform(poseStack, hand);
                poseStack.mulPose(Axis.ZP.rotationDegrees(hand * 45.0F));
                poseStack.translate(hand * 0.75F, -0.4F, 0.0F);
                poseStack.mulPose(Axis.YP.rotationDegrees(hand * 90.0F));
                poseStack.scale(0.15F, 0.15F, 0.15F);
                yield true;
            }
            case FIRST_PERSON_LEFT_HAND, FIRST_PERSON_RIGHT_HAND, NONE, HEAD, FIXED -> throw new IllegalArgumentException(
                    "ItemRenderCrucible had no 1.7.10 ItemRenderType for " + context);
        };

        render(HILT, poseStack, bufferSource, packedLight, packedOverlay);
        renderGuard(GUARD_LEFT, poseStack, bufferSource, packedLight, packedOverlay, charged, true);
        renderGuard(GUARD_RIGHT, poseStack, bufferSource, packedLight, packedOverlay, charged, false);
        if (charged) {
            poseStack.pushPose();
            poseStack.translate(0.005F, 0.0F, 0.0F);
            if (fullBrightBlade) {
                MachineModelRenderer.renderUnculledFullBright(MachineModelRenderer.model(BLADE), poseStack, bufferSource,
                        Blocks.IRON_BLOCK.defaultBlockState(), packedOverlay);
            } else {
                render(BLADE, poseStack, bufferSource, packedLight, packedOverlay);
            }
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * Bypasses the modern first-person item transform entirely.  The event is
     * posted before {@code ItemInHandRenderer#renderArmWithItem}; cancelling it
     * lets this method reproduce the complete 1.7.10 chain in its original
     * order, including the outer Y45 / 0.4 transforms that were previously
     * missing.  No BEWLR centering correction or generic position offset is
     * applied on this path.
     */
    @SubscribeEvent
    public static void renderLegacyFirstPerson(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        boolean mainHand = event.getHand() == InteractionHand.MAIN_HAND;

        ItemStack heldStack = event.getItemStack();
        if (!(heldStack.getItem() instanceof LegacyCrucibleItem)) {
            if (mainHand) {
                FIRST_PERSON_ANIMATION.mainHandCrucible = false;
                FIRST_PERSON_ANIMATION.lastSwingProgress = 0.0F;
                FIRST_PERSON_ANIMATION.equipStartedAt = 0L;
                FIRST_PERSON_ANIMATION.swingStartedAt = 0L;
            }
            return;
        }

        long now = Util.getMillis();
        boolean charged = LegacyCrucibleItem.isCharged(heldStack);
        if (mainHand && !FIRST_PERSON_ANIMATION.mainHandCrucible) {
            FIRST_PERSON_ANIMATION.mainHandCrucible = true;
            FIRST_PERSON_ANIMATION.equipStartedAt = charged ? now : 0L;
            if (charged) {
                playPlayerSound(player, HbmSoundEvents.WEAPON_CRUCIBLE_DEPLOY.get(), 1.0F);
            }
        }

        float swingProgress = event.getSwingProgress();
        boolean swingStarted = mainHand && charged && swingProgress > 0.02F
                && (FIRST_PERSON_ANIMATION.lastSwingProgress <= 0.02F
                || FIRST_PERSON_ANIMATION.lastSwingProgress - swingProgress > 0.5F);
        if (swingStarted) {
            FIRST_PERSON_ANIMATION.swingStartedAt = now;
            FIRST_PERSON_ANIMATION.swingOffset = player.getRandom().nextInt(80) - 20;
            float pitch = 0.8F + player.getRandom().nextFloat() * 0.2F;
            playPlayerSound(player, HbmSoundEvents.WEAPON_CRUCIBLE_SWING.get(), pitch);
        }
        if (mainHand) {
            FIRST_PERSON_ANIMATION.lastSwingProgress = swingProgress;
        }

        event.setCanceled(true);
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND
                ? player.getMainArm() : player.getMainArm().getOpposite();
        float hand = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();

        // ItemRenderer#renderItemInFirstPerson (1.7.10), normal-use branch.
        float swing = event.getSwingProgress();
        float swingRoot = Mth.sqrt(swing);
        float swingSin = Mth.sin(swing * (float) Math.PI);
        float swingRootSin = Mth.sin(swingRoot * (float) Math.PI);
        poseStack.translate(hand * -swingRootSin * 0.4F,
                Mth.sin(swingRoot * (float) (Math.PI * 2.0D)) * 0.2F,
                -swingSin * 0.2F);

        // In modern RenderHandEvent, equipProgress is the inverse of the
        // legacy equippedProgress value.  Expressing the old formula directly
        // keeps the original switch-in/switch-out motion intact.
        float legacyEquippedProgress = 1.0F - event.getEquipProgress();
        poseStack.translate(hand * 0.56F, -0.52F - (1.0F - legacyEquippedProgress) * 0.6F, -0.72F);
        poseStack.mulPose(Axis.YP.rotationDegrees(hand * 45.0F));
        float swingSquaredSin = Mth.sin(swing * swing * (float) Math.PI);
        poseStack.mulPose(Axis.ZP.rotationDegrees(hand * -swingSquaredSin * 20.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(hand * -swingRootSin * 20.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(-swingRootSin * 80.0F));
        poseStack.scale(0.4F, 0.4F, 0.4F);

        // ForgeHooksClient#renderEquippedItem's non-block renderer branch,
        // followed by ItemRenderCrucible#EQUIPPED_FIRST_PERSON.
        applyLegacyEquippedBaseTransform(poseStack, hand);
        poseStack.translate(hand * 1.5F, -0.3F, 0.0F);
        poseStack.scale(0.3F, 0.3F, 0.3F);
        poseStack.mulPose(Axis.ZP.rotationDegrees(hand * 45.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(hand * 90.0F));

        float guardAngle = charged ? 0.0F : 90.0F;
        if (mainHand && charged && FIRST_PERSON_ANIMATION.equipStartedAt > 0L) {
            float equipProgress = Mth.clamp((now - FIRST_PERSON_ANIMATION.equipStartedAt) / 800.0F, 0.0F, 1.0F);
            guardAngle = Mth.lerp(equipProgress, 90.0F, 0.0F);
            if (equipProgress >= 1.0F) {
                FIRST_PERSON_ANIMATION.equipStartedAt = 0L;
            }
        }
        if (mainHand) {
            applyLegacySwingAnimation(poseStack, hand, now);
        }
        render(HILT, poseStack, event.getMultiBufferSource(), event.getPackedLight(), 0);
        renderGuard(GUARD_LEFT, poseStack, event.getMultiBufferSource(), event.getPackedLight(), 0, guardAngle, true);
        renderGuard(GUARD_RIGHT, poseStack, event.getMultiBufferSource(), event.getPackedLight(), 0, guardAngle, false);
        if (charged && legacyEquippedProgress >= 0.999F) {
            poseStack.pushPose();
            poseStack.translate(0.005F, 0.0F, 0.0F);
            MachineModelRenderer.renderUnculledFullBright(MachineModelRenderer.model(BLADE), poseStack,
                    event.getMultiBufferSource(), Blocks.IRON_BLOCK.defaultBlockState(), 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * ItemRenderer applies this only on its modern non-first-person path.  It
     * is deliberately invoked per legacy context above instead of being a
     * renderer-wide offset.
     */
    private static void restoreLegacyNonFirstPersonOrigin(PoseStack poseStack) {
        poseStack.translate(0.5F, 0.5F, 0.5F);
    }

    /** Literal non-block custom-renderer branch of 1.7.10 ForgeHooksClient#renderEquippedItem. */
    private static void applyLegacyEquippedBaseTransform(PoseStack poseStack, float hand) {
        poseStack.translate(0.0F, -0.3F, 0.0F);
        poseStack.scale(1.5F, 1.5F, 1.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(hand * 50.0F));
        poseStack.mulPose(Axis.ZP.rotationDegrees(hand * -25.0F));
        poseStack.translate(hand * -0.9375F, -0.0625F, 0.0F);
    }

    private static void renderGuard(ModelResourceLocation model, PoseStack poseStack, MultiBufferSource bufferSource,
                                    int packedLight, int packedOverlay, boolean charged, boolean left) {
        renderGuard(model, poseStack, bufferSource, packedLight, packedOverlay, charged ? 0.0F : 90.0F, left);
    }

    private static void renderGuard(ModelResourceLocation model, PoseStack poseStack, MultiBufferSource bufferSource,
                                    int packedLight, int packedOverlay, float angle, boolean left) {
        poseStack.pushPose();
        if (left) {
            poseStack.translate(0.0F, 3.0F, 0.5F);
            poseStack.mulPose(Axis.XN.rotationDegrees(angle));
            poseStack.translate(0.0F, -3.0F, -0.5F);
        } else {
            poseStack.translate(0.0F, 3.0F, -0.5F);
            poseStack.mulPose(Axis.XP.rotationDegrees(angle));
            poseStack.translate(0.0F, -3.0F, 0.5F);
        }
        render(model, poseStack, bufferSource, packedLight, packedOverlay);
        poseStack.popPose();
    }

    /** Legacy ItemCrucible EQUIP/SWING ToolAnimation keyframes in milliseconds. */
    private static void applyLegacySwingAnimation(PoseStack poseStack, float hand, long now) {
        long startedAt = FIRST_PERSON_ANIMATION.swingStartedAt;
        if (startedAt <= 0L) {
            return;
        }
        long elapsed = now - startedAt;
        if (elapsed < 0L || elapsed >= 650L) {
            if (elapsed >= 650L) {
                FIRST_PERSON_ANIMATION.swingStartedAt = 0L;
            }
            return;
        }

        float offset = FIRST_PERSON_ANIMATION.swingOffset;
        float rotationX;
        float rotationY;
        float rotationZ;
        float translationX;
        if (elapsed < 75L) {
            float progress = elapsed / 75.0F;
            rotationX = Mth.lerp(progress, 0.0F, 90.0F - offset);
            rotationY = Mth.lerp(progress, 0.0F, 90.0F - offset);
            rotationZ = Mth.lerp(progress, 0.0F, 35.0F);
            translationX = Mth.lerp(progress, 0.0F, -3.0F);
        } else if (elapsed < 150L) {
            float progress = (elapsed - 75L) / 75.0F;
            rotationX = Mth.lerp(progress, 90.0F - offset, 90.0F + offset);
            rotationY = 90.0F - offset;
            rotationZ = Mth.lerp(progress, 35.0F, -45.0F);
            translationX = Mth.lerp(progress, -3.0F, 8.0F);
        } else {
            float progress = (elapsed - 150L) / 500.0F;
            rotationX = Mth.lerp(progress, 90.0F + offset, 0.0F);
            rotationY = Mth.lerp(progress, 90.0F - offset, 0.0F);
            rotationZ = Mth.lerp(progress, -45.0F, 0.0F);
            translationX = Mth.lerp(progress, 8.0F, 0.0F);
        }

        poseStack.translate(hand * translationX / 16.0F, 0.0F, 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(hand * rotationX));
        poseStack.mulPose(Axis.YP.rotationDegrees(hand * rotationY));
        poseStack.mulPose(Axis.ZP.rotationDegrees(hand * rotationZ));
    }

    private static void playPlayerSound(LocalPlayer player, SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                sound,
                SoundSource.PLAYERS,
                1.0F,
                pitch,
                player.getRandom(),
                player.getX(),
                player.getY(),
                player.getZ()
        ));
    }

    private static final class FirstPersonAnimation {
        private boolean mainHandCrucible;
        private float lastSwingProgress;
        private long equipStartedAt;
        private long swingStartedAt;
        private int swingOffset;
    }

    private static void render(ModelResourceLocation model, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight, int packedOverlay) {
        MachineModelRenderer.renderUnculled(MachineModelRenderer.model(model), poseStack, bufferSource,
                Blocks.IRON_BLOCK.defaultBlockState(), packedLight, packedOverlay);
    }
}
