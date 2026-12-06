package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationGuideConfiguration;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server validates finite gains, minimum dead zone, dimension, loaded block and physical reach. */
public record UpdateNavigationGuideSettingsPacket(ResourceLocation dimension, BlockPos pos,
    double p, double i, double d, double deadZone) implements CustomPacketPayload {
    public static final Type<UpdateNavigationGuideSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_navigation_guide_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateNavigationGuideSettingsPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBlockPos(packet.pos);
            buffer.writeDouble(packet.p);
            buffer.writeDouble(packet.i);
            buffer.writeDouble(packet.d);
            buffer.writeDouble(packet.deadZone);
        }, buffer -> new UpdateNavigationGuideSettingsPacket(buffer.readResourceLocation(), buffer.readBlockPos(),
            buffer.readDouble(), buffer.readDouble(), buffer.readDouble(), buffer.readDouble()));

    public UpdateNavigationGuideSettingsPacket { pos = pos.immutable(); }
    @Override public Type<UpdateNavigationGuideSettingsPacket> type() { return TYPE; }

    public static boolean apply(ServerPlayer player, UpdateNavigationGuideSettingsPacket packet) {
        return NavigationGuideConfiguration.apply(player, packet.dimension, packet.pos,
            packet.p, packet.i, packet.d, packet.deadZone);
    }

    public static void handle(UpdateNavigationGuideSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) apply(player, packet);
        });
    }
}
