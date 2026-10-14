package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.PlayerTradeBeaconBlock;
import cn.or15.cargoverse.trademap.TradeMapMarkerNames;
import cn.or15.cargoverse.trademap.TradeMapWorldPosition;
import cn.or15.cargoverse.blockentity.PlayerTradePointAuxiliaryBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradePointComponentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Edits the single beacon; unbound is public, bound requires management access. */
public record UpdatePlayerTradeBeaconSettingsPacket(BlockPos pos, String name)
    implements CustomPacketPayload {
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    public static final Type<UpdatePlayerTradeBeaconSettingsPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_player_trade_beacon_settings"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdatePlayerTradeBeaconSettingsPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdatePlayerTradeBeaconSettingsPacket::decode);

    public UpdatePlayerTradeBeaconSettingsPacket {
        pos = pos.immutable();
        name = TradeMapMarkerNames.normalizeName(name);
    }

    @Override public Type<UpdatePlayerTradeBeaconSettingsPacket> type() {
        return TYPE;
    }

    private static void encode(UpdatePlayerTradeBeaconSettingsPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.name, TradeMapMarkerNames.MAX_NAME_LENGTH);
    }

    private static UpdatePlayerTradeBeaconSettingsPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdatePlayerTradeBeaconSettingsPacket(buffer.readBlockPos(),
            buffer.readUtf(TradeMapMarkerNames.MAX_NAME_LENGTH));
    }

    public static void handle(UpdatePlayerTradeBeaconSettingsPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !ServerPacketValidation.loaded(player, packet.pos)
                || player.position().distanceToSqr(TradeMapWorldPosition.project(
                    player.serverLevel(), Vec3.atCenterOf(packet.pos)))
                    > MAX_DISTANCE_SQUARED
                || !(player.level().getBlockEntity(packet.pos)
                    instanceof PlayerTradePointAuxiliaryBlockEntity beacon)
                || beacon.componentType() != PlayerTradePointComponentType.BEACON
                || !(beacon.getBlockState().getBlock()
                    instanceof PlayerTradeBeaconBlock)
                || !PlayerTradeBeaconBlock.isComplete(player.level(),
                    packet.pos, beacon.getBlockState())) return;
            beacon.updateBeaconBroadcastName(player, packet.name);
        });
    }
}
