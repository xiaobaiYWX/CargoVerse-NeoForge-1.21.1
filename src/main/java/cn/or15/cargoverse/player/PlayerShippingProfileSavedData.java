package cn.or15.cargoverse.player;

import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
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
                                 String port, ResourceLocation manufacturer,
                                 RegistrationPointDefinition definition) {
        Entry existing = entries.get(playerId);
        if (existing != null) {
            return new Registration(existing.licenseId(), false);
        }
        Entry created = new Entry(normalizeName(name), nextLicenseId(),
            normalizeName(port), normalizeName(definition.licenseType()),
            Objects.requireNonNull(manufacturer, "manufacturer").toString(),
            Math.max(0L, now), 0L, Map.of());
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

    public ResourceLocation licenseManufacturer(UUID playerId) {
        Entry entry = entries.get(playerId);
        return entry == null ? null
            : ResourceLocation.tryParse(entry.licenseManufacturer());
    }

    public double manufacturerReputation(UUID playerId,
                                         ResourceLocation manufacturer) {
        Entry entry = entries.get(playerId);
        if (entry == null || manufacturer == null) return 0.0D;
        return entry.manufacturerReputation().getOrDefault(
            manufacturer.toString(), 0.0D);
    }

    public void addManufacturerReputation(UUID playerId,
                                          ResourceLocation manufacturer,
                                          double amount) {
        if (amount <= 0.0D || !Double.isFinite(amount)) return;
        Entry entry = Objects.requireNonNull(entries.get(playerId),
            "Missing registered shipping profile");
        double current = manufacturerReputation(playerId, manufacturer);
        setManufacturerReputation(playerId, manufacturer, current + amount);
    }

    public void setManufacturerReputation(UUID playerId,
                                          ResourceLocation manufacturer,
                                          double points) {
        Entry entry = Objects.requireNonNull(entries.get(playerId),
            "Missing registered shipping profile");
        Objects.requireNonNull(manufacturer, "manufacturer");
        if (!Double.isFinite(points) || points < 0.0D) {
            throw new IllegalArgumentException("Reputation points must be finite and non-negative");
        }
        Map<String, Double> updated = new LinkedHashMap<>(
            entry.manufacturerReputation());
        if (points == 0.0D) updated.remove(manufacturer.toString());
        else updated.put(manufacturer.toString(), points);
        entries.put(playerId, entry.withManufacturerReputation(updated));
        setDirty();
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
                         String licenseManufacturer,
                         long registeredAtEpochMillis,
                         long licenseValidUntilEpochMillis,
                         Map<String, Double> manufacturerReputation) {
        private Entry {
            manufacturerReputation = Map.copyOf(manufacturerReputation);
        }

        Entry withManufacturerReputation(Map<String, Double> values) {
            return new Entry(driverName, licenseId, registeredPort, licenseType,
                licenseManufacturer, registeredAtEpochMillis,
                licenseValidUntilEpochMillis, values);
        }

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
            tag.putString("LicenseManufacturer", licenseManufacturer);
            tag.putLong("RegisteredAt", registeredAtEpochMillis);
            tag.putLong("LicenseValidUntil", licenseValidUntilEpochMillis);
            ListTag reputationList = new ListTag();
            manufacturerReputation.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .limit(SavedDataLimits.MAX_ENTRIES)
                .forEach(value -> {
                    CompoundTag reputationTag = new CompoundTag();
                    reputationTag.putString("Manufacturer", value.getKey());
                    reputationTag.putDouble("Points", value.getValue());
                    reputationList.add(reputationTag);
                });
            tag.put("ManufacturerReputation", reputationList);
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            Map<String, Double> reputation = new LinkedHashMap<>();
            ListTag list = tag.getList("ManufacturerReputation",
                Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(list.size(),
                SavedDataLimits.MAX_ENTRIES); i++) {
                CompoundTag value = list.getCompound(i);
                String manufacturer = value.getString("Manufacturer");
                double points = value.getDouble("Points");
                if (ResourceLocation.tryParse(manufacturer) != null
                    && Double.isFinite(points) && points > 0.0D) {
                    reputation.put(manufacturer, points);
                }
            }
            return new Entry(normalizeName(tag.getString("DriverName")),
                normalizeName(tag.getString("LicenseId")),
                normalizeName(tag.getString("RegisteredPort")),
                normalizeName(tag.getString("LicenseType")),
                tag.getString("LicenseManufacturer"),
                Math.max(0L, tag.getLong("RegisteredAt")),
                Math.max(0L, tag.getLong("LicenseValidUntil")), reputation);
        }
    }
}
