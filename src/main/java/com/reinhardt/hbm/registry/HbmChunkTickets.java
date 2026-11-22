package com.reinhardt.hbm.registry;

import com.reinhardt.hbm.ReinhardtsHBM;
import com.reinhardt.hbm.blockentity.FrackingTowerBlockEntity;
import com.reinhardt.hbm.blockentity.TransporterRocketBlockEntity;
import com.reinhardt.hbm.config.HbmConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

public final class HbmChunkTickets {
    public static final TicketController LAUNCHER_MISSILES = new TicketController(ReinhardtsHBM.id("launcher_missiles"));
    public static final TicketController ARTILLERY_PROJECTILES =
            new TicketController(ReinhardtsHBM.id("artillery_projectiles"));
    public static final TicketController DELIVERY_DRONES =
            new TicketController(ReinhardtsHBM.id("delivery_drones"));
    /** Persistent one-chunk ticking ticket owned by each placed fracking-tower controller. */
    public static final TicketController FRACKING_TOWERS =
            new TicketController(ReinhardtsHBM.id("fracking_towers"), HbmChunkTickets::validateFrackingTowerTickets);
    /** The old transporter platform always kept its controller chunk ticking. */
    public static final TicketController TRANSPORTER_ROCKETS =
            new TicketController(ReinhardtsHBM.id("transporter_rockets"), HbmChunkTickets::validateTransporterRocketTickets);

    private HbmChunkTickets() {
    }

    public static void register(RegisterTicketControllersEvent event) {
        event.register(LAUNCHER_MISSILES);
        event.register(ARTILLERY_PROJECTILES);
        event.register(DELIVERY_DRONES);
        event.register(FRACKING_TOWERS);
        event.register(TRANSPORTER_ROCKETS);
    }

    /**
     * A block ticket survives a server restart, so validate that its source still
     * is a fracking-tower controller before NeoForge re-installs it.  Querying the
     * source block entity deliberately loads only that source chunk during server
     * startup; this prevents world-edit or corrupted-save removals from leaving a
     * permanent orphan ticket behind.
     */
    private static void validateFrackingTowerTickets(ServerLevel level, TicketHelper tickets) {
        for (BlockPos source : tickets.getBlockTickets().keySet()) {
            if (!HbmConfig.FRACKING_TOWER_CHUNK_LOADING.get()
                    || !(level.getBlockEntity(source) instanceof FrackingTowerBlockEntity)) {
                tickets.removeAllTickets(source);
            }
        }
    }

    private static void validateTransporterRocketTickets(ServerLevel level, TicketHelper tickets) {
        for (BlockPos source : tickets.getBlockTickets().keySet()) {
            if (!(level.getBlockEntity(source) instanceof TransporterRocketBlockEntity)) {
                tickets.removeAllTickets(source);
            }
        }
    }
}
