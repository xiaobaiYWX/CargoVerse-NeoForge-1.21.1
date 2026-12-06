package cn.or15.cargoverse.navigation;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Objects;
import java.util.UUID;

/** Personal map selection, with a display snapshot for when the marker cache is unavailable. */
public record PlayerNavigationWaypoint(NavigationTarget target, String markerId, ResourceLocation structureId,
                                       int prosperityLevel, UUID ownerId) {
    public static final int MAX_MARKER_ID_LENGTH = 256;

    public PlayerNavigationWaypoint {
        Objects.requireNonNull(target, "target");
        if (!validMarkerId(markerId)) throw new IllegalArgumentException("Invalid waypoint marker ID");
        prosperityLevel = Mth.clamp(prosperityLevel, -1, 5);
    }

    public CompoundTag toTag() {
        CompoundTag tag = target.toTag();
        tag.putString("MarkerId", markerId);
        if (structureId != null) tag.putString("StructureId", structureId.toString());
        tag.putInt("ProsperityLevel", prosperityLevel);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        return tag;
    }

    public static PlayerNavigationWaypoint fromTag(CompoundTag tag) {
        var target = NavigationTarget.fromTag(tag);
        String markerId = tag.getString("MarkerId");
        if (target == null || !validMarkerId(markerId)) return null;
        var structureId = tag.contains("StructureId", Tag.TAG_STRING)
            ? ResourceLocation.tryParse(tag.getString("StructureId")) : null;
        return new PlayerNavigationWaypoint(target, markerId, structureId, tag.getInt("ProsperityLevel"),
            tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null);
    }

    private static boolean validMarkerId(String markerId) {
        return markerId != null && !markerId.isBlank() && markerId.length() <= MAX_MARKER_ID_LENGTH;
    }
}
