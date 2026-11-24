package cn.or15.cargoverse.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CargoVerseNetwork {
    private static final String PROTOCOL_VERSION = "108";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(PlayerTerminalStationsPacket.TYPE,PlayerTerminalStationsPacket.STREAM_CODEC,PlayerTerminalStationsPacket::handle);
        registrar.playToServer(BindPlayerTerminalPacket.TYPE,BindPlayerTerminalPacket.STREAM_CODEC,BindPlayerTerminalPacket::handle);
        registrar.playToServer(UpdateCargoDockingFrequencyPacket.TYPE,
            UpdateCargoDockingFrequencyPacket.STREAM_CODEC, UpdateCargoDockingFrequencyPacket::handle);
        registrar.playToClient(NaturalCargoAcquisitionSnapshotPacket.TYPE,NaturalCargoAcquisitionSnapshotPacket.STREAM_CODEC,NaturalCargoAcquisitionSnapshotPacket::handle);
        registrar.playToClient(PlayerCargoAcquisitionSnapshotPacket.TYPE,PlayerCargoAcquisitionSnapshotPacket.STREAM_CODEC,PlayerCargoAcquisitionSnapshotPacket::handle);
        registrar.playToServer(PlayerCargoAreaAlignmentPacket.TYPE,PlayerCargoAreaAlignmentPacket.STREAM_CODEC,PlayerCargoAreaAlignmentPacket::handle);
        registrar.playToClient(PlayerCargoSalesSnapshotPacket.TYPE, PlayerCargoSalesSnapshotPacket.STREAM_CODEC, PlayerCargoSalesSnapshotPacket::handle);
        registrar.playToServer(PlayerCargoSalesActionPacket.TYPE, PlayerCargoSalesActionPacket.STREAM_CODEC, PlayerCargoSalesActionPacket::handle);
        registrar.playToClient(NaturalCargoSalesSnapshotPacket.TYPE,NaturalCargoSalesSnapshotPacket.STREAM_CODEC,NaturalCargoSalesSnapshotPacket::handle);
        registrar.playToClient(OpenCargoBlueprintPacket.TYPE,OpenCargoBlueprintPacket.STREAM_CODEC,OpenCargoBlueprintPacket::handle);
        registrar.playToClient(CargoInspectionPacket.TYPE,CargoInspectionPacket.STREAM_CODEC,CargoInspectionPacket::handle);
        registrar.playToServer(CargoInspectionActionPacket.TYPE,CargoInspectionActionPacket.STREAM_CODEC,CargoInspectionActionPacket::handle);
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
        registrar.playToClient(ItemCargoCatalogPacket.TYPE, ItemCargoCatalogPacket.STREAM_CODEC, ItemCargoCatalogPacket::handle);
        registrar.playToClient(ItemCargoClassificationsPacket.TYPE, ItemCargoClassificationsPacket.STREAM_CODEC,
            ItemCargoClassificationsPacket::handle);
        registrar.playToServer(DeletePlayerShippingProfileCargoPacket.TYPE,
            DeletePlayerShippingProfileCargoPacket.STREAM_CODEC,
            DeletePlayerShippingProfileCargoPacket::handle);
        registrar.playToServer(RequestCargoInfoPacket.TYPE, RequestCargoInfoPacket.STREAM_CODEC, RequestCargoInfoPacket::handle);
        registrar.playToServer(UpdatePlayerTradeBeaconSettingsPacket.TYPE,
            UpdatePlayerTradeBeaconSettingsPacket.STREAM_CODEC,
            UpdatePlayerTradeBeaconSettingsPacket::handle);
        registrar.playToClient(PlayerTradeGoodsSnapshotPacket.TYPE,
            PlayerTradeGoodsSnapshotPacket.STREAM_CODEC, PlayerTradeGoodsSnapshotPacket::handle);
        registrar.playToServer(ConfigureAutomaticCargoLoaderPacket.TYPE, ConfigureAutomaticCargoLoaderPacket.STREAM_CODEC,
            ConfigureAutomaticCargoLoaderPacket::handle);
        registrar.playToServer(UpdatePlayerTradeListingPacket.TYPE,
            UpdatePlayerTradeListingPacket.STREAM_CODEC,
            UpdatePlayerTradeListingPacket::handle);
        registrar.playToServer(SelectPlayerWarehousePacket.TYPE,
            SelectPlayerWarehousePacket.STREAM_CODEC, SelectPlayerWarehousePacket::handle);
        registrar.playToServer(UpdatePlayerTradePermissionPacket.TYPE,
            UpdatePlayerTradePermissionPacket.STREAM_CODEC,
            UpdatePlayerTradePermissionPacket::handle);
        registrar.playToServer(UpdateCargoLocatorConfigPacket.TYPE,
            UpdateCargoLocatorConfigPacket.STREAM_CODEC,
            UpdateCargoLocatorConfigPacket::handle);
        registrar.playToServer(UpdateTradePointInformationCabinetDefinitionPacket.TYPE,
            UpdateTradePointInformationCabinetDefinitionPacket.STREAM_CODEC,
            UpdateTradePointInformationCabinetDefinitionPacket::handle);
        registrar.playToClient(CargoDamageFlashPacket.TYPE, CargoDamageFlashPacket.STREAM_CODEC, CargoDamageFlashPacket::handle);
        registrar.playToClient(TradeMapStructureMarkersPacket.TYPE,
            TradeMapStructureMarkersPacket.STREAM_CODEC,
            TradeMapStructureMarkersPacket::handle);
        registrar.playToClient(TradeMapTradePointMarkersPacket.TYPE,
            TradeMapTradePointMarkersPacket.STREAM_CODEC,
            TradeMapTradePointMarkersPacket::handle);
        registrar.playToClient(PlayerTradeCoreSnapshotPacket.TYPE,
            PlayerTradeCoreSnapshotPacket.STREAM_CODEC, PlayerTradeCoreSnapshotPacket::handle);
        registrar.playToServer(UpdatePlayerTradeCorePacket.TYPE,
            UpdatePlayerTradeCorePacket.STREAM_CODEC, UpdatePlayerTradeCorePacket::handle);
        registrar.playToClient(SupplyCatalogPacket.TYPE, SupplyCatalogPacket.STREAM_CODEC, SupplyCatalogPacket::handle);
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
