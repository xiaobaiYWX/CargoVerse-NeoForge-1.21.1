package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.admin.CaroverseAdminModeSavedData;
import cn.or15.vstrade.blockentity.ShipIdentifierBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateShipIdentifierConfigPacket(BlockPos pos,
                                               String buyTypeMultipliersRaw,
                                               String marketId,
                                               String cargoDefinitionIdsRaw,
                                               int scanOffsetX,
                                               int scanOffsetY,
                                               int scanOffsetZ,
                                               int widthX,
                                               int widthY,
                                               int widthZ) implements CustomPacketPayload {
    public static final Type<UpdateShipIdentifierConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "update_sell_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShipIdentifierConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateShipIdentifierConfigPacket::decode);

    @Override
    public Type<UpdateShipIdentifierConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateShipIdentifierConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.buyTypeMultipliersRaw(), 512);
        buf.writeUtf(packet.marketId(), 64);
        buf.writeUtf(packet.cargoDefinitionIdsRaw(), 4096);
        buf.writeVarInt(packet.scanOffsetX());
        buf.writeVarInt(packet.scanOffsetY());
        buf.writeVarInt(packet.scanOffsetZ());
        buf.writeVarInt(packet.widthX());
        buf.writeVarInt(packet.widthY());
        buf.writeVarInt(packet.widthZ());
    }

    public static UpdateShipIdentifierConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateShipIdentifierConfigPacket(
            buf.readBlockPos(),
            buf.readUtf(512),
            buf.readUtf(64),
            buf.readUtf(4096),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt(),
            buf.readVarInt()
        );
    }

    public static void handle(UpdateShipIdentifierConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!CaroverseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                sensor.setTradeConfig(
                    level,
                    packet.buyTypeMultipliersRaw(),
                    packet.marketId(),
                    packet.cargoDefinitionIdsRaw(),
                    packet.scanOffsetX(),
                    packet.scanOffsetY(),
                    packet.scanOffsetZ(),
                    packet.widthX(),
                    packet.widthY(),
                    packet.widthZ()
                );
            }
        });
    }
}

