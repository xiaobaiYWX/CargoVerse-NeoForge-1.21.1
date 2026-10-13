package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.playertrade.PlayerTradeManager;
import cn.or15.cargoverse.playertrade.PlayerTradePermissionService;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Owner-authenticated add/remove request from the permissions editor. */
public record UpdatePlayerTradePermissionPacket(
    BlockPos pos, Operation operation, String playerReference)
    implements CustomPacketPayload {
    private static final double MAX_DISTANCE_SQUARED = 64.0D;
    public static final Type<UpdatePlayerTradePermissionPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_player_trade_permission"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdatePlayerTradePermissionPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdatePlayerTradePermissionPacket::decode);

    public UpdatePlayerTradePermissionPacket {
        pos = pos.immutable();
        operation = operation == null ? Operation.ADD : operation;
        playerReference = PlayerTradeManager.normalizeName(playerReference);
    }

    @Override public Type<UpdatePlayerTradePermissionPacket> type() {
        return TYPE;
    }

    private static void encode(UpdatePlayerTradePermissionPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeEnum(packet.operation);
        buffer.writeUtf(packet.playerReference,
            PlayerTradeManager.MAX_NAME_LENGTH);
    }

    private static UpdatePlayerTradePermissionPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdatePlayerTradePermissionPacket(buffer.readBlockPos(),
            buffer.readEnum(Operation.class),
            buffer.readUtf(PlayerTradeManager.MAX_NAME_LENGTH));
    }

    public static void handle(UpdatePlayerTradePermissionPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !ServerPacketValidation.loaded(player, packet.pos)
                || player.position().distanceToSqr(Vec3.atCenterOf(packet.pos))
                    > MAX_DISTANCE_SQUARED
                || !(player.level().getBlockEntity(packet.pos)
                    instanceof PlayerTradePointBlockEntity core)
                || !core.isOwner(player)) return;
            if (packet.operation == Operation.ADD) {
                PlayerTradePermissionService.add(player, core,
                    packet.playerReference);
                return;
            }
            try {
                PlayerTradePermissionService.remove(player, core,
                    UUID.fromString(packet.playerReference));
            } catch (IllegalArgumentException ignored) {
                PlayerTradePermissionService.open(player, core);
            }
        });
    }

    public enum Operation { ADD, REMOVE }
}
