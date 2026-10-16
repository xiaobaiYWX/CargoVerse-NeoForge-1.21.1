package cn.or15.cargoverse.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CargoVerseNetwork {
    private static final String PROTOCOL_VERSION = "50";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(OpenNavigationGuideMapPacket.TYPE,
            OpenNavigationGuideMapPacket.STREAM_CODEC, OpenNavigationGuideMapPacket::handle);
        registrar.playToServer(UpdateNavigationGuideDestinationPacket.TYPE,
            UpdateNavigationGuideDestinationPacket.STREAM_CODEC, UpdateNavigationGuideDestinationPacket::handle);
        registrar.playToClient(OpenNavigationGuideSettingsPacket.TYPE,
            OpenNavigationGuideSettingsPacket.STREAM_CODEC, OpenNavigationGuideSettingsPacket::handle);
        registrar.playToServer(UpdateNavigationGuideSettingsPacket.TYPE,
            UpdateNavigationGuideSettingsPacket.STREAM_CODEC, UpdateNavigationGuideSettingsPacket::handle);
        registrar.playToServer(SetNavigationTargetPacket.TYPE,
            SetNavigationTargetPacket.STREAM_CODEC, SetNavigationTargetPacket::handle);
        registrar.playToClient(CargoGoodCatalogPacket.TYPE, CargoGoodCatalogPacket.STREAM_CODEC, CargoGoodCatalogPacket::handle);
        registrar.playToServer(UpdateShipSensorRadiusPacket.TYPE, UpdateShipSensorRadiusPacket.STREAM_CODEC, UpdateShipSensorRadiusPacket::handle);
        registrar.playToServer(DeletePlayerShippingProfileCargoPacket.TYPE,
            DeletePlayerShippingProfileCargoPacket.STREAM_CODEC,
            DeletePlayerShippingProfileCargoPacket::handle);
        registrar.playToServer(RequestCargoInfoPacket.TYPE, RequestCargoInfoPacket.STREAM_CODEC, RequestCargoInfoPacket::handle);
        registrar.playToServer(PlaceCargoRailPathPacket.TYPE, PlaceCargoRailPathPacket.STREAM_CODEC, PlaceCargoRailPathPacket::handle);
        registrar.playToServer(UpdatePlayerTradeBeaconSettingsPacket.TYPE,
            UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC,
            UpdatePlayerTradeBeaconSettingsPacket::handle);
        registrar.playToServer(UpdatePlayerTradeListingPacket.TYPE,
            UpdatePlayerTradeListingPacket.STREAM_CODEC,
            UpdatePlayerTradeListingPacket::handle);
        registrar.playToServer(ClearPlayerWarehousePacket.TYPE,
            ClearPlayerWarehousePacket.STREAM_CODEC,
            ClearPlayerWarehousePacket::handle);
        registrar.playToServer(UpdatePlayerTradePermissionPacket.TYPE,
            UpdatePlayerTradePermissionPacket.STREAM_CODEC,
            UpdatePlayerTradePermissionPacket::handle);
        registrar.playToServer(UpdateCargoLocatorConfigPacket.TYPE,
            UpdateCargoLocatorConfigPacket.STREAM_CODEC,
            UpdateCargoLocatorConfigPacket::handle);
        registrar.playToServer(UpdateTradePointInformationCabinetDefinitionPacket.TYPE,
            UpdateTradePointInformationCabinetDefinitionPacket.STREAM_CODEC,
            UpdateTradePointInformationCabinetDefinitionPacket::handle);
        registrar.playToClient(CargoInfoResponsePacket.TYPE, CargoInfoResponsePacket.STREAM_CODEC, CargoInfoResponsePacket::handle);
        registrar.playToClient(CargoDamageFlashPacket.TYPE, CargoDamageFlashPacket.STREAM_CODEC, CargoDamageFlashPacket::handle);
        registrar.playToClient(TradeMapStructureMarkersPacket.TYPE,
            TradeMapStructureMarkersPacket.STREAM_CODEC,
            TradeMapStructureMarkersPacket::handle);
        registrar.playToClient(TradeMapTradePointMarkersPacket.TYPE,
            TradeMapTradePointMarkersPacket.STREAM_CODEC,
            TradeMapTradePointMarkersPacket::handle);
        registrar.playToClient(OpenPlayerTradeBeaconSettingsPacket.TYPE,
            OpenPlayerTradeBeaconSettingsPacket.STREAM_CODEC,
            OpenPlayerTradeBeaconSettingsPacket::handle);
        registrar.playToClient(OpenPlayerTradePermissionsPacket.TYPE,
            OpenPlayerTradePermissionsPacket.STREAM_CODEC,
            OpenPlayerTradePermissionsPacket::handle);
        registrar.playToClient(OpenCargoManufacturingOrderPacket.TYPE,
            OpenCargoManufacturingOrderPacket.STREAM_CODEC,
            OpenCargoManufacturingOrderPacket::handle);
        registrar.playToServer(ConfirmCargoManufacturingOrderPacket.TYPE,
            ConfirmCargoManufacturingOrderPacket.STREAM_CODEC,
            ConfirmCargoManufacturingOrderPacket::handle);
        registrar.playToClient(CargoTransferOrderPacket.TYPE,
            CargoTransferOrderPacket.STREAM_CODEC,
            CargoTransferOrderPacket::handle);
        registrar.playToServer(ConfirmCargoTransferOrderPacket.TYPE,
            ConfirmCargoTransferOrderPacket.STREAM_CODEC,
            ConfirmCargoTransferOrderPacket::handle);
        registrar.playToServer(CancelCargoTransferOrderPacket.TYPE,
            CancelCargoTransferOrderPacket.STREAM_CODEC,
            CancelCargoTransferOrderPacket::handle);
        registrar.playToClient(OpenCargoLocatorAdminScreenPacket.TYPE,
            OpenCargoLocatorAdminScreenPacket.STREAM_CODEC,
            OpenCargoLocatorAdminScreenPacket::handle);
        registrar.playToClient(OpenTradePointInformationCabinetAdminScreenPacket.TYPE,
            OpenTradePointInformationCabinetAdminScreenPacket.STREAM_CODEC,
            OpenTradePointInformationCabinetAdminScreenPacket::handle);
        registrar.playToClient(WorldUiButtonPressPacket.TYPE,
            WorldUiButtonPressPacket.STREAM_CODEC,
            WorldUiButtonPressPacket::handle);
        registrar.playToClient(WorldUiSliderSessionPacket.TYPE,
            WorldUiSliderSessionPacket.STREAM_CODEC,
            WorldUiSliderSessionPacket::handle);
        registrar.playToServer(UpdateWorldUiSliderPacket.TYPE,
            UpdateWorldUiSliderPacket.STREAM_CODEC,
            UpdateWorldUiSliderPacket::handle);
        registrar.playToClient(TradeMapNavigationMarkersPacket.TYPE,
            TradeMapNavigationMarkersPacket.STREAM_CODEC,
            TradeMapNavigationMarkersPacket::handle);
        registrar.playToClient(TradeMapWorldIdentityPacket.TYPE,
            TradeMapWorldIdentityPacket.STREAM_CODEC,
            TradeMapWorldIdentityPacket::handle);
        registrar.playToClient(OpenPlayerShippingProfilePacket.TYPE,
            OpenPlayerShippingProfilePacket.STREAM_CODEC,
            OpenPlayerShippingProfilePacket::handle);
        registrar.playToClient(TerminalConnectionSelectionPacket.TYPE,
            TerminalConnectionSelectionPacket.STREAM_CODEC,
            TerminalConnectionSelectionPacket::handle);
    }

    private CargoVerseNetwork() {
    }
}
