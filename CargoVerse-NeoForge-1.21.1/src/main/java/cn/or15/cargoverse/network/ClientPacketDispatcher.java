package cn.or15.cargoverse.network;

import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import net.minecraft.core.BlockPos;

import java.util.List;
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

    public static void syncPlayerNavigation(PlayerNavigationWaypoint waypoint) {
        handler.syncPlayerNavigation(waypoint);
    }

    public static void openCargoBlueprint(OpenCargoBlueprintPacket packet) { handler.openCargoBlueprint(packet); }

    public static void inspectCargo(CargoInspectionPacket packet) { handler.inspectCargo(packet); }

    public static void showCargoOwnershipOutlines(CargoOwnershipOutlinesPacket packet) {
        handler.showCargoOwnershipOutlines(packet);
    }

    public static void flashCargoDamage(CargoDamageFlashPacket packet) {
        handler.flashCargoDamage(packet);
    }
    public static void animateTunnelDelivery(TunnelDeliveryPacket packet) {
        handler.animateTunnelDelivery(packet);
    }

    public static void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        handler.syncTradeMapStructureMarkers(entries);
    }

    public static void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        handler.syncTradeMapTradePointMarkers(entries, removedMarkerIds, fullPlayerSnapshot);
    }

    public static void openNavigationGuideSettings(OpenNavigationGuideSettingsPacket packet) {
        handler.openNavigationGuideSettings(packet);
    }

    public static void openMassTrimSettings(OpenMassTrimSettingsPacket packet) {
        handler.openMassTrimSettings(packet);
    }



    public static void openSupplyCatalog(SupplyCatalogPacket packet) {
        handler.openSupplyCatalog(packet);
    }

    public static void openCargoTransferOrder(
        CargoTransferOrderPacket packet) {
        handler.openCargoTransferOrder(packet);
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

    public static void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        handler.pressWorldUiButton(packet);
    }

    public static void beginWorldUiSliderSession(
        WorldUiSliderSessionPacket packet) {
        handler.beginWorldUiSliderSession(packet);
    }

    public static void syncTradeMapWorldIdentity(String fingerprint) {
        handler.syncTradeMapWorldIdentity(fingerprint);
    }

    public static void syncAssemblyScenes(AssemblyScenesPacket packet) {
        handler.syncAssemblyScenes(packet);
    }

    public interface Handler {
        default void syncAssemblyScenes(AssemblyScenesPacket packet) {
        }

        default void openCargoBlueprint(OpenCargoBlueprintPacket packet) {}
        default void inspectCargo(CargoInspectionPacket packet) { }
        default void showCargoOwnershipOutlines(CargoOwnershipOutlinesPacket packet) {}
        default void syncPlayerNavigation(PlayerNavigationWaypoint waypoint) {
        }
        default void openNavigationGuideSettings(OpenNavigationGuideSettingsPacket packet) {
        }
        default void openMassTrimSettings(OpenMassTrimSettingsPacket packet) {}
        default void syncCargoGoodCatalog(ItemCargoCatalogPacket packet) {
        }
        default void syncItemCargoClassifications(ItemCargoClassificationsPacket packet) {
        }
        default void flashCargoDamage(CargoDamageFlashPacket packet) {
        }
        default void animateTunnelDelivery(TunnelDeliveryPacket packet) {
        }

        default void syncTradeMapStructureMarkers(
            List<TradeMapStructureMarkersPacket.Entry> entries) {
        }

        default void syncTradeMapTradePointMarkers(
            List<TradeMapTradePointMarkersPacket.Entry> entries,
            List<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        }



        default void openSupplyCatalog(SupplyCatalogPacket packet) {}

        default void openCargoTransferOrder(CargoTransferOrderPacket packet) {
        }

        default void openCargoLocatorAdminScreen(
            BlockPos pos, CargoLocatorType type, String locatorId,
            int offsetX, int offsetY, int offsetZ,
            int widthX, int widthY, int widthZ) {
        }

        default void openTradePointInformationCabinetAdminScreen(
            BlockPos pos, String tradePointId, String tradePointDefinitionId) {
        }

        default void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        }

        default void beginWorldUiSliderSession(
            WorldUiSliderSessionPacket packet) {
        }

        default void syncTradeMapWorldIdentity(String fingerprint) {
        }
    }

    private ClientPacketDispatcher() {
    }

    public static void syncCargoGoodCatalog(ItemCargoCatalogPacket packet) {
        handler.syncCargoGoodCatalog(packet);
    }

    public static void syncItemCargoClassifications(ItemCargoClassificationsPacket packet) {
        handler.syncItemCargoClassifications(packet);
    }
}
