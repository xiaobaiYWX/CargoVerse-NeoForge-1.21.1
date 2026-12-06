package cn.or15.cargoverse.network;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.trademap.TradeMapDiscoveryInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/** Small per-player discovery payload for generated trade-point structures. */
public record TradeMapTradePointMarkersPacket(List<Entry> entries,
                                              List<String> removedMarkerIds,
                                              boolean fullPlayerSnapshot)
    implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 128;
    public static final int PLAYER_TRADE_POINT_LEVEL = -1;
    public static final Type<TradeMapTradePointMarkersPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "trade_map_trade_point_markers"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        TradeMapTradePointMarkersPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            TradeMapTradePointMarkersPacket::decode);

    public TradeMapTradePointMarkersPacket {
        entries = entries == null ? List.of()
            : List.copyOf(entries.stream().limit(MAX_ENTRIES).toList());
        removedMarkerIds = removedMarkerIds == null ? List.of()
            : List.copyOf(removedMarkerIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .limit(MAX_ENTRIES).toList());
    }

    public TradeMapTradePointMarkersPacket(List<Entry> entries) {
        this(entries, List.of());
    }

    public TradeMapTradePointMarkersPacket(List<Entry> entries, List<String> removedMarkerIds) {
        this(entries, removedMarkerIds, false);
    }

    @Override
    public Type<TradeMapTradePointMarkersPacket> type() {
        return TYPE;
    }

    static void encode(TradeMapTradePointMarkersPacket packet,
                       FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entries.size());
        for (Entry entry : packet.entries) {
            buffer.writeUtf(entry.instanceId, 256);
            buffer.writeUtf(entry.dimension.toString(), 256);
            buffer.writeUtf(entry.structureId.toString(), 256);
            buffer.writeUtf(entry.displayName, 256);
            buffer.writeVarInt(entry.prosperityLevel);
            buffer.writeBlockPos(entry.position);
            buffer.writeInt(entry.minX);
            buffer.writeInt(entry.minZ);
            buffer.writeInt(entry.maxX);
            buffer.writeInt(entry.maxZ);
            writeCargoGoods(buffer, entry.consumedCargoGoods);
            writeCargoGoods(buffer, entry.outputCargoGoods);
            entry.discovery.write(buffer);
            buffer.writeUtf(entry.manufacturerName, 256);
        }
        buffer.writeVarInt(packet.removedMarkerIds.size());
        for (String markerId : packet.removedMarkerIds) {
            buffer.writeUtf(markerId, 256);
        }
        buffer.writeBoolean(packet.fullPlayerSnapshot);
    }

    static TradeMapTradePointMarkersPacket decode(FriendlyByteBuf buffer) {
        int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
        List<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String instanceId = buffer.readUtf(256);
            ResourceLocation dimension = ResourceLocation.tryParse(buffer.readUtf(256));
            ResourceLocation structureId = ResourceLocation.tryParse(buffer.readUtf(256));
            String displayName = buffer.readUtf(256);
            int prosperityLevel = buffer.readVarInt();
            BlockPos position = buffer.readBlockPos();
            int minX = buffer.readInt();
            int minZ = buffer.readInt();
            int maxX = buffer.readInt();
            int maxZ = buffer.readInt();
            List<String> consumedCargoGoods = readCargoGoods(buffer);
            List<String> outputCargoGoods = readCargoGoods(buffer);
            TradeMapDiscoveryInfo discovery = TradeMapDiscoveryInfo.read(buffer);
            String manufacturerName = buffer.readUtf(256);
            if (!instanceId.isBlank() && dimension != null && structureId != null) {
                entries.add(new Entry(instanceId, dimension, structureId,
                    displayName, prosperityLevel, position, minX, minZ,
                    maxX, maxZ, consumedCargoGoods, outputCargoGoods,
                    discovery, manufacturerName));
            }
        }
        int removedCount = Math.min(MAX_ENTRIES,
            Math.max(0, buffer.readVarInt()));
        List<String> removed = new ArrayList<>(removedCount);
        for (int index = 0; index < removedCount; index++) {
            String markerId = buffer.readUtf(256);
            if (!markerId.isBlank()) removed.add(markerId);
        }
        return new TradeMapTradePointMarkersPacket(entries, removed, buffer.readBoolean());
    }

    public static void handle(TradeMapTradePointMarkersPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncTradeMapTradePointMarkers(
            packet.entries, packet.removedMarkerIds, packet.fullPlayerSnapshot));
    }

    public record Entry(String instanceId, ResourceLocation dimension,
                        ResourceLocation structureId, String displayName,
                        int prosperityLevel,
                        BlockPos position, int minX, int minZ,
                        int maxX, int maxZ,
                        List<String> consumedCargoGoods,
                        List<String> outputCargoGoods,
                        TradeMapDiscoveryInfo discovery, String manufacturerName) {
        public Entry(String instanceId, ResourceLocation dimension,
                     ResourceLocation structureId, String displayName, int prosperityLevel,
                     BlockPos position, int minX, int minZ, int maxX, int maxZ,
                     List<String> consumedCargoGoods, List<String> outputCargoGoods,
                     TradeMapDiscoveryInfo discovery) {
            this(instanceId, dimension, structureId, displayName, prosperityLevel,
                position, minX, minZ, maxX, maxZ, consumedCargoGoods,
                outputCargoGoods, discovery, "");
        }

        public Entry {
            manufacturerName = manufacturerName == null ? "" : manufacturerName.strip();
            if (manufacturerName.length() > 256) {
                manufacturerName = manufacturerName.substring(0, 256);
            }
            displayName = displayName == null ? "" : displayName.trim();
            if (displayName.length() > 256) {
                displayName = displayName.substring(0, 256);
            }
            prosperityLevel = Math.max(PLAYER_TRADE_POINT_LEVEL,
                Math.min(5, prosperityLevel));
            discovery = discovery == null
                ? new TradeMapDiscoveryInfo("", 0L) : discovery;
            if (minX > maxX) {
                int swap = minX;
                minX = maxX;
                maxX = swap;
            }
            if (minZ > maxZ) {
                int swap = minZ;
                minZ = maxZ;
                maxZ = swap;
            }
            consumedCargoGoods = sanitizeCargoGoods(consumedCargoGoods);
            outputCargoGoods = sanitizeCargoGoods(outputCargoGoods);
        }

        public boolean playerTradePoint() {
            return prosperityLevel == PLAYER_TRADE_POINT_LEVEL;
        }

    }

    private static void writeCargoGoods(FriendlyByteBuf buffer,
                                        List<String> cargoGoods) {
        buffer.writeVarInt(cargoGoods.size());
        cargoGoods.forEach(cargoGood -> buffer.writeUtf(cargoGood, 256));
    }

    private static List<String> readCargoGoods(FriendlyByteBuf buffer) {
        int count = CargoGoodNetworkLimits.goodsCount(buffer.readVarInt());
        List<String> cargoGoods = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            cargoGoods.add(buffer.readUtf(256));
        }
        return cargoGoods;
    }

    private static List<String> sanitizeCargoGoods(List<String> values) {
        if (values == null || values.isEmpty()) return List.of();
        LinkedHashSet<String> result = new LinkedHashSet<>();
        for (String value : values) {
            ResourceLocation id = ResourceLocation.tryParse(value);
            if (id != null) result.add(id.toString());
            if (result.size() >= cn.or15.cargoverse.cargo.data.ItemCargoPresentationCatalog.MAX_GOODS) {
                break;
            }
        }
        return List.copyOf(result);
    }
}
