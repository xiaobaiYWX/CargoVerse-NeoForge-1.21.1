package cn.or15.cargoverse.client.trademap;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Read-only destination for the handbook; no vehicle steering or server state. */
public record TradeMapNavigationDestination(String markerId, Component name,
                                            BlockPos position, int prosperityLevel,
                                            UUID ownerId, ResourceLocation structureIconSet) {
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
                0, null, structure.iconSet());
            case TradeMapNavigationMarker beacon -> new TradeMapNavigationDestination(
                beacon.instanceId(), beacon.mapName(), beacon.position(), 0, null,
                ResourceLocation.fromNamespaceAndPath("cargoverse", "lighthouse"));
        };
    }

    /** Callers cannot mutate the session snapshot's display name. */
    @Override
    public Component name() {
        return name.copy();
    }

    public boolean playerTradePoint() {
        return structureIconSet == null && prosperityLevel < 0;
    }

    /** Horizontal, direct map distance: one world block is one metre. */
    public double distanceFrom(Vec3 origin) {
        return Math.hypot(position.getX() - origin.x, position.getZ() - origin.z);
    }
}
