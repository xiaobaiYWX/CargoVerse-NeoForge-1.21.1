package cn.or15.vstrade.network;

import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import cn.or15.vstrade.trade.TradeBuybackHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.function.Supplier;

public record TriggerShipIdentifierBuybackPacket(BlockPos pos, long shipId) {
    public static void encode(TriggerShipIdentifierBuybackPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeLong(packet.shipId());
    }

    public static TriggerShipIdentifierBuybackPacket decode(FriendlyByteBuf buf) {
        return new TriggerShipIdentifierBuybackPacket(buf.readBlockPos(), buf.readLong());
    }

    public static void handle(TriggerShipIdentifierBuybackPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() == null) {
                return;
            }
            ServerLevel level = context.getSender().serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                TradeBuybackHelper.tryBuyback(context.getSender(), sensor, packet.shipId());
            }
        });
        context.setPacketHandled(true);
    }
}
