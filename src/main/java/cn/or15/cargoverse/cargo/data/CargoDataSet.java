package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonElement;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;

/** Equipment definitions and a derived real-item selection index. No abstract content registry. */
public final class CargoDataSet {
    public static final CargoDataSet EMPTY = new CargoDataSet(Map.of(), Map.of());
    private final Map<ResourceLocation, CargoContainerDefinition> containers;
    private final Map<ResourceLocation, ManufacturerDefinition> manufacturers;
    private final Map<ResourceLocation, ItemCargoIdentity> variants = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<OptionKey,ItemCargoOption> optionCache=new java.util.concurrent.ConcurrentHashMap<>();
    private record OptionKey(ItemCargoIdentity identity,ItemTransportSnapshot transport) {}
    private List<ItemTransportProfile> profiles = List.of(new ItemTransportProfile(
        ResourceLocation.parse("cargoverse:default"), CargoClass.GENERAL_SUPPLIES, 0.001, null, List.of()));
    private volatile ItemTransportRules rules;
    private volatile List<ItemCargoOption> defaultOptions;
    private CargoDataSet(Map<ResourceLocation, CargoContainerDefinition> containers,
                         Map<ResourceLocation, ManufacturerDefinition> manufacturers) {
        this.containers = Map.copyOf(containers);
        this.manufacturers = Map.copyOf(manufacturers);
    }
    public static CargoDataSet fromJson(Map<ResourceLocation, JsonElement> containerJson,
                                        Map<ResourceLocation, JsonElement> manufacturerJson) {
        var containers = new LinkedHashMap<ResourceLocation, CargoContainerDefinition>();
        containerJson.forEach((id,json) -> containers.put(id, CargoContainerDefinition.fromJson(id,json.getAsJsonObject())));
        var manufacturers = new LinkedHashMap<ResourceLocation, ManufacturerDefinition>();
        manufacturerJson.forEach((id,json) -> manufacturers.put(id, ManufacturerDefinition.fromJson(id,json.getAsJsonObject())));
        var result = new CargoDataSet(containers, manufacturers);
        Set<String> codes = new HashSet<>();
        manufacturers.values().forEach(manufacturer -> {
            if (!codes.add(manufacturer.code())) throw new IllegalArgumentException("Duplicate manufacturer code");
            if (manufacturer.starterContainer() != null) {
                var starter = containers.get(manufacturer.starterContainer());
                if (starter == null || !starter.manufacturer().equals(manufacturer.id()))
                    throw new IllegalArgumentException("Invalid starter container " + manufacturer.id());
            }
        });
        containers.values().forEach(container -> {
            if (!manufacturers.containsKey(container.manufacturer())) throw new IllegalArgumentException("Unknown manufacturer");
            if (!container.tradeCurrency().toString().equals("cargoverse:void_byte"))
                throw new IllegalArgumentException("Unsupported container currency");
        });
        return result;
    }
    public void setProfiles(Map<ResourceLocation, JsonElement> definitions) {
        if (definitions.isEmpty()) throw new IllegalArgumentException("Item transport default profile is required");
        profiles = definitions.entrySet().stream().map(e -> ItemTransportProfile.fromJson(e.getKey(), e.getValue().getAsJsonObject())).toList();
        rules = null;
    }
    public synchronized void refreshTags() {
        var registered = Set.copyOf(BuiltInRegistries.ITEM.keySet());
        var replacement = ItemTransportRules.compile(profiles, registered, id ->
            BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, id))
                .map(tag -> tag.stream().map(holder -> BuiltInRegistries.ITEM.getKey(holder.value()))
                    .collect(java.util.stream.Collectors.toSet())).orElse(Set.of()));
        rules = replacement;
        defaultOptions=null;
        optionCache.clear();
    }
    public ItemTransportRules rules() {
        if (rules == null) refreshTags();
        return rules;
    }
    public HolderLookup.Provider registries() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? HolderLookup.Provider.create(java.util.stream.Stream.of(BuiltInRegistries.ITEM.asLookup()))
            : server.registryAccess();
    }
    public Optional<ItemCargoOption> good(ResourceLocation key) {
        if (key == null) return Optional.empty();
        var identity = variants.get(key);
        if (identity == null) {
            if (!BuiltInRegistries.ITEM.containsKey(key) || key.toString().equals("minecraft:air")) return Optional.empty();
            try { identity = ItemCargoIdentity.capture(new ItemStack(BuiltInRegistries.ITEM.get(key)), registries()); }
            catch (RuntimeException error) { return Optional.empty(); }
        }
        return Optional.of(option(identity, rules().resolve(identity.itemId())));
    }
    public ItemCargoOption option(ItemCargoIdentity identity, ItemTransportSnapshot transport) {
        registerIdentity(identity);
        return optionCache.computeIfAbsent(new OptionKey(identity,transport),ignored ->
            new ItemCargoOption(identity, identity.restore(registries()).getHoverName().getString(), transport));
    }
    /** Quote validation registers exact identities before the new item tags are bound. */
    public void registerIdentity(ItemCargoIdentity identity) {
        ItemCargoIdentity previous = variants.putIfAbsent(identity.key(), identity);
        if (previous != null && !previous.equals(identity)) throw new IllegalStateException("Item selector collision");
    }
    public Collection<ItemCargoOption> goods() {
        var cached=defaultOptions;
        if(cached==null) defaultOptions=cached=BuiltInRegistries.ITEM.keySet().stream().map(this::good).flatMap(Optional::stream).toList();
        return cached;
    }
    public List<ItemCargoOption> knownVariants() {
        return variants.values().stream().filter(identity -> !identity.components().isEmpty())
            .map(identity -> option(identity,rules().resolve(identity.itemId()))).toList();
    }
    public ItemTransportSnapshot transportFor(ResourceLocation item, CargoContainerDefinition container) {
        var base = rules().resolve(item);
        Map<ResourceLocation, CargoAffixSpec> requirements = new LinkedHashMap<>();
        base.requirements().forEach(element -> {
            var json=element.getAsJsonObject().deepCopy();
            var spec=CargoAffixSpec.fromJson(json,"item profile");
            requirements.put(spec.id(),spec);
        });
        container.specialDesigns().forEach(requirements::remove);
        container.designDefects().forEach(spec -> requirements.put(spec.id(),spec));
        return new ItemTransportProfile(base.profileId(),base.cargoClass(),base.unitMass(),null,
            List.copyOf(requirements.values())).snapshot();
    }
    public Optional<CargoContainerDefinition> container(ResourceLocation id) { return Optional.ofNullable(containers.get(id)); }
    public Optional<ManufacturerDefinition> manufacturer(ResourceLocation id) { return Optional.ofNullable(manufacturers.get(id)); }
    public Collection<CargoContainerDefinition> containers() { return containers.values(); }
    public Collection<ManufacturerDefinition> manufacturers() { return manufacturers.values(); }
    public Optional<ResolvedEmptyContainerStats> resolveEmptyContainer(ResourceLocation id) {
        return container(id).map(c -> new ResolvedEmptyContainerStats(c.id(),c.manufacturer(),c.capacity(),c.emptyMass()));
    }
    public record ResolvedEmptyContainerStats(ResourceLocation containerId, ResourceLocation manufacturerId, int capacity, double emptyMass) {}
}
