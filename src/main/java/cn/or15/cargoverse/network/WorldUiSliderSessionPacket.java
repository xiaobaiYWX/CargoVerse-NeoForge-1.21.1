package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server confirmation that the client may capture a held slider drag. */
public record WorldUiSliderSessionPacket(long token, double normalized,
                                         double dragPixelsForFullRange)
    implements CustomPacketPayload {
    public static final Type<WorldUiSliderSessionPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "world_ui_slider_session"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        WorldUiSliderSessionPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            WorldUiSliderSessionPacket::decode);

    public WorldUiSliderSessionPacket {
        normalized = clamp01(normalized);
        if (!Double.isFinite(dragPixelsForFullRange)
            || dragPixelsForFullRange <= 0.0D) {
            throw new IllegalArgumentException("invalid slider drag span");
        }
    }

    @Override
    public Type<WorldUiSliderSessionPacket> type() {
        return TYPE;
    }

    private static void encode(WorldUiSliderSessionPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeLong(packet.token);
        buffer.writeDouble(packet.normalized);
        buffer.writeDouble(packet.dragPixelsForFullRange);
    }

    private static WorldUiSliderSessionPacket decode(FriendlyByteBuf buffer) {
        return new WorldUiSliderSessionPacket(buffer.readLong(),
            buffer.readDouble(), buffer.readDouble());
    }

    public static void handle(WorldUiSliderSessionPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .beginWorldUiSliderSession(packet));
    }

    private static double clamp01(double value) {
        if (!Double.isFinite(value)) return 0.0D;
        return Math.max(0.0D, Math.min(1.0D, value));
    }
}
