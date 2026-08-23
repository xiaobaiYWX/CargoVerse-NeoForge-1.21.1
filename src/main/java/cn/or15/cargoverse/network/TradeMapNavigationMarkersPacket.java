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

import java.util.ArrayList;
import java.util.List;

/** Incremental named-beacon updates; terrain and map pixels remain client-local. */
public record TradeMapNavigationMarkersPacket(List<Entry> entries,
                                              List<String> removedMarkerIds,
                                              boolean fullSnapshot)
    implements CustomPacketPayload {
    private static final int MAX_UPDATES = 128;
    public static final Type<TradeMapNavigationMarkersPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "trade_map_navigation_markers"));
    public static final StreamCodec<RegistryFriendlyByteBuf,
        TradeMapNavigationMarkersPacket> STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            TradeMapNavigationMarkersPacket::decode);

    public TradeMapNavigationMarkersPacket {
        entries = entries == null ? List.of()
            : List.copyOf(entries.stream().limit(MAX_UPDATES).toList());
        removedMarkerIds = removedMarkerIds == null ? List.of()
            : List.copyOf(removedMarkerIds.stream().filter(id -> id != null && !id.isBlank())
                .limit(MAX_UPDATES).toList());
    }

    public TradeMapNavigationMarkersPacket(List<Entry> entries,
                                           List<String> removedMarkerIds) {
        this(entries, removedMarkerIds, false);
    }

    @Override
    public Type<TradeMapNavigationMarkersPacket> type() {
        return TYPE;
    }

    private static void encode(TradeMapNavigationMarkersPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entries.size());
        for (Entry entry : packet.entries) {
            buffer.writeUtf(entry.markerId, 256);
            buffer.writeUtf(entry.dimension.toString(), 256);
            buffer.writeUtf(entry.displayName,
                NavigationMarkBlockEntity.MAX_NAME_LENGTH);
            buffer.writeBlockPos(entry.position);
        }
        buffer.writeVarInt(packet.removedMarkerIds.size());
        for (String markerId : packet.removedMarkerIds) {
            buffer.writeUtf(markerId, 256);
        }
        buffer.writeBoolean(packet.fullSnapshot);
    }

    private static TradeMapNavigationMarkersPacket decode(FriendlyByteBuf buffer) {
        int entryCount = Math.min(MAX_UPDATES, Math.max(0, buffer.readVarInt()));
        List<Entry> entries = new ArrayList<>(entryCount);
        for (int index = 0; index < entryCount; index++) {
            String markerId = buffer.readUtf(256);
            ResourceLocation dimension = ResourceLocation.tryParse(buffer.readUtf(256));
            String displayName = buffer.readUtf(NavigationMarkBlockEntity.MAX_NAME_LENGTH);
            BlockPos position = buffer.readBlockPos();
            if (!markerId.isBlank() && dimension != null && !displayName.isBlank()) {
                entries.add(new Entry(markerId, dimension, displayName, position));
            }
        }
        int removedCount = Math.min(MAX_UPDATES, Math.max(0, buffer.readVarInt()));
        List<String> removed = new ArrayList<>(removedCount);
        for (int index = 0; index < removedCount; index++) {
            String markerId = buffer.readUtf(256);
            if (!markerId.isBlank()) removed.add(markerId);
        }
        boolean fullSnapshot = buffer.readBoolean();
        return new TradeMapNavigationMarkersPacket(entries, removed, fullSnapshot);
    }

    public static void handle(TradeMapNavigationMarkersPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncTradeMapNavigationMarkers(
            packet.entries, packet.removedMarkerIds, packet.fullSnapshot));
    }

    public record Entry(String markerId, ResourceLocation dimension,
                        String displayName, BlockPos position) {
        public Entry {
            displayName = NavigationMarkBlockEntity.normalizeName(displayName);
        }
    }
}
