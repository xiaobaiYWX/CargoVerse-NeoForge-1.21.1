package cn.or15.cargoverse.network;

import cn.or15.cargoverse.locator.CargoLocatorType;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Common-side bridge for client-bound payloads.
 *
 * <p>The network package must remain safe to load on a dedicated server, so it
 * cannot reference client classes directly. The physical client installs one
 * handler during client initialization; payload handlers then make a normal
 * virtual call instead of resolving a client class through reflection for
 * every received packet.</p>
 */
public final class ClientPacketDispatcher {
    private static final Handler NOOP = new Handler() {
    };

    private static volatile Handler handler = NOOP;

    public static void bind(Handler clientHandler) {
        handler = Objects.requireNonNull(clientHandler, "clientHandler");
    }

    public static void updateCargoInfo(boolean found, List<String> lines) {
        handler.updateCargoInfo(found, lines);
    }

    public static void flashCargoDamage(CargoDamageFlashPacket packet) {
        handler.flashCargoDamage(packet);
    }

    public static void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        handler.syncTradeMapStructureMarkers(entries);
    }

    public static void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds) {
        handler.syncTradeMapTradePointMarkers(entries, removedMarkerIds);
    }

    public static void openNavigationMarkScreen(BlockPos pos, String name,
                                                boolean shared, boolean editable) {
        handler.openNavigationMarkScreen(pos, name, shared, editable);
    }

    public static void openPlayerTradeBeaconSettings(BlockPos pos,
                                                     String name) {
        handler.openPlayerTradeBeaconSettings(pos, name);
    }

    public static void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                              String tradePointId) {
        handler.openProductionLineTerminalAdminScreen(pos, tradePointId);
    }

    public static void openCargoManufacturingPlatformAdminScreen(
        BlockPos pos, String tradePointId, String spawnPointId) {
        handler.openCargoManufacturingPlatformAdminScreen(pos, tradePointId,
            spawnPointId);
    }

    public static void openCargoManufacturingOrder(
        OpenCargoManufacturingOrderPacket packet) {
        handler.openCargoManufacturingOrder(packet);
    }

    public static void openCargoTransferOrder(
        CargoTransferOrderPacket packet) {
        handler.openCargoTransferOrder(packet);
    }

    public static void openLicenseRegistrationAdminScreen(
        BlockPos pos, String tradePointId, String spawnPointId) {
        handler.openLicenseRegistrationAdminScreen(pos, tradePointId,
            spawnPointId);
    }

    public static void openCargoLocatorAdminScreen(
        BlockPos pos, CargoLocatorType type, String locatorId,
        int offsetX, int offsetY, int offsetZ,
        int widthX, int widthY, int widthZ) {
        handler.openCargoLocatorAdminScreen(pos, type, locatorId, offsetX,
            offsetY, offsetZ, widthX, widthY, widthZ);
    }

    public static void openTradePointInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId, String tradePointDefinitionId) {
        handler.openTradePointInformationCabinetAdminScreen(pos, tradePointId,
            tradePointDefinitionId);
    }

    public static void openWarehouseInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId) {
        handler.openWarehouseInformationCabinetAdminScreen(pos, tradePointId);
    }

    public static void openItemVendingMachineAdminScreen(
        BlockPos pos, String tradePointId) {
        handler.openItemVendingMachineAdminScreen(pos, tradePointId);
    }

    public static void openContainerLoaderAdminScreen(
        BlockPos pos, String tradePointId, String locatorBindings) {
        handler.openContainerLoaderAdminScreen(pos, tradePointId,
            locatorBindings);
    }

    public static void openCargoUnloaderAdminScreen(
        BlockPos pos, String tradePointId, String locatorBindings) {
        handler.openCargoUnloaderAdminScreen(pos, tradePointId,
            locatorBindings);
    }

    public static void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        handler.pressWorldUiButton(packet);
    }

    public static void beginWorldUiSliderSession(
        WorldUiSliderSessionPacket packet) {
        handler.beginWorldUiSliderSession(packet);
    }

    public static void syncTradeMapNavigationMarkers(
        List<TradeMapNavigationMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullSnapshot) {
        handler.syncTradeMapNavigationMarkers(entries, removedMarkerIds,
            fullSnapshot);
    }

    public static void syncTradeMapWorldIdentity(String fingerprint) {
        handler.syncTradeMapWorldIdentity(fingerprint);
    }

    public static void syncPlayerTradePointConnectorSelection(
        PlayerTradePointConnectorSelectionPacket packet) {
        handler.syncPlayerTradePointConnectorSelection(packet);
    }

    public interface Handler {
        default void syncCargoGoodCatalog(CargoGoodCatalogPacket packet) {
        }
        default void updateCargoInfo(boolean found, List<String> lines) {
        }

        default void flashCargoDamage(CargoDamageFlashPacket packet) {
        }

        default void syncTradeMapStructureMarkers(
            List<TradeMapStructureMarkersPacket.Entry> entries) {
        }

        default void syncTradeMapTradePointMarkers(
            List<TradeMapTradePointMarkersPacket.Entry> entries,
            List<String> removedMarkerIds) {
        }

        default void openNavigationMarkScreen(BlockPos pos, String name,
                                              boolean shared, boolean editable) {
        }

        default void openPlayerTradeBeaconSettings(BlockPos pos,
                                                   String name) {
        }

        default void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                            String tradePointId) {
        }

        default void openCargoManufacturingPlatformAdminScreen(
            BlockPos pos, String tradePointId, String spawnPointId) {
        }

        default void openCargoManufacturingOrder(
            OpenCargoManufacturingOrderPacket packet) {
        }

        default void openCargoTransferOrder(CargoTransferOrderPacket packet) {
        }

        default void openLicenseRegistrationAdminScreen(
            BlockPos pos, String tradePointId, String spawnPointId) {}

        default void openCargoLocatorAdminScreen(
            BlockPos pos, CargoLocatorType type, String locatorId,
            int offsetX, int offsetY, int offsetZ,
            int widthX, int widthY, int widthZ) {
        }

        default void openTradePointInformationCabinetAdminScreen(
            BlockPos pos, String tradePointId, String tradePointDefinitionId) {
        }

        default void openWarehouseInformationCabinetAdminScreen(
            BlockPos pos, String tradePointId) {
        }

        default void openItemVendingMachineAdminScreen(
            BlockPos pos, String tradePointId) {
        }

        default void openContainerLoaderAdminScreen(
            BlockPos pos, String tradePointId, String locatorBindings) {
        }

        default void openCargoUnloaderAdminScreen(
            BlockPos pos, String tradePointId, String locatorBindings) {
        }

        default void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        }

        default void beginWorldUiSliderSession(
            WorldUiSliderSessionPacket packet) {
        }

        default void syncTradeMapNavigationMarkers(
            List<TradeMapNavigationMarkersPacket.Entry> entries,
            List<String> removedMarkerIds, boolean fullSnapshot) {
        }

        default void syncTradeMapWorldIdentity(String fingerprint) {
        }

        default void syncPlayerTradePointConnectorSelection(
            PlayerTradePointConnectorSelectionPacket packet) {
        }
    }

    private ClientPacketDispatcher() {
    }

    public static void syncCargoGoodCatalog(CargoGoodCatalogPacket packet) {
        handler.syncCargoGoodCatalog(packet);
    }
}
