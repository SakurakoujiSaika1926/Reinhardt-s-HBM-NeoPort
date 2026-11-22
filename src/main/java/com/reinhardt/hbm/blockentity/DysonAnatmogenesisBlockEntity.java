package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.client.DysonClientEffects;
import com.reinhardt.hbm.dyson.DysonEnergyConverter;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialEnvironmentSavedData;
import net.minecraft.core.BlockPos;import net.minecraft.core.HolderLookup;import net.minecraft.nbt.CompoundTag;import net.minecraft.network.protocol.Packet;import net.minecraft.network.protocol.game.ClientGamePacketListener;import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;import net.minecraft.server.level.ServerLevel;import net.minecraft.world.level.Level;import net.minecraft.world.level.block.Block;import net.minecraft.world.level.block.entity.BlockEntity;import net.minecraft.world.level.block.state.BlockState;import org.jetbrains.annotations.Nullable;

/** Survival atmosphere editor powered by the Dyson beam. */
public final class DysonAnatmogenesisBlockEntity extends BlockEntity implements DysonEnergyConverter {
    private static final long HE_TO_MB=28_800_000L; private HbmFluidDefinition fluid=HbmFluids.byName("oxygen").orElse(HbmFluids.none());private boolean emitting=true;private long gasProduced;private boolean converting;
    public DysonAnatmogenesisBlockEntity(BlockPos pos,BlockState state){super(HbmBlockEntities.DYSON_CONVERTER_ANATMOGENESIS.get(),pos,state);}public static void tick(Level level,BlockPos pos,BlockState state,DysonAnatmogenesisBlockEntity entity){if(level instanceof ServerLevel server)entity.tickServer(server);else DysonClientEffects.tickAnatmogenesis(entity);}
    private void tickServer(ServerLevel level){converting=gasProduced>0;gasProduced=0;setChanged();if(level.getGameTime()%5L==0L)sync();}
    @Override public boolean provideDysonEnergy(int x,int y,int z,long energy){BlockPos intake=worldPosition.relative(getBlockState().getValue(LargeMachineBlock.FACING),5).above();if(x!=intake.getX()||y!=intake.getY()||z!=intake.getZ())return false;long volume=energy/HE_TO_MB;gasProduced+=volume;if(level instanceof ServerLevel server){if(emitting)CelestialEnvironmentSavedData.emitGas(server,fluid,volume);else CelestialEnvironmentSavedData.consumeGas(server,fluid,volume);}setChanged();return true;}@Override public long maximumDysonEnergy(){return Long.MAX_VALUE;}
    public boolean selectGas(HbmFluidDefinition selected){if(selected==null||selected.isNone())return false;this.fluid=selected;setChanged();sync();return true;}public void toggleEmitting(){emitting=!emitting;setChanged();sync();}public boolean emitting(){return emitting;}public HbmFluidDefinition fluid(){return fluid;}public boolean converting(){return converting;}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider regs){super.saveAdditional(tag,regs);tag.putString("fluid",fluid.name());tag.putBoolean("emit",emitting);}@Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider regs){super.loadAdditional(tag,regs);fluid=HbmFluids.byName(tag.getString("fluid")).orElse(HbmFluids.byName("oxygen").orElse(HbmFluids.none()));emitting=tag.getBoolean("emit");}@Override public CompoundTag getUpdateTag(HolderLookup.Provider regs){CompoundTag tag=super.getUpdateTag(regs);saveAdditional(tag,regs);tag.putBoolean("converting",converting);return tag;}@Override public void handleUpdateTag(CompoundTag tag,HolderLookup.Provider regs){super.handleUpdateTag(tag,regs);loadAdditional(tag,regs);converting=tag.getBoolean("converting");}@Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);}private void sync(){if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
}
