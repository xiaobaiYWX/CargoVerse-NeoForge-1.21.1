package cn.or15.cargoverse.trade.visual;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

/** Shared world-space target sampling for cosmetic cargo drone flights. */
public final class CargoDroneVisuals {
    private static volatile Consumer<BlockEntity> clientFlightListener = terminal -> {};

    public static void bindClientFlightListener(Consumer<BlockEntity> listener) {
        clientFlightListener = listener;
    }

    public static void syncClientFlight(BlockEntity terminal) {
        if (terminal.getLevel() != null && terminal.getLevel().isClientSide()) {
            clientFlightListener.accept(terminal);
        }
    }

    public static void committed(ServerLevel level, BlockPos terminalPos, long cargoId) {
        var terminal=level.getBlockEntity(terminalPos);
        boolean playerTerminal = terminal instanceof PlayerCargoTerminalBlockEntity;
        if (!(terminal instanceof ContainerLoaderBlockEntity) && !(terminal instanceof CargoUnloaderBlockEntity) && !playerTerminal) return;
        var current = terminal instanceof ContainerLoaderBlockEntity loader ? loader.transferFlight()
            : terminal instanceof CargoUnloaderBlockEntity unloader ? unloader.transferFlight()
            : ((PlayerCargoTerminalBlockEntity)terminal).transferFlight();
        // Busy visuals drop the trigger, not the trade. Do not resolve another target or queue a replay.
        if (current.playing(level.getGameTime(), playerTerminal || terminal instanceof CargoUnloaderBlockEntity unloader && unloader.isSupply() ? 2 : 1)) return;
        var target = snapshotTarget(level, terminalPos, cargoId);
        if (target == null) return;
        var flight=new CargoDroneFlight(level.getGameTime(),target,terminal instanceof CargoUnloaderBlockEntity
            || terminal instanceof PlayerCargoTerminalBlockEntity player && player.terminalType()==PlayerCargoTerminalType.UNLOADER);
        if (terminal instanceof ContainerLoaderBlockEntity loader) loader.playTransferFlight(flight);
        else if (terminal instanceof CargoUnloaderBlockEntity unloader) unloader.playTransferFlight(flight);
        else if (terminal instanceof PlayerCargoTerminalBlockEntity player) player.playTransferFlight(flight);
    }
    /** Freeze the cargo centre and pickup height in world coordinates when the flight starts. */
    public static Vec3 snapshotTarget(ServerLevel level, BlockPos terminalPos, long cargoId) {
        var asset=CargoInstanceRepository.get(level).peekById(cargoId);
        if (asset==null || asset.physical()==null) return null;
        var physical=asset.physical();
        if (!physical.dimensionId().equals(level.dimension().location().toString())) return null;
        var physics=CargoPhysicsAdapters.current().getState(level,physical).orElse(null);
        // Never substitute a moving structure's storage-space coordinates.
        if (physics==null && !physical.physicsProvider().isBlank()) return null;
        Vec3 target=physics==null
            ? Vec3.atLowerCornerOf(physical.origin()).add(physical.sizeX()/2d,physical.sizeY(),physical.sizeZ()/2d)
            : new Vec3(physics.posX(),physics.posY()+Math.max(1,physical.sizeY())/2d,physics.posZ());
        target=target.add(0,.15,0);
        if (!Double.isFinite(target.lengthSqr()) || target.distanceToSqr(terminalPos.getCenter())>256d*256d) return null;
        return target;
    }

    private CargoDroneVisuals() {}
}
