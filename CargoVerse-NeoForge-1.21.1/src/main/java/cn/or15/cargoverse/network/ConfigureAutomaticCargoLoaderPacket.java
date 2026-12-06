package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.AutomaticCargoLoaderMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ConfigureAutomaticCargoLoaderPacket(int menuId, String cargo, boolean fixed, int amount)
    implements CustomPacketPayload {
    public static final Type<ConfigureAutomaticCargoLoaderPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath("cargoverse", "configure_automatic_cargo_loader"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ConfigureAutomaticCargoLoaderPacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> {
            buffer.writeVarInt(packet.menuId);
            buffer.writeUtf(packet.cargo, 256);
            buffer.writeBoolean(packet.fixed);
            buffer.writeVarInt(packet.amount);
        },
        buffer -> new ConfigureAutomaticCargoLoaderPacket(buffer.readVarInt(), buffer.readUtf(256),
            buffer.readBoolean(), buffer.readVarInt()));

    @Override public Type<ConfigureAutomaticCargoLoaderPacket> type() { return TYPE; }

    public static void handle(ConfigureAutomaticCargoLoaderPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player
                && player.containerMenu instanceof AutomaticCargoLoaderMenu menu && menu.containerId == packet.menuId)
                menu.apply(player, packet.cargo, packet.fixed, packet.amount);
        });
    }
}
