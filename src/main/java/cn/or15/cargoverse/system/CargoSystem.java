package cn.or15.cargoverse.system;

import cn.or15.cargoverse.block.CargoDockingConnectorInteractionHandler;
import cn.or15.cargoverse.block.DecalInteractionHandler;
import cn.or15.cargoverse.cargo.transport.CargoTransportScheduler;
import cn.or15.cargoverse.cargo.CargoInstanceRepository;
import cn.or15.cargoverse.cargo.CargoPhysicalRefreshService;
import cn.or15.cargoverse.cargo.CargoProtectionHandler;
import cn.or15.cargoverse.cargo.CargoVisualEffects;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.data.ItemCargoCatalogSync;
import cn.or15.cargoverse.maintenance.CargoAssetMaintenance;
import cn.or15.cargoverse.trade.CargoTransferOrderService;
import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModFluids;
import cn.or15.cargoverse.registry.ModItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.DyeColor;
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
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        output.accept(ModItems.CARGO_BUILDER.get());
        output.accept(ModItems.CARGO_BLUEPRINT.get());
        output.accept(ModItems.CARGO_BLUEPRINT_PRINTER.get());
        ModItems.INDUSTRY_MATERIALS.forEach(material -> output.accept(material.get()));
        output.accept(ModItems.INDUSTRIAL_SEALANT_BUCKET.get());
        ModFluids.PROCESS_LIQUIDS.forEach(liquid -> output.accept(liquid.bucket()));
        output.accept(ModItems.CARGO_INFORMATION_PDA.get());
        output.accept(ModItems.CARGO_DOCKING_CONNECTOR.get());
        output.accept(ModItems.CARGO_DOCKING_PORT.get());
        output.accept(ModItems.FREIGHT_ELECTROMAGNET.get());
        output.accept(ModItems.MAGNETIC_BOARD.get());
        output.accept(ModItems.CARGO_RAIL.get());
        output.accept(ModItems.CARGO_RAIL_STOP.get());
        output.accept(ModItems.CARGO_RAIL_INTERFACE.get());
        output.accept(ModItems.CARGO_BLOCK_BLACK.get());
        output.accept(ModItems.CARGO_BLOCK_WHITE.get());
        output.accept(ModItems.CARGO_BLOCK_RED.get());
        output.accept(ModItems.CARGO_BLOCK_ORANGE.get());
        output.accept(ModItems.CARGO_BLOCK_YELLOW.get());
        output.accept(ModItems.CARGO_BLOCK_LIME.get());
        output.accept(ModItems.CARGO_BLOCK_GREEN.get());
        output.accept(ModItems.CARGO_BLOCK_BLUE.get());
        output.accept(ModItems.CARGO_BLOCK_LIGHT_BLUE.get());
        output.accept(ModItems.CARGO_BLOCK_MAGENTA.get());
        output.accept(ModItems.CARGO_BLOCK_PINK.get());
        output.accept(ModItems.CARGO_BLOCK_GRAY.get());
        output.accept(ModItems.CARGO_BLOCK_LIGHT_GRAY.get());
        output.accept(ModItems.CARGO_BLOCK_CYAN.get());
        output.accept(ModItems.CARGO_BLOCK_PURPLE.get());
        output.accept(ModItems.CARGO_BLOCK_BROWN.get());
        output.accept(ModItems.CARGO_MASS_PLACEHOLDER.get());
        for (DyeColor color : DyeColor.values()) {
            output.accept(ModItems.CARGO_PERFORATED_PLATES.get(color).get());
        }
        for (DyeColor color : DyeColor.values()) {
            output.accept(ModItems.CARGO_PERFORATED_SHELVES.get(color).get());
        }
        ModBlocks.DECAL_TYPES.forEach(type ->
            output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.MANUFACTURER_DECAL_TYPES.forEach(type ->
            output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.MANUFACTURER_LETTER_DECAL_TYPES.forEach(type ->
            output.accept(ModItems.DECALS.get(type).get()));
        ModBlocks.WARNING_DECAL_TYPES.forEach(type ->
            output.accept(ModItems.DECALS.get(type).get()));
        output.accept(ModItems.CARGO_CLASS_DECAL_MARKER.get());
        output.accept(ModItems.AFFIX_DECAL_MARKER.get());
    }

    private CargoSystem() {
    }
}
