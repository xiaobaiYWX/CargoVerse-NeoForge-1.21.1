
package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.playertrade.PlayerTradePermissionService;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** No arbitrary-position mutation: the sender must still own this exact open core session. */
public record UpdatePlayerTradePermissionPacket(int containerId, UUID pointId,
    Operation operation, String playerReference) implements CustomPacketPayload {
    public enum Operation { ADD, REMOVE }
    public static final Type<UpdatePlayerTradePermissionPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "update_player_trade_permission"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePlayerTradePermissionPacket> STREAM_CODEC =
        StreamCodec.of((b, p) -> {
            b.writeVarInt(p.containerId); b.writeUUID(p.pointId);
            b.writeEnum(p.operation); b.writeUtf(p.playerReference, PlayerTradeManager.MAX_NAME_LENGTH);
        }, b -> new UpdatePlayerTradePermissionPacket(b.readVarInt(), b.readUUID(), b.readEnum(Operation.class),
            b.readUtf(PlayerTradeManager.MAX_NAME_LENGTH)));
    public UpdatePlayerTradePermissionPacket {
        playerReference = PlayerTradeManager.normalizeName(playerReference);
    }
    @Override public Type<UpdatePlayerTradePermissionPacket> type() { return TYPE; }
    public static void handle(UpdatePlayerTradePermissionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof PlayerTradeCoreMenu menu)
                || !menu.accepts(player, packet.containerId, packet.pointId)
                || !menu.core().isOwner(player)) return;
            if (packet.operation == Operation.ADD)
                PlayerTradePermissionService.add(player, menu.core(), packet.playerReference);
            else {
                try { PlayerTradePermissionService.remove(player, menu.core(), UUID.fromString(packet.playerReference)); }
                catch (IllegalArgumentException ignored) { menu.refresh(); }
            }
        });
    }
}
