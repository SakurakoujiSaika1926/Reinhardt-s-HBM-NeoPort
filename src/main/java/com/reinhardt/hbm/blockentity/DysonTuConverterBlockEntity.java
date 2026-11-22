package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.dyson.DysonEnergyConverter;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import net.minecraft.core.BlockPos;import net.minecraft.core.HolderLookup;import net.minecraft.nbt.CompoundTag;import net.minecraft.world.level.Level;import net.minecraft.world.level.block.entity.BlockEntity;import net.minecraft.world.level.block.state.BlockState;

/** TileEntityDysonConverterTU: beam-only input, integer heat store. */
public final class DysonTuConverterBlockEntity extends BlockEntity implements DysonEnergyConverter,HeatSourceBlockEntity {
    private int heatEnergy;
    public DysonTuConverterBlockEntity(BlockPos pos,BlockState state){super(HbmBlockEntities.DYSON_CONVERTER_TU.get(),pos,state);} public static void tick(Level level,BlockPos pos,BlockState state,DysonTuConverterBlockEntity entity){}
    @Override public boolean provideDysonEnergy(int x,int y,int z,long energy){BlockPos intake=worldPosition.relative(getBlockState().getValue(LargeMachineBlock.FACING),6).above();if(x!=intake.getX()||y!=intake.getY()||z!=intake.getZ())return false;heatEnergy=energy>Integer.MAX_VALUE?Integer.MAX_VALUE:(int)Math.min(Integer.MAX_VALUE,(long)heatEnergy+energy);setChanged();return true;} @Override public long maximumDysonEnergy(){return Integer.MAX_VALUE;} @Override public int getHeatStored(){return heatEnergy;} @Override public void useHeat(int amount){heatEnergy=Math.max(0,heatEnergy-amount);setChanged();}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider regs){super.saveAdditional(tag,regs);tag.putInt("heatEnergy",heatEnergy);}@Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider regs){super.loadAdditional(tag,regs);heatEnergy=tag.getInt("heatEnergy");}
}
