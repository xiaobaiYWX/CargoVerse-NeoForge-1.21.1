package cn.or15.cargoverse.client;

import cn.or15.cargoverse.client.screen.CargoSpawnerScreen;
import cn.or15.cargoverse.client.screen.TerminalFeedbackClient;
import cn.or15.cargoverse.client.screen.TradePointTerminalScreen;
import cn.or15.cargoverse.network.CargoDamageFlashPacket;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.screen.NavigationMarkScreen;
import cn.or15.cargoverse.client.screen.ProductionLineTerminalAdminScreen;
import cn.or15.cargoverse.client.screen.TradePointInformationCabinetAdminScreen;
import cn.or15.cargoverse.client.screen.WarehouseInformationCabinetAdminScreen;
import cn.or15.cargoverse.client.screen.ContainerLoaderAdminScreen;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonAnimations;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderDragController;
import cn.or15.cargoverse.network.WorldUiButtonPressPacket;
import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;

/** Client-only implementation of the common packet dispatch bridge. */
final class CargoVerseClientPacketHandler implements ClientPacketDispatcher.Handler {
    @Override
    public void syncCargoGoodCatalog(cn.or15.cargoverse.network.CargoGoodCatalogPacket packet) {
        CargoGoodNames.receive(packet.entries(), packet.first(), packet.last());
    }

    static final CargoVerseClientPacketHandler INSTANCE = new CargoVerseClientPacketHandler();

    @Override
    public void updateCargoInfo(boolean found, List<String> lines) {
        CargoInfoHud.update(found, lines);
    }

    @Override
    public void flashCargoDamage(CargoDamageFlashPacket packet) {
        CargoDamageFlashRenderer.receive(packet);
    }

    @Override
    public void updateCargoSpawnerStock(BlockPos pos, Map<String, Integer> remainingStocks) {
        CargoSpawnerScreen.handleStockUpdate(pos, remainingStocks);
    }

    @Override
    public void terminalFeedback(String terminal, boolean success, String message, int transferredUnits) {
        TerminalFeedbackClient.handle(terminal, success, message, transferredUnits);
    }

    @Override
    public void syncTradePointState(BlockPos pos, TradePointSnapshot snapshot) {
        TradePointTerminalScreen.handleStateSync(pos, snapshot);
        TradeMapClient.updateTradePointTerminalData(pos, snapshot.prosperityLevel(),
            snapshot.consumedResources(), snapshot.outputResources());
    }

    @Override
    public void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        TradeMapClient.receiveStructureMarkers(entries);
    }

    @Override
    public void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries) {
        TradeMapClient.receiveTradePointMarkers(entries);
    }

    @Override
    public void openNavigationMarkScreen(BlockPos pos, String name,
                                         boolean shared, boolean editable) {
        Minecraft.getInstance().setScreen(new NavigationMarkScreen(pos, name,
            shared, editable));
    }

    @Override
    public void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                       String tradePointId) {
        Minecraft.getInstance().setScreen(
            new ProductionLineTerminalAdminScreen(pos, tradePointId));
    }

    @Override
    public void openTradePointInformationCabinetAdminScreen(String tradePointId) {
        Minecraft.getInstance().setScreen(
            new TradePointInformationCabinetAdminScreen(tradePointId));
    }

    @Override
    public void openWarehouseInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId) {
        Minecraft.getInstance().setScreen(
            new WarehouseInformationCabinetAdminScreen(pos, tradePointId));
    }

    @Override
    public void openContainerLoaderAdminScreen(
        BlockPos pos, String tradePointId,
        int scanOffsetX, int scanOffsetY, int scanOffsetZ,
        int scanWidthX, int scanWidthY, int scanWidthZ) {
        Minecraft.getInstance().setScreen(
            new ContainerLoaderAdminScreen(pos, tradePointId, scanOffsetX,
                scanOffsetY, scanOffsetZ, scanWidthX, scanWidthY, scanWidthZ));
    }

    @Override
    public void openCargoUnloaderAdminScreen(
        BlockPos pos, String tradePointId,
        int scanOffsetX, int scanOffsetY, int scanOffsetZ,
        int scanWidthX, int scanWidthY, int scanWidthZ) {
        Minecraft.getInstance().setScreen(
            new ContainerLoaderAdminScreen(pos, tradePointId, scanOffsetX,
                scanOffsetY, scanOffsetZ, scanWidthX, scanWidthY, scanWidthZ,
                true));
    }

    @Override
    public void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        WorldUiButtonAnimations.receive(packet);
    }

    @Override
    public void beginWorldUiSliderSession(WorldUiSliderSessionPacket packet) {
        WorldUiSliderDragController.begin(packet);
    }

    @Override
    public void syncTradeMapNavigationMarkers(
        List<TradeMapNavigationMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullSnapshot) {
        TradeMapClient.receiveNavigationMarkers(entries, removedMarkerIds,
            fullSnapshot);
    }

    @Override
    public void syncTradeMapWorldIdentity(String fingerprint) {
        TradeMapClient.receiveWorldIdentity(fingerprint);
    }

    private CargoVerseClientPacketHandler() {
    }
}
