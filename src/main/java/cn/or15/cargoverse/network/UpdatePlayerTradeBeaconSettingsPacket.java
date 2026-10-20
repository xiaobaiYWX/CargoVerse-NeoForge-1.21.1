
package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeBeaconMenu;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Only the current menu may rename or calibrate its actual server-owned temporary stack. */
public record UpdatePlayerTradeBeaconSettingsPacket(int containerId, BlockPos pos, Operation operation, String name)
    implements CustomPacketPayload {
    public enum Operation { SAVE_NAME, BIND_COMPASS }
    public UpdatePlayerTradeBeaconSettingsPacket {
        pos = pos.immutable();
        name = TradeMapMarkerNames.normalizeName(name);
    }
    public static final Type<UpdatePlayerTradeBeaconSettingsPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,"update_player_trade_beacon_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UpdatePlayerTradeBeaconSettingsPacket> STREAM_CODEC =
        StreamCodec.of((b,p) -> {
            b.writeVarInt(p.containerId); b.writeBlockPos(p.pos); b.writeEnum(p.operation);
            b.writeUtf(p.name,TradeMapMarkerNames.MAX_NAME_LENGTH);
        }, b -> new UpdatePlayerTradeBeaconSettingsPacket(b.readVarInt(),b.readBlockPos(),
            b.readEnum(Operation.class),b.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH)));
    @Override public Type<UpdatePlayerTradeBeaconSettingsPacket> type() { return TYPE; }
    public static void handle(UpdatePlayerTradeBeaconSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !(player.containerMenu instanceof PlayerTradeBeaconMenu menu)
                || menu.containerId != packet.containerId || !menu.blockPos().equals(packet.pos)
                || !menu.stillValid(player)) return;
            if (packet.operation == Operation.BIND_COMPASS) menu.bindCompass(player);
            else menu.saveName(player,packet.name);
        });
    }
}
