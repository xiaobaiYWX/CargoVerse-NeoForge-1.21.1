package cn.or15.cargoverse.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CargoVerseNetwork {
    private static final String PROTOCOL_VERSION = "42";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(OpenLicenseRegistrationAdminScreenPacket.TYPE,
            OpenLicenseRegistrationAdminScreenPacket.STREAM_CODEC, OpenLicenseRegistrationAdminScreenPacket::handle);
        registrar.playToServer(UpdateLicenseRegistrationConfigPacket.TYPE,
            UpdateLicenseRegistrationConfigPacket.STREAM_CODEC, UpdateLicenseRegistrationConfigPacket::handle);
        registrar.playToClient(CargoGoodCatalogPacket.TYPE, CargoGoodCatalogPacket.STREAM_CODEC, CargoGoodCatalogPacket::handle);
        registrar.playToServer(UpdateShipSensorRadiusPacket.TYPE, UpdateShipSensorRadiusPacket.STREAM_CODEC, UpdateShipSensorRadiusPacket::handle);
        registrar.playToServer(DeletePlayerShippingProfileCargoPacket.TYPE,
            DeletePlayerShippingProfileCargoPacket.STREAM_CODEC,
            DeletePlayerShippingProfileCargoPacket::handle);
        registrar.playToServer(RequestCargoInfoPacket.TYPE, RequestCargoInfoPacket.STREAM_CODEC, RequestCargoInfoPacket::handle);
        registrar.playToServer(PlaceCargoRailPathPacket.TYPE, PlaceCargoRailPathPacket.STREAM_CODEC, PlaceCargoRailPathPacket::handle);
        registrar.playToServer(UpdateNavigationMarkSettingsPacket.TYPE,
            UpdateNavigationMarkSettingsPacket.STREAM_CODEC,
            UpdateNavigationMarkSettingsPacket::handle);
        registrar.playToServer(UpdatePlayerTradeBeaconSettingsPacket.TYPE,
            UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC,
            UpdatePlayerTradeBeaconSettingsPacket::handle);
        registrar.playToServer(UpdatePlayerTradeListingPacket.TYPE,
            UpdatePlayerTradeListingPacket.STREAM_CODEC,
            UpdatePlayerTradeListingPacket::handle);
        registrar.playToServer(UpdateProductionLineTerminalTradePointPacket.TYPE,
            UpdateProductionLineTerminalTradePointPacket.STREAM_CODEC,
            UpdateProductionLineTerminalTradePointPacket::handle);
        registrar.playToServer(UpdateCargoManufacturingPlatformConfigPacket.TYPE,
            UpdateCargoManufacturingPlatformConfigPacket.STREAM_CODEC,
            UpdateCargoManufacturingPlatformConfigPacket::handle);
        registrar.playToServer(UpdateCargoLocatorConfigPacket.TYPE,
            UpdateCargoLocatorConfigPacket.STREAM_CODEC,
            UpdateCargoLocatorConfigPacket::handle);
        registrar.playToServer(UpdateWarehouseInformationCabinetTradePointPacket.TYPE,
            UpdateWarehouseInformationCabinetTradePointPacket.STREAM_CODEC,
            UpdateWarehouseInformationCabinetTradePointPacket::handle);
        registrar.playToServer(UpdateTradePointInformationCabinetDefinitionPacket.TYPE,
            UpdateTradePointInformationCabinetDefinitionPacket.STREAM_CODEC,
            UpdateTradePointInformationCabinetDefinitionPacket::handle);
        registrar.playToServer(UpdateContainerLoaderTradePointPacket.TYPE,
            UpdateContainerLoaderTradePointPacket.STREAM_CODEC,
            UpdateContainerLoaderTradePointPacket::handle);
        registrar.playToServer(UpdateCargoUnloaderTradePointPacket.TYPE,
            UpdateCargoUnloaderTradePointPacket.STREAM_CODEC,
            UpdateCargoUnloaderTradePointPacket::handle);
        registrar.playToServer(UpdateItemVendingMachineTradePointPacket.TYPE,
            UpdateItemVendingMachineTradePointPacket.STREAM_CODEC,
            UpdateItemVendingMachineTradePointPacket::handle);
        registrar.playToClient(CargoInfoResponsePacket.TYPE, CargoInfoResponsePacket.STREAM_CODEC, CargoInfoResponsePacket::handle);
        registrar.playToClient(CargoDamageFlashPacket.TYPE, CargoDamageFlashPacket.STREAM_CODEC, CargoDamageFlashPacket::handle);
        registrar.playToClient(TradeMapStructureMarkersPacket.TYPE,
            TradeMapStructureMarkersPacket.STREAM_CODEC,
            TradeMapStructureMarkersPacket::handle);
        registrar.playToClient(TradeMapTradePointMarkersPacket.TYPE,
            TradeMapTradePointMarkersPacket.STREAM_CODEC,
            TradeMapTradePointMarkersPacket::handle);
        registrar.playToClient(OpenNavigationMarkScreenPacket.TYPE,
            OpenNavigationMarkScreenPacket.STREAM_CODEC,
            OpenNavigationMarkScreenPacket::handle);
        registrar.playToClient(OpenPlayerTradeBeaconSettingsPacket.TYPE,
            OpenPlayerTradeBeaconSettingsPacket.STREAM_CODEC,
            OpenPlayerTradeBeaconSettingsPacket::handle);
        registrar.playToClient(OpenProductionLineTerminalAdminScreenPacket.TYPE,
            OpenProductionLineTerminalAdminScreenPacket.STREAM_CODEC,
            OpenProductionLineTerminalAdminScreenPacket::handle);
        registrar.playToClient(OpenCargoManufacturingPlatformAdminScreenPacket.TYPE,
            OpenCargoManufacturingPlatformAdminScreenPacket.STREAM_CODEC,
            OpenCargoManufacturingPlatformAdminScreenPacket::handle);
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
        registrar.playToClient(OpenWarehouseInformationCabinetAdminScreenPacket.TYPE,
            OpenWarehouseInformationCabinetAdminScreenPacket.STREAM_CODEC,
            OpenWarehouseInformationCabinetAdminScreenPacket::handle);
        registrar.playToClient(OpenContainerLoaderAdminScreenPacket.TYPE,
            OpenContainerLoaderAdminScreenPacket.STREAM_CODEC,
            OpenContainerLoaderAdminScreenPacket::handle);
        registrar.playToClient(OpenCargoUnloaderAdminScreenPacket.TYPE,
            OpenCargoUnloaderAdminScreenPacket.STREAM_CODEC,
            OpenCargoUnloaderAdminScreenPacket::handle);
        registrar.playToClient(OpenItemVendingMachineAdminScreenPacket.TYPE,
            OpenItemVendingMachineAdminScreenPacket.STREAM_CODEC,
            OpenItemVendingMachineAdminScreenPacket::handle);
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
        registrar.playToClient(PlayerTradePointConnectorSelectionPacket.TYPE,
            PlayerTradePointConnectorSelectionPacket.STREAM_CODEC,
            PlayerTradePointConnectorSelectionPacket::handle);
    }

    private CargoVerseNetwork() {
    }
}
