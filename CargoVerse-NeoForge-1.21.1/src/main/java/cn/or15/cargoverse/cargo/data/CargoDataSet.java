package cn.or15.cargoverse.cargo.data;

import cn.or15.cargoverse.cargo.item.ItemCargoIdentity;
import cn.or15.cargoverse.cargo.transport.*;
import com.google.gson.JsonElement;
import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Equipment definitions, transport properties and derived native cargo selectors. No abstract goods registry. */
public final class CargoDataSet {
    private Map<ResourceLocation,cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe> manufacturingRecipes=Map.of();
    private Map<ResourceLocation,cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe> manufacturingByContainer=Map.of();
    public void setManufacturingRecipes(Map<ResourceLocation,JsonElement> definitions) {
        var byId=new LinkedHashMap<ResourceLocation,cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe>();
        var byContainer=new LinkedHashMap<ResourceLocation,cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe>();
        definitions.forEach((id,json)->{
            var recipe=cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.parse(id,json.getAsJsonObject());
            if(!containers.containsKey(recipe.container()))throw new IllegalArgumentException("Unknown manufacturing container "+recipe.container());
            var requirement = recipe.requiredReputation();
            var manufacturer = manufacturers.get(requirement.manufacturer());
            if (manufacturer == null) throw new IllegalArgumentException("Unknown manufacturing reputation manufacturer " + requirement.manufacturer());
            if (manufacturer.reputation().levels().stream().noneMatch(tier -> tier.level() == requirement.level()))
                throw new IllegalArgumentException("Unknown manufacturing reputation level " + requirement.level() + " for " + requirement.manufacturer());
            if (containers.get(recipe.container()).isStarter() && recipe.blueprintCost().amount() != 0)
                throw new IllegalArgumentException("Starter blueprint must be free: " + recipe.container());
            if(byContainer.putIfAbsent(recipe.container(),recipe)!=null)throw new IllegalArgumentException("Duplicate manufacturing recipe for "+recipe.container());
            byId.put(id,recipe);
        });
        manufacturingRecipes=Map.copyOf(byId);manufacturingByContainer=Map.copyOf(byContainer);
    }
    public Optional<cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe> manufacturingRecipe(ResourceLocation id){return Optional.ofNullable(manufacturingRecipes.get(id));}
    public Optional<cn.or15.cargoverse.manufacturing.CargoManufacturingRecipes.Recipe> manufacturingForContainer(ResourceLocation id){return Optional.ofNullable(manufacturingByContainer.get(id));}
    public Set<ResourceLocation> manufacturingRecipeIds(){return manufacturingRecipes.keySet();}
    public static final CargoDataSet EMPTY = new CargoDataSet(Map.of(), Map.of());
    private final Map<ResourceLocation, CargoContainerDefinition> containers;
    private final Map<ResourceLocation, cn.or15.cargoverse.cargo.entity.LivingChamber> livingChambers=new LinkedHashMap<>();
    public Optional<cn.or15.cargoverse.cargo.entity.LivingChamber> livingChamber(ResourceLocation id) { return Optional.ofNullable(livingChambers.get(id)); }
    private final Map<ResourceLocation, ManufacturerDefinition> manufacturers;
    private final Map<ResourceLocation, ItemCargoIdentity> variants = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<OptionKey,ItemCargoOption> optionCache=new java.util.concurrent.ConcurrentHashMap<>();
    private record OptionKey(ItemCargoIdentity identity,ItemTransportSnapshot transport) {}
    private final Map<ResourceLocation, cn.or15.cargoverse.cargo.entity.EntityPropertyDefinition> entityProperties = new LinkedHashMap<>();
    public void setEntityProperties(Map<ResourceLocation, JsonElement> definitions) {
        entityProperties.clear();
        definitions.forEach((file,json) -> {
            var definition=cn.or15.cargoverse.cargo.entity.EntityPropertyDefinition.fromJson(file,json.getAsJsonObject());
            if(!BuiltInRegistries.ENTITY_TYPE.containsKey(definition.entity())) throw new IllegalArgumentException("Unknown entity "+definition.entity());
            var decal=definition.transport().decal();
            if(!BuiltInRegistries.BLOCK.containsKey(decal) || !cn.or15.cargoverse.cargo.CargoDecalMarkerResolver.isDisplayDecal(BuiltInRegistries.BLOCK.get(decal)))
                throw new IllegalArgumentException("Unknown entity decal "+decal);
            if(entityProperties.putIfAbsent(definition.entity(),definition)!=null) throw new IllegalArgumentException("Duplicate entity properties "+definition.entity());
        });
    }
    public Optional<cn.or15.cargoverse.cargo.entity.EntityPropertyDefinition> entityProperties(ResourceLocation entity) { return Optional.ofNullable(entityProperties.get(entity)); }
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
    public cn.or15.cargoverse.cargo.fluid.FluidTransportSnapshot fluidTransport(ResourceLocation fluid) {
        var definition=fluidProperties.get(fluid);
        return definition==null ? cn.or15.cargoverse.cargo.fluid.FluidPropertyDefinition.fallback() : definition.snapshot();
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
        containerJson.forEach((id,json) -> {
            if(json.getAsJsonObject().has("living_chamber")) {
                if(!containers.get(id).allowedCargoClasses().contains(cn.or15.cargoverse.trade.CargoClass.LIVING)) throw new IllegalArgumentException("Nonliving chamber "+id);
                result.livingChambers.put(id,cn.or15.cargoverse.cargo.entity.LivingChamber.fromJson(json.getAsJsonObject().getAsJsonObject("living_chamber"),id.toString()));
            }
        });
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
        var bound = transport.stackSize() > 0 ? transport : transport.withStackSize(identity.restore(registries()).getMaxStackSize());
        return optionCache.computeIfAbsent(new OptionKey(identity,bound),ignored ->
            new ItemCargoOption(identity, identity.restore(registries()).getHoverName().getString(), bound));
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
    public Optional<CargoContainerDefinition> container(ResourceLocation id) { return Optional.ofNullable(containers.get(id)); }
    public Optional<ManufacturerDefinition> manufacturer(ResourceLocation id) { return Optional.ofNullable(manufacturers.get(id)); }
    public Collection<CargoContainerDefinition> containers() { return containers.values(); }
    public Collection<ManufacturerDefinition> manufacturers() { return manufacturers.values(); }
    public Optional<ResolvedEmptyContainerStats> resolveEmptyContainer(ResourceLocation id) {
        return container(id).map(c -> new ResolvedEmptyContainerStats(c.id(),c.manufacturer(),c.capacity(),c.emptyMass()));
    }
    public record ResolvedEmptyContainerStats(ResourceLocation containerId, ResourceLocation manufacturerId, int capacity, double emptyMass) {}
}
