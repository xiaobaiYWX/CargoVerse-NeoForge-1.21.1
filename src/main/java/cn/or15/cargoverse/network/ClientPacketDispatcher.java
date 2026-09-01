package cn.or15.cargoverse.network;

import cn.or15.cargoverse.network.dto.TradePointSnapshot;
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

    public static void updateCargoSpawnerStock(BlockPos pos, Map<String, Integer> remainingStocks) {
        handler.updateCargoSpawnerStock(pos, remainingStocks);
    }

    public static void terminalFeedback(String terminal, boolean success, String message, int transferredUnits) {
        handler.terminalFeedback(terminal, success, message, transferredUnits);
    }

    public static void syncTradePointState(BlockPos pos, TradePointSnapshot snapshot) {
        handler.syncTradePointState(pos, snapshot);
    }

    public static void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        handler.syncTradeMapStructureMarkers(entries);
    }

    public static void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries) {
        handler.syncTradeMapTradePointMarkers(entries);
    }

    public static void openNavigationMarkScreen(BlockPos pos, String name,
                                                boolean shared, boolean editable) {
        handler.openNavigationMarkScreen(pos, name, shared, editable);
    }

    public static void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                              String tradePointId) {
        handler.openProductionLineTerminalAdminScreen(pos, tradePointId);
    }

    public static void openTradePointInformationCabinetAdminScreen(
        String tradePointId) {
        handler.openTradePointInformationCabinetAdminScreen(tradePointId);
    }

    public static void openWarehouseInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId) {
        handler.openWarehouseInformationCabinetAdminScreen(pos, tradePointId);
    }

    public static void openContainerLoaderAdminScreen(
        BlockPos pos, String tradePointId,
        int scanOffsetX, int scanOffsetY, int scanOffsetZ,
        int scanWidthX, int scanWidthY, int scanWidthZ) {
        handler.openContainerLoaderAdminScreen(pos, tradePointId, scanOffsetX,
            scanOffsetY, scanOffsetZ, scanWidthX, scanWidthY, scanWidthZ);
    }

    public static void openCargoUnloaderAdminScreen(
        BlockPos pos, String tradePointId,
        int scanOffsetX, int scanOffsetY, int scanOffsetZ,
        int scanWidthX, int scanWidthY, int scanWidthZ) {
        handler.openCargoUnloaderAdminScreen(pos, tradePointId, scanOffsetX,
            scanOffsetY, scanOffsetZ, scanWidthX, scanWidthY, scanWidthZ);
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

    public interface Handler {
        default void syncCargoGoodCatalog(CargoGoodCatalogPacket packet) {
        }
        default void updateCargoInfo(boolean found, List<String> lines) {
        }

        default void flashCargoDamage(CargoDamageFlashPacket packet) {
        }

        default void updateCargoSpawnerStock(BlockPos pos, Map<String, Integer> remainingStocks) {
        }

        default void terminalFeedback(String terminal, boolean success, String message, int transferredUnits) {
        }

        default void syncTradePointState(BlockPos pos, TradePointSnapshot snapshot) {
        }

        default void syncTradeMapStructureMarkers(
            List<TradeMapStructureMarkersPacket.Entry> entries) {
        }

        default void syncTradeMapTradePointMarkers(
            List<TradeMapTradePointMarkersPacket.Entry> entries) {
        }

        default void openNavigationMarkScreen(BlockPos pos, String name,
                                              boolean shared, boolean editable) {
        }

        default void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                            String tradePointId) {
        }

        default void openTradePointInformationCabinetAdminScreen(
            String tradePointId) {
        }

        default void openWarehouseInformationCabinetAdminScreen(
            BlockPos pos, String tradePointId) {
        }

        default void openContainerLoaderAdminScreen(
            BlockPos pos, String tradePointId,
            int scanOffsetX, int scanOffsetY, int scanOffsetZ,
            int scanWidthX, int scanWidthY, int scanWidthZ) {
        }

        default void openCargoUnloaderAdminScreen(
            BlockPos pos, String tradePointId,
            int scanOffsetX, int scanOffsetY, int scanOffsetZ,
            int scanWidthX, int scanWidthY, int scanWidthZ) {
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
    }

    private ClientPacketDispatcher() {
    }

    public static void syncCargoGoodCatalog(CargoGoodCatalogPacket packet) {
        handler.syncCargoGoodCatalog(packet);
    }
}
