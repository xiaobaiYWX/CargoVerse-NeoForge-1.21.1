package cn.or15.vstrade.network;

import cn.or15.vstrade.VsKubeBridgeMod;
import cn.or15.vstrade.blockentity.TradePointTerminalBlockEntity;
import cn.or15.vstrade.menu.TradePointTerminalMenu;
import cn.or15.vstrade.trade.TradePointEconomyHelper;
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

public record RequestTradePointClockSyncPacket(BlockPos pos) implements CustomPacketPayload {
    public static final Type<RequestTradePointClockSyncPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(VsKubeBridgeMod.MOD_ID, "request_trade_point_clock_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RequestTradePointClockSyncPacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), RequestTradePointClockSyncPacket::decode);

    @Override
    public Type<RequestTradePointClockSyncPacket> type() {
        return TYPE;
    }

    public static void encode(RequestTradePointClockSyncPacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
    }

    public static RequestTradePointClockSyncPacket decode(FriendlyByteBuf buf) {
        return new RequestTradePointClockSyncPacket(buf.readBlockPos());
    }

    public static void handle(RequestTradePointClockSyncPacket packet, IPayloadContext context) {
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
            TradePointEconomyHelper.TradePointSnapshot snapshot = TradePointEconomyHelper.snapshot(level, terminal.effectiveTradePointId());
            PacketDistributor.sendToPlayer(player, new TradePointClockSyncPacket(packet.pos(), snapshot.ticksToNextDay()));
        });
    }
}
