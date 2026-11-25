package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoAffixSpec;
import cn.or15.cargoverse.cargo.content.CargoMeasure;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/** Value-equal frozen rules; a later reload cannot silently change a loaded container. */
public final class ItemTransportSnapshot implements cn.or15.cargoverse.cargo.content.CargoTransportRules {
    private final ResourceLocation profileId;
    private final CargoClass cargoClass;
    private final double unitMass;
    private final int stackSize;
    private final boolean legacyStackMass;
    private final JsonArray requirements;
    private final String affixIds;
    private final int schemaVersion;
    private final ItemAdmissionPolicy admissionPolicy;
    private final boolean defaultSource;
    private final ResourceLocation decal;
    private final cn.or15.cargoverse.cargo.transport.model.TransportProperties properties;

    ItemTransportSnapshot(ResourceLocation profileId, CargoClass cargoClass, double unitMass,
                          List<CargoAffixSpec> specs, int schemaVersion, ItemAdmissionPolicy admissionPolicy, boolean defaultSource,
                          ResourceLocation decal, cn.or15.cargoverse.cargo.transport.model.TransportProperties properties) {
        this.properties=Objects.requireNonNull(properties);
        this.schemaVersion=schemaVersion; this.admissionPolicy=admissionPolicy; this.defaultSource=defaultSource;
        this.decal=Objects.requireNonNull(decal);
        this.profileId = profileId;
        this.cargoClass = cargoClass;
        this.unitMass = unitMass;
        this.stackSize = 0; // An authored rule is bound to the exact ItemStack before use.
        this.legacyStackMass = false;
        requirements = new JsonArray();
        for (CargoAffixSpec spec : specs) {
            JsonObject json = spec.parameters();
            json.addProperty("id", spec.id().toString());
            requirements.add(json);
        }
        // Historical field names remain in a few view envelopes; their values are now numerical display tokens only.
        affixIds=String.join(",",cn.or15.cargoverse.cargo.transport.model.TransportLabels.properties(properties));
    }

    private ItemTransportSnapshot(ItemTransportSnapshot source, int stackSize, boolean legacyStackMass) {
        if (stackSize <= 0) throw new IllegalArgumentException("Invalid cargo stack size");
        this.profileId=source.profileId; this.cargoClass=source.cargoClass; this.unitMass=source.unitMass;
        this.requirements=source.requirements; this.affixIds=source.affixIds; this.schemaVersion=source.schemaVersion;
        this.admissionPolicy=source.admissionPolicy; this.defaultSource=source.defaultSource; this.decal=source.decal;
        this.properties=source.properties; this.stackSize=stackSize; this.legacyStackMass=legacyStackMass;
    }
    public int stackSize() { return stackSize; }
    public ItemTransportSnapshot withStackSize(int size) { return stackSize==size?this:new ItemTransportSnapshot(this,size,legacyStackMass); }
    public boolean legacyStackMass() { return legacyStackMass; }
    public ItemTransportSnapshot withLegacyStackMass() {
        return legacyStackMass ? this : new ItemTransportSnapshot(this, stackSize, true);
    }
    public CargoMeasure measure() {
        return CargoMeasure.items(stackSize > 0 ? stackSize : 1);
    }
    public ResourceLocation profileId() { return profileId; }
    public cn.or15.cargoverse.cargo.transport.model.TransportProperties properties() { return properties; }
    public int schemaVersion() { return schemaVersion; }
    public ItemAdmissionPolicy admissionPolicy() { return admissionPolicy; }
    public boolean defaultSource() { return defaultSource; }
    public ResourceLocation decal() { return decal; }
    public CargoClass cargoClass() { return cargoClass; }
    public double unitMass() { return unitMass; }
    public JsonArray requirements() { return requirements.deepCopy(); }

    public String affixIdsRaw() { return affixIds; }
    public String affixDefinitionsJson() { return "[]"; }

    public double massFor(int count) {
        if (count < 0) throw new IllegalArgumentException("Negative item count");
        return (legacyStackMass ? measure() : CargoMeasure.ITEMS).massFor(count, unitMass);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof ItemTransportSnapshot snapshot
            && stackSize == snapshot.stackSize && legacyStackMass == snapshot.legacyStackMass
            && schemaVersion == snapshot.schemaVersion && admissionPolicy == snapshot.admissionPolicy
            && profileId.equals(snapshot.profileId) && cargoClass == snapshot.cargoClass && decal.equals(snapshot.decal)
            && Double.compare(unitMass, snapshot.unitMass) == 0 && properties.equals(snapshot.properties);
    }

    @Override
    public int hashCode() { return Objects.hash(profileId, cargoClass, unitMass, properties, schemaVersion, admissionPolicy, decal, stackSize, legacyStackMass); }
}
