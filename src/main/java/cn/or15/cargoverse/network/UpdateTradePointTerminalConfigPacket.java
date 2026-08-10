package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.TradePointTerminalBlockEntity;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateTradePointTerminalConfigPacket(BlockPos pos, String tradePointDefinitionId) implements CustomPacketPayload {
    public static final Type<UpdateTradePointTerminalConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_trade_point_terminal_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateTradePointTerminalConfigPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), UpdateTradePointTerminalConfigPacket::decode);

    @Override
    public Type<UpdateTradePointTerminalConfigPacket> type() {
        return TYPE;
    }

    public static void encode(UpdateTradePointTerminalConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeUtf(packet.tradePointDefinitionId() == null ? "" : packet.tradePointDefinitionId(), 256);
    }

    public static UpdateTradePointTerminalConfigPacket decode(FriendlyByteBuf buf) {
        return new UpdateTradePointTerminalConfigPacket(buf.readBlockPos(), buf.readUtf(256));
    }

    public static void handle(UpdateTradePointTerminalConfigPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), TradePointTerminalMenu.class)) return;
            if (!CargoVerseAdminModeSavedData.get(level).isEnabled(player.getUUID())) {
                return;
            }
            if (level.getBlockEntity(packet.pos()) instanceof TradePointTerminalBlockEntity terminal) {
                terminal.setConfig(packet.tradePointDefinitionId());
            }
        });
    }
}
