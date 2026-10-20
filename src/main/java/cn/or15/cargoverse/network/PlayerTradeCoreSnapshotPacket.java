package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.PlayerTradeCoreMenu;
import cn.or15.cargoverse.playertrade.CoreRegistrationHold;
import cn.or15.cargoverse.playertrade.PlayerTradeCoreSnapshot;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import java.util.ArrayList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PlayerTradeCoreSnapshotPacket(int containerId, PlayerTradeCoreSnapshot snapshot)
    implements CustomPacketPayload {
    public static final Type<PlayerTradeCoreSnapshotPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, "player_trade_core_snapshot"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PlayerTradeCoreSnapshotPacket> STREAM_CODEC =
        StreamCodec.of((b, packet) -> {
            var s = packet.snapshot;
            b.writeVarInt(packet.containerId);
            b.writeUUID(s.pointId()); b.writeUUID(s.ownerId());
            b.writeUtf(s.ownerName(), 64); b.writeUtf(s.name(), 64);
            b.writeBoolean(s.registrationAllowed());
            b.writeVarInt(s.managers().size());
            for (var manager : s.managers()) {
                b.writeUUID(manager.playerId()); b.writeUtf(manager.playerName(), 64);
            }
            b.writeEnum(s.holdOperation()); b.writeUUID(s.holdToken());
        }, b -> {
            int menu = b.readVarInt();
            var point = b.readUUID(); var owner = b.readUUID();
            String ownerName = b.readUtf(64), name = b.readUtf(64);
            boolean registrationAllowed = b.readBoolean();
            int count = b.readVarInt();
            if (count < 0 || count > PlayerTradeCoreSnapshot.MAX_MANAGERS)
                throw new IllegalArgumentException("Invalid manager count");
            var managers = new ArrayList<PlayerTradeManager>(count);
            for (int i = 0; i < count; i++) managers.add(new PlayerTradeManager(b.readUUID(), b.readUtf(64)));
            return new PlayerTradeCoreSnapshotPacket(menu, new PlayerTradeCoreSnapshot(point, owner,
                ownerName, name, registrationAllowed, managers, b.readEnum(CoreRegistrationHold.Operation.class), b.readUUID()));
        });
    @Override public Type<PlayerTradeCoreSnapshotPacket> type() { return TYPE; }
    public static void handle(PlayerTradeCoreSnapshotPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player().containerMenu instanceof PlayerTradeCoreMenu menu
                && menu.containerId == packet.containerId) menu.acceptSnapshot(packet.snapshot);
        });
    }
}
