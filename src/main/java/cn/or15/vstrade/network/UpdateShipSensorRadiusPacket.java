package cn.or15.vstrade.network;

import cn.or15.vstrade.blockentity.AbstractShipSensorBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UpdateShipSensorRadiusPacket(BlockPos pos, String sensorId, String buyTemplateId, String marketId, int radius, int height) {
    public static void encode(UpdateShipSensorRadiusPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.sensorId(), 64);
        buf.writeUtf(packet.buyTemplateId(), 128);
        buf.writeUtf(packet.marketId(), 64);
        buf.writeVarInt(packet.radius());
        buf.writeVarInt(packet.height());
    }

    public static UpdateShipSensorRadiusPacket decode(FriendlyByteBuf buf) {
        return new UpdateShipSensorRadiusPacket(buf.readBlockPos(), buf.readUtf(64), buf.readUtf(128), buf.readUtf(64), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(UpdateShipSensorRadiusPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getSender() == null) {
                return;
            }
            ServerLevel level = context.getSender().serverLevel();
            if (level.getBlockEntity(packet.pos()) instanceof AbstractShipSensorBlockEntity sensor) {
                sensor.setScanParametersAndRescan(level, packet.sensorId(), packet.buyTemplateId(), packet.marketId(), packet.radius(), packet.height());
            }
        });
        context.setPacketHandled(true);
    }
}
