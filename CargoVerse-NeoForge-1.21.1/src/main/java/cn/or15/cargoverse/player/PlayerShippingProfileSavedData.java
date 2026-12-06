package cn.or15.cargoverse.player;

import cn.or15.cargoverse.maintenance.AuthoritativeSavedData;
import cn.or15.cargoverse.maintenance.SavedDataLimits;
import cn.or15.cargoverse.navigation.PlayerNavigationWaypoint;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/** Persists shipping licenses and experience, manufacturer history, and map destinations. */
public final class PlayerShippingProfileSavedData extends SavedData {
    private static final String DATA_NAME = "cargoverse_player_shipping_profiles";
    private static final int DATA_VERSION = 2;
    private static final SavedData.Factory<PlayerShippingProfileSavedData> FACTORY =
        new SavedData.Factory<>(PlayerShippingProfileSavedData::new, PlayerShippingProfileSavedData::load);
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private final Map<UUID, Integer> licenseExperience = new LinkedHashMap<>();
    private final Map<UUID, ManufacturerHistory> manufacturerHistories =
        new LinkedHashMap<>();
    private final Map<UUID, PlayerNavigationWaypoint> navigationWaypoints = new LinkedHashMap<>();

    public static PlayerShippingProfileSavedData get(ServerLevel level) {
        return AuthoritativeSavedData.get(level, FACTORY, DATA_NAME);
    }

    public static PlayerShippingProfileSavedData load(CompoundTag tag,
                                                       HolderLookup.Provider registries) {
        if (tag.getInt("DataVersion") != DATA_VERSION) {
            throw new IllegalArgumentException("Unsupported player shipping profile version: " + tag.getInt("DataVersion"));
        }
        PlayerShippingProfileSavedData data = new PlayerShippingProfileSavedData();
        ListTag list = tag.getList("Profiles", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            if (!(list.get(i) instanceof CompoundTag profileTag)
                || !profileTag.hasUUID("PlayerId")) {
                continue;
            }
            UUID playerId = profileTag.getUUID("PlayerId");
            data.entries.put(playerId, Entry.fromTag(profileTag));
        }
        ListTag experienceRows = tag.getList("LicenseExperience", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(experienceRows.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            CompoundTag row = experienceRows.getCompound(i);
            int experience = row.getInt("Experience");
            if (row.hasUUID("PlayerId") && experience > 0) {
                data.licenseExperience.put(row.getUUID("PlayerId"), experience);
            }
        }
        ListTag manufacturerProfiles = tag.getList("ManufacturerProfiles",
            Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(manufacturerProfiles.size(),
            SavedDataLimits.MAX_ENTRIES); i++) {
            if (!(manufacturerProfiles.get(i) instanceof CompoundTag row)
                || !row.hasUUID("PlayerId")) {
                continue;
            }
            data.manufacturerHistories.put(row.getUUID("PlayerId"),
                ManufacturerHistory.fromTag(row));
        }
        ListTag waypoints = tag.getList("NavigationWaypoints", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(waypoints.size(), SavedDataLimits.MAX_ENTRIES); i++) {
            CompoundTag row = waypoints.getCompound(i);
            if (!row.hasUUID("PlayerId")) continue;
            var waypoint = PlayerNavigationWaypoint.fromTag(row);
            if (waypoint != null) data.navigationWaypoints.put(row.getUUID("PlayerId"), waypoint);
        }
        return data;
    }

    public PlayerNavigationWaypoint navigationWaypoint(UUID playerId) {
        return navigationWaypoints.get(playerId);
    }

    public void setNavigationWaypoint(UUID playerId, PlayerNavigationWaypoint waypoint) {
        var previous = waypoint == null ? navigationWaypoints.remove(playerId) : navigationWaypoints.put(playerId, waypoint);
        if (!Objects.equals(previous, waypoint)) setDirty();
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
            Math.max(0L, now), 0L);
        entries.put(playerId, created);
        discoverManufacturerInternal(playerId, manufacturer);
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

    public int licenseExperience(UUID playerId) {
        return licenseExperience.getOrDefault(playerId, 0);
    }

    public void addLicenseExperience(UUID playerId, int amount) {
        if (amount > 0) setLicenseExperience(playerId,
            (int) Math.min(Integer.MAX_VALUE, (long) licenseExperience(playerId) + amount));
    }

    public void setLicenseExperience(UUID playerId, int experience) {
        if (playerId == null) return;
        int value = Math.max(0, experience);
        if (value == licenseExperience(playerId)) return;
        if (value == 0) licenseExperience.remove(playerId);
        else licenseExperience.put(playerId, value);
        setDirty();
    }

    public Runnable licenseExperienceCompensation(UUID playerId) {
        int previous = licenseExperience(playerId);
        return () -> setLicenseExperience(playerId, previous);
    }

    public ResourceLocation licenseManufacturer(UUID playerId) {
        Entry entry = entries.get(playerId);
        return entry == null ? null
            : ResourceLocation.tryParse(entry.licenseManufacturer());
    }

    public double manufacturerReputation(UUID playerId,
                                         ResourceLocation manufacturer) {
        ManufacturerHistory history = manufacturerHistories.get(playerId);
        if (history == null || manufacturer == null) return 0.0D;
        return history.reputation().getOrDefault(manufacturer, 0.0D);
    }

    public List<ResourceLocation> discoveredManufacturers(UUID playerId) {
        ManufacturerHistory history = manufacturerHistories.get(playerId);
        return history == null ? List.of() : history.discovered();
    }

    public boolean hasDiscoveredManufacturer(UUID playerId,
                                             ResourceLocation manufacturer) {
        ManufacturerHistory history = manufacturerHistories.get(playerId);
        return history != null && manufacturer != null
            && history.discovered().contains(manufacturer);
    }

    public boolean discoverManufacturer(UUID playerId,
                                        ResourceLocation manufacturer) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(manufacturer, "manufacturer");
        return discoverManufacturerInternal(playerId, manufacturer);
    }

    public boolean removeDiscoveredManufacturer(
        UUID playerId, ResourceLocation manufacturer) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(manufacturer, "manufacturer");
        ManufacturerHistory history = manufacturerHistories.getOrDefault(
            playerId, ManufacturerHistory.EMPTY);
        List<ResourceLocation> updated = new ArrayList<>(
            history.discovered());
        if (!updated.remove(manufacturer)) return false;
        manufacturerHistories.put(playerId,
            history.withDiscoveredManufacturers(updated));
        setDirty();
        return true;
    }

    public void addManufacturerReputation(UUID playerId,
                                          ResourceLocation manufacturer,
                                          double amount) {
        if (amount <= 0.0D || !Double.isFinite(amount)) return;
        Objects.requireNonNull(playerId, "playerId");
        double current = manufacturerReputation(playerId, manufacturer);
        setManufacturerReputation(playerId, manufacturer, current + amount);
    }

    public void setManufacturerReputation(UUID playerId,
                                          ResourceLocation manufacturer,
                                          double points) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(manufacturer, "manufacturer");
        if (!Double.isFinite(points) || points < 0.0D) {
            throw new IllegalArgumentException("Reputation points must be finite and non-negative");
        }
        ManufacturerHistory history = manufacturerHistories.getOrDefault(
            playerId, ManufacturerHistory.EMPTY);
        Map<ResourceLocation, Double> updated = new LinkedHashMap<>(
            history.reputation());
        if (points == 0.0D) updated.remove(manufacturer);
        else updated.put(manufacturer, points);
        manufacturerHistories.put(playerId,
            history.withManufacturerReputation(updated));
        setDirty();
    }

    /**
     * Removes license-specific data while retaining manufacturer discovery
     * order and reputation earned with every other manufacturer.
     */
    public boolean unregister(UUID playerId) {
        if (playerId == null) return false;
        Entry removed = entries.remove(playerId);
        if (removed == null) return false;
        licenseExperience.remove(playerId);
        ResourceLocation canceledManufacturer = ResourceLocation.tryParse(
            removed.licenseManufacturer());
        if (canceledManufacturer != null) {
            resetManufacturerReputation(playerId, canceledManufacturer);
        }
        setDirty();
        return true;
    }

    private boolean discoverManufacturerInternal(
        UUID playerId, ResourceLocation manufacturer) {
        ManufacturerHistory history = manufacturerHistories.getOrDefault(
            playerId, ManufacturerHistory.EMPTY);
        if (history.discovered().contains(manufacturer)
            || history.discovered().size()
            >= PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS) {
            return false;
        }
        List<ResourceLocation> updated = new ArrayList<>(
            history.discovered());
        updated.add(manufacturer);
        manufacturerHistories.put(playerId,
            history.withDiscoveredManufacturers(updated));
        setDirty();
        return true;
    }

    private void resetManufacturerReputation(
        UUID playerId, ResourceLocation manufacturer) {
        ManufacturerHistory history = manufacturerHistories.get(playerId);
        if (history == null || !history.reputation().containsKey(manufacturer)) {
            return;
        }
        Map<ResourceLocation, Double> updated = new LinkedHashMap<>(
            history.reputation());
        updated.remove(manufacturer);
        manufacturerHistories.put(playerId,
            history.withManufacturerReputation(updated));
    }


    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("DataVersion", DATA_VERSION);
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Entry> mapEntry : entries.entrySet()) {
            if (list.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag profileTag = mapEntry.getValue().toTag();
            profileTag.putUUID("PlayerId", mapEntry.getKey());
            list.add(profileTag);
        }
        tag.put("Profiles", list);
        ListTag experienceRows = new ListTag();
        for (var entry : licenseExperience.entrySet()) {
            if (experienceRows.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = new CompoundTag();
            row.putUUID("PlayerId", entry.getKey());
            row.putInt("Experience", entry.getValue());
            experienceRows.add(row);
        }
        tag.put("LicenseExperience", experienceRows);
        ListTag manufacturerProfiles = new ListTag();
        for (Map.Entry<UUID, ManufacturerHistory> mapEntry
            : manufacturerHistories.entrySet()) {
            if (manufacturerProfiles.size() >= SavedDataLimits.MAX_ENTRIES) {
                break;
            }
            CompoundTag profileTag = mapEntry.getValue().toTag();
            profileTag.putUUID("PlayerId", mapEntry.getKey());
            manufacturerProfiles.add(profileTag);
        }
        tag.put("ManufacturerProfiles", manufacturerProfiles);
        ListTag waypoints = new ListTag();
        for (var entry : navigationWaypoints.entrySet()) {
            if (waypoints.size() >= SavedDataLimits.MAX_ENTRIES) break;
            CompoundTag row = entry.getValue().toTag();
            row.putUUID("PlayerId", entry.getKey());
            waypoints.add(row);
        }
        tag.put("NavigationWaypoints", waypoints);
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
            tag.putString("LicenseManufacturer", licenseManufacturer);
            tag.putLong("RegisteredAt", registeredAtEpochMillis);
            tag.putLong("LicenseValidUntil", licenseValidUntilEpochMillis);
            return tag;
        }

        static Entry fromTag(CompoundTag tag) {
            return new Entry(normalizeName(tag.getString("DriverName")),
                normalizeName(tag.getString("LicenseId")),
                normalizeName(tag.getString("RegisteredPort")),
                normalizeName(tag.getString("LicenseType")),
                tag.getString("LicenseManufacturer"),
                Math.max(0L, tag.getLong("RegisteredAt")),
                Math.max(0L, tag.getLong("LicenseValidUntil")));
        }
    }

    private record ManufacturerHistory(
        List<ResourceLocation> discovered,
        Map<ResourceLocation, Double> reputation) {
        private static final ManufacturerHistory EMPTY =
            new ManufacturerHistory(List.of(), Map.of());

        private ManufacturerHistory {
            discovered = List.copyOf(discovered);
            reputation = Map.copyOf(reputation);
        }

        ManufacturerHistory withManufacturerReputation(
            Map<ResourceLocation, Double> values) {
            return new ManufacturerHistory(discovered, values);
        }

        ManufacturerHistory withDiscoveredManufacturers(
            List<ResourceLocation> values) {
            return new ManufacturerHistory(values, reputation);
        }

        CompoundTag toTag() {
            CompoundTag tag = new CompoundTag();
            ListTag discoveredList = new ListTag();
            discovered.stream()
                .limit(PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS)
                .map(ResourceLocation::toString)
                .map(StringTag::valueOf).forEach(discoveredList::add);
            tag.put("DiscoveredManufacturers", discoveredList);
            ListTag reputationList = new ListTag();
            reputation.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(
                    ResourceLocation::toString)))
                .limit(SavedDataLimits.MAX_ENTRIES)
                .forEach(value -> {
                    CompoundTag reputationTag = new CompoundTag();
                    reputationTag.putString("Manufacturer",
                        value.getKey().toString());
                    reputationTag.putDouble("Points", value.getValue());
                    reputationList.add(reputationTag);
                });
            tag.put("ManufacturerReputation", reputationList);
            return tag;
        }

        static ManufacturerHistory fromTag(CompoundTag tag) {
            LinkedHashSet<ResourceLocation> discovered = new LinkedHashSet<>();
            ListTag discoveredList = tag.getList("DiscoveredManufacturers",
                Tag.TAG_STRING);
            for (int i = 0; i < Math.min(discoveredList.size(),
                PlayerShippingProfileManufacturerData.MAX_MANUFACTURERS); i++) {
                ResourceLocation manufacturer = ResourceLocation.tryParse(
                    discoveredList.getString(i));
                if (manufacturer != null) {
                    discovered.add(manufacturer);
                }
            }
            Map<ResourceLocation, Double> reputation = new LinkedHashMap<>();
            ListTag list = tag.getList("ManufacturerReputation",
                Tag.TAG_COMPOUND);
            for (int i = 0; i < Math.min(list.size(),
                SavedDataLimits.MAX_ENTRIES); i++) {
                CompoundTag value = list.getCompound(i);
                ResourceLocation manufacturer = ResourceLocation.tryParse(
                    value.getString("Manufacturer"));
                double points = value.getDouble("Points");
                if (manufacturer != null && Double.isFinite(points)
                    && points > 0.0D) {
                    reputation.put(manufacturer, points);
                }
            }
            return new ManufacturerHistory(List.copyOf(discovered), reputation);
        }
    }
}
