package com.reinhardt.hbm.integration.jade;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.block.ConcreteColoredBlock;
import com.reinhardt.hbm.block.MachineDummyBlock;
import com.reinhardt.hbm.block.PileMk2DeviceBlock;
import com.reinhardt.hbm.block.RadioTorchBlock;
import com.reinhardt.hbm.blockentity.MachineDummyBlockEntity;
import com.reinhardt.hbm.blockentity.PileControlBlockEntity;
import com.reinhardt.hbm.blockentity.PileLoaderBlockEntity;
import com.reinhardt.hbm.blockentity.PileMk2CoreBlockEntity;
import com.reinhardt.hbm.blockentity.PileVentBlockEntity;
import com.reinhardt.hbm.blockentity.RadioTorchBlockEntity;
import com.reinhardt.hbm.item.ConcreteColoredBlockItem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

@WailaPlugin
public final class HbmJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(MachineDummyProvider.INSTANCE, MachineDummyBlock.class);
        registration.registerBlockComponent(ConcreteVariantProvider.INSTANCE, ConcreteColoredBlock.class);
        registration.registerBlockComponent(PileDeviceProvider.INSTANCE, PileMk2DeviceBlock.class);
        registration.registerBlockComponent(RttyRelayProvider.INSTANCE, RadioTorchBlock.class);
    }

    private enum ConcreteVariantProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            BlockState state = accessor.getBlockState();
            if (!(state.getBlock().asItem() instanceof ConcreteColoredBlockItem item)
                    || !state.hasProperty(ConcreteColoredBlock.META)) {
                return;
            }

            tooltip.replace(JadeIds.CORE_OBJECT_NAME, item.variantName(state.getValue(ConcreteColoredBlock.META)));
        }

        @Override
        public ResourceLocation getUid() {
            return ReinhardtsHBM.id("jade_concrete_variant");
        }

        @Override
        public int getDefaultPriority() {
            return -10_090;
        }

        @Override
        public boolean isRequired() {
            return true;
        }
    }

    private enum MachineDummyProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof MachineDummyBlockEntity dummy)) {
                return;
            }

            BlockEntity core = dummy.core();
            if (core == null) {
                return;
            }

            BlockState coreState = accessor.getLevel().getBlockState(core.getBlockPos());
            if (coreState.isAir()) {
                return;
            }

            // Jade already renders the core object name and all storage components.
            // Replace only that name so dummy blocks identify the actual machine.
            tooltip.replace(JadeIds.CORE_OBJECT_NAME, coreState.getBlock().getName());
        }

        @Override
        public ResourceLocation getUid() {
            return ReinhardtsHBM.id("jade_machine_dummy");
        }

        @Override
        public int getDefaultPriority() {
            return -10_090;
        }

        @Override
        public boolean isRequired() {
            return true;
        }
    }

    /** Restores the old ILookOverlay readout for Chicago Pile devices. */
    private enum PileDeviceProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlockEntity() instanceof PileLoaderBlockEntity loader) {
                if (loader.channelNumber() >= 0) {
                    tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.channel",
                            loader.channelNumber() + 1).withStyle(ChatFormatting.GRAY));
                }
                tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.temperature",
                        Math.round(loader.channelTemperature()), PileMk2CoreBlockEntity.MAX_HEAT)
                        .withStyle(ChatFormatting.GRAY));

                ItemStack staged = loader.loadingStack();
                if (!staged.isEmpty()) {
                    tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.staged",
                            staged.getHoverName()).withStyle(ChatFormatting.YELLOW));
                }
                if (loader.isLoading()) {
                    tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.loading")
                            .withStyle(ChatFormatting.YELLOW));
                }

                ItemStack channelStack = loader.channelStack();
                if (!channelStack.isEmpty()) {
                    tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.last_rod",
                            channelStack.getHoverName()).withStyle(ChatFormatting.GRAY));
                    if (loader.channelDepletion() > 0.0D) {
                        tooltip.add(Component.translatable("jade.reinhardtshbm.pile_loader.depletion",
                                Math.round(loader.channelDepletion())).withStyle(ChatFormatting.GRAY));
                    }
                }
            } else if (accessor.getBlockEntity() instanceof PileControlBlockEntity control) {
                tooltip.add(Component.translatable("jade.reinhardtshbm.pile_control.insertion",
                        Math.round(control.level() * 100.0D)).withStyle(ChatFormatting.GRAY));
            } else if (accessor.getBlockEntity() instanceof PileVentBlockEntity vent) {
                if (vent.channelNumber() >= 0) {
                    tooltip.add(Component.translatable("jade.reinhardtshbm.pile_vent.channel",
                            vent.channelNumber() + 1).withStyle(ChatFormatting.GRAY));
                }
                tooltip.add(Component.translatable(vent.active()
                        ? "jade.reinhardtshbm.pile_vent.active"
                        : "jade.reinhardtshbm.pile_vent.idle").withStyle(
                        vent.active() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return ReinhardtsHBM.id("jade_chicago_pile");
        }

        @Override
        public int getDefaultPriority() {
            return -10_090;
        }

        @Override
        public boolean isRequired() {
            return true;
        }
    }

    private enum RttyRelayProvider implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (!(accessor.getBlockEntity() instanceof RadioTorchBlockEntity relay)
                    || relay.kind() != RadioTorchBlock.Kind.RELAY) {
                return;
            }

            if (!relay.relayChannel().isEmpty()) {
                tooltip.add(Component.translatable("jade.reinhardtshbm.rtty_relay.frequency",
                        relay.relayChannel()).withStyle(ChatFormatting.AQUA));
            }
            tooltip.add(Component.translatable("jade.reinhardtshbm.rtty_relay.signal",
                    relay.relayLastState()).withStyle(ChatFormatting.RED));
        }

        @Override
        public ResourceLocation getUid() {
            return ReinhardtsHBM.id("jade_rtty_relay");
        }

        @Override
        public int getDefaultPriority() {
            return -10_090;
        }

        @Override
        public boolean isRequired() {
            return true;
        }
    }
}
