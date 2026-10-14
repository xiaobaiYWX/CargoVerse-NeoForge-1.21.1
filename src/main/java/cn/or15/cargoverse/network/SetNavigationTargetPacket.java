package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationTarget;
import cn.or15.cargoverse.navigation.PlayerNavigationService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;

/** Updates only the sender's personal waypoint; never accepts another player's UUID. */
public record SetNavigationTargetPacket(ResourceLocation dimension, BlockPos position, String name)
    implements CustomPacketPayload {
    public static final Type<SetNavigationTargetPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "set_navigation_target"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SetNavigationTargetPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBoolean(packet.position != null);
            if (packet.position != null) {
                buffer.writeBlockPos(packet.position);
                buffer.writeUtf(packet.name, TradeMapMarkerNames.MAX_NAME_LENGTH);
            }
        }, SetNavigationTargetPacket::decode);

    private static SetNavigationTargetPacket decode(RegistryFriendlyByteBuf buffer) {
        ResourceLocation dimension = buffer.readResourceLocation();
        BlockPos position = buffer.readBoolean() ? buffer.readBlockPos() : null;
        return new SetNavigationTargetPacket(dimension, position,
            position == null ? "" : buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH));
    }

    public SetNavigationTargetPacket(ResourceLocation dimension, BlockPos position) {
        this(dimension, position, "");
    }

    public SetNavigationTargetPacket {
        if (position != null) position = position.immutable();
        name = position == null ? "" : TradeMapMarkerNames.normalizeName(name);
    }

    @Override public Type<SetNavigationTargetPacket> type() { return TYPE; }

    public static void handle(SetNavigationTargetPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !player.serverLevel().dimension().location().equals(packet.dimension)) return;
            PlayerNavigationService.select(player, packet.position == null ? null
                : new NavigationTarget(packet.dimension, packet.position, packet.name));
        });
    }
}
