package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class BedrockOreBlockEntity extends BlockEntity {
    private ItemStack resource = ItemStack.EMPTY;
    private HbmFluidStack acidRequirement = HbmFluidStack.EMPTY;
    private int tier;
    private int color;
    private int shape;

    public BedrockOreBlockEntity(BlockPos pos, BlockState blockState) {
        super(HbmBlockEntities.BEDROCK_ORE.get(), pos, blockState);
    }

    public ItemStack resource() {
        return this.resource;
    }

    public HbmFluidStack acidRequirement() {
        return this.acidRequirement;
    }

    public int tier() {
        return this.tier;
    }

    public int color() {
        return this.color;
    }

    public int shape() {
        return this.shape;
    }

    public void configure(ItemStack resource, HbmFluidStack acidRequirement, int color, int tier, int shape) {
        this.resource = resource == null ? ItemStack.EMPTY : resource.copy();
        this.acidRequirement = acidRequirement == null ? HbmFluidStack.EMPTY : acidRequirement;
        this.color = color;
        this.tier = tier;
        this.shape = Math.floorMod(shape, 10);
        setChanged();
    }

    public void setResource(ItemStack resource) {
        configure(resource, this.acidRequirement, this.color, this.tier, this.shape + 1);
    }

    public void setAcidRequirement(HbmFluidStack acidRequirement) {
        configure(this.resource, acidRequirement, this.color, this.tier, this.shape);
    }

    public void setTier(int tier) {
        configure(this.resource, this.acidRequirement, this.color, tier, this.shape);
    }

    public Component statusLine() {
        Component fluid = this.acidRequirement.isEmpty()
                ? Component.translatable("message.reinhardtshbm.bedrock_ore.no_fluid")
                : Component.translatable(
                        "message.reinhardtshbm.bedrock_ore.fluid_requirement",
                        this.acidRequirement.amount(),
                        Component.translatable(this.acidRequirement.type().translationKey())
                );
        Component resourceName = this.resource.isEmpty()
                ? Component.translatable("message.reinhardtshbm.bedrock_ore.unconfigured")
                : this.resource.getHoverName();
        return Component.translatable("message.reinhardtshbm.bedrock_ore.status", resourceName, this.tier, fluid);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Resource", this.resource.saveOptional(registries));
        tag.put("Acid", this.acidRequirement.save());
        tag.putInt("Tier", this.tier);
        tag.putInt("Color", this.color);
        tag.putInt("Shape", this.shape);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.resource = ItemStack.parseOptional(registries, tag.getCompound("Resource"));
        if (this.resource.isEmpty()) {
            // The 1.7.10 tile entity resolves a missing/invalid resource to iron powder on load.
            this.resource = new ItemStack(BuiltInRegistries.ITEM.get(ReinhardtsHBM.id("powder_iron")));
        }
        this.acidRequirement = HbmFluidStack.load(tag.getCompound("Acid"));
        this.tier = tag.getInt("Tier");
        this.color = tag.getInt("Color");
        this.shape = Math.floorMod(tag.getInt("Shape"), 10);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
