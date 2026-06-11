package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.NetworkRegistry;
import net.neoforged.neoforge.network.simple.SimpleChannel;

public final class VsBridgeNetwork {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation(VsKubeBridgeMod.MOD_ID, "main"),
        () -> PROTOCOL_VERSION,
        PROTOCOL_VERSION::equals,
        PROTOCOL_VERSION::equals
    );

    private static int nextId = 0;

    public static void register() {
        CHANNEL.registerMessage(
            nextId++,
            UpdateShipSensorRadiusPacket.class,
            UpdateShipSensorRadiusPacket::encode,
            UpdateShipSensorRadiusPacket::decode,
            UpdateShipSensorRadiusPacket::handle
        );
        CHANNEL.registerMessage(
            nextId++,
            UpdateCargoSpawnerConfigPacket.class,
            UpdateCargoSpawnerConfigPacket::encode,
            UpdateCargoSpawnerConfigPacket::decode,
            UpdateCargoSpawnerConfigPacket::handle
        );
        CHANNEL.registerMessage(
            nextId++,
            TriggerCargoSpawnerPurchasePacket.class,
            TriggerCargoSpawnerPurchasePacket::encode,
            TriggerCargoSpawnerPurchasePacket::decode,
            TriggerCargoSpawnerPurchasePacket::handle
        );
        CHANNEL.registerMessage(
            nextId++,
            TriggerShipIdentifierBuybackPacket.class,
            TriggerShipIdentifierBuybackPacket::encode,
            TriggerShipIdentifierBuybackPacket::decode,
            TriggerShipIdentifierBuybackPacket::handle
        );
        CHANNEL.registerMessage(
            nextId++,
            TriggerShipIdentifierScanPacket.class,
            TriggerShipIdentifierScanPacket::encode,
            TriggerShipIdentifierScanPacket::decode,
            TriggerShipIdentifierScanPacket::handle
        );
        CHANNEL.registerMessage(
            nextId++,
            UpdateShipIdentifierConfigPacket.class,
            UpdateShipIdentifierConfigPacket::encode,
            UpdateShipIdentifierConfigPacket::decode,
            UpdateShipIdentifierConfigPacket::handle
        );
    }

    private VsBridgeNetwork() {
    }
}
