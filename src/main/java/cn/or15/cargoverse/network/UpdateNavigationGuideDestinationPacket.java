package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationGuideConfiguration;
import cn.or15.cargoverse.navigation.NavigationTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sets or clears only the nearby guide addressed by this editor. */
public record UpdateNavigationGuideDestinationPacket(ResourceLocation dimension, BlockPos pos,
                                                      NavigationTarget destination) implements CustomPacketPayload {
    public static final Type<UpdateNavigationGuideDestinationPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_navigation_guide_destination"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateNavigationGuideDestinationPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBlockPos(packet.pos);
            NavigationGuideMapTargetCodec.write(buffer, packet.destination);
        }, buffer -> new UpdateNavigationGuideDestinationPacket(buffer.readResourceLocation(), buffer.readBlockPos(),
            NavigationGuideMapTargetCodec.read(buffer)));

    public UpdateNavigationGuideDestinationPacket { pos = pos.immutable(); }
    @Override public Type<UpdateNavigationGuideDestinationPacket> type() { return TYPE; }
    public static void handle(UpdateNavigationGuideDestinationPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                NavigationGuideConfiguration.setDestination(player, packet.dimension, packet.pos, packet.destination);
            }
        });
    }
}
