package cn.or15.vstrade.network;

import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UpdateShipIdentifierConfigPacket(BlockPos pos,
                                               String deliveryPointId,
                                               String buyTemplateId,
                                               String marketId,
                                               String taskIdsRaw,
                                               int scanOffsetX,
                                               int scanOffsetY,
                                               int scanOffsetZ,
                                               int radius,
                                               int height) {
    public static void encode(UpdateShipIdentifierConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.deliveryPointId(), 64);
        buf.writeUtf(packet.buyTemplateId(), 128);
        buf.writeUtf(packet.marketId(), 64);
        buf.writeUtf(packet.taskIdsRaw(), 4096);
        buf.writeVarInt(packet.scanOffsetX());
        buf.writeVarInt(packet.scanOffsetY());
        buf.writeVarInt(packet.scanOffsetZ());
        buf.writeVarInt(packet.radius());
        buf.writeVarInt(packet.height());
    }

    public static UpdateShipIdentifierConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateShipIdentifierConfigPacket(
            buf.readBlockPos(),
            buf.readUtf(64),
            buf.readUtf(128),
            buf.readUtf(64),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt()
        );
    }

    public static void handle(UpdateShipIdentifierConfigPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() == null) {
                return;
            }
            ServerLevel level = context.getSender().serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                sensor.setTradeConfig(
                    level,
                    packet.deliveryPointId(),
                    packet.buyTemplateId(),
                    packet.marketId(),
                    packet.taskIdsRaw(),
                    packet.scanOffsetX(),
                    packet.scanOffsetY(),
                    packet.scanOffsetZ(),
                    packet.radius(),
                    packet.height()
                );
            }
        });
        context.setPacketHandled(true);
    }
}
