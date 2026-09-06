package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.locator.CargoLocatorId;
import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens the license registration terminal trade-point and spawn-point binding panel. */
public record OpenLicenseRegistrationAdminScreenPacket(
    BlockPos pos, String tradePointId, String spawnPointId
) implements CustomPacketPayload {
    public static final Type<OpenLicenseRegistrationAdminScreenPacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_license_registration_admin_screen"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenLicenseRegistrationAdminScreenPacket> STREAM_CODEC =
        StreamCodec.of((buffer, packet) -> encode(packet, buffer),
            OpenLicenseRegistrationAdminScreenPacket::decode);

    public OpenLicenseRegistrationAdminScreenPacket {
        pos = pos.immutable();
        tradePointId = TradePointIds.effective(tradePointId);
        spawnPointId = spawnPointId == null ? "" : spawnPointId;
    }

    @Override public Type<OpenLicenseRegistrationAdminScreenPacket> type() { return TYPE; }

    private static void encode(OpenLicenseRegistrationAdminScreenPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeBlockPos(packet.pos);
        buffer.writeUtf(packet.tradePointId, TradePointIds.MAX_LENGTH);
        buffer.writeUtf(packet.spawnPointId, CargoLocatorId.MAX_LENGTH);
    }

    private static OpenLicenseRegistrationAdminScreenPacket decode(FriendlyByteBuf buffer) {
        return new OpenLicenseRegistrationAdminScreenPacket(
            buffer.readBlockPos(), buffer.readUtf(TradePointIds.MAX_LENGTH),
            buffer.readUtf(CargoLocatorId.MAX_LENGTH));
    }

    public static void handle(OpenLicenseRegistrationAdminScreenPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher
            .openLicenseRegistrationAdminScreen(packet.pos,
                packet.tradePointId, packet.spawnPointId));
    }
}
