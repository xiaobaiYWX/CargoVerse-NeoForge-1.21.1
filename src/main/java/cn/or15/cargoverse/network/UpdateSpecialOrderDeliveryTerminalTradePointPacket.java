package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.SpecialOrderTerminalBlockEntity;
import cn.or15.cargoverse.trade.TradePointIds;
import cn.or15.cargoverse.locator.CargoLocatorId;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Applies an administrator-authorized delivery-terminal trade point binding. */
public record UpdateSpecialOrderDeliveryTerminalTradePointPacket(
    BlockPos pos, String tradePointId, String locatorBindings) implements CustomPacketPayload {
    public static final Type<UpdateSpecialOrderDeliveryTerminalTradePointPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_special_order_delivery_terminal_trade_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateSpecialOrderDeliveryTerminalTradePointPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateSpecialOrderDeliveryTerminalTradePointPacket::decode);

    public UpdateSpecialOrderDeliveryTerminalTradePointPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
        locatorBindings = locatorBindings == null ? "" : locatorBindings;
    }
    @Override public Type<UpdateSpecialOrderDeliveryTerminalTradePointPacket> type() { return TYPE; }
    private static void encode(UpdateSpecialOrderDeliveryTerminalTradePointPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.locatorBindings, CargoLocatorId.MAX_BINDING_TEXT_LENGTH);
    }
    private static UpdateSpecialOrderDeliveryTerminalTradePointPacket decode(FriendlyByteBuf buffer) {
        return new UpdateSpecialOrderDeliveryTerminalTradePointPacket(buffer.readBlockPos(),
            buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_BINDING_TEXT_LENGTH));
    }
    public static void handle(UpdateSpecialOrderDeliveryTerminalTradePointPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof SpecialOrderTerminalBlockEntity terminal) {
                terminal.setConfiguration(packet.tradePointId, packet.locatorBindings);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.cargoverse.special_order.delivery_terminal_bound",
                    terminal.tradePointId()), true);
            }
        });
    }
}
