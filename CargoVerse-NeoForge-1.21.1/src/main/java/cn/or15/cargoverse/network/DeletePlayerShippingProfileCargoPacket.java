package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoDeleteService;
import cn.or15.cargoverse.player.PlayerShippingProfileViewService;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Requests permanent deletion of one container owned by the sender. */
public record DeletePlayerShippingProfileCargoPacket(long containerId)
    implements CustomPacketPayload {
    public static final Type<DeletePlayerShippingProfileCargoPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "delete_player_shipping_profile_cargo"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        DeletePlayerShippingProfileCargoPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> buffer.writeVarLong(packet.containerId()),
            buffer -> new DeletePlayerShippingProfileCargoPacket(
                buffer.readVarLong()));

    @Override
    public Type<DeletePlayerShippingProfileCargoPacket> type() {
        return TYPE;
    }

    public static void handle(DeletePlayerShippingProfileCargoPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            PlayerShippingProfileCargoDeleteService.Result result =
                PlayerShippingProfileCargoDeleteService.delete(player,
                    packet.containerId());
            player.displayClientMessage(result.message(), false);
            if (result.success()) {
                PacketDistributor.sendToPlayer(player,
                    new OpenPlayerShippingProfilePacket(
                        PlayerShippingProfileViewService.create(
                            player.serverLevel(), player), true));
            }
        });
    }
}
