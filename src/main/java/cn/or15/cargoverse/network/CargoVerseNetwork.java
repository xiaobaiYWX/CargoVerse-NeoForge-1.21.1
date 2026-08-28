package cn.or15.cargoverse.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class CargoVerseNetwork {
    private static final String PROTOCOL_VERSION = "10";

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(CargoGoodCatalogPacket.TYPE, CargoGoodCatalogPacket.STREAM_CODEC, CargoGoodCatalogPacket::handle);
        registrar.playToServer(UpdateShipSensorRadiusPacket.TYPE, UpdateShipSensorRadiusPacket.STREAM_CODEC, UpdateShipSensorRadiusPacket::handle);
        registrar.playToServer(UpdateCargoSpawnerConfigPacket.TYPE, UpdateCargoSpawnerConfigPacket.STREAM_CODEC, UpdateCargoSpawnerConfigPacket::handle);
        registrar.playToServer(UpdateShopTerminalConfigPacket.TYPE, UpdateShopTerminalConfigPacket.STREAM_CODEC, UpdateShopTerminalConfigPacket::handle);
        registrar.playToServer(UpdateTradePointTerminalConfigPacket.TYPE, UpdateTradePointTerminalConfigPacket.STREAM_CODEC, UpdateTradePointTerminalConfigPacket::handle);
        registrar.playToServer(TriggerShopCheckoutPacket.TYPE, TriggerShopCheckoutPacket.STREAM_CODEC, TriggerShopCheckoutPacket::handle);
        registrar.playToServer(TriggerCargoSpawnerPurchasePacket.TYPE, TriggerCargoSpawnerPurchasePacket.STREAM_CODEC, TriggerCargoSpawnerPurchasePacket::handle);
        registrar.playToServer(TriggerShipIdentifierBuybackPacket.TYPE, TriggerShipIdentifierBuybackPacket.STREAM_CODEC, TriggerShipIdentifierBuybackPacket::handle);
        registrar.playToServer(TriggerShipIdentifierScanPacket.TYPE, TriggerShipIdentifierScanPacket.STREAM_CODEC, TriggerShipIdentifierScanPacket::handle);
        registrar.playToServer(UpdateShipIdentifierConfigPacket.TYPE, UpdateShipIdentifierConfigPacket.STREAM_CODEC, UpdateShipIdentifierConfigPacket::handle);
        registrar.playToServer(TriggerShippingTerminalDeletePacket.TYPE, TriggerShippingTerminalDeletePacket.STREAM_CODEC, TriggerShippingTerminalDeletePacket::handle);
        registrar.playToServer(TriggerCargoHandlingUnloadPacket.TYPE, TriggerCargoHandlingUnloadPacket.STREAM_CODEC, TriggerCargoHandlingUnloadPacket::handle);
        registrar.playToServer(TriggerCargoLoadingPacket.TYPE, TriggerCargoLoadingPacket.STREAM_CODEC, TriggerCargoLoadingPacket::handle);
        registrar.playToServer(RequestCargoInfoPacket.TYPE, RequestCargoInfoPacket.STREAM_CODEC, RequestCargoInfoPacket::handle);
        registrar.playToServer(RequestTradePointStateSyncPacket.TYPE, RequestTradePointStateSyncPacket.STREAM_CODEC, RequestTradePointStateSyncPacket::handle);
        registrar.playToServer(PlaceCargoRailPathPacket.TYPE, PlaceCargoRailPathPacket.STREAM_CODEC, PlaceCargoRailPathPacket::handle);
        registrar.playToServer(UpdateNavigationMarkSettingsPacket.TYPE,
            UpdateNavigationMarkSettingsPacket.STREAM_CODEC,
            UpdateNavigationMarkSettingsPacket::handle);
        registrar.playToClient(CargoInfoResponsePacket.TYPE, CargoInfoResponsePacket.STREAM_CODEC, CargoInfoResponsePacket::handle);
        registrar.playToClient(CargoSpawnerStockUpdatePacket.TYPE, CargoSpawnerStockUpdatePacket.STREAM_CODEC, CargoSpawnerStockUpdatePacket::handle);
        registrar.playToClient(TradePointStateSyncPacket.TYPE, TradePointStateSyncPacket.STREAM_CODEC, TradePointStateSyncPacket::handle);
        registrar.playToClient(TerminalFeedbackPacket.TYPE, TerminalFeedbackPacket.STREAM_CODEC, TerminalFeedbackPacket::handle);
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
        registrar.playToClient(TradeMapNavigationMarkersPacket.TYPE,
            TradeMapNavigationMarkersPacket.STREAM_CODEC,
            TradeMapNavigationMarkersPacket::handle);
        registrar.playToClient(TradeMapWorldIdentityPacket.TYPE,
            TradeMapWorldIdentityPacket.STREAM_CODEC,
            TradeMapWorldIdentityPacket::handle);
    }

    private CargoVerseNetwork() {
    }
}
