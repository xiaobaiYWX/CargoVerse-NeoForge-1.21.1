package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.player.PlayerShippingProfileScreenDispatcher;
import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

/** Opens the profile book with an authoritative snapshot from the server. */
public record OpenPlayerShippingProfilePacket(
    PlayerShippingProfileViewData profile
) implements CustomPacketPayload {
    public static final Type<OpenPlayerShippingProfilePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_player_shipping_profile"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenPlayerShippingProfilePacket> STREAM_CODEC = StreamCodec.of(
            OpenPlayerShippingProfilePacket::encode,
            OpenPlayerShippingProfilePacket::decode);

    @Override
    public Type<OpenPlayerShippingProfilePacket> type() {
        return TYPE;
    }

    private static void encode(RegistryFriendlyByteBuf buffer,
                               OpenPlayerShippingProfilePacket packet) {
        PlayerShippingProfileViewData profile = packet.profile;
        buffer.writeBoolean(profile.registered());
        buffer.writeUUID(profile.playerId());
        writeText(buffer, profile.driverName());
        writeText(buffer, profile.licenseId());
        writeText(buffer, profile.registeredPort());
        writeText(buffer, profile.licenseType());
        buffer.writeLong(profile.registeredAtEpochMillis());
        buffer.writeLong(profile.licenseValidUntilEpochMillis());
        writeText(buffer, profile.licenseLevel());
        buffer.writeDouble(profile.licenseProgressRatio());
        buffer.writeVarInt(profile.remainingDispatchPoints());
        writeRadarData(buffer, profile.radarData());
    }

    private static OpenPlayerShippingProfilePacket decode(
        RegistryFriendlyByteBuf buffer) {
        boolean registered = buffer.readBoolean();
        UUID playerId = buffer.readUUID();
        String driverName = readText(buffer);
        String licenseId = readText(buffer);
        String registeredPort = readText(buffer);
        String licenseType = readText(buffer);
        long registeredAt = buffer.readLong();
        long validUntil = buffer.readLong();
        String licenseLevel = readText(buffer);
        double licenseProgress = buffer.readDouble();
        int remainingDispatchPoints = buffer.readVarInt();
        PlayerShippingProfileRadarData radarData = readRadarData(buffer);
        return new OpenPlayerShippingProfilePacket(
            new PlayerShippingProfileViewData(registered, playerId,
                driverName, licenseId, registeredPort, licenseType,
                registeredAt, validUntil, licenseLevel, licenseProgress,
                remainingDispatchPoints, radarData));
    }

    private static void writeRadarData(FriendlyByteBuf buffer,
                                       PlayerShippingProfileRadarData data) {
        buffer.writeBoolean(data.available());
        buffer.writeDouble(data.loadScale());
        buffer.writeDouble(data.cargoValue());
        buffer.writeDouble(data.richness());
        buffer.writeDouble(data.coverage());
        buffer.writeDouble(data.reliability());
    }

    private static PlayerShippingProfileRadarData readRadarData(
        FriendlyByteBuf buffer) {
        return new PlayerShippingProfileRadarData(buffer.readBoolean(),
            buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
            buffer.readDouble(), buffer.readDouble());
    }

    private static void writeText(FriendlyByteBuf buffer, String value) {
        buffer.writeUtf(value, PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }

    private static String readText(FriendlyByteBuf buffer) {
        return buffer.readUtf(PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }

    public static void handle(OpenPlayerShippingProfilePacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() ->
            PlayerShippingProfileScreenDispatcher.open(packet.profile));
    }
}
