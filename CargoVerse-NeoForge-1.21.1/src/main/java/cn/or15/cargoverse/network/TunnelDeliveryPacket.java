package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** A transient, already-committed item delivery. The first and last positions are entrances. */
public record TunnelDeliveryPacket(ResourceLocation dimension, long startedTick, List<BlockPos> path)
        implements CustomPacketPayload {
    private static final int MAX_POSITIONS = 130;
    public static final Type<TunnelDeliveryPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "tunnel_delivery"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TunnelDeliveryPacket> STREAM_CODEC =
        StreamCodec.of(TunnelDeliveryPacket::encode, TunnelDeliveryPacket::decode);

    public TunnelDeliveryPacket {
        path = List.copyOf(path);
        checkSize(path.size());
        for (int i = 1; i < path.size(); i++) {
            var from = path.get(i - 1);
            var to = path.get(i);
            int dy = Math.abs(from.getY() - to.getY());
            if (Math.abs(from.getX() - to.getX()) + Math.abs(from.getZ() - to.getZ()) != 1
                || dy > 1 || dy != 0 && (i == 1 || i == path.size() - 1)) {
                throw new IllegalArgumentException("Disconnected tunnel delivery path");
            }
        }
    }

    private static void encode(RegistryFriendlyByteBuf buf, TunnelDeliveryPacket packet) {
        buf.writeResourceLocation(packet.dimension());
        buf.writeVarLong(packet.startedTick());
        buf.writeVarInt(packet.path().size());
        for (var point : packet.path()) buf.writeBlockPos(point);
    }

    private static TunnelDeliveryPacket decode(RegistryFriendlyByteBuf buf) {
        var dimension = buf.readResourceLocation();
        long started = buf.readVarLong();
        int size = buf.readVarInt();
        checkSize(size);
        var path = new ArrayList<BlockPos>(size);
        for (int i = 0; i < size; i++) path.add(buf.readBlockPos());
        return new TunnelDeliveryPacket(dimension, started, path);
    }

    private static void checkSize(int size) {
        if (size < 3 || size > MAX_POSITIONS) throw new IllegalArgumentException("Invalid tunnel delivery path length");
    }

    @Override
    public Type<TunnelDeliveryPacket> type() { return TYPE; }

    public static void handle(TunnelDeliveryPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.animateTunnelDelivery(packet));
    }
}
