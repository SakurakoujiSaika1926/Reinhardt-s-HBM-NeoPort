package com.reinhardt.hbm.blockentity;

import com.reinhardt.hbm.block.RbmkComponentBlock;
import com.reinhardt.hbm.block.MachineDummyBlock;
import com.reinhardt.hbm.client.sound.RbmkAutoloaderClientSounds;
import com.reinhardt.hbm.config.HbmConfig;
import com.reinhardt.hbm.fluid.HbmFluidDefinition;
import com.reinhardt.hbm.fluid.HbmFluidTank;
import com.reinhardt.hbm.fluid.HbmFluidNetworks;
import com.reinhardt.hbm.fluid.HbmThermalConversions;
import com.reinhardt.hbm.item.FluidIdentifierItem;
import com.reinhardt.hbm.item.RbmkFuelRodItem;
import com.reinhardt.hbm.blockentity.rbmk.RbmkAutoloaderBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkBoilerBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkConsoleBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkControlRodBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkCoolerBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkCraneConsoleBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkDisplayBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkFuelRodBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkHeaterBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkLoaderBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkMiniPanelBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkOutgasserBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkPassiveColumnBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkSteamPortBlockEntity;
import com.reinhardt.hbm.blockentity.rbmk.RbmkStorageBlockEntity;
import com.reinhardt.hbm.menu.RbmkComponentMenu;
import com.reinhardt.hbm.network.RbmkRenderSyncPayload;
import com.reinhardt.hbm.recipe.RbmkOutgasserRecipe;
import com.reinhardt.hbm.registry.HbmBlockEntities;
import com.reinhardt.hbm.registry.HbmBlocks;
import com.reinhardt.hbm.registry.HbmFluids;
import com.reinhardt.hbm.registry.HbmParticleTypes;
import com.reinhardt.hbm.registry.HbmRecipeTypes;
import com.reinhardt.hbm.registry.HbmSoundEvents;
import com.reinhardt.hbm.radiation.ChunkRadiationData;
import com.reinhardt.hbm.power.PowerEndpoint;
import com.reinhardt.hbm.power.PowerNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public abstract class RbmkComponentBlockEntity extends BlockEntity implements MachineInventory, WorldlyContainer,
        NeutronFluxProvider, MenuProvider, PowerEndpoint, ClientRenderNeighborSnapshot {
    private static volatile Consumer<RbmkComponentBlockEntity> clientRenderSnapshotUpdater = ignored -> { };
    private static volatile Consumer<RbmkComponentBlockEntity> clientGpuCacheDisposer = ignored -> { };
    private static volatile long clientRenderSnapshotRevision;
    private static final Set<RbmkComponentBlockEntity> LOADED_CLIENT_INSTANCES =
            Collections.newSetFromMap(new WeakHashMap<>());
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_BUFFER = 1;
    public static final int AUTOLOADER_INPUT_START = 0;
    public static final int AUTOLOADER_INPUT_END = 9;
    public static final int AUTOLOADER_OUTPUT_START = 9;
    public static final int AUTOLOADER_OUTPUT_END = 18;
    public static final int SLOT_COUNT = 18;
    public static final int OUTGASSER_GAS_TYPE_DATA = 21;
    public static final int DATA_COUNT = OUTGASSER_GAS_TYPE_DATA + 1;
    public static final int WATER_CAPACITY = 10_000;
    public static final int STEAM_CAPACITY = 1_000_000;
    public static final int HEATER_TANK_CAPACITY = 16_000;
    public static final int OUTGASSER_GAS_CAPACITY = 64_000;
    public static final int OUTGASSER_DURATION = 10_000;
    public static final int REASIM_INTERNAL_CAPACITY = 16_000;
    public static final int REASIM_PORT_CAPACITY = 32_000;
    /** Exact 1.7.10 RBMK cooler tank size (cold and warmed perfluoromethyl). */
    public static final int COOLER_TANK_CAPACITY = 4_000;
    public static final int CONSOLE_GRID_SIZE = 15;
    public static final int CONSOLE_COLUMN_COUNT = CONSOLE_GRID_SIZE * CONSOLE_GRID_SIZE;
    public static final int DISPLAY_GRID_SIZE = 7;
    public static final int DISPLAY_COLUMN_COUNT = DISPLAY_GRID_SIZE * DISPLAY_GRID_SIZE;
    protected static final double HEAT_EXCHANGER_TU_PER_DEGREE = 2_000.0D;
    /** 1.7.10 ReaSim control rods consume 5,000 HE for every moving tick. */
    protected static final long REASIM_CONTROL_CONSUMPTION = 5_000L;
    protected static final long REASIM_CONTROL_MAX_POWER = REASIM_CONTROL_CONSUMPTION * 10L;

    private static final int[] FUEL_SLOT = {SLOT_FUEL};
    private static final int[] TWO_SLOTS = {SLOT_FUEL, SLOT_BUFFER};
    protected static final int[] STORAGE_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11};
    private static final int[] AUTOLOADER_SLOTS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17};

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOT_COUNT, ItemStack.EMPTY);

    protected double heat;
    /** Flux buffered by this column during the current neutron pass. */
    protected double lastFlux;
    protected double lastFluxFastRatio;
    /** Flux emitted by a fuel rod for the next neutron pass. */
    protected double emittedFlux;
    protected double emittedFastRatio;
    /**
     * Legacy ReaSim stream fan angle (0..3, in nine-degree increments).  The
     * old tile chose this when it emitted its eight rays; it is deliberately
     * transient because the old stream list was not persisted either.
     */
    protected int reasimRayOffset;
    private int redstoneLevel;
    protected int reasimWater;
    protected int reasimSteam;
    protected int craneIndicator;
    private LidType lidType = LidType.NONE;
    /**
     * The client receives a compact column-render packet instead of the
     * complete persistent block-entity tag.  Fuel/lid visuals must therefore
     * not depend on the client inventory copy being current.
     */
    private boolean clientColumnVisualsReceived;
    private boolean clientVisualHasLid;
    private boolean clientVisualHasFuel;
    private LidType clientVisualLidType = LidType.NONE;
    private int clientVisualFuelChannelColor = 0x304825;
    @Nullable
    private RbmkRenderSyncPayload lastRenderSyncPayload;
    private long lastRenderSyncGameTime = Long.MIN_VALUE;
    private boolean meltingDown;
    /**
     * Renderer-visible state is published as one immutable object.  Section
     * compilation may call the renderer's bounding-box method off-thread, so
     * neither that method nor the render pass may assemble crane geometry by
     * independently reading these mutable simulation fields.
     */
    private volatile RenderSnapshot renderSnapshot;
    private boolean loadedOnClient;
    private int clientHiddenHorizontalFaceMask;
    private final net.minecraft.world.inventory.ContainerData dataAccess = new net.minecraft.world.inventory.ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case 0 -> (int) Math.round(heat);
                case 1 -> (int) Math.round(lastFlux);
                case 2 -> (int) Math.round(controlLevel() * 1000.0D);
                case 3 -> (int) Math.round(targetControlLevel() * 1000.0D);
                case 4 -> waterAmount();
                case 5 -> steamAmount();
                case 6 -> steamCompression();
                case 7 -> boilerOutputAmount();
                case 8 -> heaterInputAmount();
                case 9 -> heaterOutputAmount();
                case 10 -> outgasserGasAmount();
                case 11 -> (int) Math.round(outgasserProgress());
                case 12 -> (int) Math.round(autoloaderPistonForData() * 1000.0D);
                case 13 -> autoloaderCycle();
                case 14 -> autoloaderRetracting() ? 1 : 0;
                case 15 -> (int) Math.round(autoLevelUpperValue());
                case 16 -> (int) Math.round(autoLevelLowerValue());
                case 17 -> (int) Math.round(autoHeatUpperValue());
                case 18 -> (int) Math.round(autoHeatLowerValue());
                case 19 -> autoControlFunctionOrdinal();
                case 20 -> colorGroup();
                // An irradiation channel is not limited to tritium: the
                // legacy tank is retargeted by the matched recipe (e.g.
                // chlorinated petroleum wax -> high-performance solvent).
                // Keep the type alongside the amount so the client GUI can
                // report the actual contents rather than assuming tritium.
                case OUTGASSER_GAS_TYPE_DATA -> outgasserGasTypeId();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case 2 -> setControlLevelFromData(value / 1000.0D);
                case 3 -> setTargetControlLevel(value / 1000.0D);
                case 6 -> {
                    setSteamCompression(value);
                    return;
                }
                case 13 -> setAutoloaderCycleFromData(value);
                case 15, 16, 17, 18, 19 -> setAutoControlFromData(index, value);
                case 20 -> setControlColorGroup(value);
                default -> {
                }
            }
            setChangedAndSync();
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    /**
     * 每个组件子类都有独立的 block entity 类型；基类只承载共享的
     * 柱体物理与容器机制。
     */
    protected RbmkComponentBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState blockState) {
        super(type, pos, blockState);
        renderSnapshot = buildRenderSnapshot(false).withGeometry(
                null, zeroVolumeBounds(pos), clientRenderSnapshotRevision);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, RbmkComponentBlockEntity rbmk) {
        if (level.isClientSide) {
            rbmk.clientTick(level, pos);
            return;
        }
        RbmkComponentBlock.Kind kind = rbmk.kind();
        if (rbmk.meltingDown && kind.isColumn()) {
            return;
        }
        /*
         * 1.7.10 ordering is deliberate: each specialised tile performs its
         * own work first, then calls TileEntityRBMKBase.updateEntity, which
         * decrements the crane indicator, moves heat and applies passive
         * cooling, and finally runs the optional ReaSim boiler.
         */
        rbmk.tickComponent(level, pos, state);
        // Legacy boiler/heater/cooler/outgasser tiles actively called
        // tryProvide() every tick, even when no new fluid was produced.
        // ReaSim outlets likewise pushed their tank to all six sides every
        // tick. Keep this pass outside the conversion methods so existing
        // output is still delivered on idle/full ticks.
        rbmk.pushComponentFluid(level);
        rbmk.beforeHeatDiffusion(level, pos);
        // TileEntityRBMKBase.updateEntity() decremented this immediately
        // after each specialised update and before moveHeat().
        if (kind.isColumn() && rbmk.craneIndicator > 0) {
            rbmk.craneIndicator--;
        }
        if (kind.isColumn()) {
            rbmk.diffuseHeat(level, pos);
            if (HbmConfig.reasimBoilers()) {
                // TileEntityRBMKBase boils ReaSim water after heat movement.
                rbmk.boilReasimWater();
            }
            // TileEntityRBMKRod called TileEntityRBMKBase.updateEntity() before
            // checking maxHeat().  The shared heat pass above is that base
            // update in the merged implementation, so perform the rod's
            // 1,500°C check only after diffusion and optional ReaSim boiling.
            if (rbmk.afterHeatDiffusion(level, pos)) {
                return;
            }
            // TileEntityRBMKBase.networkPackNT() ran every server tick,
            // including for blank/moderator/reflector columns whose only
            // changing state is heat, ReaSim buffers, or the crane lamp.
            // Preserve that unconditional client update instead of relying
            // on a specialised ticker having called setChangedAndSync().
            rbmk.setChangedAndSync();
        }
        rbmk.redstoneLevel = Math.max(0, Math.min(15, (int) Math.round(rbmk.heat / 100.0D)));
    }

    /** 子类自身更新，对应 1.7.10 中各 RBMK tile 的 updateEntity 特化部分。 */
    protected void tickComponent(Level level, BlockPos pos, BlockState state) {
    }

    /** 每 tick 的主动流体推送，对应 1.7.10 各 tile 的 tryProvide。 */
    protected void pushComponentFluid(Level level) {
    }

    /** 热量扩散前的收尾，例如储罐压缩。 */
    protected void beforeHeatDiffusion(Level level, BlockPos pos) {
    }

    /** 热量扩散后的判定；返回 true 表示提前结束（燃料棒熔毁）。 */
    protected boolean afterHeatDiffusion(Level level, BlockPos pos) {
        return false;
    }

    public RbmkComponentBlock.Kind kind() {
        if (getBlockState().getBlock() instanceof RbmkComponentBlock block) {
            return block.kind();
        }
        return RbmkComponentBlock.Kind.BLANK;
    }

    @Override
    public BlockPos getPowerPos() {
        return worldPosition;
    }

    @Override
    public List<BlockPos> getPowerConnectorPositions(LevelAccessor level) {
        return List.of();
    }

    @Override
    public boolean canConnectPower(LevelAccessor level, BlockPos connectorPos, Direction machineSide) {
        return false;
    }

    @Override
    public long getAvailableOutput() {
        return 0L;
    }

    @Override
    public long getRequestedInput() {
        return 0L;
    }

    @Override
    public void applyPower(long usedOutput, long receivedInput) {
    }

    @Override
    public PowerEndpoint.ConnectionPriority getPowerPriority() {
        // Matches TileEntityRBMKControl.getPriority(): LOW (the old comment
        // explicitly noted that this intentionally was not HIGH).
        return PowerEndpoint.ConnectionPriority.LOW;
    }

    @Override
    public Component getPowerStatus() {
        return Component.empty();
    }

    public int redstoneLevel() {
        return redstoneLevel;
    }

    @Override
    public NeutronFluxProvider.NeutronFlux neutronFluxSpectrum(Level level, BlockPos requesterPos) {
        RbmkComponentBlock.Kind kind = kind();
        if (kind == RbmkComponentBlock.Kind.REFLECTOR) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        if (kind == RbmkComponentBlock.Kind.ABSORBER) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        if (kind.isControl()) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        if (!kind.acceptsFuel() || items.get(SLOT_FUEL).isEmpty()) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        // A lid only suppresses radiation leakage in 1.7.10; it does not
        // attenuate the rod's neutron output.
        double flux = Math.max(0.0D, emittedFlux);
        return NeutronFluxProvider.NeutronFlux.fromRatio(flux, emittedFastRatio);
    }

    public boolean canUseLid() {
        return kind().isColumn() && !kind().isControl();
    }

    public boolean hasLid() {
        // TileEntityRBMKBase.hasLid() in 1.7.10 treated the fixed-lid
        // control variants as permanently covered: their
        // isLidRemovable() implementation returned false.  The modern
        // control renderer has its own lid, so keep that same logical state
        // even though controls never store a removable lid item.
        return kind().isControl() || lidType != LidType.NONE;
    }

    public LidType lidType() {
        return lidType;
    }

    public boolean installLid(LidType type) {
        if (!canUseLid() || type == LidType.NONE || hasLid()) {
            return false;
        }
        if (level != null && !level.isClientSide && !canPlaceLidCollisionDummy()) {
            return false;
        }
        lidType = type;
        updateLidCollisionDummy();
        setChangedAndSync();
        return true;
    }

    public ItemStack removeLidStack() {
        // Fixed-lid controls report hasLid() for radiation/collision logic,
        // but the old screwdriver could not remove their lid.
        if (!canUseLid() || lidType == LidType.NONE) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(lidType == LidType.GLASS
                ? com.reinhardt.hbm.registry.HbmItems.RBMK_LID_GLASS.get()
                : com.reinhardt.hbm.registry.HbmItems.RBMK_LID.get());
        lidType = LidType.NONE;
        updateLidCollisionDummy();
        setChangedAndSync();
        return stack;
    }

    private boolean canPlaceLidCollisionDummy() {
        if (level == null) {
            return true;
        }
        BlockPos lidPos = worldPosition.above(RbmkComponentBlock.columnHeight(level));
        BlockState state = level.getBlockState(lidPos);
        if (state.isAir() || state.canBeReplaced()) {
            return true;
        }
        return state.is(HbmBlocks.MACHINE_DUMMY.get())
                && level.getBlockEntity(lidPos) instanceof MachineDummyBlockEntity dummy
                && dummy.getCorePos().equals(worldPosition);
    }

    private void updateLidCollisionDummy() {
        if (level == null || level.isClientSide || !canUseLid()) {
            return;
        }
        BlockPos lidPos = worldPosition.above(RbmkComponentBlock.columnHeight(level));
        if (hasLid()) {
            BlockState state = level.getBlockState(lidPos);
            if (state.isAir() || state.canBeReplaced()) {
                level.setBlock(lidPos, HbmBlocks.MACHINE_DUMMY.get().defaultBlockState(), 3);
            }
            if (level.getBlockEntity(lidPos) instanceof MachineDummyBlockEntity dummy) {
                dummy.setCorePos(worldPosition);
            }
        } else if (level.getBlockState(lidPos).is(HbmBlocks.MACHINE_DUMMY.get())
                && level.getBlockEntity(lidPos) instanceof MachineDummyBlockEntity dummy
                && dummy.getCorePos().equals(worldPosition)) {
            MachineDummyBlock.runWithoutCoreDestroy(() -> level.removeBlock(lidPos, false));
        }
        BlockState lidState = level.getBlockState(lidPos);
        level.sendBlockUpdated(lidPos, lidState, lidState, Block.UPDATE_CLIENTS);
        level.updateNeighborsAt(lidPos, lidState.getBlock());
    }

    public boolean handleItemUse(Player player, net.minecraft.world.InteractionHand hand, ItemStack stack) {
        RbmkComponentBlock.Kind kind = kind();
        if (kind.acceptsFuel() && stack.getItem() instanceof RbmkFuelRodItem) {
            if (level != null && !level.isClientSide && items.get(SLOT_FUEL).isEmpty()) {
                ItemStack inserted = stack.copyWithCount(1);
                items.set(SLOT_FUEL, inserted);
                stack.shrink(1);
                setChangedAndSync();
            }
            return true;
        }
        return false;
    }

    public boolean handleEmptyHand(Player player) {
        // The 1.7.10 RBMK block activators delegated to openInv.  Sneaking
        // therefore consumed the click without unloading fuel, cycling a
        // control target, or changing boiler compression; these actions were
        // only available through their GUI/console controls.
        return false;
    }

    public void printInfo(Player player) {
        RbmkComponentBlock.Kind kind = kind();
        if (kind == RbmkComponentBlock.Kind.HEATER) {
            HbmFluidTank input = heaterInputTank();
            HbmFluidTank output = heaterOutputTank();
            if (input == null || output == null) {
                return;
            }
            player.displayClientMessage(Component.translatable(
                    "rbmk.heater.input",
                    input.amount(),
                    input.capacity()
            ).append(Component.literal("  ")).append(Component.translatable(
                    "rbmk.heater.output",
                    output.amount(),
                    output.capacity()
            )), true);
            return;
        }
        if (kind == RbmkComponentBlock.Kind.OUTGASSER) {
            HbmFluidTank gas = outgasserGasTank();
            if (gas == null) {
                return;
            }
            player.displayClientMessage(Component.translatable(
                    "rbmk.outgasser.gas",
                    Component.translatable(gas.type().translationKey()),
                    gas.amount(),
                    gas.capacity()
            ).append(Component.literal("  ")).append(Component.translatable(
                    "rbmk.outgasser.progress",
                    Math.round(outgasserProgress()),
                    OUTGASSER_DURATION,
                    outgasserProgressPercent()
            )), true);
            return;
        }
        if (kind == RbmkComponentBlock.Kind.BOILER) {
            HbmFluidTank waterTank = waterTank();
            HbmFluidTank steamTank = steamTank();
            if (waterTank == null || steamTank == null) {
                return;
            }
            player.displayClientMessage(Component.translatable(
                    "rbmk.boiler.water",
                    waterTank.amount(),
                    waterTank.capacity()
            ).append(Component.literal("  ")).append(Component.translatable(
                    "rbmk.boiler.steam",
                    steamTank.amount(),
                    steamTank.capacity()
            )), true);
            return;
        }
        if (kind == RbmkComponentBlock.Kind.STEAM_INLET) {
            HbmFluidTank inlet = steamInletTank();
            if (inlet == null) {
                return;
            }
            player.displayClientMessage(Component.translatable(
                    "rbmk.reasim.inlet",
                    inlet.amount(),
                    inlet.capacity()
            ), true);
            return;
        }
        if (kind == RbmkComponentBlock.Kind.STEAM_OUTLET) {
            HbmFluidTank outlet = steamOutletTank();
            if (outlet == null) {
                return;
            }
            player.displayClientMessage(Component.translatable(
                    "rbmk.reasim.outlet",
                    outlet.amount(),
                    outlet.capacity()
            ), true);
            return;
        }
        if (kind.isColumn() && HbmConfig.reasimBoilers()) {
            player.displayClientMessage(Component.translatable(
                    "rbmk.reasim.internal",
                    reasimWater,
                    REASIM_INTERNAL_CAPACITY,
                    reasimSteam,
                    REASIM_INTERNAL_CAPACITY
            ), true);
            return;
        }
        if (kind.isControl()) {
            player.displayClientMessage(Component.translatable(
                    "rbmk.control.level",
                    Math.round(controlLevel() * 100.0D) + "% -> " + Math.round(targetControlLevel() * 100.0D) + "%"
            ), true);
            return;
        }
        player.displayClientMessage(Component.translatable("rbmk.heat", Math.round(heat)), true);
    }

    public double heat() {
        return heat;
    }

    /** 供相邻冷却器等子类跨实例调整热量。 */
    public void setHeat(double value) {
        heat = value;
    }

    public double lastFlux() {
        return lastFlux;
    }

    /** 控制棒子类持有的抽插位置；其他组件恒为 0。 */
    public double controlLevel() {
        return 0.0D;
    }

    public double controlLevel(float partialTick) {
        return controlLevel();
    }

    public double lastControlLevel() {
        return 0.0D;
    }

    public double targetControlLevel() {
        return 0.0D;
    }

    public double maxConsoleHeat() {
        // TileEntityRBMKBase.maxHeat() is the column's hull threshold and is
        // fixed at 1500°C in 1.7.10.  A fuel rod's own melting point belongs
        // only to the c_maxHeat/fuel tooltip field, not the column indicator.
        return 1500.0D;
    }

    public int waterAmount() {
        HbmFluidTank tank = waterTank();
        return tank == null ? 0 : tank.amount();
    }

    public int steamAmount() {
        HbmFluidTank tank = steamTank();
        return tank == null ? 0 : tank.amount();
    }

    public int colorGroup() {
        return -1;
    }

    /** 控制台/吊车台跨实例写入控制棒颜色组。 */
    public void setControlColorGroup(int value) {
    }

    /** 供控制台/显示子类跨实例读取吊车指示灯计数。 */
    public int craneIndicator() {
        return craneIndicator;
    }

    /** 供吊车控制台子类跨实例点亮目标列的指示灯。 */
    public void setCraneIndicator(int value) {
        craneIndicator = Math.max(0, value);
    }

    /** 供控制台子类跨实例读取锅炉蒸汽压缩档位。 */
    public int steamCompression() {
        return 0;
    }

    protected int boilerOutputAmount() {
        return 0;
    }

    protected int heaterInputAmount() {
        HbmFluidTank tank = heaterInputTank();
        return tank == null ? 0 : tank.amount();
    }

    protected int heaterOutputAmount() {
        HbmFluidTank tank = heaterOutputTank();
        return tank == null ? 0 : tank.amount();
    }

    protected int outgasserGasAmount() {
        HbmFluidTank tank = outgasserGasTank();
        return tank == null ? 0 : tank.amount();
    }

    protected int outgasserGasTypeId() {
        HbmFluidTank tank = outgasserGasTank();
        return tank == null ? 0 : tank.type().oldId();
    }

    protected double autoloaderPistonForData() {
        return 0.0D;
    }

    protected double autoloaderPistonPreviousValue() {
        return 0.0D;
    }

    /** 客户端渲染包中的控制棒/颜色组写入，仅控制棒子类覆写。 */
    protected void applyClientControlValues(double level, int group) {
    }

    public int autoloaderCycle() {
        return 0;
    }

    protected boolean autoloaderRetracting() {
        return false;
    }

    protected double autoLevelUpperValue() {
        return 0.0D;
    }

    protected double autoLevelLowerValue() {
        return 0.0D;
    }

    protected double autoHeatUpperValue() {
        return 0.0D;
    }

    protected double autoHeatLowerValue() {
        return 0.0D;
    }

    protected int autoControlFunctionOrdinal() {
        return 0;
    }

    /** 供吊车控制台子类跨实例读取目标列槽位。 */
    public ItemStack itemAt(int slot) {
        return items.get(slot);
    }

    /** 供吊车控制台子类跨实例写入目标列槽位。 */
    public void setItemAt(int slot, ItemStack stack) {
        items.set(slot, stack);
    }

    public ItemStack fuelStack() {
        return items.get(SLOT_FUEL).copy();
    }

    public boolean hasFuelRod() {
        return items.get(SLOT_FUEL).getItem() instanceof RbmkFuelRodItem;
    }

    public int fuelChannelColor() {
        ItemStack fuel = items.get(SLOT_FUEL);
        return fuel.getItem() instanceof RbmkFuelRodItem rod ? rod.channelColor(fuel) : 0x304825;
    }

    /** 组件自定义流体罐；不持有该罐的子类返回 null。 */
    @Nullable
    public HbmFluidTank waterTank() {
        return null;
    }

    @Nullable
    public HbmFluidTank steamTank() {
        return null;
    }

    @Nullable
    public HbmFluidTank heaterInputTank() {
        return null;
    }

    @Nullable
    public HbmFluidTank heaterOutputTank() {
        return null;
    }

    @Nullable
    public HbmFluidTank outgasserGasTank() {
        return null;
    }

    /** Receiving (cold) coolant tank of the legacy RBMK cooler. */
    @Nullable
    public HbmFluidTank coolerInputTank() {
        return null;
    }

    /** Sending (warmed) coolant tank of the legacy RBMK cooler. */
    @Nullable
    public HbmFluidTank coolerOutputTank() {
        return null;
    }

    /** ReaSim 进水口缓存罐；仅 RbmkSteamPortBlockEntity 的进水变体覆写。 */
    @Nullable
    public HbmFluidTank steamInletTank() {
        return null;
    }

    /** ReaSim 出汽口缓存罐；仅 RbmkSteamPortBlockEntity 的出汽变体覆写。 */
    @Nullable
    public HbmFluidTank steamOutletTank() {
        return null;
    }

    /** 流体机器向 RBMK LOADER 暴露的输出罐；非流体组件返回 null。 */
    @Nullable
    public HbmFluidTank exposedOutputTank() {
        return null;
    }

    public double outgasserProgress() {
        return 0.0D;
    }

    public int reasimWater() {
        return reasimWater;
    }

    public int reasimSteam() {
        return reasimSteam;
    }

    /** 蒸汽口子类需要跨实例搬运 ReaSim 缓冲。 */
    public void addReasimWater(int amount) {
        reasimWater += amount;
    }

    public void addReasimSteam(int amount) {
        reasimSteam += amount;
    }

    public Map<String, String> diagnosticData() {
        TreeMap<String, String> data = new TreeMap<>();
        data.put("heat", stripNumber(heat));
        data.put("reasimWater", Integer.toString(reasimWater));
        data.put("reasimSteam", Integer.toString(reasimSteam));

        if (kind().acceptsFuel()) {
            data.put("fluxSlow", stripNumber(lastFlux * (1.0D - lastFluxFastRatio)));
            data.put("fluxFast", stripNumber(lastFlux * lastFluxFastRatio));
            ItemStack fuel = items.get(SLOT_FUEL);
            boolean hasFuel = fuel.getItem() instanceof RbmkFuelRodItem;
            data.put("hasRod", Boolean.toString(hasFuel));
            if (hasFuel && fuel.getItem() instanceof RbmkFuelRodItem rod) {
                data.put("f_yield", stripNumber((1.0D - RbmkFuelRodItem.depletion(fuel)) * 100.0D) + "%");
                data.put("f_xenon", stripNumber(RbmkFuelRodItem.xenon(fuel) * 100.0D) + "%");
                data.put("f_heat", stripNumber(RbmkFuelRodItem.coreHeat(fuel))
                        + " / " + stripNumber(RbmkFuelRodItem.hullHeat(fuel))
                        + " / " + stripNumber(rod.meltingPoint(fuel)));
            }
        }

        if (kind().isControl()) {
            data.put("level", stripNumber(controlLevel()));
            data.put("targetLevel", stripNumber(targetControlLevel()));
            if (kind().isAutomaticControl()) {
                data.put("levelLower", stripNumber(autoLevelLowerValue()));
                data.put("levelUpper", stripNumber(autoLevelUpperValue()));
                data.put("heatLower", stripNumber(autoHeatLowerValue()));
                data.put("heatUpper", stripNumber(autoHeatUpperValue()));
                data.put("function", Integer.toString(autoControlFunctionOrdinal()));
            } else if (isManualControlKind()) {
                data.put("startingLevel", stripNumber(startingControlLevelValue()));
                data.put("mult", stripNumber(controlMultiplier()));
                if (colorGroup() >= 0) {
                    data.put("color", Integer.toString(colorGroup()));
                }
            }
        }

        if (kind() == RbmkComponentBlock.Kind.BOILER) {
            putTankDiagnostic(data, "feed", waterTank());
            putTankDiagnostic(data, "steam", steamTank());
        } else if (kind() == RbmkComponentBlock.Kind.HEATER) {
            putTankDiagnostic(data, "feed", heaterInputTank());
            putTankDiagnostic(data, "steam", heaterOutputTank());
        } else if (kind() == RbmkComponentBlock.Kind.OUTGASSER) {
            data.put("progress", stripNumber(outgasserProgress()));
            putTankDiagnostic(data, "gas", outgasserGasTank());
        } else if (kind() == RbmkComponentBlock.Kind.COOLER) {
            putTankDiagnostic(data, "coolantIn", coolerInputTank());
            putTankDiagnostic(data, "coolantOut", coolerOutputTank());
        }
        return data;
    }

    private static void putTankDiagnostic(Map<String, String> data, String key, @Nullable HbmFluidTank tank) {
        if (tank == null) {
            return;
        }
        data.put(key + "_amt", Integer.toString(tank.amount()));
        data.put(key + "_max", Integer.toString(tank.capacity()));
        data.put(key + "_type", Integer.toString(tank.type().oldId()));
        data.put(key + "_p", "0");
    }

    private static String stripNumber(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }

    public void applyAutoControl(int function, int levelUpper, int levelLower, int heatUpper, int heatLower,
                                 boolean updateParameters) {
    }

    public void applyManualControlLevel(int percent) {
    }

    public void applyManualControlColor(int color) {
    }

    protected void setControlLevelFromData(double level) {
    }

    protected void setTargetControlLevel(double target) {
    }

    protected double controlMultiplier() {
        return 0.0D;
    }

    protected double startingControlLevelValue() {
        return 0.0D;
    }

    protected void setAutoloaderCycleFromData(int value) {
    }

    protected void setAutoControlFromData(int index, int value) {
    }

    /** 控制台扫描缓存；仅 RbmkConsoleBlockEntity 覆写。 */
    public int consoleKind(int index) {
        return -1;
    }

    public int consoleHeat(int index) {
        return 0;
    }

    public int consoleMaxHeat(int index) {
        return 1500;
    }

    public int consoleFlux(int index) {
        return 0;
    }

    public int consoleControl(int index) {
        return 0;
    }

    public int consoleColorGroup(int index) {
        return -1;
    }

    public int consoleCraneIndicator(int index) {
        return 0;
    }

    public int consoleFuelCoreHeat(int index) {
        return 0;
    }

    public int consoleFuelHullHeat(int index) {
        return 0;
    }

    public int consoleFuelDepletion(int index) {
        return 0;
    }

    public int consoleFuelXenon(int index) {
        return 0;
    }

    public int consoleFuelMaxHeat(int index) {
        return 0;
    }

    public int consoleWater(int index) {
        return 0;
    }

    public int consoleMaxWater(int index) {
        return 0;
    }

    public int consoleSteam(int index) {
        return 0;
    }

    public int consoleMaxSteam(int index) {
        return 0;
    }

    public int consoleSteamType(int index) {
        return 0;
    }

    public int consoleHeaterInput(int index) {
        return 0;
    }

    public int consoleHeaterOutput(int index) {
        return 0;
    }

    public int consoleHeaterMax(int index) {
        return 0;
    }

    public int consoleTotalFlux() {
        return 0;
    }

    public int consoleFluxHistory(int index) {
        return 0;
    }

    public int consoleFluxHistorySize() {
        return 0;
    }

    public int consoleScreenType(int index) {
        return 0;
    }

    public int consoleScreenDisplay(int index) {
        return 0;
    }

    /** 显示屏扫描缓存；仅 RbmkDisplayBlockEntity 覆写。 */
    public int displayKind(int index) {
        return -1;
    }

    public int displayHeat(int index) {
        return 0;
    }

    public int displayMaxHeat(int index) {
        return 1500;
    }

    public int displayControl(int index) {
        return 0;
    }

    public int displayColorGroup(int index) {
        return -1;
    }

    public int displayCraneIndicator(int index) {
        return 0;
    }

    public int displayFuelDepletion(int index) {
        return 0;
    }

    /** 吊车控制台状态；仅 RbmkCraneConsoleBlockEntity 覆写。 */
    public boolean craneIsSetUp() {
        return false;
    }

    @Nullable
    public BlockPos craneCenter() {
        return null;
    }

    public int craneSpanF() {
        return 0;
    }

    public int craneSpanB() {
        return 0;
    }

    public int craneSpanL() {
        return 0;
    }

    public int craneSpanR() {
        return 0;
    }

    public int craneHeight() {
        return 0;
    }

    public int craneRotationOffset() {
        return 0;
    }

    protected double craneLastTiltFront() {
        return 0.0D;
    }

    protected double craneTiltFront() {
        return 0.0D;
    }

    protected double craneLastTiltLeft() {
        return 0.0D;
    }

    protected double craneTiltLeft() {
        return 0.0D;
    }

    protected double craneLastPosFront() {
        return 0.0D;
    }

    protected double cranePosFront() {
        return 0.0D;
    }

    protected double craneLastPosLeft() {
        return 0.0D;
    }

    protected double cranePosLeft() {
        return 0.0D;
    }

    protected double craneLastProgress() {
        return 1.0D;
    }

    protected double craneProgress() {
        return 1.0D;
    }

    public boolean craneHasLoadedItem() {
        return false;
    }

    public boolean craneIsLoading() {
        return false;
    }

    public double craneLoadedHeat() {
        return 0.0D;
    }

    public double craneLoadedEnrichment() {
        return 0.0D;
    }

    public boolean craneAboveValidTarget() {
        return false;
    }

    /** One atomic renderer view, including the envelope derived from it. */
    public RenderSnapshot renderSnapshot() {
        return renderSnapshot;
    }

    public boolean isPlayerInCraneOperationArea(Player player) {
        return false;
    }

    @Nullable
    public BlockPos consoleTarget() {
        return null;
    }

    public void setConsoleTarget(BlockPos target) {
    }

    public void applyConsoleControl(int action, int value, int[] selected) {
    }

    public void rotateConsoleScan() {
    }

    public void rotateDisplayScan() {
    }

    public void cycleCraneRotation() {
    }

    public void applyCraneInput(Player player, boolean up, boolean down, boolean left, boolean right, boolean load) {
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Nullable
    @Override
    public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int containerId, net.minecraft.world.entity.player.Inventory playerInventory, Player player) {
        if (!kind().hasMenu()) {
            return null;
        }
        return new RbmkComponentMenu(containerId, playerInventory, this, this.dataAccess, worldPosition);
    }

    public net.minecraft.world.inventory.ContainerData dataAccess() {
        return dataAccess;
    }

    @Nullable
    public IFluidHandler fluidHandler(@Nullable Direction side) {
        return fluidHandler(worldPosition, side);
    }

    /**
     * Resolve the handler at the physical block position queried by a pipe.
     * RBMK fluid machines did not expose one unrestricted tank on every face
     * in 1.7.10: their subscriptions and provisions were registered at the
     * exact bottom/top/loader coordinates.  Keeping that coordinate here is
     * also what lets a column dummy represent its top output port.
     */
    @Nullable
    public IFluidHandler fluidHandler(BlockPos exposedPos, @Nullable Direction side) {
        return null;
    }

    /** 流体输出口通过相邻 RBMK LOADER 暴露时的通用方向判定。 */
    protected boolean isLoaderOutputPort(BlockPos exposedPos, Direction side) {
        if (level == null) {
            return false;
        }
        BlockPos loader = null;
        if (level.getBlockState(worldPosition.below()).is(HbmBlocks.RBMK_LOADER.get())) {
            loader = worldPosition.below();
        } else if (level.getBlockState(worldPosition.below(2)).is(HbmBlocks.RBMK_LOADER.get())) {
            loader = worldPosition.below(2);
        }
        if (loader == null) {
            return false;
        }
        return (exposedPos.equals(loader.east()) && side == Direction.WEST)
                || (exposedPos.equals(loader.west()) && side == Direction.EAST)
                || (exposedPos.equals(loader.south()) && side == Direction.NORTH)
                || (exposedPos.equals(loader.north()) && side == Direction.SOUTH)
                || (exposedPos.equals(loader.below()) && side == Direction.UP);
    }

    /**
     * The 1.7.10 neutron walker converted every stream coordinate with
     * {@code floor(0.5 + component * distance)}.  Keeping that operation in
     * one place is important for the diagonal ReaSim fan: rounding the vector
     * with block-position helpers changes which columns receive a stream.
     */
    private static int legacyRayCoordinate(double component, int distance) {
        return (int) Math.floor(0.5D + component * distance);
    }

    protected static boolean isReasimFuelKind(RbmkComponentBlock.Kind kind) {
        return kind == RbmkComponentBlock.Kind.FUEL_ROD_REASIM
                || kind == RbmkComponentBlock.Kind.FUEL_ROD_REASIM_MOD;
    }

    /** TileEntityRBMKBase.isModerated(), including the moderated control rod. */
    private static boolean isModeratedKind(RbmkComponentBlock.Kind kind) {
        return kind == RbmkComponentBlock.Kind.MODERATOR
                || kind == RbmkComponentBlock.Kind.FUEL_ROD_MOD
                || kind == RbmkComponentBlock.Kind.FUEL_ROD_REASIM_MOD
                || kind == RbmkComponentBlock.Kind.CONTROL_MOD;
    }

    protected NeutronFluxProvider.NeutronFlux rbmkIncomingSpectrum(Level level, BlockPos pos) {
        NeutronFluxProvider.NeutronFlux total = NeutronFluxProvider.NeutronFlux.ZERO;
        int range = Math.max(1, Math.min(100, HbmConfig.RBMK_FLUX_RANGE.get()));
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            NeutronFluxProvider.NeutronFlux directional = scanRbmkFluxLine(level, pos, direction, range);
            total = total.add(directional);
        }

        // ReaSim did not emit cardinal streams.  It selected one of four
        // nine-degree offsets and emitted eight rays separated by 45 degrees;
        // each ray carried 75% of the rod output.  Inverting those exact
        // floor-rounded paths here gives the same result while retaining the
        // modern buffered (target-driven) neutron pass.
        for (int rayOffset = 0; rayOffset < 4; rayOffset++) {
            double offset = Math.toRadians(rayOffset * 9.0D);
            for (int ray = 0; ray < 8; ray++) {
                double angle = offset + Math.toRadians(ray * 45.0D);
                double forwardX = Math.cos(angle);
                // Vec3.rotateAroundYDeg in 1.7.10 uses a negative Z sine.
                double forwardZ = -Math.sin(angle);
                total = total.add(scanRbmkRay(level, pos,
                        -forwardX, -forwardZ, forwardX, forwardZ,
                        range, rayOffset));
            }
        }
        return total;
    }

    private NeutronFluxProvider.NeutronFlux scanRbmkFluxLine(Level level, BlockPos origin, Direction direction, int range) {
        for (int distance = 1; distance <= range; distance++) {
            BlockPos cursor = origin.relative(direction, distance);
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, cursor);
            if (rbmk != null) {
                RbmkComponentBlock.Kind kind = rbmk.kind();
                if (kind == RbmkComponentBlock.Kind.REFLECTOR) {
                    // A reflector with efficiency below one attenuates the
                    // outbound stream and lets it continue.  Only an exact
                    // one reflects the stream back to its origin in 1.7.10.
                    if (reflectorEfficiency() == 1.0D) {
                        return reflectedFluxToSelf(level, origin, direction, distance);
                    }
                    continue;
                }
                if (kind.acceptsFuel()) {
                    // TileEntityRBMKRod only received and stopped a stream
                    // when it actually contained a rod; an empty channel was
                    // transparent to the legacy neutron walker.
                    if (rbmk.items.get(SLOT_FUEL).isEmpty()) {
                        continue;
                    }
                    // ReaSim rods emit only their eight diagonal streams.  A
                    // cardinal stream therefore stops at a loaded ReaSim rod
                    // instead of incorrectly using its full output here.
                    if (isReasimFuelKind(kind)) {
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    NeutronFluxProvider.NeutronFlux emitted = rbmk.neutronFluxSpectrum(level, origin);
                    return streamFlux(level, cursor, direction.getOpposite(), distance, emitted, true);
                }
                if (kind == RbmkComponentBlock.Kind.OUTGASSER) {
                    // An outgasser consumes a stream only while a recipe can
                    // actually run.  The legacy neutron walker continued
                    // past an idle/full outgasser instead of treating it as
                    // an unconditional barrier.
                    RecipeHolder<RbmkOutgasserRecipe> recipe = outgasserRecipe(level, rbmk.items.get(SLOT_FUEL));
                    if (recipe != null && rbmk.canAbsorbNeutronStream(level)) {
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    continue;
                }
                continue;
            }
            if (opaqueColumnHits(level, cursor) >= RbmkComponentBlock.columnHeight(level)) {
                return NeutronFluxProvider.NeutronFlux.ZERO;
            }
        }
        return NeutronFluxProvider.NeutronFlux.ZERO;
    }

    /**
     * Scan one of the eight diagonal ReaSim rays.  The scan is performed from
     * a possible receiver back toward a possible source; the source is
     * accepted only when its transient random nine-degree fan offset matches
     * this ray.  Every coordinate uses the old floor(0.5 + vector * i)
     * conversion, including the reverse lookup.
     */
    private NeutronFluxProvider.NeutronFlux scanRbmkRay(
            Level level,
            BlockPos origin,
            double reverseX,
            double reverseZ,
            double forwardX,
            double forwardZ,
            int range,
            int rayOffset) {
        for (int distance = 1; distance <= range; distance++) {
            BlockPos cursor = origin.offset(
                    legacyRayCoordinate(reverseX, distance),
                    0,
                    legacyRayCoordinate(reverseZ, distance));
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, cursor);
            if (rbmk != null) {
                RbmkComponentBlock.Kind kind = rbmk.kind();
                if (kind == RbmkComponentBlock.Kind.REFLECTOR) {
                    if (reflectorEfficiency() != 1.0D) {
                        // Non-perfect reflectors continue the original ray;
                        // they do not return flux to the source rod.
                        continue;
                    }
                    return reflectedRayFluxToSelf(level, origin, cursor,
                            forwardX, forwardZ, distance, rayOffset);
                }
                if (kind.acceptsFuel()) {
                    if (rbmk.items.get(SLOT_FUEL).isEmpty()) {
                        continue;
                    }
                    // Only a ReaSim rod can be the source of a diagonal fan;
                    // a loaded ordinary rod receives/stops a ray instead.
                    if (!isReasimFuelKind(kind)
                            || rbmk.reasimRayOffset != rayOffset
                            || rbmk.emittedFlux <= 0.0D) {
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    NeutronFluxProvider.NeutronFlux emitted =
                            NeutronFluxProvider.NeutronFlux.fromRatio(
                                    rbmk.emittedFlux * 0.75D,
                                    rbmk.emittedFastRatio);
                    return streamFluxVector(level, cursor, forwardX, forwardZ,
                            distance, emitted, true, true, null);
                }
                if (kind == RbmkComponentBlock.Kind.OUTGASSER) {
                    if (rbmk.canAbsorbNeutronStream(level)) {
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    continue;
                }
                continue;
            }
            if (opaqueColumnHits(level, cursor) >= RbmkComponentBlock.columnHeight(level)) {
                return NeutronFluxProvider.NeutronFlux.ZERO;
            }
        }
        return NeutronFluxProvider.NeutronFlux.ZERO;
    }

    private NeutronFluxProvider.NeutronFlux reflectedFluxToSelf(Level level, BlockPos origin, Direction directionToReflector, int distance) {
        if (!kind().acceptsFuel()
                || isReasimFuelKind(kind())
                || items.get(SLOT_FUEL).isEmpty()
                || emittedFlux <= 0.0D) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        NeutronFluxProvider.NeutronFlux reflected =
                NeutronFluxProvider.NeutronFlux.fromRatio(emittedFlux, emittedFastRatio);
        int[] moderatedCount = {0};
        reflected = streamFluxVector(level, origin,
                directionToReflector.getStepX(), directionToReflector.getStepZ(),
                distance, reflected, false, false, moderatedCount);
        if (reflected.total() <= 0.0D) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }

        BlockPos reflectorPos = origin.relative(directionToReflector, distance);
        RbmkComponentBlockEntity reflector = rbmkColumnAt(level, reflectorPos);
        if (reflector != null && !reflector.hasLid() && level instanceof ServerLevel serverLevel) {
            ChunkRadiationData.get(serverLevel).incrementRadiation(reflectorPos, reflected.total() * 0.05D);
        }

        // The old handler added the origin's moderated flag at the reflector,
        // then re-applied moderation for the complete count on the reflected
        // stream.  This is intentionally not a single generic multiplier.
        if (isModeratedKind(kind())) {
            moderatedCount[0]++;
        }
        if (reflected.fastRatio() > 0.0D) {
            for (int i = 0; i < moderatedCount[0]; i++) {
                reflected = moderate(reflected);
            }
        }
        return NeutronFluxProvider.NeutronFlux.fromRatio(
                reflected.total() * reflectorEfficiency(), reflected.fastRatio());
    }

    private NeutronFluxProvider.NeutronFlux reflectedRayFluxToSelf(
            Level level,
            BlockPos origin,
            BlockPos reflectorPos,
            double forwardX,
            double forwardZ,
            int distance,
            int rayOffset) {
        if (!isReasimFuelKind(kind())
                || reasimRayOffset != rayOffset
                || items.get(SLOT_FUEL).isEmpty()
                || emittedFlux <= 0.0D) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        NeutronFluxProvider.NeutronFlux reflected =
                NeutronFluxProvider.NeutronFlux.fromRatio(emittedFlux * 0.75D, emittedFastRatio);
        int[] moderatedCount = {0};
        reflected = streamFluxVector(level, origin, forwardX, forwardZ,
                distance, reflected, false, false, moderatedCount);
        if (reflected.total() <= 0.0D) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        RbmkComponentBlockEntity reflector = rbmkColumnAt(level, reflectorPos);
        if (reflector != null && !reflector.hasLid() && level instanceof ServerLevel serverLevel) {
            ChunkRadiationData.get(serverLevel).incrementRadiation(reflectorPos, reflected.total() * 0.05D);
        }
        if (isModeratedKind(kind())) {
            moderatedCount[0]++;
        }
        if (reflected.fastRatio() > 0.0D) {
            for (int i = 0; i < moderatedCount[0]; i++) {
                reflected = moderate(reflected);
            }
        }
        return NeutronFluxProvider.NeutronFlux.fromRatio(
                reflected.total() * reflectorEfficiency(), reflected.fastRatio());
    }

    private NeutronFluxProvider.NeutronFlux streamFlux(
            Level level,
            BlockPos source,
            Direction streamDirection,
            int distanceToTarget,
            NeutronFluxProvider.NeutronFlux flux,
            boolean includeTarget) {
        return streamFluxVector(level, source,
                streamDirection.getStepX(), streamDirection.getStepZ(),
                distanceToTarget, flux, includeTarget, true, null);
    }

    /** Run a legacy floor-rounded stream along either a cardinal or diagonal vector. */
    private NeutronFluxProvider.NeutronFlux streamFluxVector(
            Level level,
            BlockPos source,
            double vectorX,
            double vectorZ,
            int distanceToTarget,
            NeutronFluxProvider.NeutronFlux flux,
            boolean includeTarget,
            boolean applyReflectorReturnModeration,
            @Nullable int[] reflectedModerationCount) {
        NeutronFluxProvider.NeutronFlux current = flux;
        int moderatedCount = 0;
        RbmkComponentBlockEntity sourceRbmk = rbmkColumnAt(level, source);
        for (int step = 1; step <= distanceToTarget; step++) {
            if (current.total() <= 0.0D) {
                return NeutronFluxProvider.NeutronFlux.ZERO;
            }
            boolean targetStep = step == distanceToTarget;
            if (targetStep && !includeTarget) {
                break;
            }
            BlockPos cursor = source.offset(
                    legacyRayCoordinate(vectorX, step),
                    0,
                    legacyRayCoordinate(vectorZ, step));
            RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, cursor);
            if (rbmk != null) {
                RbmkComponentBlock.Kind kind = rbmk.kind();
                // runStreamInteraction irradiated every RBMK node before its
                // type-specific receive/control logic, including the target.
                if (!rbmk.hasLid() && level instanceof ServerLevel serverLevel) {
                    ChunkRadiationData.get(serverLevel).incrementRadiation(
                            cursor, current.total() * 0.05D);
                }
                if (isModeratedKind(kind)) {
                    moderatedCount++;
                    current = moderate(current);
                }
                if (kind.isControl()) {
                    if (rbmk.controlLevel() <= 0.0D) {
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    current = NeutronFluxProvider.NeutronFlux.fromRatio(
                            current.total() * rbmk.controlMultiplier(), current.fastRatio());
                } else if (kind == RbmkComponentBlock.Kind.REFLECTOR) {
                    if (applyReflectorReturnModeration) {
                        if (sourceRbmk != null && isModeratedKind(sourceRbmk.kind())) {
                            moderatedCount++;
                        }
                        if (current.fastRatio() > 0.0D) {
                            for (int i = 0; i < moderatedCount; i++) {
                                current = moderate(current);
                            }
                        }
                    }
                    if (reflectorEfficiency() == 1.0D) {
                        // Perfect reflection returns to the origin and cannot
                        // reach a downstream target.
                        return NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                    // A partial reflector is an outbound attenuation point;
                    // the old handler continued the same stream.
                    current = NeutronFluxProvider.NeutronFlux.fromRatio(
                            current.total() * reflectorEfficiency(), current.fastRatio());
                } else if (kind == RbmkComponentBlock.Kind.ABSORBER) {
                    current = rbmk.absorbFlux(current);
                } else if (kind == RbmkComponentBlock.Kind.OUTGASSER) {
                    if (rbmk.canAbsorbNeutronStream(level)) {
                        // The target outgasser receives this flux; an
                        // intermediate processable outgasser consumes it.
                        return targetStep ? current : NeutronFluxProvider.NeutronFlux.ZERO;
                    }
                } else if (kind.acceptsFuel() && !targetStep
                        && !rbmk.items.get(SLOT_FUEL).isEmpty()) {
                    // A loaded rod receives and stops a stream even when it is
                    // not the requested receiver.  Empty channels are the
                    // only transparent fuel nodes in the legacy walker.
                    return NeutronFluxProvider.NeutronFlux.ZERO;
                }
                if (current.total() <= 0.0D) {
                    return NeutronFluxProvider.NeutronFlux.ZERO;
                }
                continue;
            }
            int hits = opaqueColumnHits(level, cursor);
            if (hits >= RbmkComponentBlock.columnHeight(level)) {
                return NeutronFluxProvider.NeutronFlux.ZERO;
            }
            if (hits > 0) {
                double multiplier = 1.0D - (double) hits / RbmkComponentBlock.columnHeight(level);
                current = NeutronFluxProvider.NeutronFlux.fromRatio(
                        current.total() * multiplier, current.fastRatio());
                if (level instanceof ServerLevel serverLevel) {
                    ChunkRadiationData.get(serverLevel).incrementRadiation(
                            cursor, current.total() * 0.05D, 2_000.0D);
                }
            } else if (level instanceof ServerLevel serverLevel && current.total() > 0.0D) {
                ChunkRadiationData.get(serverLevel).incrementRadiation(cursor, current.total() * 0.05D);
            }
        }
        if (reflectedModerationCount != null) {
            reflectedModerationCount[0] = moderatedCount;
        }
        return current;
    }

    private static NeutronFluxProvider.NeutronFlux moderate(NeutronFluxProvider.NeutronFlux flux) {
        double efficiency = moderatorEfficiency();
        double moderatedFast = flux.fast() * efficiency;
        return new NeutronFluxProvider.NeutronFlux(flux.slow() + moderatedFast, flux.fast() - moderatedFast);
    }

    private NeutronFluxProvider.NeutronFlux absorbFlux(NeutronFluxProvider.NeutronFlux flux) {
        heat += flux.total() * absorberHeatConversion();
        setChangedAndSync();
        double efficiency = absorberEfficiency();
        if (efficiency >= 1.0D) {
            return NeutronFluxProvider.NeutronFlux.ZERO;
        }
        return NeutronFluxProvider.NeutronFlux.fromRatio(flux.total() * Math.max(0.0D, efficiency), flux.fastRatio());
    }

    private static int opaqueColumnHits(Level level, BlockPos pos) {
        int hits = 0;
        int height = RbmkComponentBlock.columnHeight(level);
        for (int y = 0; y < height; y++) {
            BlockPos target = pos.above(y);
            BlockState state = level.getBlockState(target);
            // Legacy used Block#isOpaqueCube(), not collision-shape fullness.
            if (!state.isAir() && state.isSolidRender(level, target)) {
                hits++;
            }
        }
        return hits;
    }

    public boolean triggerBreakMeltdown(Level level, BlockPos pos) {
        if (level.isClientSide || meltingDown || !kind().acceptsFuel() || meltdownsDisabled()) {
            return false;
        }
        ItemStack fuel = items.get(SLOT_FUEL);
        if (fuel.getItem() instanceof RbmkFuelRodItem && RbmkFuelRodItem.hullHeat(fuel) >= 1500.0F) {
            meltdown(level, pos);
            return true;
        }
        return false;
    }

    /** Entry point for the original ItemDyatlov, which bypassed fuel safety checks. */
    public void forceMeltdown(Level level, BlockPos pos) {
        meltdown(level, pos);
    }

    protected void meltdown(Level level, BlockPos pos) {
        if (level.isClientSide || meltingDown || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        meltingDown = true;
        Set<RbmkComponentBlockEntity> columns = connectedColumns(level, pos);
        if (columns.isEmpty()) {
            columns.add(this);
        }
        List<RbmkComponentBlockEntity> orderedColumns = new ArrayList<>(columns);
        orderedColumns.sort(Comparator
                .comparingInt((RbmkComponentBlockEntity rbmk) -> rbmk.getBlockPos().getX())
                .thenComparingInt(rbmk -> rbmk.getBlockPos().getZ())
                .thenComparingInt(rbmk -> rbmk.getBlockPos().getY()));
        List<BlockPos> boilerOutputs = new ArrayList<>();
        int minX = pos.getX();
        int maxX = pos.getX();
        int minZ = pos.getZ();
        int maxZ = pos.getZ();
        boolean digamma = false;
        int height = RbmkComponentBlock.columnHeight(level);
        for (RbmkComponentBlockEntity rbmk : orderedColumns) {
            BlockPos columnPos = rbmk.getBlockPos();
            minX = Math.min(minX, columnPos.getX());
            maxX = Math.max(maxX, columnPos.getX());
            minZ = Math.min(minZ, columnPos.getZ());
            maxZ = Math.max(maxZ, columnPos.getZ());
            ItemStack fuel = rbmk.items.get(SLOT_FUEL);
            if (fuel.getItem() instanceof RbmkFuelRodItem rod && rod.isDigammaFuel(fuel)) {
                digamma = true;
            }
            if (rbmk.kind() == RbmkComponentBlock.Kind.BOILER) {
                // TileEntityRBMKBoiler collected its fluid networks before
                // replacing its own block in onMelt(). Preserve that order;
                // after melting, kind() is no longer BOILER.
                boilerOutputs.addAll(rbmkBoilerOutputPositions(level, columnPos, height));
            }
        }

        List<RbmkMeltdownManager.ColumnSnapshot> snapshots = new ArrayList<>();
        for (RbmkComponentBlockEntity rbmk : orderedColumns) {
            BlockPos columnPos = rbmk.getBlockPos();
            int minDist = Math.min(
                    columnPos.getX() - minX,
                    Math.min(maxX - columnPos.getX(), Math.min(columnPos.getZ() - minZ, maxZ - columnPos.getZ()))
            );
            snapshots.add(rbmk.prepareMeltdownSnapshot(level, columnPos, minDist + 1, height));
        }
        int smallDim = Math.min(maxX - minX, maxZ - minZ);
        int avgX = minX + (maxX - minX) / 2;
        int avgZ = minZ + (maxZ - minZ) / 2;
        RbmkMeltdownManager.schedule(serverLevel, new RbmkMeltdownManager.Request(
                pos,
                avgX,
                avgZ,
                smallDim,
                digamma,
                level.random.nextLong(),
                snapshots,
                boilerOutputs
        ));
    }

    private RbmkMeltdownManager.ColumnSnapshot prepareMeltdownSnapshot(Level level, BlockPos pos, int reduce, int height) {
        RbmkComponentBlock.Kind meltKind = kind();
        boolean hasFuel = meltKind.acceptsFuel() && items.get(SLOT_FUEL).getItem() instanceof RbmkFuelRodItem;
        boolean hadNormalLid = lidType == LidType.NORMAL;
        clearContent();
        lidType = LidType.NONE;
        updateLidCollisionDummy();
        heat = 0.0D;
        lastFlux = 0.0D;
        lastFluxFastRatio = 0.0D;
        emittedFlux = 0.0D;
        emittedFastRatio = 0.0D;
        reasimRayOffset = 0;
        redstoneLevel = 0;
        meltingDown = true;
        setChangedAndSync();
        return new RbmkMeltdownManager.ColumnSnapshot(pos, meltKind, hasFuel, hadNormalLid, reduce, height);
    }

    void finishAsyncMeltdown() {
        meltingDown = false;
        setChangedAndSync();
    }

    private static Set<RbmkComponentBlockEntity> connectedColumns(Level level, BlockPos start) {
        Set<BlockPos> visited = new HashSet<>();
        Set<RbmkComponentBlockEntity> result = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (!visited.add(pos)) {
                continue;
            }
            BlockEntity blockEntity = level.getBlockEntity(pos);
            if (!(blockEntity instanceof RbmkComponentBlockEntity rbmk) || !rbmk.kind().isColumn()) {
                continue;
            }
            result.add(rbmk);
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                queue.add(pos.relative(direction));
            }
        }
        return result;
    }

    private static List<BlockPos> rbmkBoilerOutputPositions(Level level, BlockPos base, int height) {
        List<BlockPos> outputs = new ArrayList<>();
        // Legacy output is base.y + effectiveHeight + 1.  Modern height is
        // the total four-block column, so this is base.y + height (y + 4).
        outputs.add(base.above(height));
        if (level.getBlockState(base.below()).is(HbmBlocks.RBMK_LOADER.get())) {
            addBoilerLoaderOutputPositions(outputs, base, 1);
        } else if (level.getBlockState(base.below(2)).is(HbmBlocks.RBMK_LOADER.get())) {
            addBoilerLoaderOutputPositions(outputs, base, 2);
        }
        return outputs;
    }

    private static void addBoilerLoaderOutputPositions(List<BlockPos> outputs, BlockPos base, int offsetBelow) {
        BlockPos loader = base.below(offsetBelow);
        outputs.add(loader.east());
        outputs.add(loader.west());
        outputs.add(loader.south());
        outputs.add(loader.north());
        outputs.add(loader.below());
    }

    /**
     * The 1.7.10 RBMK fluid machines actively called tryProvide() every
     * server tick.  A capability by itself is only pull-based in the modern
     * fluid network, so mirror the old sender pass at the exact old output
     * coordinates.  The side is the receiving face (the opposite of the
     * sender's ForgeDirection).
     */
    protected void pushFluidThroughPorts(Level level, HbmFluidTank tank, List<RbmkFluidOutput> outputs) {
        for (RbmkFluidOutput output : outputs) {
            if (tank.amount() <= 0) {
                break;
            }
            FluidStack offered = HbmFluids.toNeoStack(tank.type(), tank.amount());
            int accepted = HbmFluidNetworks.fillInto(
                    level,
                    output.target(),
                    output.receivingSide(),
                    offered,
                    worldPosition,
                    true
            );
            if (accepted > 0) {
                tank.drain(tank.type(), accepted, false);
                setChanged();
            }
        }
    }

    public record RbmkFluidOutput(BlockPos target, Direction receivingSide) {
    }

    protected static boolean meltdownsDisabled() {
        try {
            return HbmConfig.RBMK_DISABLE_MELTDOWNS.get();
        } catch (IllegalStateException ignored) {
            return false;
        }
    }

    private void clientTick(Level level, BlockPos pos) {
        // Column snapshots are updated by the compact server render packet.
        if (kind().isColumn()) {
            return;
        }
        clientTickComponent(level, pos);
    }

    /** 客户端每 tick 的组件特化逻辑，默认只发布渲染快照。 */
    protected void clientTickComponent(Level level, BlockPos pos) {
        publishRenderSnapshot(false);
    }

    /** Apply only the legacy client-side crane tilt prediction. */
    public void applyClientCraneVisualInput(boolean up, boolean down, boolean left, boolean right) {
    }

    public double autoloaderPiston(float partialTick) {
        return 0.0D;
    }

    /**
     * Resolve an RBMK column from either its base block entity or one of the
     * MachineDummy segments used for the old multi-block column.  The 1.7.10
     * code consistently called RBMKBase.findCore/Compat.getTileStandard for
     * these lookups, so checking only the directly stored BE loses columns
     * when a port or neutron path touches a dummy segment.
     */
    @Nullable
    protected RbmkComponentBlockEntity rodBelow(Level level, BlockPos pos) {
        RbmkComponentBlockEntity rbmk = rbmkColumnAt(level, pos.below());
        return rbmk != null && rbmk.kind().acceptsFuel() ? rbmk : null;
    }

    @Nullable
    protected static RbmkComponentBlockEntity rbmkColumnAt(Level level, BlockPos pos) {
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (blockEntity instanceof RbmkComponentBlockEntity rbmk && rbmk.kind().isColumn()) {
            return rbmk;
        }
        if (blockEntity instanceof MachineDummyBlockEntity dummy
                && dummy.core() instanceof RbmkComponentBlockEntity rbmk
                && rbmk.kind().isColumn()) {
            return rbmk;
        }
        return null;
    }

    protected static boolean coldEnoughForAutoloader(ItemStack stack) {
        return stack.isEmpty() || !(stack.getItem() instanceof RbmkFuelRodItem) || RbmkFuelRodItem.hullHeat(stack) <= 1000.0F;
    }

    private static boolean coldEnoughForManual(ItemStack stack) {
        return stack.isEmpty() || !(stack.getItem() instanceof RbmkFuelRodItem) || RbmkFuelRodItem.hullHeat(stack) <= 200.0F;
    }

    protected static float remainingFuelPercent(ItemStack stack) {
        if (!(stack.getItem() instanceof RbmkFuelRodItem)) {
            return 0.0F;
        }
        return (float) Math.max(0.0D, Math.min(100.0D, (1.0D - RbmkFuelRodItem.depletion(stack)) * 100.0D));
    }

    /** 当前是否有一条可执行的排气机配方来吸收中子流。 */
    protected boolean canAbsorbNeutronStream(Level level) {
        return false;
    }

    private int outgasserProgressPercent() {
        return Mth.clamp(
                (int) Math.floor(outgasserProgress() * 100.0D / OUTGASSER_DURATION),
                0,
                100
        );
    }

    private void diffuseHeat(Level level, BlockPos pos) {
        RbmkComponentBlockEntity[] members = new RbmkComponentBlockEntity[5];
        members[0] = this;
        int count = 1;
        double total = this.heat;
        int totalWater = this.reasimWater;
        int totalSteam = this.reasimSteam;
        boolean distributeReasim = HbmConfig.reasimBoilers();
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            RbmkComponentBlockEntity other = rbmkColumnAt(level, pos.relative(direction));
            if (other != null) {
                members[count++] = other;
                total += other.heat;
                if (distributeReasim) {
                    totalWater += other.reasimWater;
                    totalSteam += other.reasimSteam;
                }
            }
        }
        if (count > 1) {
            double target = total / count;
            int waterEach = totalWater / count;
            int waterRemainder = totalWater % count;
            int steamEach = totalSteam / count;
            int steamRemainder = totalSteam % count;
            for (int i = 0; i < count; i++) {
                RbmkComponentBlockEntity rbmk = members[i];
                rbmk.heat += (target - rbmk.heat) * columnHeatFlow();
                if (distributeReasim) {
                    rbmk.reasimWater = waterEach;
                    rbmk.reasimSteam = steamEach;
                }
                rbmk.setChanged();
            }
            if (distributeReasim) {
                this.reasimWater += waterRemainder;
                this.reasimSteam += steamRemainder;
            }
        }
        coolPassively(count - 1);
    }

    private void boilReasimWater() {
        if (heat <= 100.0D || reasimWater <= 0 || reasimSteam >= REASIM_INTERNAL_CAPACITY) {
            return;
        }
        double availableHeat = (heat - 100.0D) / boilerHeatConsumption();
        double speed = Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_REASIM_BOILER_SPEED.get()));
        int processed = (int) Math.floor(Math.min(availableHeat, Math.min(reasimWater, REASIM_INTERNAL_CAPACITY - reasimSteam)) * speed);
        if (processed <= 0) {
            return;
        }
        reasimWater -= processed;
        reasimSteam += processed;
        heat -= processed * boilerHeatConsumption();
        setChangedAndSync();
    }

    private void coolPassively(int neighbors) {
        double clampedNeighbors = Math.max(0.0D, Math.min(4.0D, neighbors));
        double cooling = passiveCoolingInner() + (passiveCoolingEdge() - passiveCoolingInner()) * ((4.0D - clampedNeighbors) / 4.0D);
        heat = Math.max(20.0D, heat - cooling);
    }

    public boolean isManualControlKind() {
        RbmkComponentBlock.Kind kind = kind();
        return kind == RbmkComponentBlock.Kind.CONTROL
                || kind == RbmkComponentBlock.Kind.CONTROL_MOD
                || kind == RbmkComponentBlock.Kind.CONTROL_REASIM;
    }

    private static double passiveCoolingEdge() {
        return Math.max(0.0D, HbmConfig.RBMK_PASSIVE_COOLING.get());
    }

    private static double passiveCoolingInner() {
        return Math.max(0.0D, HbmConfig.RBMK_PASSIVE_COOLING_INNER.get());
    }

    private static double columnHeatFlow() {
        return Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_COLUMN_HEAT_FLOW.get()));
    }

    protected static double fuelDiffusionMod() {
        return Math.max(0.0D, HbmConfig.RBMK_FUEL_DIFFUSION_MOD.get());
    }

    protected static double fuelHeatProvision() {
        return Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_HEAT_PROVISION.get()));
    }

    protected static double boilerHeatConsumption() {
        return Math.max(0.000001D, HbmConfig.RBMK_BOILER_HEAT_CONSUMPTION.get());
    }

    protected static double controlSpeed() {
        return 0.00277D * Math.max(0.0D, HbmConfig.RBMK_CONTROL_SPEED.get());
    }

    protected static double reactivityMod() {
        return Math.max(0.0D, HbmConfig.RBMK_REACTIVITY_MOD.get());
    }

    protected static double surgeMod() {
        return Math.max(0.0D, HbmConfig.RBMK_SURGE_MOD.get());
    }

    protected static double outgasserSpeedMod() {
        return Math.max(0.0D, HbmConfig.RBMK_OUTGASSER_SPEED_MOD.get());
    }

    protected static boolean depletionEnabled() {
        return HbmConfig.RBMK_ENABLE_DEPLETION.get();
    }

    protected static boolean xenonEnabled() {
        return HbmConfig.RBMK_ENABLE_XENON.get();
    }

    private static double moderatorEfficiency() {
        return Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_MODERATOR_EFFICIENCY.get()));
    }

    private static double absorberEfficiency() {
        return Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_ABSORBER_EFFICIENCY.get()));
    }

    private static double absorberHeatConversion() {
        return Math.max(0.0D, HbmConfig.RBMK_ABSORBER_HEAT_CONVERSION.get());
    }

    private static double reflectorEfficiency() {
        return Math.max(0.0D, Math.min(1.0D, HbmConfig.RBMK_REFLECTOR_EFFICIENCY.get()));
    }

    protected final NonNullList<ItemStack> inventoryItems() {
        return items;
    }

    /**
     * 1.7.10 的 RBMK 加热器在解析换热步骤前，用槽位里的流体标识符重定向
     * 输入罐。保持该契约在本文件的共享基类中，供加热器子类调用。
     */
    protected void applyHeaterFluidIdentifier(ItemStack identifier) {
        HbmFluidTank heaterInput = heaterInputTank();
        if (heaterInput == null) {
            return;
        }
        if ((heat <= 50.0D || heaterInput.amount() <= 0)
                && identifier.getItem() instanceof FluidIdentifierItem) {
            HbmFluidDefinition selected = FluidIdentifierItem.primary(identifier);
            if (heaterInput.type() != selected) {
                heaterInput.setType(selected);
            }
        }
    }

    public void cycleSteamCompression() {
        setSteamCompression((steamCompression() + 1) & 3);
    }

    private void setSteamCompression(int value) {
        HbmFluidTank water = waterTank();
        HbmFluidTank steam = steamTank();
        if (water == null || steam == null) {
            return;
        }
        if (heat > 50.0D && water.amount() > 0) {
            return;
        }
        int next = Math.max(0, Math.min(3, value));
        if (steamCompression() == next) {
            return;
        }
        // TileEntityRBMKBoiler.cyceCompressor() converted the amount while
        // changing the actual tank type.  It did not empty the tank: STEAM,
        // HOTSTEAM and SUPERHOTSTEAM are divided by ten on each step, while
        // ULTRAHOTSTEAM wraps to STEAM and is multiplied by one thousand.
        // HbmFluidTank#setType clears its amount, so retain the old amount
        // explicitly around the type change.
        int previousCompression = steamCompressionFor(steam.type());
        if (previousCompression < 0) {
            // HbmFluidTank clears its type when the amount reaches zero;
            // legacy FluidTank retained the selected steam type in that case.
            previousCompression = steamCompression();
        }
        int previousAmount = steam.amount();
        int convertedAmount = previousAmount;
        if (previousCompression == 3 && next == 0) {
            convertedAmount = (int) Math.min((long) previousAmount * 1000L, steam.capacity());
        } else if (next == previousCompression + 1) {
            convertedAmount = previousAmount / 10;
        }
        HbmFluidDefinition nextType = steamDefinition(next);
        setSteamCompressionValue(next);
        steam.setType(nextType);
        steam.setAmount(convertedAmount);
        setChangedAndSync();
    }

    protected void setSteamCompressionValue(int value) {
    }

    private static HbmFluidDefinition steamDefinition(int compression) {
        String name = switch (compression) {
            case 1 -> "hotsteam";
            case 2 -> "superhotsteam";
            case 3 -> "ultrahotsteam";
            default -> "steam";
        };
        return HbmFluids.byName(name).orElse(HbmFluids.byName("steam").orElse(HbmFluids.none()));
    }

    private static int steamCompressionFor(HbmFluidDefinition fluid) {
        if (fluid == null || fluid.isNone()) {
            return -1;
        }
        return switch (fluid.name()) {
            case "steam" -> 0;
            case "hotsteam" -> 1;
            case "superhotsteam" -> 2;
            case "ultrahotsteam" -> 3;
            default -> -1;
        };
    }

    @Nullable
    protected static RecipeHolder<RbmkOutgasserRecipe> outgasserRecipe(Level level, ItemStack input) {
        if (input.isEmpty()) {
            return null;
        }
        return level.getRecipeManager()
                .getRecipeFor(HbmRecipeTypes.RBMK_OUTGASSER.get(), new RbmkOutgasserRecipe.Input(input), level)
                .orElse(null);
    }

    private static LidType parseLidType(String name) {
        try {
            return name == null || name.isBlank() ? LidType.NONE : LidType.valueOf(name);
        } catch (IllegalArgumentException ignored) {
            return LidType.NONE;
        }
    }

    public enum LidType {
        NONE,
        NORMAL,
        GLASS;

        public static LidType byOrdinal(int ordinal) {
            LidType[] values = values();
            return ordinal < 0 || ordinal >= values.length ? NONE : values[ordinal];
        }
    }

    public enum ConsoleScreenType {
        NONE,
        COL_TEMP,
        ROD_EXTRACTION,
        FUEL_DEPLETION,
        FUEL_POISON,
        FUEL_TEMP;

        public static ConsoleScreenType byOrdinal(int ordinal) {
            ConsoleScreenType[] values = values();
            return ordinal < 0 || ordinal >= values.length ? NONE : values[ordinal];
        }
    }

    public enum AutoControlFunction {
        LINEAR,
        QUAD_UP,
        QUAD_DOWN;

        public static AutoControlFunction byOrdinal(int ordinal) {
            AutoControlFunction[] values = values();
            return values[Math.floorMod(ordinal, values.length)];
        }

        public static AutoControlFunction byName(String name) {
            try {
                return name == null || name.isBlank() ? LINEAR : valueOf(name);
            } catch (IllegalArgumentException ignored) {
                return LINEAR;
            }
        }
    }

    @Override
    public void refreshClientRenderNeighborSnapshot() {
        if (this.level == null || !this.level.isClientSide) {
            return;
        }
        int hiddenMask = 0;
        if (kind().isColumn()) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                if (this.level.getBlockEntity(this.worldPosition.relative(direction))
                        instanceof RbmkComponentBlockEntity other && other.kind().isColumn()) {
                    hiddenMask |= 1 << direction.ordinal();
                }
            }
        }
        this.clientHiddenHorizontalFaceMask = hiddenMask;
        publishRenderSnapshot(false);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && level.isClientSide) {
            loadedOnClient = true;
            synchronized (LOADED_CLIENT_INSTANCES) {
                LOADED_CLIENT_INSTANCES.add(this);
            }
        }
        refreshClientRenderNeighborSnapshot();
        refreshAdjacentClientColumnSnapshots();
        if (level != null && level.isClientSide) {
            clientRenderSnapshotUpdater.accept(this);
        }
    }

    @Override
    public void setRemoved() {
        Level currentLevel = this.level;
        boolean notifyColumns = currentLevel != null && currentLevel.isClientSide && kind().isColumn();
        if (loadedOnClient) {
            loadedOnClient = false;
            synchronized (LOADED_CLIENT_INSTANCES) {
                LOADED_CLIENT_INSTANCES.remove(this);
            }
            clientGpuCacheDisposer.accept(this);
        }
        super.setRemoved();
        if (notifyColumns) {
            refreshAdjacentClientColumnSnapshots(currentLevel);
        }
    }

    private void refreshAdjacentClientColumnSnapshots() {
        if (this.level != null && this.level.isClientSide && kind().isColumn()) {
            refreshAdjacentClientColumnSnapshots(this.level);
        }
    }

    private void refreshAdjacentClientColumnSnapshots(Level clientLevel) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            ClientRenderNeighborSnapshot.refreshAt(clientLevel, this.worldPosition.relative(direction));
        }
    }

    public void setChangedAndSync() {
        setChanged();
        if (level != null) {
            if (level.isClientSide) {
                publishRenderSnapshot(true);
            } else if (kind().isColumn()) {
                syncColumnRenderState();
            } else {
                BlockState state = getBlockState();
                level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Mirrors {@code TileEntityLoadedBase.networkPackNT}: send immediately
     * when the compact visual state changes, and once per second otherwise so
     * a client that re-enters range cannot remain at its default state.
     */
    private void syncColumnRenderState() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        RbmkRenderSyncPayload payload = new RbmkRenderSyncPayload(
                worldPosition,
                heat,
                lastFlux,
                controlLevel(),
                reasimWater,
                reasimSteam,
                craneIndicator,
                fuelChannelColor(),
                colorGroup(),
                lidType.ordinal(),
                hasLid(),
                hasFuelRod()
        );
        long gameTime = serverLevel.getGameTime();
        if (payload.equals(lastRenderSyncPayload) && gameTime - lastRenderSyncGameTime < 20L) {
            return;
        }
        lastRenderSyncPayload = payload;
        lastRenderSyncGameTime = gameTime;
        RbmkRenderSyncPayload.sendToTracking(serverLevel, payload);
    }

    /** Applies the legacy-style compact render packet on the logical client. */
    public void applyClientRenderSync(RbmkRenderSyncPayload payload) {
        if (level == null || !level.isClientSide || !kind().isColumn()) {
            return;
        }
        heat = payload.heat();
        lastFlux = payload.flux();
        applyClientControlValues(payload.controlLevel(), payload.colorGroup());
        reasimWater = Math.max(0, Math.min(REASIM_INTERNAL_CAPACITY, payload.reasimWater()));
        reasimSteam = Math.max(0, Math.min(REASIM_INTERNAL_CAPACITY, payload.reasimSteam()));
        craneIndicator = Math.max(0, payload.craneIndicator());
        clientColumnVisualsReceived = true;
        clientVisualHasLid = payload.hasLid();
        clientVisualHasFuel = payload.hasFuel();
        clientVisualLidType = LidType.byOrdinal(payload.lidType());
        clientVisualFuelChannelColor = payload.fuelChannelColor();
        redstoneLevel = Math.max(0, Math.min(15, (int) Math.round(heat / 100.0D)));
        publishRenderSnapshot(false);
    }

    protected void publishRenderSnapshot(boolean rebuildClientSection) {
        if (level != null && level.isClientSide) {
            clientRenderSnapshotUpdater.accept(this);
            return;
        }
        this.renderSnapshot = buildRenderSnapshot(false).withGeometry(
                null, zeroVolumeBounds(worldPosition), clientRenderSnapshotRevision);
    }

    /** Captures all state used by the client renderer before geometry is attached atomically. */
    public RenderSnapshot captureClientRenderInputs() {
        return buildRenderSnapshot(true);
    }

    /** Installed by the client renderer without linking client-only classes on a dedicated server. */
    public static void setClientRenderSnapshotUpdater(Consumer<RbmkComponentBlockEntity> updater) {
        clientRenderSnapshotUpdater = Objects.requireNonNull(updater);
    }

    /** Installed by the client renderer so an unloaded instance releases only its own GPU buffers. */
    public static void setClientGpuCacheDisposer(Consumer<RbmkComponentBlockEntity> disposer) {
        clientGpuCacheDisposer = Objects.requireNonNull(disposer);
    }

    /** Refreshes every loaded client instance after one post-bake geometry generation is published. */
    public static void invalidateClientRenderSnapshotsAfterBake() {
        clientRenderSnapshotRevision++;
        ArrayList<RbmkComponentBlockEntity> loaded;
        synchronized (LOADED_CLIENT_INSTANCES) {
            loaded = new ArrayList<>(LOADED_CLIENT_INSTANCES);
        }
        for (RbmkComponentBlockEntity rbmk : loaded) {
            clientRenderSnapshotUpdater.accept(rbmk);
        }
    }

    public static long clientRenderSnapshotRevision() {
        return clientRenderSnapshotRevision;
    }

    public void publishClientRenderSnapshot(RenderSnapshot next) {
        if (level == null || !level.isClientSide) {
            return;
        }
        RenderSnapshot previous = this.renderSnapshot;
        this.renderSnapshot = Objects.requireNonNull(next);
        if (previous != null && !sameSectionCoverage(previous.bounds(), next.bounds())) {
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private RenderSnapshot buildRenderSnapshot(boolean queryClientWorld) {
        BlockState state = getBlockState();
        RbmkComponentBlock.Kind snapshotKind = state.getBlock() instanceof RbmkComponentBlock block
                ? block.kind() : RbmkComponentBlock.Kind.BLANK;
        boolean useClientColumnVisuals = queryClientWorld && clientColumnVisualsReceived && snapshotKind.isColumn();
        Direction facing = state.hasProperty(RbmkComponentBlock.FACING)
                ? state.getValue(RbmkComponentBlock.FACING) : Direction.NORTH;
        int columnHeight = RbmkComponentBlock.columnHeight();
        boolean aboveValidTarget = queryClientWorld && level != null && level.isClientSide
                && snapshotKind == RbmkComponentBlock.Kind.CRANE_CONSOLE && craneAboveValidTarget();
        return new RenderSnapshot(
                state, snapshotKind, facing, columnHeight,
                autoloaderPistonPreviousValue(), autoloaderPistonForData(),
                craneCenter() == null ? null : craneCenter().immutable(),
                craneSpanF(), craneSpanB(), craneSpanL(), craneSpanR(), craneHeight(), craneRotationOffset(),
                craneLastTiltFront(), craneTiltFront(), craneLastTiltLeft(), craneTiltLeft(),
                craneLastPosFront(), cranePosFront(), craneLastPosLeft(), cranePosLeft(),
                craneLastProgress(), craneProgress(),
                craneHasLoadedItem(), craneIsLoading(), aboveValidTarget,
                craneLoadedHeat(), craneLoadedEnrichment(),
                this.clientHiddenHorizontalFaceMask,
                lastControlLevel(), controlLevel(),
                useClientColumnVisuals ? clientVisualHasLid : hasLid(),
                useClientColumnVisuals ? clientVisualLidType : lidType(),
                useClientColumnVisuals ? clientVisualHasFuel : hasFuelRod(),
                useClientColumnVisuals ? clientVisualFuelChannelColor : fuelChannelColor(),
                lastFlux, colorGroup(),
                null, zeroVolumeBounds(worldPosition), clientRenderSnapshotRevision
        );
    }

    private static AABB zeroVolumeBounds(BlockPos pos) {
        return new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean sameSectionCoverage(AABB first, AABB second) {
        return section(first.minX) == section(second.minX)
                && section(inclusiveMaximum(first.minX, first.maxX)) == section(inclusiveMaximum(second.minX, second.maxX))
                && section(first.minY) == section(second.minY)
                && section(inclusiveMaximum(first.minY, first.maxY)) == section(inclusiveMaximum(second.minY, second.maxY))
                && section(first.minZ) == section(second.minZ)
                && section(inclusiveMaximum(first.minZ, first.maxZ)) == section(inclusiveMaximum(second.minZ, second.maxZ));
    }

    private static int section(double coordinate) {
        return SectionPos.blockToSectionCoord(Mth.floor(coordinate));
    }

    private static double inclusiveMaximum(double min, double max) {
        return max > min ? Math.nextDown(max) : max;
    }

    public record RenderSnapshot(
            BlockState blockState, RbmkComponentBlock.Kind kind, Direction facing, int columnHeight,
            double previousAutoloaderPiston, double autoloaderPiston,
            @Nullable BlockPos craneCenter,
            int craneSpanF, int craneSpanB, int craneSpanL, int craneSpanR,
            int craneHeight, int craneRotationOffset,
            double previousCraneTiltFront, double craneTiltFront,
            double previousCraneTiltLeft, double craneTiltLeft,
            double previousCranePosFront, double cranePosFront,
            double previousCranePosLeft, double cranePosLeft,
            double previousCraneProgress, double craneProgress,
            boolean craneHasLoadedItem, boolean craneIsLoading, boolean craneAboveValidTarget,
            double craneLoadedHeat, double craneLoadedEnrichment,
            int hiddenHorizontalFaceMask,
            double previousControlLevel, double controlLevel,
            boolean hasLid, LidType lidType, boolean hasFuelRod, int fuelChannelColor,
            double lastFlux, int colorGroup,
            Object geometryToken, AABB bounds, long geometryRevision
    ) {
        public RenderSnapshot withGeometry(Object token, AABB renderedBounds, long revision) {
            return new RenderSnapshot(
                    blockState, kind, facing, columnHeight,
                    previousAutoloaderPiston, autoloaderPiston,
                    craneCenter, craneSpanF, craneSpanB, craneSpanL, craneSpanR,
                    craneHeight, craneRotationOffset,
                    previousCraneTiltFront, craneTiltFront,
                    previousCraneTiltLeft, craneTiltLeft,
                    previousCranePosFront, cranePosFront,
                    previousCranePosLeft, cranePosLeft,
                    previousCraneProgress, craneProgress,
                    craneHasLoadedItem, craneIsLoading, craneAboveValidTarget,
                    craneLoadedHeat, craneLoadedEnrichment, hiddenHorizontalFaceMask,
                    previousControlLevel, controlLevel,
                    hasLid, lidType, hasFuelRod, fuelChannelColor, lastFlux, colorGroup,
                    token, renderedBounds, revision);
        }

        public double autoloaderPiston(float partialTick) {
            return previousAutoloaderPiston + (autoloaderPiston - previousAutoloaderPiston) * partialTick;
        }

        public double craneTiltFront(float partialTick) {
            return previousCraneTiltFront + (craneTiltFront - previousCraneTiltFront) * partialTick;
        }

        public double craneTiltLeft(float partialTick) {
            return previousCraneTiltLeft + (craneTiltLeft - previousCraneTiltLeft) * partialTick;
        }

        public double cranePosFront(float partialTick) {
            return previousCranePosFront + (cranePosFront - previousCranePosFront) * partialTick;
        }

        public double cranePosLeft(float partialTick) {
            return previousCranePosLeft + (cranePosLeft - previousCranePosLeft) * partialTick;
        }

        public double craneProgress(float partialTick) {
            return previousCraneProgress + (craneProgress - previousCraneProgress) * partialTick;
        }

        public boolean hiddenHorizontalFace(Direction direction) {
            return (hiddenHorizontalFaceMask & 1 << direction.ordinal()) != 0;
        }
    }

    @Override
    public int getContainerSize() {
        return SLOT_COUNT;
    }

    @Override
    public boolean isEmpty() {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public ItemStack getItem(int slot) {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            setChangedAndSync();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack);
        if (!stack.isEmpty() && stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChangedAndSync();
    }

    @Override
    public boolean stillValid(Player player) {
        if (MachineDummyMenuAccess.validDummyAccess(this, player)) {
            return true;
        }
        // TileEntityMachineBase/TileEntityRBMKActiveBase used the same
        // 128-block-squared menu validity check for every RBMK GUI in 1.7.10.
        double maxDistance = 128.0D;
        return level != null
                && level.getBlockEntity(worldPosition) == this
                && player.distanceToSqr(worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= maxDistance;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (kind() == RbmkComponentBlock.Kind.AUTOLOADER) {
            return slot >= AUTOLOADER_INPUT_START
                    && slot < AUTOLOADER_INPUT_END
                    && stack.getItem() instanceof RbmkFuelRodItem
                    && remainingFuelPercent(stack) >= autoloaderCycle();
        }
        // The legacy outgasser accepts its recipe input in slot 0.  Check this
        // before the generic RBMK fuel slot rule: an outgasser is not a fuel
        // column, so routing slot 0 through acceptsFuel() would reject every
        // valid recipe item.
        if (kind() == RbmkComponentBlock.Kind.OUTGASSER) {
            return slot == SLOT_FUEL
                    && !stack.isEmpty()
                    && (level == null || level.isClientSide || outgasserRecipe(level, stack) != null);
        }
        if (slot == SLOT_FUEL) {
            return (kind().acceptsFuel() || kind() == RbmkComponentBlock.Kind.STORAGE) && stack.getItem() instanceof RbmkFuelRodItem;
        }
        if (kind() == RbmkComponentBlock.Kind.STORAGE) {
            return stack.getItem() instanceof RbmkFuelRodItem;
        }
        return kind() == RbmkComponentBlock.Kind.STORAGE;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        if (kind() == RbmkComponentBlock.Kind.OUTGASSER) {
            return TWO_SLOTS;
        }
        if (kind() == RbmkComponentBlock.Kind.STORAGE) {
            return STORAGE_SLOTS;
        }
        if (kind() == RbmkComponentBlock.Kind.AUTOLOADER && autoloaderPistonForData() <= 0.0D) {
            return AUTOLOADER_SLOTS;
        }
        return new int[0];
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        if (kind() == RbmkComponentBlock.Kind.AUTOLOADER) {
            return slot >= AUTOLOADER_OUTPUT_START && slot < AUTOLOADER_OUTPUT_END && autoloaderPistonForData() <= 0.0D;
        }
        if (kind() == RbmkComponentBlock.Kind.OUTGASSER) {
            return slot == SLOT_BUFFER;
        }
        return kind() == RbmkComponentBlock.Kind.STORAGE;
    }

    @Override
    public void clearContent() {
        items.clear();
    }

    @Override
    public void dropContents(Level level, BlockPos pos) {
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, stack.copy()));
            }
        }
        clearContent();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putDouble("heat", heat);
        tag.putDouble("lastFlux", lastFlux);
        tag.putDouble("lastFluxFastRatio", lastFluxFastRatio);
        tag.putDouble("emittedFlux", emittedFlux);
        tag.putDouble("emittedFastRatio", emittedFastRatio);
        tag.putInt("redstoneLevel", redstoneLevel);
        tag.putInt("reasimWater", reasimWater);
        tag.putInt("reasimSteam", reasimSteam);
        tag.putString("lidType", lidType.name());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        items.clear();
        ContainerHelper.loadAllItems(tag, items, registries);
        heat = tag.getDouble("heat");
        lastFlux = tag.getDouble("lastFlux");
        lastFluxFastRatio = Math.max(0.0D, Math.min(1.0D, tag.getDouble("lastFluxFastRatio")));
        emittedFlux = Math.max(0.0D, tag.getDouble("emittedFlux"));
        emittedFastRatio = Math.max(0.0D, Math.min(1.0D, tag.getDouble("emittedFastRatio")));
        redstoneLevel = tag.getInt("redstoneLevel");
        reasimWater = Math.max(0, Math.min(REASIM_INTERNAL_CAPACITY, tag.getInt("reasimWater")));
        reasimSteam = Math.max(0, Math.min(REASIM_INTERNAL_CAPACITY, tag.getInt("reasimSteam")));
        craneIndicator = tag.getInt("craneIndicator");
        lidType = parseLidType(tag.getString("lidType"));
        if (level == null || level.isClientSide) {
            if (level != null && level.isClientSide && kind().isColumn()) {
                // Chunk-load data remains the authoritative initial visual
                // state. Subsequent per-tick updates use the compact packet.
                clientColumnVisualsReceived = true;
                clientVisualHasLid = hasLid();
                clientVisualHasFuel = hasFuelRod();
                clientVisualLidType = lidType;
                clientVisualFuelChannelColor = fuelChannelColor();
            }
            publishRenderSnapshot(true);
        }
    }

    private static void loadIntArray(CompoundTag tag, String key, int[] target, int fallback) {
        int[] source = tag.getIntArray(key);
        java.util.Arrays.fill(target, fallback);
        System.arraycopy(source, 0, target, 0, Math.min(source.length, target.length));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        saveAdditional(tag, registries);
        // TileEntityRBMKBase serialized this transient lamp counter in its
        // network packet, but never in writeToNBT().  Keep it out of disk
        // saves while retaining the old client/display update.
        tag.putInt("craneIndicator", craneIndicator);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    protected final class RbmkFluidHandler implements IFluidHandler {
        private final BlockPos exposedPos;
        @Nullable
        private final Direction side;

        public RbmkFluidHandler(BlockPos exposedPos, @Nullable Direction side) {
            this.exposedPos = exposedPos;
            this.side = side;
        }

        @Override
        public int getTanks() {
            return componentTankCount();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return componentFluidInTank(tank);
        }

        @Override
        public int getTankCapacity(int tank) {
            return componentTankCapacity(tank);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return componentCanFill(exposedPos, side) && componentIsFluidValid(tank, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return componentCanFill(exposedPos, side) ? componentFill(resource, action) : 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            return componentCanDrain(exposedPos, side) ? componentDrain(resource, action) : FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            return componentCanDrain(exposedPos, side) ? componentDrain(maxDrain, action) : FluidStack.EMPTY;
        }
    }

    protected boolean componentCanFill(BlockPos exposedPos, @Nullable Direction side) {
        return false;
    }

    protected boolean componentCanDrain(BlockPos exposedPos, @Nullable Direction side) {
        return false;
    }

    /** 流体机器通用的注入口：底面或无限面。 */
    protected boolean isBottomFillPort(BlockPos exposedPos, @Nullable Direction side) {
        return side == null || (exposedPos.equals(worldPosition) && side == Direction.DOWN);
    }

    /** 流体机器通用的输出口：顶部、无限面或相邻 LOADER。 */
    protected boolean isColumnDrainPort(BlockPos exposedPos, @Nullable Direction side) {
        if (side == null) {
            return true;
        }
        if (exposedPos.equals(worldPosition.above(RbmkComponentBlock.columnHeight(level)))
                && side == Direction.DOWN) {
            return true;
        }
        return isLoaderOutputPort(exposedPos, side);
    }

    protected int componentTankCount() {
        return 0;
    }

    protected FluidStack componentFluidInTank(int tank) {
        return FluidStack.EMPTY;
    }

    protected int componentTankCapacity(int tank) {
        return 0;
    }

    protected boolean componentIsFluidValid(int tank, FluidStack stack) {
        return false;
    }

    protected int componentFill(FluidStack resource, IFluidHandler.FluidAction action) {
        return 0;
    }

    protected FluidStack componentDrain(FluidStack resource, IFluidHandler.FluidAction action) {
        return FluidStack.EMPTY;
    }

    protected FluidStack componentDrain(int maxDrain, IFluidHandler.FluidAction action) {
        return FluidStack.EMPTY;
    }
}
