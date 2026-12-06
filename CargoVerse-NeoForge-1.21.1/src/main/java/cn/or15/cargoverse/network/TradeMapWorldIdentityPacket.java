package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trademap.TradeMapWorldIdentity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sends a one-way persistent-world fingerprint used to partition client map caches. */
public record TradeMapWorldIdentityPacket(String fingerprint)
    implements CustomPacketPayload {
    public static final Type<TradeMapWorldIdentityPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "trade_map_world_identity"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        TradeMapWorldIdentityPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            TradeMapWorldIdentityPacket::decode);

    public TradeMapWorldIdentityPacket {
        fingerprint = TradeMapWorldIdentity.sanitize(fingerprint);
    }

    @Override
    public Type<TradeMapWorldIdentityPacket> type() {
        return TYPE;
    }

    private static void encode(TradeMapWorldIdentityPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeUtf(packet.fingerprint, TradeMapWorldIdentity.FINGERPRINT_LENGTH);
    }

    private static TradeMapWorldIdentityPacket decode(FriendlyByteBuf buffer) {
        return new TradeMapWorldIdentityPacket(buffer.readUtf(
            TradeMapWorldIdentity.FINGERPRINT_LENGTH));
    }

    public static void handle(TradeMapWorldIdentityPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() ->
            ClientPacketDispatcher.syncTradeMapWorldIdentity(packet.fingerprint));
    }
}
