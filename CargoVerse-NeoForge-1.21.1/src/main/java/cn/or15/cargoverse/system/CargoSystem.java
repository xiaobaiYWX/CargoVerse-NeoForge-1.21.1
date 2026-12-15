package cn.or15.cargoverse.system;

import cn.or15.cargoverse.block.CargoDockingConnectorInteractionHandler;
import cn.or15.cargoverse.block.DecalInteractionHandler;
import cn.or15.cargoverse.cargo.transport.CargoTransportScheduler;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoOwnershipOutlines;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.CargoProtectionHandler;
import cn.or15.cargoverse.cargo.CargoVisualEffects;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoCatalogSync;
import cn.or15.cargoverse.maintenance.CargoAssetMaintenance;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.IEventBus;

/** 货柜系统：货柜模板、物理货柜运行数据、轨道、对接与贴花。 */
public final class CargoSystem {
    public static void registerGameEvents(IEventBus gameBus) {
        gameBus.addListener(CargoDataReloadListener::onAddReloadListeners);
        gameBus.addListener(CargoDataReloadListener::onTagsUpdated);
        gameBus.addListener(ItemCargoCatalogSync::onDatapackSync);
        gameBus.addListener(CargoAssetMaintenance::onLogin);
        gameBus.addListener(CargoTransferOrderService::onLogout);
        gameBus.addListener(CargoTransferOrderService::onDimensionChange);
        gameBus.addListener(CargoTransferOrderService::onServerStopped);
        gameBus.addListener(CargoAssetMaintenance::onLogout);
        gameBus.addListener(DecalInteractionHandler::onRightClickBlock);
        gameBus.register(CargoDockingConnectorInteractionHandler.class);
        gameBus.register(CargoProtectionHandler.class);
    }

    public static void tick(MinecraftServer server) {
        CargoInstanceRepository.tickSpatialIndexes(server);
        CargoPhysicalRefreshService.tick(server);
        CargoTransportScheduler.tick(server);
        CargoTransferOrderService.tick(server);
        CargoVisualEffects.tick(server);
        CargoOwnershipOutlines.tick(server);
    }

    private CargoSystem() {
    }
}
