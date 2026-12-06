package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerCargoSalesMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Stable cargo keys avoid stale row indices; menu and management permission are rechecked on the server. */
public record PlayerCargoSalesActionPacket(int menuId, String key) implements CustomPacketPayload {
    public static final Type<PlayerCargoSalesActionPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:player_cargo_sales_action"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerCargoSalesActionPacket> STREAM_CODEC = StreamCodec.of(
        (buffer, packet) -> buffer.writeVarInt(packet.menuId).writeUtf(packet.key,256),
        buffer -> new PlayerCargoSalesActionPacket(buffer.readVarInt(),buffer.readUtf(256)));
    @Override public Type<PlayerCargoSalesActionPacket> type() { return TYPE; }
    public static void handle(PlayerCargoSalesActionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof PlayerCargoSalesMenu menu
                && menu.containerId == packet.menuId) menu.select(player, packet.key);
        });
    }
}
