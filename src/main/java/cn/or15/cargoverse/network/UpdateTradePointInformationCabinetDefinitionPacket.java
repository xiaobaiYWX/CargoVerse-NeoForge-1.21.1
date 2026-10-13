package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.TradePointInformationCabinetBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Rebinds the information-cabinet UUID anchor to a loaded definition. */
public record UpdateTradePointInformationCabinetDefinitionPacket(
    BlockPos pos, String tradePointDefinitionId
) implements CustomPacketPayload {
    public static final Type<UpdateTradePointInformationCabinetDefinitionPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_trade_point_information_cabinet_definition"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateTradePointInformationCabinetDefinitionPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateTradePointInformationCabinetDefinitionPacket::decode);

    public UpdateTradePointInformationCabinetDefinitionPacket {
        pos = pos.immutable();
        tradePointDefinitionId = normalizeDefinition(tradePointDefinitionId);
    }

    @Override
    public Type<UpdateTradePointInformationCabinetDefinitionPacket> type() {
        return TYPE;
    }

    private static void encode(
        UpdateTradePointInformationCabinetDefinitionPacket packet,
        FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointDefinitionId, 256);
    }

    private static UpdateTradePointInformationCabinetDefinitionPacket decode(
        FriendlyByteBuf buffer) {
        return new UpdateTradePointInformationCabinetDefinitionPacket(
            buffer.readBlockPos(), buffer.readUtf(256));
    }

    public static void handle(
        UpdateTradePointInformationCabinetDefinitionPacket packet,
        IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (!(player.serverLevel().getBlockEntity(packet.pos)
                instanceof TradePointInformationCabinetBlockEntity cabinet)) return;
            if (cabinet.isStructureLocked()) {
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.terminal_connector.structure_locked"),
                    true);
                return;
            }
            if (!cabinet.setTradePointDefinitionId(
                packet.tradePointDefinitionId)) {
                player.displayClientMessage(Component.translatable(
                    "message.cargoverse.trade_point_information_cabinet.invalid_definition",
                    packet.tradePointDefinitionId), true);
                return;
            }
            player.displayClientMessage(Component.translatable(
                "message.cargoverse.trade_point_information_cabinet.definition_bound",
                cabinet.tradePointId(), cabinet.tradePointDefinitionId()), true);
        });
    }

    private static String normalizeDefinition(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.length() <= 256 ? normalized
            : normalized.substring(0, 256);
    }
}
