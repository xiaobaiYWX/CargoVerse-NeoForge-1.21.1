package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.admin.CargoVerseAdminModeSavedData;
import cn.or15.cargoverse.blockentity.LicenseRegistrationTerminalBlockEntity;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.trade.TradePointIds;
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

/** Saves the license registration terminal trade-point and single spawn-point binding. */
public record UpdateLicenseRegistrationConfigPacket(
    BlockPos pos, String tradePointId, String spawnPointId
) implements CustomPacketPayload {
    public static final Type<UpdateLicenseRegistrationConfigPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "update_license_registration_config"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        UpdateLicenseRegistrationConfigPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            UpdateLicenseRegistrationConfigPacket::decode);

    public UpdateLicenseRegistrationConfigPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.normalize(tradePointId);
        spawnPointId = spawnPointId == null ? "" : spawnPointId.trim();
    }

    @Override public Type<UpdateLicenseRegistrationConfigPacket> type() { return TYPE; }

    private static void encode(UpdateLicenseRegistrationConfigPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.spawnPointId, CargoLocatorId.MAX_LENGTH);
    }

    private static UpdateLicenseRegistrationConfigPacket decode(FriendlyByteBuf buffer) {
        return new UpdateLicenseRegistrationConfigPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_LENGTH));
    }

    public static void handle(UpdateLicenseRegistrationConfigPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)
                || !CargoVerseAdminModeSavedData.get(player.serverLevel())
                    .isEnabled(player.getUUID())
                || player.distanceToSqr(Vec3.atCenterOf(packet.pos)) > 64.0D) return;
            if (player.serverLevel().getBlockEntity(packet.pos)
                instanceof LicenseRegistrationTerminalBlockEntity platform) {
                platform.setTerminalConfig(packet.tradePointId,
                    packet.spawnPointId);
                Component feedback = platform.tradePointBound()
                    ? Component.translatable(
                        "message.cargoverse.license_registration.bound",
                        platform.getTradePointId())
                    : Component.translatable(
                        "message.cargoverse.license_registration.unbound");
                player.displayClientMessage(feedback, true);
            }
        });
    }
}
