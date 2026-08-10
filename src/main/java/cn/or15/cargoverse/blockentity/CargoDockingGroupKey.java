package cn.or15.cargoverse.blockentity;

import dev.ryanhcode.sable.sublevel.SubLevel;

import java.util.UUID;

/** Stable identity for one connector group on one movable structure. */
record CargoDockingGroupKey(UUID structureId, String groupName) {
    static CargoDockingGroupKey from(CargoDockingPortBlockEntity port) {
        if (port == null || !port.isActiveConnectorForGroup()) return null;
        SubLevel subLevel = port.getLatestSubLevel();
        UUID structureId = subLevel == null ? null : subLevel.getUniqueId();
        return structureId == null ? null
            : new CargoDockingGroupKey(structureId, port.getDockingGroupIdentity());
    }
}
