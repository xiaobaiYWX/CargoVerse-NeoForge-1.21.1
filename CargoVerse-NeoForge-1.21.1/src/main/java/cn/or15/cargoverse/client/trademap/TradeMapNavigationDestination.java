package cn.or15.cargoverse.client.trademap;

import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Read-only destination for the handbook and goggles HUD. */
public record TradeMapNavigationDestination(String markerId, Component name,
                                            BlockPos position, int prosperityLevel,
                                            UUID ownerId, TradeMapMarkerIcon markerIcon) {
    public TradeMapNavigationDestination {
        position = position.immutable();
        name = name.copy();
    }

    static TradeMapNavigationDestination from(TradeMapSelectableMarker marker) {
        return switch (marker) {
            case TradeMapTradePointMarker point -> new TradeMapNavigationDestination(
                point.instanceId(), point.mapName(), point.position(),
                point.prosperityLevel(), point.ownerId(), null);
            case TradeMapStructureMarker structure -> new TradeMapNavigationDestination(
                structure.instanceId(), structure.mapName(), structure.position(),
                0, null, structure.icon());
        };
    }

    static TradeMapNavigationDestination from(PlayerNavigationWaypoint waypoint) {
        var target = waypoint.target();
        var icon = waypoint.structureId() == null ? null : TradeMapMarkerIcon.forStructure(waypoint.structureId());
        return new TradeMapNavigationDestination(waypoint.markerId(), Component.literal(target.displayName()),
            target.position(), waypoint.prosperityLevel(), waypoint.ownerId(), icon);
    }

    /** Callers cannot mutate the session snapshot's display name. */
    @Override
    public Component name() {
        return name.copy();
    }

    public boolean playerTradePoint() {
        return markerIcon == null && prosperityLevel < 0;
    }

    /** Horizontal, direct map distance: one world block is one metre. */
    public double distanceFrom(Vec3 origin) {
        return Math.hypot(position.getX() - origin.x, position.getZ() - origin.z);
    }
}
