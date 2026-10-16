package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.navigation.NavigationTarget;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Server snapshot for the instrument's independent map editor. */
public record OpenNavigationGuideMapPacket(ResourceLocation dimension, BlockPos pos,
                                            NavigationTarget destination) implements CustomPacketPayload {
    public static final Type<OpenNavigationGuideMapPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "open_navigation_guide_map"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenNavigationGuideMapPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> {
            buffer.writeResourceLocation(packet.dimension);
            buffer.writeBlockPos(packet.pos);
            NavigationGuideMapTargetCodec.write(buffer, packet.destination);
        }, buffer -> new OpenNavigationGuideMapPacket(buffer.readResourceLocation(), buffer.readBlockPos(),
            NavigationGuideMapTargetCodec.read(buffer)));

    public OpenNavigationGuideMapPacket { pos = pos.immutable(); }
    @Override public Type<OpenNavigationGuideMapPacket> type() { return TYPE; }
    public static void handle(OpenNavigationGuideMapPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.openNavigationGuideMap(packet));
    }
}
