package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdatePlayerTradeCorePacket(int containerId, UUID pointId, String name)
    implements CustomPacketPayload {
    public UpdatePlayerTradeCorePacket { name = PlayerTradeCoreSnapshot.normalize(name); }
    public static final Type<UpdatePlayerTradeCorePacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_player_trade_core"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePlayerTradeCorePacket> STREAM_CODEC =
        StreamCodec.of((b, p) -> {
            b.writeVarInt(p.containerId); b.writeUUID(p.pointId);
            b.writeUtf(p.name, 64);
        }, b -> new UpdatePlayerTradeCorePacket(b.readVarInt(), b.readUUID(), b.readUtf(64)));
    @Override public Type<UpdatePlayerTradeCorePacket> type() { return TYPE; }
    public static void handle(UpdatePlayerTradeCorePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof PlayerTradeCoreMenu menu)
                || !menu.accepts(player, packet.containerId, packet.pointId)) return;
            menu.rename(packet.name);
        });
    }
}
