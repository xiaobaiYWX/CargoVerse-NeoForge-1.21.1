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
import java.util.List;

/** Shared discovery metadata plus recipient-local visit state; never map pixels. */
public record TradeMapStructureMarkersPacket(List<Entry> entries)
    implements CustomPacketPayload {
    private static final int MAX_ENTRIES = 128;
    public static final Type<TradeMapStructureMarkersPacket> TYPE = new Type<>(
        ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID,
            "trade_map_structure_markers"));
    public static final StreamCodec<RegistryFriendlyByteBuf, TradeMapStructureMarkersPacket>
        STREAM_CODEC = StreamCodec.of(
            (buffer, packet) -> encode(packet, buffer),
            TradeMapStructureMarkersPacket::decode);

    public TradeMapStructureMarkersPacket {
        entries = entries == null ? List.of()
            : List.copyOf(entries.stream().limit(MAX_ENTRIES).toList());
    }

    @Override
    public Type<TradeMapStructureMarkersPacket> type() {
        return TYPE;
    }

    private static void encode(TradeMapStructureMarkersPacket packet,
                               FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entries.size());
        for (Entry entry : packet.entries) {
            buffer.writeUtf(entry.instanceId, 256);
            buffer.writeUtf(entry.dimension.toString(), 256);
            buffer.writeUtf(entry.structureId.toString(), 256);
            buffer.writeUtf(entry.iconSet.toString(), 256);
            buffer.writeUtf(entry.displayName, 256);
            buffer.writeBlockPos(entry.position);
            buffer.writeInt(entry.minX);
            buffer.writeInt(entry.minZ);
            buffer.writeInt(entry.maxX);
            buffer.writeInt(entry.maxZ);
            entry.discovery.write(buffer);
            buffer.writeBoolean(entry.visitedByRecipient);
        }
    }

    private static TradeMapStructureMarkersPacket decode(FriendlyByteBuf buffer) {
        int count = Math.min(MAX_ENTRIES, Math.max(0, buffer.readVarInt()));
        List<Entry> entries = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            String instanceId = buffer.readUtf(256);
            ResourceLocation dimension = ResourceLocation.tryParse(buffer.readUtf(256));
            ResourceLocation structure = ResourceLocation.tryParse(buffer.readUtf(256));
            ResourceLocation iconSet = ResourceLocation.tryParse(buffer.readUtf(256));
            String displayName = buffer.readUtf(256);
            BlockPos position = buffer.readBlockPos();
            int minX = buffer.readInt();
            int minZ = buffer.readInt();
            int maxX = buffer.readInt();
            int maxZ = buffer.readInt();
            TradeMapDiscoveryInfo discovery = TradeMapDiscoveryInfo.read(buffer);
            boolean visitedByRecipient = buffer.readBoolean();
            if (!instanceId.isBlank() && dimension != null && structure != null
                && iconSet != null) {
                entries.add(new Entry(instanceId, dimension, structure, iconSet,
                    displayName, position, minX, minZ, maxX, maxZ,
                    discovery, visitedByRecipient));
            }
        }
        return new TradeMapStructureMarkersPacket(entries);
    }

    public static void handle(TradeMapStructureMarkersPacket packet,
                              IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketDispatcher.syncTradeMapStructureMarkers(
            packet.entries));
    }

    public record Entry(String instanceId, ResourceLocation dimension,
                        ResourceLocation structureId, ResourceLocation iconSet,
                        String displayName, BlockPos position,
                        int minX, int minZ, int maxX, int maxZ,
                        TradeMapDiscoveryInfo discovery,
                        boolean visitedByRecipient) {
        public Entry {
            displayName = displayName == null ? "" : displayName.trim();
            if (displayName.length() > 256) {
                displayName = displayName.substring(0, 256);
            }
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
        }
    }
}
