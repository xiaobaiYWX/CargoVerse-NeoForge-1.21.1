package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens or refreshes the core terminal's delegated-manager editor. */
public record OpenPlayerTradePermissionsPacket(
    BlockPos pos, List<PlayerTradeManager> managers)
    implements CustomPacketPayload {
    private static final int MAX_MANAGERS = 64;
    public static final Type<OpenPlayerTradePermissionsPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_player_trade_permissions"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenPlayerTradePermissionsPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenPlayerTradePermissionsPacket::decode);

    public OpenPlayerTradePermissionsPacket {
        pos = pos.immutable();
        managers = List.copyOf(managers == null ? List.of()
            : managers.stream().limit(MAX_MANAGERS).toList());
    }

    @Override public Type<OpenPlayerTradePermissionsPacket> type() {
        return TYPE;
    }

    private static void encode(OpenPlayerTradePermissionsPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeVarInt(packet.managers.size());
        for (PlayerTradeManager manager : packet.managers) {
            buffer.writeUUID(manager.playerId());
            buffer.writeUtf(manager.playerName(),
                PlayerTradeManager.MAX_NAME_LENGTH);
        }
    }

    private static OpenPlayerTradePermissionsPacket decode(
        FriendlyByteBuf buffer) {
        BlockPos pos = buffer.readBlockPos();
        int count = Math.clamp(buffer.readVarInt(), 0, MAX_MANAGERS);
        List<PlayerTradeManager> managers = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            managers.add(new PlayerTradeManager(buffer.readUUID(),
                buffer.readUtf(PlayerTradeManager.MAX_NAME_LENGTH)));
        }
        return new OpenPlayerTradePermissionsPacket(pos, managers);
    }

    public static void handle(OpenPlayerTradePermissionsPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openPlayerTradePermissions(packet.pos, packet.managers));
    }
}
