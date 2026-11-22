package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmFluidStack;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.worldgen.dimension.CelestialDimensionEnvironment;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/** Exact functional port of 1.7.10 {@code TileEntityAlgaeFilm}. */
public final class AlgaeFilmBlockEntity extends BlockEntity {
    public static final int TANK_CAPACITY = 8_000;
    private static final int PUSH_PER_SIDE = 1_000;

    private final HbmFluidTank carbonDioxide = new HbmFluidTank(carbonDioxide(), TANK_CAPACITY);
    private final HbmFluidTank oxygen = new HbmFluidTank(oxygen(), TANK_CAPACITY);
    private final IFluidHandler fluidHandler = new AlgaeFluidHandler();
    private boolean canOperate;

    public AlgaeFilmBlockEntity(BlockPos pos, BlockState state) {
        super(HbmBlockEntities.ALGAE_FILM.get(), pos, state);
    }

    public static <T extends BlockEntity> void tick(Level level, BlockPos pos, BlockState state, T blockEntity) {
        if (blockEntity instanceof AlgaeFilmBlockEntity film && !level.isClientSide) {
            film.tickServer(level);
        }
    }

    public HbmFluidTank carbonDioxideTank() {
        return carbonDioxide;
    }

    public HbmFluidTank oxygenTank() {
        return oxygen;
    }

    public boolean canOperate() {
        return canOperate;
    }

    /** Legacy adaptive ports: all horizontal faces expose the two tanks. */
    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return side == null || side.getAxis().isHorizontal() ? fluidHandler : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("t0", carbonDioxide.save());
        tag.put("t1", oxygen.save());
        tag.putBoolean("CanOperate", canOperate);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        carbonDioxide.load(tag.getCompound("t0"));
        oxygen.load(tag.getCompound("t1"));
        carbonDioxide.setCapacity(TANK_CAPACITY);
        oxygen.setCapacity(TANK_CAPACITY);
        conformTanks();
        canOperate = tag.getBoolean("CanOperate");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private void tickServer(Level level) {
        conformTanks();
        boolean wasOperating = canOperate;
        canOperate = CelestialDimensionEnvironment.forLevel(level)
                .map(environment -> environment == CelestialDimensionEnvironment.ORBIT)
                .orElse(false);

        // Old code deliberately uses the world's random boolean, so this is
        // 0.5 mB/t on average rather than a deterministic every-other-tick rate.
        if (canOperate && level.random.nextBoolean()
                && carbonDioxide.amount() > 0 && oxygen.amount() < oxygen.capacity()) {
            carbonDioxide.drain(carbonDioxide(), 1, false);
            oxygen.fill(oxygen(), 1, false);
        }
        pushOxygen(level);
        setChanged();
        if (wasOperating != canOperate || level.getGameTime() % 20L == 0L) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void pushOxygen(Level level) {
        if (oxygen.amount() <= 0) {
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (oxygen.amount() <= 0) {
                break;
            }
            int transfer = Math.min(PUSH_PER_SIDE, oxygen.amount());
            int accepted = HbmFluidNetworks.fillInto(level, worldPosition.relative(side), side.getOpposite(),
                    HbmFluids.toNeoStack(oxygen(), transfer), worldPosition, true);
            if (accepted > 0) {
                oxygen.drain(oxygen(), accepted, false);
            }
        }
    }

    private void conformTanks() {
        carbonDioxide.setCapacity(TANK_CAPACITY);
        oxygen.setCapacity(TANK_CAPACITY);
        if (carbonDioxide.type().isNone()) {
            carbonDioxide.setType(carbonDioxide());
        }
        if (oxygen.type().isNone()) {
            oxygen.setType(oxygen());
        }
    }

    private static HbmFluidDefinition carbonDioxide() {
        return HbmFluids.byName("carbondioxide").orElse(HbmFluids.none());
    }

    private static HbmFluidDefinition oxygen() {
        return HbmFluids.byName("oxygen").orElse(HbmFluids.none());
    }

    private final class AlgaeFluidHandler implements IFluidHandler {
        @Override
        public int getTanks() {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return switch (tank) {
                case 0 -> carbonDioxide.getFluidInTank(0);
                case 1 -> oxygen.getFluidInTank(0);
                default -> FluidStack.EMPTY;
            };
        }

        @Override
        public int getTankCapacity(int tank) {
            return tank == 0 ? carbonDioxide.capacity() : tank == 1 ? oxygen.capacity() : 0;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return tank == 0 && HbmFluids.fromNeoFluid(stack.getFluid()).orElse(HbmFluids.none()) == carbonDioxide();
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            if (fluid != carbonDioxide()) {
                return 0;
            }
            int accepted = carbonDioxide.fill(fluid, resource.getAmount(), action.simulate());
            if (accepted > 0 && !action.simulate()) {
                setChanged();
            }
            return accepted;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            HbmFluidDefinition fluid = HbmFluids.fromNeoFluid(resource.getFluid()).orElse(HbmFluids.none());
            return fluid == oxygen() ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            HbmFluidStack drained = oxygen.drain(oxygen(), maxDrain, action.simulate());
            if (!drained.isEmpty() && !action.simulate()) {
                setChanged();
            }
            return drained.isEmpty() ? FluidStack.EMPTY : HbmFluids.toNeoStack(drained.type(), drained.amount());
        }
    }
}
