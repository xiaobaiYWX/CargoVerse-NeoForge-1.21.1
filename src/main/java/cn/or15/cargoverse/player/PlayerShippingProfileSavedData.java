package cn.or15.cargoverse.player;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Persistent records created only after a player registers a shipping license. */
public final class PlayerShippingProfileSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_shipping_profiles";
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private final Map<UUID, StarterEntitlement> starterEntitlements = new LinkedHashMap<>();

    public static PlayerShippingProfileSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
            new SavedData.Factory<>(PlayerShippingProfileSavedData::new,
                PlayerShippingProfileSavedData::load), DATA_NAME);
    }

    public static PlayerShippingProfileSavedData load(CompoundTag tag,
                                                       HolderLookup.Provider registries) {
        PlayerShippingProfileSavedData data = new PlayerShippingProfileSavedData();
        ListTag list = tag.getList("Profiles", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            if (!(list.get(i) instanceof CompoundTag profileTag)
                || !profileTag.hasUUID("PlayerId")) {
                continue;
            }
            UUID playerId = profileTag.getUUID("PlayerId");
            data.entries.put(playerId, Entry.fromTag(profileTag));
            data.starterEntitlements.put(playerId, new StarterEntitlement(
                profileTag.getString("RegistrationDefinition"),
                profileTag.getString("StarterDefinition"),
                Math.max(0L, profileTag.getLong("StarterContainerId"))));
        }
        return data;
    }

    public Registration register(UUID playerId, String name, long now,
                                 String port, RegistrationPointDefinition definition) {
        Entry existing = entries.get(playerId);
        if (existing != null) {
            return new Registration(existing.licenseId(), false);
        }
        Entry created = new Entry(normalizeName(name), nextLicenseId(),
            normalizeName(port), normalizeName(definition.licenseType()),
            Math.max(0L, now), 0L);
        entries.put(playerId, created);
        starterEntitlements.put(playerId, new StarterEntitlement(
            definition.id().toString(), definition.starterContainer() == null
                ? "" : definition.starterContainer().toString(), 0L));
        setDirty();
        return new Registration(created.licenseId(), true);
    }

    public PlayerShippingProfileViewData view(UUID playerId,
                                              String currentDriverName,
                                              String licenseLevel,
                                              double licenseProgressRatio,
                                              int remainingDispatchPoints,
                                              PlayerShippingProfileRadarData radarData) {
        Entry entry = entries.get(playerId);
        return entry == null
            ? PlayerShippingProfileViewData.unregistered(playerId,
                currentDriverName)
            : entry.toView(playerId, licenseLevel, licenseProgressRatio,
                remainingDispatchPoints, radarData);
    }

    public boolean isRegistered(UUID playerId) {
        return playerId != null && entries.containsKey(playerId);
    }

    /** Removes the complete personal profile while leaving owned cargo assets untouched. */
    public boolean unregister(UUID playerId) {
        if (playerId == null) return false;
        boolean changed = entries.remove(playerId) != null;
        changed |= starterEntitlements.remove(playerId) != null;
        if (changed) setDirty();
        return changed;
    }

    public StarterEntitlement starterEntitlement(UUID playerId) {
        return starterEntitlements.get(playerId);
    }

    public void setStarterContainerId(UUID playerId, long id) {
        StarterEntitlement old = starterEntitlements.get(playerId);
        if (old == null) throw new IllegalStateException("Missing registration entitlement");
        starterEntitlements.put(playerId, new StarterEntitlement(old.registrationDefinition(),
            old.starterDefinition(), Math.max(0L, id)));
        setDirty();
    }

    public record StarterEntitlement(String registrationDefinition, String starterDefinition,
                                     long containerId) {}

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", SavedDataLimits.FORMAT_VERSION);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Entry> mapEntry : entries.entrySet()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag profileTag = mapEntry.getValue().toTag();
            profileTag.putUUID("PlayerId", mapEntry.getKey());
            StarterEntitlement entitlement = Objects.requireNonNull(
                starterEntitlements.get(mapEntry.getKey()),
                "Registered profile has no starter entitlement");
            profileTag.putString("RegistrationDefinition",
                entitlement.registrationDefinition());
            profileTag.putString("StarterDefinition",
                entitlement.starterDefinition());
            profileTag.putLong("StarterContainerId", entitlement.containerId());
            list.add(profileTag);
        }
        tag.put("Profiles", list);
        return tag;
    }

    private String nextLicenseId() {
        int combinations = 10_000 * 26;
        int start = ThreadLocalRandom.current().nextInt(combinations);
        for (int offset = 0; offset < combinations; offset++) {
            int value = (start + offset) % combinations;
            String candidate = "FL-" + String.format(Locale.ROOT, "%04d",
                value / 26)
                + (char) ('A' + value % 26);
            if (entries.values().stream().noneMatch(
                entry -> entry.licenseId().equals(candidate))) {
                return candidate;
            }
        }
        throw new IllegalStateException("No shipping license IDs remain");
    }

    private static String normalizeName(String value) {
        String safe = value == null ? "" : value.strip();
        return safe.length() <= PlayerShippingProfileViewData.MAX_TEXT_LENGTH
            ? safe : safe.substring(0,
                PlayerShippingProfileViewData.MAX_TEXT_LENGTH);
    }

    public record Registration(String licenseId, boolean newlyRegistered) {
    }

    private record Entry(String driverName, String licenseId,
                         String registeredPort, String licenseType,
                         long registeredAtEpochMillis,
                         long licenseValidUntilEpochMillis) {
        PlayerShippingProfileViewData toView(UUID playerId,
                                             String licenseLevel,
                                             double licenseProgressRatio,
                                             int remainingDispatchPoints,
                                             PlayerShippingProfileRadarData radarData) {
            return new PlayerShippingProfileViewData(true, playerId, driverName,
                licenseId, registeredPort, licenseType,
                registeredAtEpochMillis, licenseValidUntilEpochMillis,
                licenseLevel, licenseProgressRatio, remainingDispatchPoints,
                radarData, java.util.List.of());
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            tag.putString("DriverName", driverName);
            tag.putString("LicenseId", licenseId);
            tag.putString("RegisteredPort", registeredPort);
            tag.putString("LicenseType", licenseType);
            tag.putLong("RegisteredAt", registeredAtEpochMillis);
            tag.putLong("LicenseValidUntil", licenseValidUntilEpochMillis);
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            return new Entry(normalizeName(tag.getString("DriverName")),
                normalizeName(tag.getString("LicenseId")),
                normalizeName(tag.getString("RegisteredPort")),
                normalizeName(tag.getString("LicenseType")),
                Math.max(0L, tag.getLong("RegisteredAt")),
                Math.max(0L, tag.getLong("LicenseValidUntil")));
        }
    }
}
