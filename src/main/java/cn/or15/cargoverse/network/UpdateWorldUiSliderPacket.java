package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.worldui.slider.WorldUiSliderSessionService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client drag sample; accepted only while a matching server session exists. */
public record UpdateWorldUiSliderPacket(long token, double normalized,
                                        boolean finished)
    implements CustomPacketPayload {
    public static final Type<UpdateWorldUiSliderPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_world_ui_slider"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateWorldUiSliderPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateWorldUiSliderPacket::decode);

    @Override
    public Type<UpdateWorldUiSliderPacket> type() {
        return TYPE;
    }

    private static void encode(UpdateWorldUiSliderPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeLong(packet.token);
        buffer.writeDouble(packet.normalized);
        buffer.writeBoolean(packet.finished);
    }

    private static UpdateWorldUiSliderPacket decode(FriendlyByteBuf buffer) {
        return new UpdateWorldUiSliderPacket(buffer.readLong(),
            buffer.readDouble(), buffer.readBoolean());
    }

    public static void handle(UpdateWorldUiSliderPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                WorldUiSliderSessionService.update(player, packet.token,
                    packet.normalized, packet.finished);
            }
        });
    }
}
