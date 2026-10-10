package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.currency.CurrencyIds;
import com.google.gson.JsonElement;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Immutable, cross-validated snapshot of all first-generation cargo data definitions. */
public final class CargoDataSet {
    public static final CargoDataSet EMPTY = new CargoDataSet(Map.of(), Map.of(), Map.of(), false);

    private final Map<ResourceLocation, CargoGoodDefinition> goods;
    private final Map<ResourceLocation, CargoContainerDefinition> containers;
    private final Map<ResourceLocation, ManufacturerDefinition> manufacturers;

    private CargoDataSet(Map<ResourceLocation, CargoGoodDefinition> goods,
                         Map<ResourceLocation, CargoContainerDefinition> containers,
                         Map<ResourceLocation, ManufacturerDefinition> manufacturers,
                         boolean validate) {
        this.goods = Map.copyOf(goods);
        this.containers = Map.copyOf(containers);
        this.manufacturers = Map.copyOf(manufacturers);
        if (validate) validate();
    }

    public static CargoDataSet fromJson(Map<ResourceLocation, JsonElement> goodJson,
                                        Map<ResourceLocation, JsonElement> containerJson,
                                        Map<ResourceLocation, JsonElement> manufacturerJson) {
        Map<ResourceLocation, CargoGoodDefinition> goods = parseDefinitions(
            goodJson, "cargo good", CargoGoodDefinition::fromJson);
        Map<ResourceLocation, ManufacturerDefinition> manufacturers = parseDefinitions(
            manufacturerJson, "manufacturer", ManufacturerDefinition::fromJson);
        Map<ResourceLocation, CargoContainerDefinition> containers = parseDefinitions(
            containerJson, "cargo container", CargoContainerDefinition::fromJson);
        return new CargoDataSet(goods, containers, manufacturers, true);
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

    public Optional<ResolvedContainerStats> resolveContainer(ResourceLocation containerId,
                                                             ResourceLocation cargoGoodId) {
        CargoContainerDefinition container = this.containers.get(containerId);
        CargoGoodDefinition good = this.goods.get(cargoGoodId);
        if (container == null || good == null
            || !container.supports(good.cargoClass())) {
            return Optional.empty();
        }
        if (!this.manufacturers.containsKey(container.manufacturer())) return Optional.empty();
        return Optional.of(resolve(container, good));
    }

    /** Resolves the equipment-only values used before a container has any cargo loaded. */
    public Optional<ResolvedEmptyContainerStats> resolveEmptyContainer(ResourceLocation containerId) {
        CargoContainerDefinition container = this.containers.get(containerId);
        if (container == null) return Optional.empty();
        if (!this.manufacturers.containsKey(container.manufacturer())) return Optional.empty();
        return Optional.of(new ResolvedEmptyContainerStats(
            container.id(),
            container.manufacturer(),
            container.capacity(),
            container.emptyMass()
        ));
    }

    private void validate() {
        if (goods.size() > CargoGoodCatalog.MAX_GOODS) throw new IllegalArgumentException("Too many cargo goods");
        for (CargoGoodDefinition good : this.goods.values()) {
            if (!CurrencyIds.VOID_BYTE.equals(good.tradeCurrency())) {
                throw new IllegalArgumentException("Unsupported currency " + good.tradeCurrency()
                    + " referenced by cargo good " + good.id());
            }
        }

        Set<String> manufacturerCodes = new LinkedHashSet<>();
        for (ManufacturerDefinition manufacturer : this.manufacturers.values()) {
            ResourceLocation starterId = manufacturer.starterContainer();
            if (starterId != null) {
                CargoContainerDefinition starter = this.containers.get(starterId);
                if (starter == null) {
                    throw new IllegalArgumentException("Unknown starter container " + starterId
                        + " referenced by manufacturer " + manufacturer.id());
                }
                if (!manufacturer.id().equals(starter.manufacturer())) {
                    throw new IllegalArgumentException("Starter container " + starterId
                        + " must belong to manufacturer " + manufacturer.id());
                }
            }
            if (!manufacturerCodes.add(manufacturer.code())) {
                throw new IllegalArgumentException("Duplicate manufacturer code " + manufacturer.code());
            }
        }

        for (CargoContainerDefinition container : this.containers.values()) {
            if (!CurrencyIds.VOID_BYTE.equals(container.tradeCurrency())) {
                throw new IllegalArgumentException("Unsupported currency " + container.tradeCurrency()
                    + " referenced by cargo container " + container.id());
            }
            if (!this.manufacturers.containsKey(container.manufacturer())) {
                throw new IllegalArgumentException("Unknown manufacturer " + container.manufacturer()
                    + " referenced by cargo container " + container.id());
            }
            for (CargoGoodDefinition good : this.goods.values()) {
                if (!container.supports(good.cargoClass())) continue;
                validateResolvedAffixes(container, good);
                resolve(container, good);
            }
            validateBaseResolvedValues(container);
        }
    }

    private static void validateResolvedAffixes(CargoContainerDefinition container,
                                                CargoGoodDefinition good) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        good.transportRequirements().forEach(spec -> ids.add(spec.id()));
        ids.removeAll(container.specialDesigns());
        container.designDefects().forEach(spec -> ids.add(spec.id()));
        if (ids.size() > CargoAffixSpec.MAX_AFFIXES) {
            throw new IllegalArgumentException("Resolved affix count exceeds " + CargoAffixSpec.MAX_AFFIXES
                + " for container " + container.id() + " and cargo good " + good.id());
        }
    }

    private static void validateBaseResolvedValues(CargoContainerDefinition container) {
        for (var entry : container.cargoClassCapacityModifiers().entrySet()) {
            checkedProduct(container.capacity(), entry.getValue(), Integer.MAX_VALUE,
                "cargo class capacity", container.id());
        }
    }

    private static ResolvedContainerStats resolve(CargoContainerDefinition container,
                                                   CargoGoodDefinition good) {
        double capacity = checkedProduct(
            container.capacity(),
            container.capacityMultiplier(good.cargoClass()),
            Integer.MAX_VALUE,
            "cargo capacity", container.id());
        return new ResolvedContainerStats(
            container.id(),
            good.id(),
            container.manufacturer(),
            (int) Math.floor(capacity),
            container.emptyMass()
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
        double emptyMass
    ) {
    }

    public record ResolvedEmptyContainerStats(
        ResourceLocation containerId,
        ResourceLocation manufacturerId,
        int capacity,
        double emptyMass
    ) {
    }
}
