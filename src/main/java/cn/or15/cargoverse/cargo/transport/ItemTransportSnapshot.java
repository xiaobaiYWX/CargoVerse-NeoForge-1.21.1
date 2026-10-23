package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/** Value-equal frozen rules; a later reload cannot silently change a loaded container. */
public final class ItemTransportSnapshot implements cn.or15.cargoverse.cargo.content.CargoTransportRules {
    private final ResourceLocation profileId;
    private final CargoClass cargoClass;
    private final double unitMass;
    private final long unitMassTenths;
    private final JsonArray requirements;
    private final String affixIds;
    private final String affixJson;
    private final int schemaVersion;
    private final ItemAdmissionPolicy admissionPolicy;
    private final boolean defaultSource;
    private final ResourceLocation decal;

    ItemTransportSnapshot(ResourceLocation profileId, CargoClass cargoClass, double unitMass,
                          List<CargoAffixSpec> specs, int schemaVersion, ItemAdmissionPolicy admissionPolicy, boolean defaultSource,
                          ResourceLocation decal) {
        this.schemaVersion=schemaVersion; this.admissionPolicy=admissionPolicy; this.defaultSource=defaultSource;
        this.decal=Objects.requireNonNull(decal);
        this.profileId = profileId;
        this.cargoClass = cargoClass;
        this.unitMass = unitMass;
        // New one-decimal rules use integer tenths. Do not round historical or addon precision.
        long tenths = Math.round(unitMass * 10.0D);
        this.unitMassTenths = schemaVersion >= 2 && unitMass == tenths / 10.0D ? tenths : -1L;
        requirements = new JsonArray();
        for (CargoAffixSpec spec : specs) {
            JsonObject json = spec.parameters();
            json.addProperty("id", spec.id().toString());
            requirements.add(json);
        }
        affixIds=specs.stream().map(spec -> spec.id().toString()).collect(java.util.stream.Collectors.joining(","));
        affixJson=cn.or15.cargoverse.cargo.CargoAffixSerialization.encode(specs.stream()
            .map(spec -> cn.or15.cargoverse.cargo.CargoAffixDefinitionParser.parse(profileId,spec)).toList());
    }

    public ResourceLocation profileId() { return profileId; }
    public int schemaVersion() { return schemaVersion; }
    public ItemAdmissionPolicy admissionPolicy() { return admissionPolicy; }
    public boolean defaultSource() { return defaultSource; }
    public ResourceLocation decal() { return decal; }
    public CargoClass cargoClass() { return cargoClass; }
    public double unitMass() { return unitMass; }
    public JsonArray requirements() { return requirements.deepCopy(); }

    public String affixIdsRaw() { return affixIds; }
    public String affixDefinitionsJson() { return affixJson; }

    public Optional<CargoLossSchedule> timeLimit() {
        for (var element : requirements) {
            JsonObject json = element.getAsJsonObject();
            if ("cargoverse:time_limit".equals(json.get("id").getAsString())) {
                return Optional.of(new CargoLossSchedule(json.get("protection_ticks").getAsLong(),
                    json.get("loss_interval_ticks").getAsLong(), json.get("loss_count").getAsInt()));
            }
        }
        return Optional.empty();
    }

    public double massFor(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative item count");
        return unitMassTenths >= 0 ? unitMassTenths * (long) count / 10.0D : unitMass * count;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ItemTransportSnapshot snapshot
            && schemaVersion == snapshot.schemaVersion && admissionPolicy == snapshot.admissionPolicy
            && profileId.equals(snapshot.profileId) && cargoClass == snapshot.cargoClass && decal.equals(snapshot.decal)
            && Double.compare(unitMass, snapshot.unitMass) == 0 && requirements.equals(snapshot.requirements);
    }

    @Override
    public int hashCode() { return Objects.hash(profileId, cargoClass, unitMass, requirements, schemaVersion, admissionPolicy, decal); }
}
