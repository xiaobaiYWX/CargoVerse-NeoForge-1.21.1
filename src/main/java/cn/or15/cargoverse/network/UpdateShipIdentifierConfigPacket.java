package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.blockentity.CargoHandlingTerminalBlockEntity;
import cn.or15.cargoverse.blockentity.CargoLoadingTerminalBlockEntity;
import cn.or15.cargoverse.menu.CargoHandlingTerminalMenu;
import cn.or15.cargoverse.menu.CargoLoadingTerminalMenu;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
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
                                               String tradePointId,
                                               int scanOffsetX,
                                               int scanOffsetY,
                                               int scanOffsetZ,
                                               int widthX,
                                               int widthY,
                                               int widthZ) implements CustomPacketPayload {
    public static final Type<UpdateShipIdentifierConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_sell_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateShipIdentifierConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateShipIdentifierConfigPacket::decode);

    @Override
    public Type<UpdateShipIdentifierConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateShipIdentifierConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.tradePointId(), 64);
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
            buf.readUtf(64),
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
            boolean validMenu = ServerPacketValidation.menu(player, packet.pos(), ShipIdentifierMenu.class)
                || ServerPacketValidation.menu(player, packet.pos(), CargoHandlingTerminalMenu.class)
                || ServerPacketValidation.menu(player, packet.pos(), CargoLoadingTerminalMenu.class);
            if (!validMenu) return;
            if (!CargoVerseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                sensor.setTradeConfig(
                    level,
                    packet.tradePointId(),
                    packet.scanOffsetX(),
                    packet.scanOffsetY(),
                    packet.scanOffsetZ(),
                    packet.widthX(),
                    packet.widthY(),
                    packet.widthZ()
                );
            } else if (level.getBlockEntity(packet.pos()) instanceof CargoHandlingTerminalBlockEntity terminal) {
                terminal.setTradeConfig(level, packet.tradePointId(), packet.scanOffsetX(), packet.scanOffsetY(),
                    packet.scanOffsetZ(), packet.widthX(), packet.widthY(), packet.widthZ());
            } else if (level.getBlockEntity(packet.pos()) instanceof CargoLoadingTerminalBlockEntity terminal) {
                terminal.setTradeConfig(level, packet.tradePointId(), packet.scanOffsetX(), packet.scanOffsetY(),
                    packet.scanOffsetZ(), packet.widthX(), packet.widthY(), packet.widthZ());
            }
        });
    }
}

