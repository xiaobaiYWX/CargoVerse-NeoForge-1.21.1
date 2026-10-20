package cn.or15.cargoverse.playertrade;

import java.util.List;
import java.util.UUID;

/** Small owner-only menu projection, independent of warehouse and world-surface data. */
public record PlayerTradeCoreSnapshot(UUID pointId, UUID ownerId, String ownerName, String name,
    boolean registrationAllowed, List<PlayerTradeManager> managers, CoreRegistrationHold.Operation holdOperation, UUID holdToken) {
    public static final int MAX_NAME_LENGTH = 64, MAX_MANAGERS = 64;
    public PlayerTradeCoreSnapshot {
        ownerName = normalize(ownerName);
        name = normalize(name);
        managers = List.copyOf(managers);
        if (managers.size() > MAX_MANAGERS) throw new IllegalArgumentException("Too many managers");
    }
    public boolean hasOwner() { return !ownerId.equals(new UUID(0, 0)); }
    public static String normalize(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.length() > MAX_NAME_LENGTH ? trimmed.substring(0, MAX_NAME_LENGTH) : trimmed;
    }
}
