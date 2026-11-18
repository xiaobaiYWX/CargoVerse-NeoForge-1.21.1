package cn.or15.cargoverse.network;

import cn.or15.cargoverse.menu.PlayerCargoSalesMenu;
import cn.or15.cargoverse.menu.PlayerCargoAcquisitionMenu;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Both fixed terminal areas use this menu-bound request; permission is checked again by the core. */
public record PlayerCargoAreaAlignmentPacket(int menuId,int alignment) implements CustomPacketPayload {
    public static final Type<PlayerCargoAreaAlignmentPacket> TYPE = new Type<>(ResourceLocation.parse("cargoverse:player_cargo_area_alignment"));
    public static final StreamCodec<RegistryFriendlyByteBuf,PlayerCargoAreaAlignmentPacket> STREAM_CODEC = StreamCodec.of(
        (buffer,packet) -> buffer.writeVarInt(packet.menuId).writeVarInt(packet.alignment),
        buffer -> new PlayerCargoAreaAlignmentPacket(buffer.readVarInt(),buffer.readVarInt()));
    @Override public Type<PlayerCargoAreaAlignmentPacket> type() { return TYPE; }
    public static void handle(PlayerCargoAreaAlignmentPacket packet,IPayloadContext context) {
        context.enqueueWork(() -> {
            if(context.player() instanceof net.minecraft.server.level.ServerPlayer player && player.containerMenu instanceof cn.or15.cargoverse.menu.PlayerTradeInventoryMenu menu && menu.containerId==packet.menuId())menu.align(player,packet.alignment());
            if (!(context.player() instanceof ServerPlayer player) || player.containerMenu.containerId!=packet.menuId) return;
            if (player.containerMenu instanceof PlayerCargoSalesMenu menu) menu.align(player,packet.alignment);
            else if (player.containerMenu instanceof PlayerCargoAcquisitionMenu menu) menu.align(player,packet.alignment);
        });
    }
}
