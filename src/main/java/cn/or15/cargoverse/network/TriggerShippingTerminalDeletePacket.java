package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trade.ShippingTerminalCargoDeleteHelper;
import cn.or15.cargoverse.menu.ShippingTerminalMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TriggerShippingTerminalDeletePacket(BlockPos pos, long cargoBoxId) implements CustomPacketPayload {
    public static final Type<TriggerShippingTerminalDeletePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "trigger_shipping_terminal_delete"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerShippingTerminalDeletePacket> STREAM_CODEC =
        StreamCodec.of((buf, packet) -> encode(packet, buf), TriggerShippingTerminalDeletePacket::decode);

    @Override
    public Type<TriggerShippingTerminalDeletePacket> type() {
        return TYPE;
    }

    public static void encode(TriggerShippingTerminalDeletePacket packet, FriendlyByteBuf buf) {
        buf.writeBlockPos(packet.pos());
        buf.writeLong(packet.cargoBoxId());
    }

    public static TriggerShippingTerminalDeletePacket decode(FriendlyByteBuf buf) {
        return new TriggerShippingTerminalDeletePacket(buf.readBlockPos(), buf.readLong());
    }

    public static void handle(TriggerShippingTerminalDeletePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                if (!ServerPacketValidation.menu(player, packet.pos(), ShippingTerminalMenu.class)) return;
                ShippingTerminalCargoDeleteHelper.DeleteResult result = ShippingTerminalCargoDeleteHelper.tryDelete(player, packet.cargoBoxId());
                PacketDistributor.sendToPlayer(player, new TerminalFeedbackPacket(
                    TerminalFeedbackPacket.SHIPPING_TERMINAL,
                    result.success(),
                    result.message().getString()
                ));
            }
        });
    }
}
