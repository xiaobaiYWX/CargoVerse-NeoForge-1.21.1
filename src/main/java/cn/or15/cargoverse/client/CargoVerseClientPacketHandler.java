package cn.or15.cargoverse.client;

import cn.or15.cargoverse.network.CargoDamageFlashPacket;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.network.TradeMapNavigationMarkersPacket;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.screen.NavigationMarkScreen;
import cn.or15.cargoverse.client.screen.PlayerTradeBeaconSettingsScreen;
import cn.or15.cargoverse.client.screen.ProductionLineTerminalAdminScreen;
import cn.or15.cargoverse.client.screen.CargoManufacturingPlatformAdminScreen;
import cn.or15.cargoverse.client.screen.CargoManufacturingOrderScreen;
import cn.or15.cargoverse.client.screen.CargoTransferOrderScreen;
import cn.or15.cargoverse.client.screen.TradePointInformationCabinetAdminScreen;
import cn.or15.cargoverse.client.screen.WarehouseInformationCabinetAdminScreen;
import cn.or15.cargoverse.client.screen.ItemVendingMachineAdminScreen;
import cn.or15.cargoverse.client.screen.ContainerLoaderAdminScreen;
import cn.or15.cargoverse.client.screen.CargoLocatorAdminScreen;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonAnimations;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderValueScreen;
import cn.or15.cargoverse.network.WorldUiButtonPressPacket;
import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import cn.or15.cargoverse.network.OpenCargoManufacturingOrderPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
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
    public void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        TradeMapClient.receiveStructureMarkers(entries);
    }

    @Override
    public void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds) {
        TradeMapClient.receiveTradePointMarkers(entries, removedMarkerIds);
    }

    @Override
    public void openNavigationMarkScreen(BlockPos pos, String name,
                                         boolean shared, boolean editable) {
        Minecraft.getInstance().setScreen(new NavigationMarkScreen(pos, name,
            shared, editable));
    }

    @Override
    public void openPlayerTradeBeaconSettings(BlockPos pos, String name) {
        Minecraft.getInstance().setScreen(
            new PlayerTradeBeaconSettingsScreen(pos, name));
    }

    @Override
    public void openProductionLineTerminalAdminScreen(BlockPos pos,
                                                       String tradePointId) {
        Minecraft.getInstance().setScreen(
            new ProductionLineTerminalAdminScreen(pos, tradePointId));
    }

    @Override
    public void openCargoManufacturingPlatformAdminScreen(
        BlockPos pos, String tradePointId, String spawnPointId) {
        Minecraft.getInstance().setScreen(
            new CargoManufacturingPlatformAdminScreen(pos, tradePointId,
                spawnPointId));
    }

    @Override
    public void openCargoManufacturingOrder(
        OpenCargoManufacturingOrderPacket packet) {
        Minecraft.getInstance().setScreen(
            new CargoManufacturingOrderScreen(packet));
    }

    @Override
    public void openCargoTransferOrder(CargoTransferOrderPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof CargoTransferOrderScreen screen
            && screen.accepts(packet)) {
            screen.update(packet);
            return;
        }
        minecraft.setScreen(new CargoTransferOrderScreen(packet));
    }

    @Override
    public void openLicenseRegistrationAdminScreen(
        BlockPos pos, String tradePointId, String spawnPointId) {
        Minecraft.getInstance().setScreen(
            new cn.or15.cargoverse.client.screen.LicenseRegistrationAdminScreen(
                pos, tradePointId, spawnPointId));
    }

    @Override
    public void openCargoLocatorAdminScreen(
        BlockPos pos, CargoLocatorType type, String locatorId,
        int offsetX, int offsetY, int offsetZ,
        int widthX, int widthY, int widthZ) {
        Minecraft.getInstance().setScreen(new CargoLocatorAdminScreen(pos,
            type, locatorId, offsetX, offsetY, offsetZ, widthX, widthY,
            widthZ));
    }

    @Override
    public void openTradePointInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId, String tradePointDefinitionId) {
        Minecraft.getInstance().setScreen(
            new TradePointInformationCabinetAdminScreen(pos, tradePointId,
                tradePointDefinitionId));
    }

    @Override
    public void openWarehouseInformationCabinetAdminScreen(
        BlockPos pos, String tradePointId) {
        Minecraft.getInstance().setScreen(
            new WarehouseInformationCabinetAdminScreen(pos, tradePointId));
    }

    @Override
    public void openItemVendingMachineAdminScreen(
        BlockPos pos, String tradePointId) {
        Minecraft.getInstance().setScreen(
            new ItemVendingMachineAdminScreen(pos, tradePointId));
    }

    @Override
    public void openContainerLoaderAdminScreen(
        BlockPos pos, String tradePointId, String locatorBindings) {
        Minecraft.getInstance().setScreen(
            new ContainerLoaderAdminScreen(pos, tradePointId, locatorBindings));
    }

    @Override
    public void openCargoUnloaderAdminScreen(
        BlockPos pos, String tradePointId, String locatorBindings) {
        Minecraft.getInstance().setScreen(
            new ContainerLoaderAdminScreen(pos, tradePointId, locatorBindings,
                true));
    }

    @Override
    public void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        WorldUiButtonAnimations.receive(packet);
    }

    @Override
    public void beginWorldUiSliderSession(WorldUiSliderSessionPacket packet) {
        WorldUiSliderValueScreen.open(packet);
    }

    @Override
    public void syncPlayerTradePointConnectorSelection(
        cn.or15.cargoverse.network.PlayerTradePointConnectorSelectionPacket packet) {
        cn.or15.cargoverse.client.renderer.PlayerTradePointConnectionRenderer
            .receive(packet);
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
