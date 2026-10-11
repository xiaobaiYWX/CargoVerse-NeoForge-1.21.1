package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.NavigationMarkBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the lightweight broadcast-name editor for a player beacon. */
public record OpenPlayerTradeBeaconSettingsPacket(BlockPos pos, String name)
    implements CustomPacketPayload {
    public static final Type<OpenPlayerTradeBeaconSettingsPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_player_trade_beacon_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenPlayerTradeBeaconSettingsPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            OpenPlayerTradeBeaconSettingsPacket::decode);

    public OpenPlayerTradeBeaconSettingsPacket {
        pos = pos.immutable();
        name = NavigationMarkBlockEntity.normalizeName(name);
    }

    @Override public Type<OpenPlayerTradeBeaconSettingsPacket> type() {
        return TYPE;
    }

    private static void encode(OpenPlayerTradeBeaconSettingsPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.name, NavigationMarkBlockEntity.MAX_NAME_LENGTH);
    }

    private static OpenPlayerTradeBeaconSettingsPacket decode(
        FriendlyByteBuf buffer) {
        return new OpenPlayerTradeBeaconSettingsPacket(buffer.readBlockPos(),
            buffer.readUtf(NavigationMarkBlockEntity.MAX_NAME_LENGTH));
    }

    public static void handle(OpenPlayerTradeBeaconSettingsPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openPlayerTradeBeaconSettings(packet.pos, packet.name));
    }
}
