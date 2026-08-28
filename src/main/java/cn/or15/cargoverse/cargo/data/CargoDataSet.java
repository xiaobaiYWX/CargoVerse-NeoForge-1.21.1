package cn.or15.cargoverse.cargo.data;

import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Immutable, cross-validated snapshot of all first-generation cargo data definitions. */
public final class CargoDataSet {
    public static final CargoDataSet EMPTY = new CargoDataSet(Map.of(), Map.of(), Map.of(), Set.of(), false);

    private final Map<ResourceLocation, CargoGoodDefinition> goods;
    private final Map<ResourceLocation, CargoContainerDefinition> containers;
    private final Map<ResourceLocation, ManufacturerDefinition> manufacturers;
    private final Set<ResourceLocation> currencyGroups;

    private CargoDataSet(Map<ResourceLocation, CargoGoodDefinition> goods,
                         Map<ResourceLocation, CargoContainerDefinition> containers,
                         Map<ResourceLocation, ManufacturerDefinition> manufacturers,
                         Set<ResourceLocation> currencyGroups,
                         boolean validate) {
        this.goods = Map.copyOf(goods);
        this.containers = Map.copyOf(containers);
        this.manufacturers = Map.copyOf(manufacturers);
        this.currencyGroups = Set.copyOf(currencyGroups);
        if (validate) validate();
    }

    public static CargoDataSet fromJson(Map<ResourceLocation, JsonElement> goodJson,
                                        Map<ResourceLocation, JsonElement> containerJson,
                                        Map<ResourceLocation, JsonElement> manufacturerJson,
                                        Set<ResourceLocation> currencyGroups) {
        Map<ResourceLocation, CargoGoodDefinition> goods = parseDefinitions(
            goodJson, "cargo good", CargoGoodDefinition::fromJson);
        Map<ResourceLocation, ManufacturerDefinition> manufacturers = parseDefinitions(
            manufacturerJson, "manufacturer", ManufacturerDefinition::fromJson);
        Map<ResourceLocation, CargoContainerDefinition> containers = parseDefinitions(
            containerJson, "cargo container", CargoContainerDefinition::fromJson);
        return new CargoDataSet(goods, containers, manufacturers, currencyGroups, true);
    }

    public Optional<CargoGoodDefinition> good(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(this.goods.get(id));
    }

    public Optional<CargoContainerDefinition> container(ResourceLocation id) {
        return Optional.ofNullable(this.containers.get(id));
    }

    public Optional<ManufacturerDefinition> manufacturer(ResourceLocation id) {
        return Optional.ofNullable(this.manufacturers.get(id));
    }

    public Collection<CargoGoodDefinition> goods() {
        return this.goods.values();
    }

    public Collection<CargoContainerDefinition> containers() {
        return this.containers.values();
    }

    public Collection<ManufacturerDefinition> manufacturers() {
        return this.manufacturers.values();
    }

    public Set<ResourceLocation> currencyGroups() {
        return this.currencyGroups;
    }

    public Optional<ResolvedContainerStats> resolveContainer(ResourceLocation containerId,
                                                             ResourceLocation cargoGoodId) {
        CargoContainerDefinition container = this.containers.get(containerId);
        CargoGoodDefinition good = this.goods.get(cargoGoodId);
        if (container == null || good == null || !container.supports(cargoGoodId)) {
            return Optional.empty();
        }
        ManufacturerDefinition manufacturer = this.manufacturers.get(container.manufacturer());
        if (manufacturer == null) return Optional.empty();
        return Optional.of(resolve(container, good, manufacturer));
    }

    /** Resolves the equipment-only values used before a container has any cargo loaded. */
    public Optional<ResolvedEmptyContainerStats> resolveEmptyContainer(ResourceLocation containerId) {
        CargoContainerDefinition container = this.containers.get(containerId);
        if (container == null) return Optional.empty();
        ManufacturerDefinition manufacturer = this.manufacturers.get(container.manufacturer());
        if (manufacturer == null) return Optional.empty();
        ManufacturerDefinition.ContainerTraits traits = manufacturer.containerTraits();
        return Optional.of(new ResolvedEmptyContainerStats(
            container.id(),
            manufacturer.id(),
            (int) Math.floor(checkedProduct(container.capacity(), traits.capacityMultiplier(), Integer.MAX_VALUE,
                "capacity", container.id())),
            checkedProduct(container.emptyMass(), traits.emptyMassMultiplier(), 1_000_000_000.0D,
                "empty mass", container.id()),
            checkedProduct(container.maxDurability(), traits.durabilityMultiplier(), 1_000_000_000.0D,
                "durability", container.id()),
            (int) Math.round(checkedProduct(container.baseValue(), traits.valueMultiplier(), Integer.MAX_VALUE,
                "base value", container.id()))
        ));
    }

    private void validate() {
        if (goods.size() > CargoGoodCatalog.MAX_GOODS) throw new IllegalArgumentException("Too many cargo goods");
        for (CargoGoodDefinition good : this.goods.values()) {
            if (!this.currencyGroups.contains(good.tradeCurrency())) {
                throw new IllegalArgumentException("Unknown currency group " + good.tradeCurrency()
                    + " referenced by cargo good " + good.id());
            }
        }

        Set<String> manufacturerCodes = new LinkedHashSet<>();
        for (ManufacturerDefinition manufacturer : this.manufacturers.values()) {
            if (!manufacturerCodes.add(manufacturer.code())) {
                throw new IllegalArgumentException("Duplicate manufacturer code " + manufacturer.code());
            }
            for (ResourceLocation goodId : manufacturer.containerTraits().cargoModifiers().keySet()) {
                requireGood(goodId, "manufacturer " + manufacturer.id());
            }
        }

        for (CargoContainerDefinition container : this.containers.values()) {
            if (!this.currencyGroups.contains(container.tradeCurrency())) {
                throw new IllegalArgumentException("Unknown currency group " + container.tradeCurrency()
                    + " referenced by cargo container " + container.id());
            }
            ManufacturerDefinition manufacturer = this.manufacturers.get(container.manufacturer());
            if (manufacturer == null) {
                throw new IllegalArgumentException("Unknown manufacturer " + container.manufacturer()
                    + " referenced by cargo container " + container.id());
            }
            for (ResourceLocation goodId : container.allowedCargo()) {
                CargoGoodDefinition good = requireGood(goodId, "cargo container " + container.id());
                validateResolvedAffixes(container, good, manufacturer);
                resolve(container, good, manufacturer);
            }
            validateBaseResolvedValues(container, manufacturer);
        }
    }

    private CargoGoodDefinition requireGood(ResourceLocation id, String context) {
        CargoGoodDefinition good = this.goods.get(id);
        if (good == null) {
            throw new IllegalArgumentException("Unknown cargo good " + id + " referenced by " + context);
        }
        return good;
    }

    private static void validateResolvedAffixes(CargoContainerDefinition container,
                                                CargoGoodDefinition good,
                                                ManufacturerDefinition manufacturer) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        good.transportRequirements().forEach(spec -> ids.add(spec.id()));
        ids.removeAll(manufacturer.containerTraits().specialDesigns());
        ids.removeAll(container.specialDesigns());
        manufacturer.containerTraits().designDefects().forEach(spec -> ids.add(spec.id()));
        container.designDefects().forEach(spec -> ids.add(spec.id()));
        if (ids.size() > CargoAffixSpec.MAX_AFFIXES) {
            throw new IllegalArgumentException("Resolved affix count exceeds " + CargoAffixSpec.MAX_AFFIXES
                + " for container " + container.id() + " and cargo good " + good.id());
        }
    }

    private static void validateBaseResolvedValues(CargoContainerDefinition container,
                                                   ManufacturerDefinition manufacturer) {
        ManufacturerDefinition.ContainerTraits traits = manufacturer.containerTraits();
        checkedProduct(container.emptyMass(), traits.emptyMassMultiplier(), 1_000_000_000.0D,
            "empty mass", container.id());
        checkedProduct(container.maxDurability(), traits.durabilityMultiplier(), 1_000_000_000.0D,
            "durability", container.id());
        checkedProduct(container.baseValue(), traits.valueMultiplier(), Integer.MAX_VALUE,
            "base value", container.id());
        checkedProduct(container.capacity(), traits.capacityMultiplier(), Integer.MAX_VALUE,
            "capacity", container.id());
    }

    private static ResolvedContainerStats resolve(CargoContainerDefinition container,
                                                   CargoGoodDefinition good,
                                                   ManufacturerDefinition manufacturer) {
        ManufacturerDefinition.ContainerTraits traits = manufacturer.containerTraits();
        ManufacturerDefinition.CargoModifier cargoModifier = traits.cargoModifiers().get(good.id());
        double cargoCapacityMultiplier = cargoModifier == null ? 1.0D : cargoModifier.capacityMultiplier();
        double capacity = checkedProduct(
            checkedProduct(container.capacity(), traits.capacityMultiplier(), Integer.MAX_VALUE,
                "capacity", container.id()),
            cargoCapacityMultiplier,
            Integer.MAX_VALUE,
            "cargo capacity", container.id());
        double emptyMass = checkedProduct(container.emptyMass(), traits.emptyMassMultiplier(), 1_000_000_000.0D,
            "empty mass", container.id());
        double maxDurability = checkedProduct(container.maxDurability(), traits.durabilityMultiplier(), 1_000_000_000.0D,
            "durability", container.id());
        double value = checkedProduct(container.baseValue(), traits.valueMultiplier(), Integer.MAX_VALUE,
            "base value", container.id());
        return new ResolvedContainerStats(
            container.id(),
            good.id(),
            manufacturer.id(),
            (int) Math.floor(capacity),
            emptyMass,
            maxDurability,
            (int) Math.round(value)
        );
    }

    private static double checkedProduct(double left, double right, double maximum,
                                         String field, ResourceLocation containerId) {
        double value = left * right;
        if (!Double.isFinite(value) || value < 0.0D || value > maximum) {
            throw new IllegalArgumentException("Resolved " + field + " is out of range for cargo container "
                + containerId + ": " + value);
        }
        return value;
    }

    private static <T> Map<ResourceLocation, T> parseDefinitions(
        Map<ResourceLocation, JsonElement> source,
        String type,
        DefinitionParser<T> parser) {
        Map<ResourceLocation, T> values = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : source.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
                throw new IllegalArgumentException(type + " " + entry.getKey() + " must be a JSON object");
            }
            values.put(entry.getKey(), parser.parse(entry.getKey(), entry.getValue().getAsJsonObject()));
        }
        return values;
    }

    @FunctionalInterface
    private interface DefinitionParser<T> {
        T parse(ResourceLocation id, com.google.gson.JsonObject json);
    }

    public record ResolvedContainerStats(
        ResourceLocation containerId,
        ResourceLocation cargoGoodId,
        ResourceLocation manufacturerId,
        int capacity,
        double emptyMass,
        double maxDurability,
        int baseValue
    ) {
    }

    public record ResolvedEmptyContainerStats(
        ResourceLocation containerId,
        ResourceLocation manufacturerId,
        int capacity,
        double emptyMass,
        double maxDurability,
        int baseValue
    ) {
    }
}
