package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.ShipIdentifierBlockEntity;
import cn.or15.cargoverse.menu.ShipIdentifierMenu;
import cn.or15.cargoverse.trade.TradeBuybackHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TriggerShipIdentifierBuybackPacket(BlockPos pos, long shipId) implements CustomPacketPayload {
    public static final Type<TriggerShipIdentifierBuybackPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_sell_terminal_buyback"));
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
            if (!ServerPacketValidation.menu(player, packet.pos(), ShipIdentifierMenu.class)) return;
            if (level.getBlockEntity(packet.pos()) instanceof ShipIdentifierBlockEntity sensor) {
                TradeBuybackHelper.BuybackResult result = TradeBuybackHelper.tryBuyback(player, sensor, packet.shipId());
                sendFeedback(player, result.success(), result.message());
            } else {
                sendFeedback(player, false, Component.translatable("message.cargoverse.buyback.no_valid_cargo"));
            }
        });
    }

    private static void sendFeedback(ServerPlayer player, boolean success, Component message) {
        PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
            TerminalFeedbackPacket.SELL_TERMINAL,
            success,
            message == null ? "" : message.getString()
        ));
    }
}

