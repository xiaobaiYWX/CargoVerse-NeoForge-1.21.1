package cn.or15.cargoverse.client;

import cn.or15.cargoverse.network.CargoDamageFlashPacket;
import cn.or15.cargoverse.network.CargoOwnershipOutlinesPacket;
import cn.or15.cargoverse.network.TunnelDeliveryPacket;
import cn.or15.cargoverse.client.renderer.TunnelDeliveryRenderer;
import cn.or15.cargoverse.network.ClientPacketDispatcher;
import cn.or15.cargoverse.network.TradeMapStructureMarkersPacket;
import cn.or15.cargoverse.network.TradeMapTradePointMarkersPacket;
import cn.or15.cargoverse.client.trademap.TradeMapClient;
import cn.or15.cargoverse.client.screen.CargoTransferOrderScreen;
import cn.or15.cargoverse.client.screen.TradePointInformationCabinetAdminScreen;
import cn.or15.cargoverse.client.screen.CargoLocatorAdminScreen;
import cn.or15.cargoverse.client.screen.MassTrimSettingsScreen;
import cn.or15.cargoverse.locator.CargoLocatorType;
import cn.or15.cargoverse.client.worldui.button.WorldUiButtonAnimations;
import cn.or15.cargoverse.client.worldui.slider.WorldUiSliderValueScreen;
import cn.or15.cargoverse.network.WorldUiButtonPressPacket;
import cn.or15.cargoverse.network.WorldUiSliderSessionPacket;
import cn.or15.cargoverse.network.CargoTransferOrderPacket;
import cn.or15.cargoverse.network.OpenMassTrimSettingsPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

import java.util.List;

/** Client-only implementation of the common packet dispatch bridge. */
final class CargoVerseClientPacketHandler implements ClientPacketDispatcher.Handler {
    @Override
    public void syncAssemblyScenes(cn.or15.cargoverse.network.AssemblyScenesPacket packet) {
        cn.or15.cargoverse.client.ponder.AssemblyPonderScenes.receive(packet);
    }

    @Override public void openCargoBlueprint(cn.or15.cargoverse.network.OpenCargoBlueprintPacket packet) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || minecraft.screen != null
            || !minecraft.level.dimension().location().equals(packet.dimension())) return;
        var player = minecraft.player;
        if (packet.recipe().equals(cn.or15.cargoverse.manufacturing.builder.CargoBlueprints.recipe(player.getMainHandItem()))
            || packet.recipe().equals(cn.or15.cargoverse.manufacturing.builder.CargoBlueprints.recipe(player.getOffhandItem()))) {
            minecraft.setScreen(new cn.or15.cargoverse.client.screen.CargoBlueprintScreen(packet.details()));
        }
    }
    @Override public void syncPlayerNavigation(cn.or15.cargoverse.navigation.PlayerNavigationWaypoint waypoint) {
        TradeMapClient.receiveNavigation(waypoint);
    }
    @Override public void openNavigationGuideSettings(
        cn.or15.cargoverse.network.OpenNavigationGuideSettingsPacket packet) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.dimension().location().equals(packet.dimension())) {
            minecraft.setScreen(new cn.or15.cargoverse.client.screen.NavigationGuideSettingsScreen(packet));
        }
    }
    @Override public void openMassTrimSettings(OpenMassTrimSettingsPacket packet) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.dimension().equals(packet.target().dimension())) {
            minecraft.setScreen(new MassTrimSettingsScreen(packet));
        }
    }
    @Override
    public void syncCargoGoodCatalog(cn.or15.cargoverse.network.ItemCargoCatalogPacket packet) {
        ItemCargoNames.receive(packet.entries(), packet.first(), packet.last());
    }

    static final CargoVerseClientPacketHandler INSTANCE = new CargoVerseClientPacketHandler();

    @Override
    public void syncItemCargoClassifications(cn.or15.cargoverse.network.ItemCargoClassificationsPacket packet) {
        ClientItemCargoClassifications.receive(packet);
    }

    @Override public void inspectCargo(cn.or15.cargoverse.network.CargoInspectionPacket packet) {
        cn.or15.cargoverse.client.screen.CargoInspectionScreen.receive(packet);
    }

    @Override
    public void showCargoOwnershipOutlines(CargoOwnershipOutlinesPacket packet) {
        CargoOwnershipOutlineRenderer.receive(packet);
    }

    @Override
    public void flashCargoDamage(CargoDamageFlashPacket packet) {
        CargoDamageFlashRenderer.receive(packet);
    }

    @Override
    public void animateTunnelDelivery(TunnelDeliveryPacket packet) {
        TunnelDeliveryRenderer.receive(packet);
    }

    @Override
    public void syncTradeMapStructureMarkers(
        List<TradeMapStructureMarkersPacket.Entry> entries) {
        TradeMapClient.receiveStructureMarkers(entries);
    }

    @Override
    public void syncTradeMapTradePointMarkers(
        List<TradeMapTradePointMarkersPacket.Entry> entries,
        List<String> removedMarkerIds, boolean fullPlayerSnapshot) {
        TradeMapClient.receiveTradePointMarkers(entries, removedMarkerIds, fullPlayerSnapshot);
    }



    @Override
    public void openSupplyCatalog(cn.or15.cargoverse.network.SupplyCatalogPacket packet) {
        net.minecraft.client.Minecraft.getInstance().setScreen(new cn.or15.cargoverse.client.screen.SupplyCatalogScreen(packet));
    }

    @Override
    public void openCargoTransferOrder(CargoTransferOrderPacket packet) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) return;
        if (minecraft.screen instanceof CargoTransferOrderScreen screen
            && screen.accepts(packet)) {
            screen.update(packet);
            return;
        }
        if (minecraft.screen == null && CargoTransferOrderScreen.REPLIES.mayOpen(packet.token(),
            packet.phase() == CargoTransferOrderPacket.Phase.PREVIEW)) {
            minecraft.setScreen(new CargoTransferOrderScreen(packet));
        } else if (packet.phase() == CargoTransferOrderPacket.Phase.PREVIEW) {
            CargoTransferOrderScreen.REPLIES.dismiss(packet.token());
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new cn.or15.cargoverse.network.CancelCargoTransferOrderPacket(packet.token()));
        }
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
    public void pressWorldUiButton(WorldUiButtonPressPacket packet) {
        WorldUiButtonAnimations.receive(packet);
    }

    @Override
    public void beginWorldUiSliderSession(WorldUiSliderSessionPacket packet) {
        WorldUiSliderValueScreen.open(packet);
    }

    @Override
    public void syncTradeMapWorldIdentity(String fingerprint) {
        TradeMapClient.receiveWorldIdentity(fingerprint);
    }

    private CargoVerseClientPacketHandler() {
    }
}
