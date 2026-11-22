package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.DysonLauncherBlock;
import com.reinhardt.hbm.block.LargeMachineBlock;
import com.reinhardt.hbm.block.PlushieType;
import com.reinhardt.hbm.dyson.DysonSwarmSavedData;
import com.reinhardt.hbm.item.PlushieBlockItem;
import com.reinhardt.hbm.item.SatelliteChipItem;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmItems;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import java.util.List;

/** Exact state machine from TileEntityDysonLauncher. */
public final class DysonLauncherBlockEntity extends BlockEntity implements PowerEndpoint, WorldlyContainer {
    public static final long MAX_POWER = 20_000_000L;
    private static final int MEMBERS_PER_LAUNCH = 4;
    private static final int[] SWARM_SLOT = {0};
    private final ItemStack[] items = {ItemStack.EMPTY, ItemStack.EMPTY};
    private long power;
    private int operatingTime;
    private boolean spinningDown;
    private boolean sunsetOverdrive;
    private boolean operating;
    private int swarmId;
    private int swarmCount;
    private float clientRotation;
    private float clientLastRotation;
    private float clientSpeed;
    private int clientPayloadTicks;

    public DysonLauncherBlockEntity(BlockPos pos, BlockState state) { super(HbmBlockEntities.DYSON_LAUNCHER.get(),pos,state); }
    public static void tick(Level level,BlockPos pos,BlockState state,DysonLauncherBlockEntity launcher){if(level instanceof ServerLevel server)launcher.tickServer(server);else launcher.tickClient();}
    private void tickServer(ServerLevel level){
        PowerNetworkManager.tickFromEndpoint(level,this);
        pullMember(level);
        this.swarmId=SatelliteChipItem.frequency(this.items[1]);
        DysonSwarmSavedData swarms=DysonSwarmSavedData.get(level);
        this.swarmCount=swarms.count(this.swarmId);
        this.operating=!this.spinningDown&&this.power>=powerPerTick()&&!this.items[0].isEmpty()&&this.items[0].is(HbmItems.SWARM_MEMBER.get())&&this.swarmId>0;
        if(this.spinningDown){if(++this.operatingTime>spinDownTime()){this.spinningDown=false;this.operatingTime=0;}}
        else if(this.operating){
            if(this.operatingTime++==0)level.playSound(null,this.worldPosition.above(8),HbmSoundEvents.DYSON_SPIN_CHARGE.get(),SoundSource.BLOCKS,1.5F,this.sunsetOverdrive?1.0F:0.25F);
            this.power-=powerPerTick();
            if(this.operatingTime>spinUpTime()){
                int launched=Math.min(this.items[0].getCount(),MEMBERS_PER_LAUNCH);
                swarms.launch(this.swarmId,launched);
                this.items[0].shrink(launched);
                if(this.items[0].isEmpty())this.items[0]=ItemStack.EMPTY;
                Direction facing=facing();
                BlockPos launchPos=this.worldPosition.relative(facing.getClockWise(),6).above(8);
                level.playSound(null,launchPos,HbmSoundEvents.DYSON_SPIN_SHOT.get(),SoundSource.BLOCKS,4.0F,0.9F+level.random.nextFloat()*0.3F);
                level.playSound(null,launchPos,HbmSoundEvents.DYSON_SPIN_SHOT.get(),SoundSource.BLOCKS,4.0F,1.0F+level.random.nextFloat()*0.3F);
                level.sendParticles(ParticleTypes.CLOUD,launchPos.getX()+0.5D,launchPos.getY()+0.5D,launchPos.getZ()+0.5D,16,
                        facing.getStepX()*0.5D,0.35D,facing.getStepZ()*0.5D,0.35D);
                this.operatingTime=0;this.spinningDown=true;
            }
        }else this.operatingTime=0;
        setChanged(); if(level.getGameTime()%5L==0L)sync();
    }
    private void tickClient(){
        float acceleration=this.sunsetOverdrive?2.5F:0.75F;
        float deceleration=this.sunsetOverdrive?15.0F:3.0F;
        float resetSpeed=this.sunsetOverdrive?30.0F:8.0F;
        if(this.operating){this.clientSpeed=Math.min(90.0F,this.clientSpeed+acceleration);}
        else if(this.clientSpeed>0.1F){this.clientSpeed-=deceleration;if(this.clientSpeed<resetSpeed)this.clientSpeed=resetSpeed;}
        this.clientLastRotation=this.clientRotation;
        if(!this.operating&&this.clientSpeed<=resetSpeed&&this.clientRotation>360.0F-resetSpeed*1.5F){this.clientLastRotation-=360.0F;this.clientRotation=0.0F;this.clientSpeed=0.0F;}
        else this.clientRotation+=this.clientSpeed;
        if(this.clientRotation>=360.0F){this.clientRotation-=360.0F;this.clientLastRotation-=360.0F;}
        this.clientPayloadTicks=this.spinningDown?this.clientPayloadTicks+1:0;
    }
    private void pullMember(ServerLevel level){
        if(!this.items[0].isEmpty()&&this.items[0].getCount()>=MEMBERS_PER_LAUNCH)return;
        BlockEntity target=level.getBlockEntity(this.worldPosition.relative(facing().getOpposite(),9));
        if(!(target instanceof WorldlyContainer inventory))return;
        Direction access=facing();
        for(int slot:inventory.getSlotsForFace(access)){
            ItemStack stack=inventory.getItem(slot);
            if(stack.is(HbmItems.SWARM_MEMBER.get())&&inventory.canTakeItemThroughFace(slot,stack,access)){
                ItemStack removed=inventory.removeItem(slot,1);
                if(!removed.isEmpty())this.items[0]=removed.copyWithCount(this.items[0].isEmpty()?1:this.items[0].getCount()+1);
                return;
            }
        }
    }
    public boolean handleInteraction(Player player,ItemStack held,net.minecraft.world.InteractionHand hand){
        if(this.level==null||this.level.isClientSide)return held.is(HbmItems.SAT_CHIP.get())||held.isEmpty()||isFato(held);
        if(held.is(HbmItems.SAT_CHIP.get())&&this.items[1].isEmpty()){
            this.items[1]=held.copyWithCount(1);held.shrink(1);this.level.playSound(null,this.worldPosition,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,1,1);sync();return true;
        }
        if(held.isEmpty()&&!this.items[1].isEmpty()){player.getInventory().placeItemBackInInventory(this.items[1]);this.items[1]=ItemStack.EMPTY;sync();return true;}
        if(isFato(held)){
            if(!this.sunsetOverdrive){this.sunsetOverdrive=true;held.shrink(1);sync();}
            return true;
        }
        return false;
    }
    private static boolean isFato(ItemStack stack){return stack.getItem() instanceof PlushieBlockItem&&PlushieBlockItem.type(stack)==PlushieType.FATO;}
    private Direction facing(){return getBlockState().getValue(LargeMachineBlock.FACING);}
    private int spinUpTime(){return this.sunsetOverdrive?38:132;} private int spinDownTime(){return this.sunsetOverdrive?12:68;} private long powerPerTick(){return MAX_POWER/spinUpTime();}
    public boolean operating(){return operating;} public boolean spinningDown(){return spinningDown;} public int operatingTime(){return operatingTime;} public int swarmCount(){return swarmCount;} public float clientRotation(float partialTick){return clientLastRotation+(clientRotation-clientLastRotation)*partialTick;} public int clientPayloadTicks(){return clientPayloadTicks;}
    @Override public BlockPos getPowerPos(){return worldPosition;}
    @Override public List<BlockPos> getPowerConnectorPositions(LevelAccessor level){Direction d=facing(),r=d.getClockWise();return java.util.stream.IntStream.rangeClosed(0,4).mapToObj(i->worldPosition.relative(d.getOpposite(),i).relative(r.getCounterClockWise(),2).immutable()).toList();}
    @Override public boolean canConnectPower(LevelAccessor l,BlockPos p,Direction side){return getPowerConnectorPositions(l).contains(p);}
    @Override public long getAvailableOutput(){return 0;} @Override public long getRequestedInput(){return Math.max(0,Math.min(MAX_POWER-power,powerPerTick()));}
    @Override public void applyPower(long used,long received){power=Math.min(MAX_POWER,power+Math.max(0,received));setChanged();}
    @Override public Component getPowerStatus(){return Component.literal("Dyson launcher: "+power+" / "+MAX_POWER+" HE");}
    @Override public int getContainerSize(){return 2;} @Override public boolean isEmpty(){return items[0].isEmpty()&&items[1].isEmpty();}
    @Override public void clearContent(){items[0]=ItemStack.EMPTY;items[1]=ItemStack.EMPTY;setChanged();}
    @Override public ItemStack getItem(int slot){return slot>=0&&slot<2?items[slot]:ItemStack.EMPTY;} @Override public ItemStack removeItem(int slot,int amount){if(slot<0||slot>=2)return ItemStack.EMPTY;ItemStack out=items[slot].split(amount);if(items[slot].isEmpty())items[slot]=ItemStack.EMPTY;return out;} @Override public ItemStack removeItemNoUpdate(int slot){if(slot<0||slot>=2)return ItemStack.EMPTY;ItemStack out=items[slot];items[slot]=ItemStack.EMPTY;return out;} @Override public void setItem(int slot,ItemStack stack){if(slot==0&&stack.is(HbmItems.SWARM_MEMBER.get()))items[0]=stack.copyWithCount(Math.min(4,stack.getCount()));} @Override public boolean canPlaceItem(int slot,ItemStack stack){return slot==0&&stack.is(HbmItems.SWARM_MEMBER.get())&&items[0].getCount()<4;} @Override public int[] getSlotsForFace(Direction side){return SWARM_SLOT;} @Override public boolean canPlaceItemThroughFace(int slot,ItemStack stack,@Nullable Direction side){return canPlaceItem(slot,stack);} @Override public boolean canTakeItemThroughFace(int slot,ItemStack stack,Direction side){return false;} @Override public boolean stillValid(Player player){return this.level!=null&&player.distanceToSqr(worldPosition.getX()+.5,worldPosition.getY()+.5,worldPosition.getZ()+.5)<64;}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider regs){super.saveAdditional(tag,regs);tag.putLong("power",power);tag.putInt("time",operatingTime);tag.putBoolean("spinDown",spinningDown);tag.putBoolean("overdrive",sunsetOverdrive);tag.put("swarm",items[0].saveOptional(regs));tag.put("chip",items[1].saveOptional(regs));}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider regs){super.loadAdditional(tag,regs);power=Math.min(MAX_POWER,tag.getLong("power"));operatingTime=tag.getInt("time");spinningDown=tag.getBoolean("spinDown");sunsetOverdrive=tag.getBoolean("overdrive");items[0]=ItemStack.parseOptional(regs,tag.getCompound("swarm"));items[1]=ItemStack.parseOptional(regs,tag.getCompound("chip"));}
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider regs){CompoundTag tag=super.getUpdateTag(regs);saveAdditional(tag,regs);tag.putBoolean("operating",operating);tag.putInt("swarmCount",swarmCount);return tag;} @Override public void handleUpdateTag(CompoundTag tag,HolderLookup.Provider regs){super.handleUpdateTag(tag,regs);loadAdditional(tag,regs);operating=tag.getBoolean("operating");swarmCount=tag.getInt("swarmCount");} @Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket(){return ClientboundBlockEntityDataPacket.create(this);} private void sync(){if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),Block.UPDATE_CLIENTS);}
}
