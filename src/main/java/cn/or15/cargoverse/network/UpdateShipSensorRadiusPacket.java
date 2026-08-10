package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.AbstractShipSensorBlockEntity;
import cn.or15.cargoverse.menu.ShipSensorMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateShipSensorRadiusPacket(BlockPos pos, String sensorId, String tradePointId, int radius, int height) implements CustomPacketPayload {
    public static final Type<UpdateShipSensorRadiusPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_ship_sensor_radius"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShipSensorRadiusPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateShipSensorRadiusPacket::decode);

    @Override
    public Type<UpdateShipSensorRadiusPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateShipSensorRadiusPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.sensorId(), 64);
        buf.writeUtf(packet.tradePointId(), 64);
        buf.writeVarInt(packet.radius());
        buf.writeVarInt(packet.height());
    }

    public static UpdateShipSensorRadiusPacket decode(FriendlyByteBuf buf) {
        return new UpdateShipSensorRadiusPacket(buf.readBlockPos(), buf.readUtf(64), buf.readUtf(64), buf.readVarInt(), buf.readVarInt());
    }

    public static void handle(UpdateShipSensorRadiusPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), ShipSensorMenu.class)) return;
            if (level.getBlockEntity(packet.pos()) instanceof AbstractShipSensorBlockEntity sensor) {
                sensor.setScanParametersAndRescan(level, packet.sensorId(), packet.tradePointId(), packet.radius(), packet.height());
            }
        });
    }
}
