package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.TradePointTerminalBlockEntity;
import cn.or15.cargoverse.menu.TradePointTerminalMenu;
import cn.or15.cargoverse.network.dto.TradePointSnapshot;
import cn.or15.cargoverse.trade.TradePointSnapshotFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RequestTradePointStateSyncPacket(BlockPos pos) implements CustomPacketPayload {
    public static final Type<RequestTradePointStateSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "request_trade_point_state_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestTradePointStateSyncPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), RequestTradePointStateSyncPacket::decode);

    @Override
    public Type<RequestTradePointStateSyncPacket> type() {
        return TYPE;
    }

    public static void encode(RequestTradePointStateSyncPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
    }

    public static RequestTradePointStateSyncPacket decode(FriendlyByteBuf buf) {
        return new RequestTradePointStateSyncPacket(buf.readBlockPos());
    }

    public static void handle(RequestTradePointStateSyncPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            ServerLevel level = player.serverLevel();
            if (!ServerPacketValidation.menu(player, packet.pos(), TradePointTerminalMenu.class)) return;
            if (!level.isLoaded(packet.pos())) {
                return;
            }
            BlockEntity blockEntity = level.getBlockEntity(packet.pos());
            if (!(blockEntity instanceof TradePointTerminalBlockEntity terminal)) {
                return;
            }
            TradePointSnapshot snapshot = TradePointSnapshotFactory.create(level, terminal.effectiveTradePointId());
            PacketDistributor.sendToPlayer(player, new TradePointStateSyncPacket(packet.pos(), snapshot));
        });
    }
}
