package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.client.DysonClientEffects;
import com.reinhardt.hbm.dyson.DysonEnergyConverter;
import com.reinhardt.hbm.dyson.DysonSwarmSavedData;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.satellite.SatelliteSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/** Exact day/relay gate, Gompertz output law and destructive beam receiver. */
public final class DysonReceiverBlockEntity extends BlockEntity {
    private ItemStack chip=ItemStack.EMPTY;
    private boolean receiving;
    private int swarmId,swarmCount,swarmConsumers,beamLength;
    public DysonReceiverBlockEntity(BlockPos pos,BlockState state){super(HbmBlockEntities.DYSON_RECEIVER.get(),pos,state);}
    public static void tick(Level level,BlockPos pos,BlockState state,DysonReceiverBlockEntity receiver){if(level instanceof ServerLevel server)receiver.tickServer(server);else DysonClientEffects.tickReceiver(receiver);}
    public static long energyOutput(int swarmCount){double density=(double)swarmCount/1024D;double curve=Math.exp(-32D*Math.exp(-1.3D*density));return (long)((Long.MAX_VALUE/10D)*curve)/20L;}
    private void tickServer(ServerLevel level){
        this.swarmId=SatelliteChipItem.frequency(chip);
        boolean relay=SatelliteSavedData.get(level).satellite(swarmId).map(record->record.kind()==SatelliteSavedData.SatelliteKind.DYSON_RELAY).orElse(false);
        int sun=level.getBrightness(LightLayer.SKY,worldPosition)-11;
        boolean occluded=false;
        for(int x=-3;x<=3&&!occluded;x++)for(int z=-3;z<=3;z++)if(level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,worldPosition.getX()+x,worldPosition.getZ()+z)>worldPosition.getY()+10){occluded=true;break;}
        DysonSwarmSavedData swarms=DysonSwarmSavedData.get(level);
        this.swarmCount=swarms.count(swarmId);this.swarmConsumers=swarms.consumers(swarmId);
        this.receiving=(relay||sun>0)&&swarmId>0&&!occluded&&swarmCount>0&&swarmConsumers>0;
        if(receiving)fireBeam(level,energyOutput(swarmCount)/swarmConsumers);
        setChanged();if(level.getGameTime()%5L==0L)sync();
    }
    private void fireBeam(ServerLevel level,long energy){
        Direction direction=facing().getOpposite();this.beamLength=24;
        for(int index=9;index<24;index++){
            BlockPos target=worldPosition.relative(direction,index).above();
            BlockEntity entity=targetEntity(level,target,index);
            boolean detonate=true;
            if(entity instanceof DysonEnergyConverter converter)detonate=!converter.provideDysonEnergy(target.getX(),target.getY(),target.getZ(),energy);
            if(!level.getBlockState(target).isAir()&&level.getBlockState(target).isSolidRender(level,target)||entity!=null){
                if(detonate){level.removeBlock(target,false);level.explode(null,target.getX()+.5,target.getY()+.5,target.getZ()+.5,3F,Level.ExplosionInteraction.BLOCK);}
                this.beamLength=index;break;
            }
        }
        AABB beam=new AABB(worldPosition.getX(),worldPosition.getY()+1,worldPosition.getZ(),worldPosition.relative(direction,beamLength).getX()+1,worldPosition.getY()+2,worldPosition.relative(direction,beamLength).getZ()+1).inflate(.2D);
        for(LivingEntity living:level.getEntitiesOfClass(LivingEntity.class,beam,LivingEntity::isAlive)){living.invulnerableTime=0;living.hurt(level.damageSources().magic(),Math.min(Float.MAX_VALUE,(float)Math.max(3L,Math.min(energy,1_000_000L))));living.invulnerableTime=0;}
    }
    @Nullable private static BlockEntity targetEntity(ServerLevel level,BlockPos target,int index){if(index<=10)return null;BlockEntity entity=level.getBlockEntity(target);if(entity instanceof MachineDummyBlockEntity dummy)entity=level.getBlockEntity(dummy.getCorePos());return entity;}
    public boolean handleInteraction(Player player,ItemStack held){if(level==null||level.isClientSide)return held.isEmpty()||held.is(com.reinhardt.hbm.registry.HbmItems.SAT_CHIP.get());if(held.is(com.reinhardt.hbm.registry.HbmItems.SAT_CHIP.get())&&chip.isEmpty()){chip=held.copyWithCount(1);held.shrink(1);sync();return true;}if(held.isEmpty()&&!chip.isEmpty()){player.getInventory().placeItemBackInInventory(chip);chip=ItemStack.EMPTY;sync();return true;}return false;}
    private Direction facing(){return getBlockState().getValue(LargeMachineBlock.FACING);} public boolean receiving(){return receiving;} public int beamLength(){return beamLength;}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider regs){super.saveAdditional(tag,regs);tag.put("chip",chip.saveOptional(regs));}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider regs){super.loadAdditional(tag,regs);chip=ItemStack.parseOptional(regs,tag.getCompound("chip"));}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider regs){CompoundTag tag=super.getUpdateTag(regs);saveAdditional(tag,regs);tag.putBoolean("receiving",receiving);tag.putInt("beam",beamLength);return tag;} @Override public void handleUpdateTag(CompoundTag tag,HolderLookup.Provider regs){super.handleUpdateTag(tag,regs);loadAdditional(tag,regs);receiving=tag.getBoolean("receiving");beamLength=tag.getInt("beam");} @Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);} private void sync(){if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
}
