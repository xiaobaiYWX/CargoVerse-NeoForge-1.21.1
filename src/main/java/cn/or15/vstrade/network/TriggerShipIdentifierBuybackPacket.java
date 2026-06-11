package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.trade.TradeBuybackHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TriggerShipIdentifierBuybackPacket(BlockPos pos, long shipId) implements CustomPacketPayload {
    public static final Type<TriggerShipIdentifierBuybackPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "trigger_ship_identifier_buyback"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerShipIdentifierBuybackPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerShipIdentifierBuybackPacket::decode);

    @Override
    public Type<TriggerShipIdentifierBuybackPacket> type() {
        return TYPE;
    }

    public static void encode(TriggerShipIdentifierBuybackPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeLong(packet.shipId());
    }

    public static TriggerShipIdentifierBuybackPacket decode(FriendlyByteBuf buf) {
        return new TriggerShipIdentifierBuybackPacket(buf.readBlockPos(), buf.readLong());
    }

    public static void handle(TriggerShipIdentifierBuybackPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                TradeBuybackHelper.tryBuyback(player, sensor, packet.shipId());
            }
        });
    }
}
