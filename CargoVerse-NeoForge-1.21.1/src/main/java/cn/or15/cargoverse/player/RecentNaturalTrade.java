package cn.or15.cargoverse.player;

import cn.or15.cargoverse.trade.TradePointIds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/** The most recent successful transaction at one natural trade point. */
public record RecentNaturalTrade(String tradePointId, String stationName,
                                 ResourceLocation dimension, BlockPos position,
                                 long completedAtEpochMillis) {
    public static final int MAX_STATIONS = 3;
    public static final int MAX_NAME_LENGTH = 128;

    public RecentNaturalTrade {
        tradePointId = TradePointIds.normalize(tradePointId);
        if (tradePointId.isBlank()) throw new IllegalArgumentException("Missing trade point ID");
        stationName = normalizeName(stationName, tradePointId);
        Objects.requireNonNull(dimension, "dimension");
        position = position.immutable();
        completedAtEpochMillis = Math.max(0L, completedAtEpochMillis);
    }

    static String normalizeName(String name, String fallback) {
        String value = name == null || name.isBlank() ? fallback : name.strip();
        if (value.length() <= MAX_NAME_LENGTH) return value;
        int end = Character.isHighSurrogate(value.charAt(MAX_NAME_LENGTH - 1))
            ? MAX_NAME_LENGTH - 1 : MAX_NAME_LENGTH;
        return value.substring(0, end);
    }

    CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("TradePointId", tradePointId);
        tag.putString("StationName", stationName);
        tag.putString("Dimension", dimension.toString());
        tag.putLong("Position", position.asLong());
        tag.putLong("CompletedAt", completedAtEpochMillis);
        return tag;
    }

    static RecentNaturalTrade fromTag(CompoundTag tag) {
        String id = TradePointIds.normalize(tag.getString("TradePointId"));
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("Dimension"));
        if (id.isBlank() || dimension == null || !tag.contains("Position", Tag.TAG_LONG)) {
            return null;
        }
        return new RecentNaturalTrade(id, tag.getString("StationName"),
            dimension, BlockPos.of(tag.getLong("Position")), tag.getLong("CompletedAt"));
    }
}
