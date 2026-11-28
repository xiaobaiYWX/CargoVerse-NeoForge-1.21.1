package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.navigation.PlayerNavigationService;
import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client selection and login restore. The server always takes the player ID from the connection. */
public record PlayerNavigationPacket(ResourceLocation dimension, PlayerNavigationWaypoint waypoint)
    implements CustomPacketPayload {
    public static final Type<PlayerNavigationPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "player_navigation"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerNavigationPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> packet.encode(buffer), PlayerNavigationPacket::decode);

    public PlayerNavigationPacket {
        if (waypoint != null && !dimension.equals(waypoint.target().dimension())) {
            throw new IllegalArgumentException("Waypoint dimension mismatch");
        }
    }

    private void encode(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(dimension);
        buffer.writeBoolean(waypoint != null);
        if (waypoint == null) return;
        buffer.writeBlockPos(waypoint.target().position());
        buffer.writeUtf(waypoint.target().name(), TradeMapMarkerNames.MAX_NAME_LENGTH);
        buffer.writeUtf(waypoint.markerId(), PlayerNavigationWaypoint.MAX_MARKER_ID_LENGTH);
        buffer.writeNullable(waypoint.structureId(), (buf, id) -> buf.writeResourceLocation(id));
        buffer.writeVarInt(waypoint.prosperityLevel());
        buffer.writeNullable(waypoint.ownerId(), (buf, id) -> buf.writeUUID(id));
    }

    private static PlayerNavigationPacket decode(RegistryFriendlyByteBuf buffer) {
        var dimension = buffer.readResourceLocation();
        if (!buffer.readBoolean()) return new PlayerNavigationPacket(dimension, null);
        var target = new NavigationTarget(dimension, buffer.readBlockPos(),
            buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH));
        var waypoint = new PlayerNavigationWaypoint(target, buffer.readUtf(PlayerNavigationWaypoint.MAX_MARKER_ID_LENGTH),
            buffer.readNullable(buf -> buf.readResourceLocation()), buffer.readVarInt(),
            buffer.readNullable(buf -> buf.readUUID()));
        return new PlayerNavigationPacket(dimension, waypoint);
    }

    @Override public Type<PlayerNavigationPacket> type() { return TYPE; }

    public static void handle(PlayerNavigationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.flow() == PacketFlow.CLIENTBOUND) {
                ClientPacketDispatcher.syncPlayerNavigation(packet.waypoint);
            } else if (context.player() instanceof ServerPlayer player
                && player.serverLevel().dimension().location().equals(packet.dimension)) {
                PlayerNavigationService.select(player, packet.waypoint);
            }
        });
    }
}
