package cn.or15.cargoverse.trade.visual;

import cn.or15.cargoverse.blockentity.CargoUnloaderBlockEntity;
import cn.or15.cargoverse.blockentity.ContainerLoaderBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerCargoTerminalBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerCargoTerminalType;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.physics.CargoPhysicsSnapshotCache;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Called after commit only; reads the actual-world cargo position once. */
public final class CargoDroneVisuals {
    public static void committed(ServerLevel level, BlockPos terminalPos, long cargoId) {
        var terminal=level.getBlockEntity(terminalPos);
        boolean playerTerminal = terminal instanceof PlayerCargoTerminalBlockEntity;
        if (!(terminal instanceof ContainerLoaderBlockEntity) && !(terminal instanceof CargoUnloaderBlockEntity) && !playerTerminal) return;
        var current = terminal instanceof ContainerLoaderBlockEntity loader ? loader.transferFlight()
            : terminal instanceof CargoUnloaderBlockEntity unloader ? unloader.transferFlight()
            : ((PlayerCargoTerminalBlockEntity)terminal).transferFlight();
        // Busy visuals drop the trigger, not the trade. Do not resolve another target or queue a replay.
        if(current.playing(level.getGameTime(),playerTerminal?2:1))return;
        var asset=CargoInstanceRepository.get(level).peekById(cargoId);
        if (asset==null || asset.physical()==null) return;
        var physical=asset.physical();
        if (!physical.dimensionId().equals(level.dimension().location().toString())) return;
        var physics=CargoPhysicsSnapshotCache.get(level,cargoId,physical).orElse(null);
        // Never substitute a moving structure's storage-space coordinates.
        if (physics==null && !physical.physicsProvider().isBlank()) return;
        Vec3 target=physics==null
            ? Vec3.atLowerCornerOf(physical.origin()).add(physical.sizeX()/2d,physical.sizeY(),physical.sizeZ()/2d)
            : new Vec3(physics.posX(),physics.posY()+Math.max(1,physical.sizeY())/2d,physics.posZ());
        target=target.add(0,.15,0);
        if (!Double.isFinite(target.lengthSqr()) || target.distanceToSqr(terminalPos.getCenter())>256d*256d) return;
        var flight=new CargoDroneFlight(level.getGameTime(),target,terminal instanceof CargoUnloaderBlockEntity
            || terminal instanceof PlayerCargoTerminalBlockEntity player && player.terminalType()==PlayerCargoTerminalType.UNLOADER);
        if (terminal instanceof ContainerLoaderBlockEntity loader) loader.playTransferFlight(flight);
        else if (terminal instanceof CargoUnloaderBlockEntity unloader) unloader.playTransferFlight(flight);
        else if (terminal instanceof PlayerCargoTerminalBlockEntity player) player.playTransferFlight(flight);
    }
    private CargoDroneVisuals() {}
}
