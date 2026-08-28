package cn.or15.cargoverse.trade;

import java.util.Locale;
import java.util.UUID;

public final class TradePointIds {
    public static final String DEFAULT = "cargoverse:resource/general/default";
    public static final int MAX_LENGTH = 64;

    private TradePointIds() {
    }

    public static String normalize(String value) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > MAX_LENGTH ? trimmed.substring(0, MAX_LENGTH) : trimmed;
    }

    public static String effective(String value) {
        String normalized = normalize(value);
        return normalized.isBlank() ? DEFAULT : normalized;
    }

    public static String generated(String instanceId) {
        String safeInstanceId = normalize(instanceId).toLowerCase(Locale.ROOT);
        return safeInstanceId.isBlank() ? UUID.randomUUID().toString() : safeInstanceId;
    }
}
