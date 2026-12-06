package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerTradeInventoryMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Only the administrator editor may adjust a terminal area; recheck its live authorization. */
public record PlayerCargoAreaAlignmentPacket(int menuId,int alignment) implements CustomPacketPayload {
    public static final Type<PlayerCargoAreaAlignmentPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:player_cargo_area_alignment"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerCargoAreaAlignmentPacket> STREAM_CODEC = StreamCodec.of(
        (buffer,packet) -> buffer.writeVarInt(packet.menuId).writeVarInt(packet.alignment),
        buffer -> new PlayerCargoAreaAlignmentPacket(buffer.readVarInt(),buffer.readVarInt()));
    @Override public Type<PlayerCargoAreaAlignmentPacket> type() { return TYPE; }
    public boolean apply(ServerPlayer player) {
        return player.containerMenu instanceof PlayerTradeInventoryMenu menu && menu.containerId == menuId
            && menu.align(player, alignment);
    }
    public static void handle(PlayerCargoAreaAlignmentPacket packet,IPayloadContext context) {
        context.enqueueWork(() -> { if (context.player() instanceof ServerPlayer player) packet.apply(player); });
    }
}
