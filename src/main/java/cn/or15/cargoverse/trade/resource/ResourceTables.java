package cn.or15.cargoverse.trade.resource;
import com.google.gson.JsonElement;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
/** Station-local exact-item quotes; empty bundled tables do not disable custom quotations. */
public final class ResourceTables {
    public static final int MAX_TABLES=4096;
    public static final ResourceTables EMPTY=new ResourceTables(Map.of());
    private final Map<ResourceLocation,ResourceTableDefinition> definitions;
    private ResourceTables(Map<ResourceLocation,ResourceTableDefinition> definitions) { this.definitions=Map.copyOf(definitions); }
    public static ResourceTables fromJson(Map<ResourceLocation,JsonElement> source) {
        if(source.size()>MAX_TABLES) throw new IllegalArgumentException("Too many cargo market tables");
        var definitions=new LinkedHashMap<ResourceLocation,ResourceTableDefinition>();
        source.forEach((id,json) -> definitions.put(id,ResourceTableDefinition.fromJson(id,json.getAsJsonObject())));
        return new ResourceTables(definitions);
    }
    public Collection<ResourceTableDefinition> all() { return definitions.values(); }
    public static ResourceTables fromJson(Map<ResourceLocation,JsonElement> source,
                                          cn.or15.cargoverse.cargo.data.CargoDataSet cargo) {
        var parsed = fromJson(source);
        var validated = new LinkedHashMap<ResourceLocation, ResourceTableDefinition>();
        parsed.all().forEach(table -> validated.put(table.id(), table.mapItems(identity -> {
            var canonical = cn.or15.cargoverse.cargo.item.ItemCargoIdentity.capture(
                identity.restore(cargo.registries()), cargo.registries());
            cargo.registerIdentity(canonical);
            return canonical;
        })));
        return new ResourceTables(validated);
    }
    public Optional<ResourceTableDefinition> get(ResourceLocation id) { return Optional.ofNullable(definitions.get(id)); }
    public Optional<TradePointResourceCatalog> resolve(ResourceLocation id) {
        return get(id).map(ResourceTableDefinition::catalog);
    }
}
