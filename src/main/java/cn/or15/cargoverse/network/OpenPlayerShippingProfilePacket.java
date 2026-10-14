package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.player.PlayerShippingProfileCargoContainerData;
import cn.or15.cargoverse.player.PlayerCareerStatisticsViewData;
import cn.or15.cargoverse.player.PlayerShippingProfileManufacturerData;
import cn.or15.cargoverse.player.PlayerShippingProfileRadarData;
import cn.or15.cargoverse.player.PlayerShippingProfileScreenDispatcher;
import cn.or15.cargoverse.player.PlayerShippingProfileViewData;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Opens the profile book with an authoritative snapshot from the server. */
public record OpenPlayerShippingProfilePacket(
    PlayerShippingProfileViewData profile,
    boolean preserveNavigation
) implements CustomPacketPayload {
    public static final Type<OpenPlayerShippingProfilePacket> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "open_player_shipping_profile"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        OpenPlayerShippingProfilePacket> STREAM_CODEC = StreamCodec.of(
            OpenPlayerShippingProfilePacket::encode,
            OpenPlayerShippingProfilePacket::decode);

    public OpenPlayerShippingProfilePacket(
        PlayerShippingProfileViewData profile) {
        this(profile, false);
    }

    @Override
    public Type<OpenPlayerShippingProfilePacket> type() {
        return TYPE;
    }

    private static void encode(RegistryFriendlyByteBuf buffer,
                               OpenPlayerShippingProfilePacket packet) {
        buffer.writeBoolean(packet.preserveNavigation());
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
        PlayerCareerStatisticsStreamCodec.write(buffer,
            profile.careerStatistics());
        writeCargoContainers(buffer, profile.cargoContainers());
        writeCargoContainers(buffer, profile.starterContainer() == null
            ? List.of() : List.of(profile.starterContainer()));
        writeManufacturers(buffer, profile.manufacturers());
        buffer.writeVarInt(profile.cargoUnits().size());
        profile.cargoUnits().forEach((good, units) -> {
            buffer.writeUtf(good,
                cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_TEXT_LENGTH);
            buffer.writeVarLong(units);
        });
    }

    private static OpenPlayerShippingProfilePacket decode(
        RegistryFriendlyByteBuf buffer) {
        boolean preserveNavigation = buffer.readBoolean();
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
        PlayerCareerStatisticsViewData careerStatistics =
            PlayerCareerStatisticsStreamCodec.read(buffer);
        List<PlayerShippingProfileCargoContainerData> cargoContainers =
            readCargoContainers(buffer);
        var starter = readCargoContainers(buffer);
        if (starter.size() > 1) {
            throw new IllegalArgumentException("Multiple starter containers");
        }
        List<PlayerShippingProfileManufacturerData> manufacturers =
            readManufacturers(buffer);
        int goodsCount = readCount(buffer,
            cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_GOODS);
        java.util.Map<String, Long> cargoUnits = new java.util.LinkedHashMap<>();
        for (int index = 0; index < goodsCount; index++) {
            String good = buffer.readUtf(
                cn.or15.cargoverse.cargo.data.CargoGoodCatalog.MAX_TEXT_LENGTH);
            long units = buffer.readVarLong();
            if (units <= 0 || ResourceLocation.tryParse(good) == null
                || cargoUnits.putIfAbsent(good, units) != null) {
                throw new IllegalArgumentException("Invalid owned cargo summary");
            }
        }
        return new OpenPlayerShippingProfilePacket(
            new PlayerShippingProfileViewData(registered, playerId,
                driverName, licenseId, registeredPort, licenseType,
                registeredAt, validUntil, licenseLevel, licenseProgress,
                remainingDispatchPoints, radarData, cargoContainers,
                starter.isEmpty() ? null : starter.getFirst(), manufacturers,
                careerStatistics, cargoUnits),
            preserveNavigation);
    }

    private static void writeManufacturers(
        RegistryFriendlyByteBuf buffer,
        List<PlayerShippingProfileManufacturerData> manufacturers) {
        int count = Math.min(manufacturers.size(),
            PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS);
        buffer.writeVarInt(count);
        for (int index = 0; index < count; index++) {
            var manufacturer = manufacturers.get(index);
            writeText(buffer, manufacturer.manufacturerId());
            writeText(buffer, manufacturer.code());
            writeComponent(buffer, manufacturer.description());
            buffer.writeVarInt(manufacturer.reputationLevel());
            writeComponent(buffer, manufacturer.relationship());
            buffer.writeDouble(manufacturer.reputationPoints());
            buffer.writeDouble(manufacturer.nextLevelPoints());
            buffer.writeBoolean(manufacturer.maximumLevel());
        }
    }

    private static List<PlayerShippingProfileManufacturerData>
        readManufacturers(RegistryFriendlyByteBuf buffer) {
        int count = readCount(buffer,
            PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS);
        List<PlayerShippingProfileManufacturerData> manufacturers =
            new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            manufacturers.add(new PlayerShippingProfileManufacturerData(
                readText(buffer), readText(buffer), readComponent(buffer),
                buffer.readVarInt(), readComponent(buffer),
                buffer.readDouble(), buffer.readDouble(),
                buffer.readBoolean()));
        }
        return List.copyOf(manufacturers);
    }

    private static void writeCargoContainers(
        RegistryFriendlyByteBuf buffer,
        List<PlayerShippingProfileCargoContainerData> containers) {
        int count = Math.min(containers.size(),
            PlayerShippingProfileCargoContainerData.MAX_CONTAINERS);
        buffer.writeVarInt(count);
        for (int index = 0; index < count; index++) {
            var container = containers.get(index);
            buffer.writeVarLong(container.containerId());
            writeText(buffer, container.displayName());
            writeText(buffer, container.sizeClass());
            writeText(buffer, container.cargoGoodId());
            buffer.writeBoolean(container.located());
            writeText(buffer, container.dimensionId());
            buffer.writeBlockPos(container.position());
            buffer.writeVarInt(container.dispatchPoints());
            buffer.writeDouble(container.cargoIntegrity());
            buffer.writeDouble(container.maximumCargoIntegrity());
            buffer.writeVarInt(container.cargoUnits());
            buffer.writeVarInt(container.capacity());
            buffer.writeDouble(container.emptyMass());
            buffer.writeDouble(container.totalMass());
            writeTextList(buffer, container.specialDesigns());
            writeTextList(buffer, container.designDefects());
            writeTextList(buffer, container.allowedCargoClasses());
            CargoStructurePreviewSnapshot.write(buffer, container.preview());
        }
    }

    private static List<PlayerShippingProfileCargoContainerData>
        readCargoContainers(RegistryFriendlyByteBuf buffer) {
        int count = readCount(buffer,
            PlayerShippingProfileCargoContainerData.MAX_CONTAINERS);
        List<PlayerShippingProfileCargoContainerData> containers =
            new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            containers.add(new PlayerShippingProfileCargoContainerData(
                buffer.readVarLong(), readText(buffer), readText(buffer),
                readText(buffer),
                buffer.readBoolean(), readText(buffer), buffer.readBlockPos(),
                buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(),
                buffer.readDouble(), readTextList(buffer,
                    PlayerShippingProfileCargoContainerData.MAX_TRAITS),
                readTextList(buffer,
                    PlayerShippingProfileCargoContainerData.MAX_TRAITS),
                readTextList(buffer,
                    PlayerShippingProfileCargoContainerData.MAX_CARGO_CLASSES),
                CargoStructurePreviewSnapshot.read(buffer)));
        }
        return List.copyOf(containers);
    }

    private static void writeTextList(FriendlyByteBuf buffer,
                                      List<String> values) {
        buffer.writeVarInt(values.size());
        values.forEach(value -> writeText(buffer, value));
    }

    private static List<String> readTextList(FriendlyByteBuf buffer,
                                             int maximum) {
        int count = readCount(buffer, maximum);
        List<String> values = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            values.add(readText(buffer));
        }
        return List.copyOf(values);
    }

    private static int readCount(FriendlyByteBuf buffer, int maximum) {
        int count = buffer.readVarInt();
        if (count < 0 || count > maximum) {
            throw new IllegalArgumentException(
                "Invalid shipping-profile collection size: " + count);
        }
        return count;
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

    private static void writeComponent(FriendlyByteBuf buffer,
                                       Component value) {
        String json = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE,
            value).getOrThrow().toString();
        buffer.writeUtf(json,
            PlayerShippingProfileManufacturerData.MAX_COMPONENT_JSON_LENGTH);
    }

    private static Component readComponent(FriendlyByteBuf buffer) {
        String json = buffer.readUtf(
            PlayerShippingProfileManufacturerData.MAX_COMPONENT_JSON_LENGTH);
        return ComponentSerialization.CODEC.parse(JsonOps.INSTANCE,
            JsonParser.parseString(json)).getOrThrow();
    }

    public static void handle(OpenPlayerShippingProfilePacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> {
            if (packet.preserveNavigation()) {
                PlayerShippingProfileScreenDispatcher.refresh(packet.profile);
            } else {
                PlayerShippingProfileScreenDispatcher.open(packet.profile);
            }
        });
    }
}
