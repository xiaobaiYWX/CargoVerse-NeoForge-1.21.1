package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.currency.CurrencyDefinitionReloadListener;
import cn.or15.cargoverse.trade.TradePointDefinitionReloadListener;
import cn.or15.cargoverse.trade.production.ProductionLinePools;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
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

/** Atomically loads cargo data, production pools and trade points with validated cross-references. */
public final class CargoDataReloadListener extends SimplePreparableReloadListener<CargoDataReloadListener.Definitions> {
    public static final CargoDataReloadListener INSTANCE = new CargoDataReloadListener();

    private static final String GOOD_DIRECTORY = "cargo_goods";
    private static final String CONTAINER_DIRECTORY = "cargo_containers";
    private static final String MANUFACTURER_DIRECTORY = "manufacturers";
    private static final String CURRENCY_GROUP_DIRECTORY = "currency_groups";

    private volatile Definitions definitions = new Definitions(CargoDataSet.EMPTY, ProductionLinePools.EMPTY, Map.of());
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
                loadDirectory(resourceManager, MANUFACTURER_DIRECTORY),
                CurrencyDefinitionReloadListener.parseDefinitions(
                    loadDirectory(resourceManager, CURRENCY_GROUP_DIRECTORY), false).keySet()
            );
            validateComponents(prepared);
            validateTemplates(resourceManager, prepared);
            // Validate dependants during preparation, before publishing a replacement goods registry.
            ProductionLinePools pools = ProductionLinePools.fromJson(loadDirectory(resourceManager,
                cn.or15.cargoverse.trade.production.ProductionLinePoolDefinition.DIRECTORY), prepared);
            var tradePoints = TradePointDefinitionReloadListener.parseDefinitions(loadDirectory(resourceManager,
                cn.or15.cargoverse.trade.TradePointDefinition.DIRECTORY), pools);
            loadDirectory(resourceManager, "shop_definitions").forEach((id, json) ->
                cn.or15.cargoverse.shop.ShopDefinition.fromJson(id, json.getAsJsonObject()).validateGoods(prepared));
            return new Definitions(prepared, pools, tradePoints);
        } finally {
            profiler.pop();
        }
    }

    @Override
    protected void apply(Definitions prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.definitions = prepared;
        this.revision++;
        CargoVerseMod.LOGGER.info("[CargoVerse] Loaded {} cargo goods, {} cargo containers, {} manufacturers, {} production line pools and {} trade points",
            prepared.cargo().goods().size(), prepared.cargo().containers().size(), prepared.cargo().manufacturers().size(),
            prepared.productionLinePools().all().size(), prepared.tradePoints().size());
    }

    public CargoDataSet get() {
        return this.definitions.cargo();
    }

    public ProductionLinePools productionLinePools() { return this.definitions.productionLinePools(); }

    /** Capture once when using interdependent registries to avoid crossing a reload boundary. */
    public Definitions snapshot() { return this.definitions; }

    public record Definitions(CargoDataSet cargo, ProductionLinePools productionLinePools,
        Map<ResourceLocation, cn.or15.cargoverse.trade.TradePointDefinition> tradePoints) {
        public Definitions { tradePoints = Map.copyOf(tradePoints); }
    }

    public long revision() {
        return this.revision;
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

    private static void validateComponents(CargoDataSet data) {
        data.manufacturers().forEach(manufacturer -> {
            manufacturer.displayName().toComponent();
            manufacturer.description().toComponent();
        });
    }
}
