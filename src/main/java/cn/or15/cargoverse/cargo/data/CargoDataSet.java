package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.transport.*;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonElement;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Equipment definitions, transport properties and derived native cargo selectors. No abstract goods registry. */
public final class CargoDataSet {
    public static final CargoDataSet EMPTY = new CargoDataSet(Map.of(), Map.of());
    private final Map<ResourceLocation, CargoContainerDefinition> containers;
    private final Map<ResourceLocation, ManufacturerDefinition> manufacturers;
    private final Map<ResourceLocation, ItemCargoIdentity> variants = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<OptionKey,ItemCargoOption> optionCache=new java.util.concurrent.ConcurrentHashMap<>();
    private record OptionKey(ItemCargoIdentity identity,ItemTransportSnapshot transport) {}
    private final Map<ResourceLocation, cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition> fluidProperties = new LinkedHashMap<>();
    private final Map<ResourceLocation, cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity> fluidVariants = new java.util.concurrent.ConcurrentHashMap<>();
    public void setFluidProperties(Map<ResourceLocation, JsonElement> definitions) {
        fluidProperties.clear();
        definitions.forEach((id,json) -> {
            var definition = cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition.fromJson(id,json.getAsJsonObject());
            if (!BuiltInRegistries.FLUID.containsKey(definition.fluid())) throw new IllegalArgumentException("Unknown fluid " + definition.fluid());
            var decal=definition.snapshot().decal();
            if(!BuiltInRegistries.BLOCK.containsKey(decal) || !cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.isDisplayDecal(BuiltInRegistries.BLOCK.get(decal)))
                throw new IllegalArgumentException("Unknown fluid decal " + decal);
            if (fluidProperties.putIfAbsent(definition.fluid(), definition) != null) throw new IllegalArgumentException("Duplicate fluid properties");
        });
    }
    public cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity registerFluid(cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity identity) {
        var previous = fluidVariants.putIfAbsent(identity.key(),identity);
        if (previous != null && !previous.equals(identity)) throw new IllegalArgumentException("Fluid selector collision");
        return identity;
    }
    public java.util.Optional<cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity> fluid(ResourceLocation key) {
        if(key==null || cn.or15.cargoverse.cargo.content.CargoSelectors.kind(key.toString()) != cn.or15.cargoverse.cargo.content.CargoKind.LIQUID) return Optional.empty();
        var known=fluidVariants.get(key); if(known!=null) return Optional.of(known);
        if(key.getPath().contains("/variant/")) return Optional.empty();
        var id=cn.or15.cargoverse.cargo.content.CargoSelectors.fluidId(key.toString());
        if(!BuiltInRegistries.FLUID.containsKey(id) || id.toString().equals("minecraft:empty")) return Optional.empty();
        try {
            var identity=cn.or15.cargoverse.cargo.fluid.FluidCargoIdentity.capture(new net.neoforged.neoforge.fluids.FluidStack(BuiltInRegistries.FLUID.get(id),1),registries());
            return Optional.of(registerFluid(identity));
        } catch(RuntimeException unsupported) { return Optional.empty(); }
    }
    public cn.or15.cargoverse.cargo.fluid.FluidTransportSnapshot fluidTransport(ResourceLocation fluid, CargoContainerDefinition container) {
        var definition=fluidProperties.get(fluid);
        var base=definition==null ? cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition.fallback() : definition.snapshot();
        if(container==null) return base;
        var specs=new LinkedHashMap<ResourceLocation,CargoAffixSpec>();
        base.rules().requirements().forEach(e -> {var spec=CargoAffixSpec.fromJson(e.getAsJsonObject(),"fluid"); specs.put(spec.id(),spec);});
        container.specialDesigns().forEach(specs::remove);
        container.designDefects().forEach(spec -> specs.put(spec.id(),spec));
        return new cn.or15.cargoverse.cargo.fluid.FluidTransportSnapshot(new ItemTransportProfile(base.rules().profileId(),CargoClass.LIQUID,
            base.massPerBucket(),List.copyOf(specs.values()),3,ItemAdmissionPolicy.STANDARD,base.decal()).snapshot());
    }
    private List<ItemPropertyDefinition> properties = List.of();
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
    public void setItemProperties(Map<ResourceLocation, JsonElement> definitions) {
        properties = definitions.entrySet().stream().map(e -> ItemPropertyDefinition.fromJson(e.getKey(), e.getValue().getAsJsonObject())).toList();
        rules = null;
        defaultOptions = null;
        optionCache.clear();
    }
    public synchronized void refreshItemProperties() {
        var registered = Set.copyOf(BuiltInRegistries.ITEM.keySet());
        var replacement = ItemTransportRules.compile(properties, registered, id ->
            BuiltInRegistries.BLOCK.containsKey(id)
                && cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.isDisplayDecal(BuiltInRegistries.BLOCK.get(id)));
        rules = replacement;
        defaultOptions=null;
        optionCache.clear();
    }
    public ItemTransportRules rules() {
        if (rules == null) refreshItemProperties();
        return rules;
    }
    public HolderLookup.Provider registries() {
        var server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return server == null ? HolderLookup.Provider.create(java.util.stream.Stream.of(BuiltInRegistries.ITEM.asLookup(),BuiltInRegistries.FLUID.asLookup()))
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
        return new ItemTransportProfile(base.profileId(),base.cargoClass(),base.unitMass(),
            List.copyOf(requirements.values()),base.schemaVersion(),base.admissionPolicy(),base.decal()).snapshot();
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
