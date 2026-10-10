package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinitionReloadListener;
import cn.or15.cargoverse.shop.ItemShopDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointStructureBindingReloadListener;
import cn.or15.cargoverse.trade.resource.ResourceTableDefinition;
import cn.or15.cargoverse.trade.resource.ResourceTables;
import cn.or15.cargoverse.registration.RegistrationPointDefinition;
import cn.or15.cargoverse.specialorder.SpecialOrderDefinition;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/** Atomically loads cargo and all trade-point-dependent data registries. */
public final class CargoDataReloadListener extends SimplePreparableReloadListener<CargoDataReloadListener.Definitions> {
    public static final CargoDataReloadListener INSTANCE = new CargoDataReloadListener();

    private static final String GOOD_DIRECTORY = "cargo_goods";
    private static final String CONTAINER_DIRECTORY = "cargo_containers";
    private static final String MANUFACTURER_DIRECTORY = "manufacturers";

    private volatile Definitions definitions = new Definitions(CargoDataSet.EMPTY,
        ResourceTables.EMPTY, Map.of(), Map.of(), Map.of(), Map.of(), Map.of(),
        Map.of());
    private volatile long revision;

    private CargoDataReloadListener() {
    }

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(INSTANCE);
    }

    @Override
    protected Definitions prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        profiler.push("cargoverse_cargo_data");
        try {
            CargoDataSet prepared = CargoDataSet.fromJson(
                loadDirectory(resourceManager, GOOD_DIRECTORY),
                loadDirectory(resourceManager, CONTAINER_DIRECTORY),
                loadDirectory(resourceManager, MANUFACTURER_DIRECTORY)
            );
            validateComponents(prepared);
            validateTemplates(resourceManager, prepared);
            Map<ResourceLocation, RegistrationPointDefinition> registrations = new LinkedHashMap<>();
            loadDirectory(resourceManager, RegistrationPointDefinition.DIRECTORY).forEach((id, value) -> {
                var definition = RegistrationPointDefinition.fromJson(id, value.getAsJsonObject());
                for (var item : definition.items()) {
                    if (!BuiltInRegistries.ITEM.containsKey(item.item())
                        || item.item().equals(ResourceLocation.parse("minecraft:air")))
                        throw new IllegalArgumentException("Invalid registration reward item " + item.item());
                }
                registrations.put(id, definition);
            });
            // Validate dependants during preparation, before publishing a replacement goods registry.
            ResourceTables resourceTables = ResourceTables.fromJson(
                loadDirectory(resourceManager, ResourceTableDefinition.DIRECTORY), prepared);
            var shops = ItemShopDefinitionReloadListener.parseDefinitions(
                loadDirectory(resourceManager,
                    ItemShopDefinitionReloadListener.DIRECTORY));
            shops.values().forEach(definition ->
                definition.displayName().toComponent());
            validateShopResultItems(shops);
            var manufacturing = CargoManufacturingPlatformDefinitionReloadListener
                .parseDefinitions(loadDirectory(resourceManager,
                    CargoManufacturingPlatformDefinitionReloadListener.DIRECTORY),
                    prepared);
            manufacturing.values().forEach(definition -> {
                definition.displayName().toComponent();
                definition.validateIngredients();
            });
            var tradePoints = TradePointDefinitionReloadListener.parseDefinitions(loadDirectory(resourceManager,
                cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY), resourceTables);
            Map<ResourceLocation, SpecialOrderDefinition> specialOrders =
                parseSpecialOrders(loadDirectory(resourceManager,
                    SpecialOrderDefinition.DIRECTORY));
            validateSpecialOrderTemplates(resourceManager, specialOrders);
            validateSpecialOrderDestinations(specialOrders, tradePoints);
            for (var definition : tradePoints.values()) {
                if (definition.manufacturer() != null
                    && prepared.manufacturer(definition.manufacturer()).isEmpty()) {
                    throw new IllegalArgumentException("Unknown manufacturer "
                        + definition.manufacturer() + " referenced by trade point "
                        + definition.id());
                }
                validateModuleDefinitions(definition, "item_shop", shops);
                validateModuleDefinitions(definition,
                    "cargo_manufacturing_platform", manufacturing);
                validateModuleDefinitions(definition, RegistrationPointDefinition.MODULE, registrations);
                validateSpecialOrderModule(definition, specialOrders);
            }
            var structureBindings = TradePointStructureBindingReloadListener.parseDefinitions(
                loadDirectory(resourceManager, TradePointStructureBindingReloadListener.DIRECTORY),
                tradePoints);
            return new Definitions(prepared, resourceTables, tradePoints, shops,
                manufacturing, structureBindings, registrations,
                specialOrders);
        } finally {
            profiler.pop();
        }
    }

    @Override
    protected void apply(Definitions prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.definitions = prepared;
        ItemShopDefinitionReloadListener.INSTANCE.replace(
            prepared.shopDefinitions());
        CargoManufacturingPlatformDefinitionReloadListener.INSTANCE.replace(
            prepared.manufacturingDefinitions());
        this.revision++;
        CargoVerseMod.LOGGER.info("[CargoVerse] Loaded {} cargo goods, {} cargo containers, {} manufacturers, {} shop definitions, {} manufacturing definitions, {} resource tables, {} trade points, {} special orders and {} structure bindings",
            prepared.cargo().goods().size(), prepared.cargo().containers().size(), prepared.cargo().manufacturers().size(),
            prepared.shopDefinitions().size(), prepared.manufacturingDefinitions().size(),
            prepared.resourceTables().all().size(), prepared.tradePoints().size(),
            prepared.specialOrders().size(), prepared.structureBindings().size());
    }

    public CargoDataSet get() {
        return this.definitions.cargo();
    }

    public ResourceTables resourceTables() { return this.definitions.resourceTables(); }

    /** Capture once when using interdependent registries to avoid crossing a reload boundary. */
    public Definitions snapshot() { return this.definitions; }

    public record Definitions(CargoDataSet cargo, ResourceTables resourceTables,
        Map<ResourceLocation, cn.or15.cargoverse.trade.TradePointDefinition> tradePoints,
        Map<ResourceLocation, cn.or15.cargoverse.shop.ItemShopDefinition> shopDefinitions,
        Map<ResourceLocation, cn.or15.cargoverse.manufacturing.CargoManufacturingPlatformDefinition> manufacturingDefinitions,
        Map<ResourceLocation, TradePointStructureBindingReloadListener.Binding> structureBindings,
        Map<ResourceLocation, RegistrationPointDefinition> registrationPoints,
        Map<ResourceLocation, SpecialOrderDefinition> specialOrders) {
        public Definitions {
            tradePoints = Map.copyOf(tradePoints);
            shopDefinitions = Map.copyOf(shopDefinitions);
            manufacturingDefinitions = Map.copyOf(manufacturingDefinitions);
            structureBindings = Map.copyOf(structureBindings);
            registrationPoints = Map.copyOf(registrationPoints);
            specialOrders = Map.copyOf(specialOrders);
        }
    }

    public long revision() {
        return this.revision;
    }

    private static void validateModuleDefinitions(
        cn.or15.cargoverse.trade.TradePointDefinition tradePoint,
        String moduleId,
        Map<ResourceLocation, ?> definitions
    ) {
        var module = tradePoint.modules().get(moduleId);
        if (module == null) return;
        for (var candidate : module.definitionsPool()) {
            if (!definitions.containsKey(candidate.definition())) {
                throw new IllegalArgumentException("Unknown " + moduleId
                    + " definition " + candidate.definition()
                    + " in trade point " + tradePoint.id());
            }
        }
    }

    private static void validateShopResultItems(
        Map<ResourceLocation, cn.or15.cargoverse.shop.ItemShopDefinition> shops
    ) {
        for (var definition : shops.values()) {
            for (var offer : definition.offers()) {
                ResourceLocation item = offer.result().item();
                if (!BuiltInRegistries.ITEM.containsKey(item)) {
                    throw new IllegalArgumentException("Unknown result item "
                        + item + " in item shop " + definition.id()
                        + " offer " + offer.id());
                }
            }
        }
    }

    private static Map<ResourceLocation, JsonElement> loadDirectory(ResourceManager resourceManager,
                                                                    String directory) {
        Map<ResourceLocation, JsonElement> values = new LinkedHashMap<>();
        Map<ResourceLocation, Resource> resources = resourceManager.listResources(
            directory, location -> location.getPath().endsWith(".json"));
        for (Map.Entry<ResourceLocation, Resource> entry : resources.entrySet()) {
            ResourceLocation fileId = entry.getKey();
            ResourceLocation definitionId = definitionId(fileId, directory);
            try (InputStreamReader reader = new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8)) {
                values.put(definitionId, JsonParser.parseReader(reader));
            } catch (IOException | RuntimeException exception) {
                throw new IllegalArgumentException("Unable to read " + directory + " definition " + fileId,
                    exception);
            }
        }
        return values;
    }

    private static ResourceLocation definitionId(ResourceLocation fileId, String directory) {
        String prefix = directory + "/";
        String path = fileId.getPath();
        if (!path.startsWith(prefix) || !path.endsWith(".json")) {
            throw new IllegalArgumentException("Unexpected definition path " + fileId + " for " + directory);
        }
        String definitionPath = path.substring(prefix.length(), path.length() - ".json".length());
        return ResourceLocation.fromNamespaceAndPath(fileId.getNamespace(), definitionPath);
    }

    private static void validateTemplates(ResourceManager resourceManager, CargoDataSet data) {
        for (CargoContainerDefinition container : data.containers()) {
            ResourceLocation template = container.template();
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(
                template.getNamespace(), "structure/" + template.getPath() + ".nbt");
            if (resourceManager.getResource(file).isEmpty()) {
                throw new IllegalArgumentException("Missing structure template " + template
                    + " referenced by cargo container " + container.id());
            }
        }
    }

    private static Map<ResourceLocation, SpecialOrderDefinition> parseSpecialOrders(
        Map<ResourceLocation, JsonElement> source) {
        Map<ResourceLocation, SpecialOrderDefinition> result = new LinkedHashMap<>();
        source.forEach((id, value) -> {
            if (value == null || !value.isJsonObject()) {
                throw new IllegalArgumentException("Special order " + id
                    + " must be a JSON object");
            }
            result.put(id, SpecialOrderDefinition.fromJson(id,
                value.getAsJsonObject()));
        });
        return Map.copyOf(result);
    }

    private static void validateSpecialOrderTemplates(
        ResourceManager resources,
        Map<ResourceLocation, SpecialOrderDefinition> orders) {
        orders.values().forEach(order -> {
            ResourceLocation template = order.shipment().template();
            ResourceLocation file = ResourceLocation.fromNamespaceAndPath(
                template.getNamespace(), "structure/" + template.getPath()
                    + ".nbt");
            if (resources.getResource(file).isEmpty()) {
                throw new IllegalArgumentException("Missing structure template "
                    + template + " referenced by special order " + order.id());
            }
        });
    }

    private static void validateSpecialOrderDestinations(
        Map<ResourceLocation, SpecialOrderDefinition> orders,
        Map<ResourceLocation, cn.or15.cargoverse.trade.TradePointDefinition> tradePoints) {
        orders.values().forEach(order -> order.destination()
            .tradePointDefinitions().forEach(destination -> {
                if (!tradePoints.containsKey(destination)) {
                    throw new IllegalArgumentException(
                        "Unknown destination trade point " + destination
                            + " in special order " + order.id());
                }
            }));
    }

    private static void validateComponents(CargoDataSet data) {
        data.manufacturers().forEach(manufacturer -> {
            manufacturer.displayName().toComponent();
            manufacturer.description().toComponent();
            manufacturer.reputation().levels().forEach(level ->
                level.displayName().toComponent());
        });
    }

    private static void validateSpecialOrderModule(
        cn.or15.cargoverse.trade.TradePointDefinition tradePoint,
        Map<ResourceLocation, SpecialOrderDefinition> orders) {
        var module = tradePoint.specialOrders();
        if (module == null) return;
        module.orders().forEach(entry -> {
            if (!orders.containsKey(entry.order())) {
                throw new IllegalArgumentException("Unknown special order "
                    + entry.order() + " in trade point " + tradePoint.id());
            }
        });
    }
}
