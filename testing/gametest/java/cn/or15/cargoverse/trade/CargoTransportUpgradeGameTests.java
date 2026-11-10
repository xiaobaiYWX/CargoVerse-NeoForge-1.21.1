package cn.or15.cargoverse.trade;
import cn.or15.cargoverse.cargo.item.ItemCargoLoads;

import cn.or15.cargoverse.cargo.*;
import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.cargo.item.*;
import cn.or15.cargoverse.cargo.transport.*;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.box.PackageItem;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.neoforged.neoforge.gametest.*;

/** New loading form, exact restoration and atomic legacy upgrade contracts with real registries. */
@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class CargoTransportUpgradeGameTests {
    private static ResourceLocation id(String value) { return ResourceLocation.parse(value); }
    @GameTest(template="rail_empty",timeoutTicks=100,batch="transport_v2_contract")
    public static void allCurrentContainerTemplatesResolveAgainstActualBlockRegistry(GameTestHelper helper) throws Exception {
        int models = 0;
        var level = helper.getLevel();
        for (var definition : CargoDataReloadListener.INSTANCE.get().containers()) {
            if (!definition.manufacturable()) continue;
            models++;
            var template = definition.template();
            helper.assertTrue(level.getStructureManager().get(template).isPresent(), "Missing template " + template);
            var file = ResourceLocation.fromNamespaceAndPath(template.getNamespace(), "structure/" + template.getPath() + ".nbt");
            try (var input = level.getServer().getResourceManager().getResourceOrThrow(file).open()) {
                var root = NbtIo.readCompressed(input, NbtAccounter.create(32L * 1024 * 1024));
                for (var entry : root.getList("palette", Tag.TAG_COMPOUND)) {
                    var state = (CompoundTag) entry;
                    var blockId = id(state.getString("Name"));
                    var registry = net.minecraft.core.registries.BuiltInRegistries.BLOCK;
                    helper.assertTrue(registry.containsKey(blockId), template + " unknown block " + blockId);
                    var block = registry.get(blockId);
                    var properties = state.getCompound("Properties");
                    for (String key : properties.getAllKeys()) {
                        var property = block.getStateDefinition().getProperty(key);
                        helper.assertTrue(property != null && property.getValue(properties.getString(key)).isPresent(),
                            template + " invalid state " + blockId + " " + key + "=" + properties.getString(key));
                    }
                }
            }
        }
        helper.assertTrue(models == 62, "Expected 45 ordinary solid + 8 starter + 6 liquid + 3 living current models, found " + models);
        helper.succeed();
    }
    private static CargoContainerInstance legacy(String definition) {
        var box = new CargoContainerSnapshot("Legacy", "", "legacy:template", "cargoverse:aui", "S",
            9, 200, 999, List.of("construction_material"), List.of(), "cargoverse:void_byte", 123);
        return new CargoContainerInstance(991, UUID.randomUUID(), "preserve-instance", definition,
            box, CargoLoad.EMPTY, null, "active", "", 1, 0, BlockPos.ZERO, true);
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="transport_v2_contract")
    public static void legacyPreviewIsPureAndOnlySuccessfulLoadingUpgradesEquipment(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var source = legacy("cargoverse:aui/atlas_sd_s");
        var definition = data.container(id(source.containerDefinitionId())).orElseThrow();
        var glass = data.good(id("minecraft:glass")).orElseThrow();
        helper.assertTrue(CargoLoadingRules.loadingReason(source, glass.id().toString()) == null, "Legacy empty box could not prepare");
        helper.assertTrue(source.container().emptyMass() == 999 && source.container().capacity() == 200,
            "Preview mutated original equipment");
        var upgraded = CargoLoadAssembler.append(helper.getLevel(), source, definition, glass, 10, "cargoverse:void_byte", 3, 0);
        helper.assertTrue(upgraded.container().emptyMass() == definition.emptyMass()
            && upgraded.container().capacity() == definition.capacity() && ItemCargoLoads.require(upgraded.load()).transport().schemaVersion() == 3,
            "Successful load did not atomically adopt new equipment/rules");
        helper.assertTrue(upgraded.containerId() == source.containerId() && upgraded.ownerId().equals(source.ownerId())
            && upgraded.instanceId().equals(source.instanceId()) && upgraded.starterContainer()
            && upgraded.container().purchasePrice() == 123
            && upgraded.containerDefinitionId().equals(source.containerDefinitionId()), "Upgrade changed asset identity");
        var payload = new ItemCargoPayload(glass.identity(), 10);
        var oldRules = new ItemTransportProfile(id("legacy:glass"), CargoClass.CONSTRUCTION_MATERIAL, 7, null, List.of()).snapshot().withStackSize(1);
        var oldLoad = source.withLoad(new CargoLoad(ItemCargoLoad.load(payload, oldRules, source.container(), 0),
            new CompoundTag(), 3, "active", "", 0));
        helper.assertTrue(CargoLoadingRules.loadingReason(oldLoad, glass.id().toString()).equals("legacy_cargo"),
            "Historical load accepted new cargo");
        var ledger = new CargoContainerSavedData();
        ledger.put(oldLoad);
        var registries = helper.getLevel().registryAccess();
        var restored = CargoContainerSavedData.load(ledger.save(new CompoundTag(), registries), registries).get(oldLoad.containerId());
        helper.assertTrue(restored.load().cargoMass() == 70 && restored.container().emptyMass() == 999,
            "Historical mass was recomputed");
        var empty = restored.withLoad(CargoLoadMutation.remove(restored.load(), 10));
        helper.assertTrue(!empty.hasCargo() && CargoLoadingRules.loadingReason(empty, glass.id().toString()) == null,
            "Unloaded historical equipment could not upgrade");
        var missing = legacy("cargoverse:hec/reclaimer_sd_m");
        helper.assertTrue(CargoLoadingRules.loadingReason(missing, glass.id().toString()).equals("legacy_container")
            && CargoEquipmentUpgrade.forLoading(missing).equals(missing), "Unavailable legacy model was silently remapped");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="transport_v2_contract")
    public static void siloPreservesIntrinsicPropertiesInsteadOfRemovingRiskIds(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var definition = data.container(id("cargoverse:dmc/silo_sd_l")).orElseThrow();
        // Gunpowder now has active humidity requirements, so loading needs a real observed location.
        var source = legacy(definition.id().toString()).withPhysical(new CargoPhysicalState(
            helper.getLevel().dimension().location().toString(), "", "", 0,
            definition.template().toString(), helper.absolutePos(new BlockPos(1, 1, 1)), 1, 1, 1, 1));
        var powder = data.good(id("minecraft:gunpowder")).orElseThrow();
        helper.assertTrue(powder.cargoClass() == CargoClass.SOLID, "Gunpowder not independent solid");
        var loaded = CargoLoadAssembler.append(helper.getLevel(), source, definition, powder, 10, "cargoverse:void_byte", 0, 0);
        helper.assertTrue(loaded.load().units() == 10 && !loaded.load().content().transport().affixIdsRaw().contains("flammable")
            && loaded.load().content().transport().equals(powder.transport()), "Container rewrote intrinsic transport properties");
        var atlas = legacy("cargoverse:aui/atlas_sd_s");
        helper.assertTrue(CargoLoadingRules.loadingReason(atlas,powder.id().toString()) == null,
            "Independent-solid container rejected gunpowder despite matching form");
        helper.assertTrue(source.container().emptyMass() == 999, "Rejected/test load mutated caller");
        helper.succeed();
    }
    @GameTest(template="rail_empty",timeoutTicks=25,batch="transport_v2_contract")
    public static void reviewedEmptyStoragePairsAndComponentsRemainLossless(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var registries = helper.getLevel().registryAccess();
        for (var element : manifest().getAsJsonArray("items")) {
            var stack = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id(element.getAsString())));
            ItemCargoAdmission.requirePackable(stack, ItemAdmissionPolicy.EMPTY_STORAGE);
        }
        var box = new ItemStack(Items.CHEST, 3);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        rejected(helper,box,"contained_items");
        var hive = new ItemStack(Items.BEEHIVE);
        var bees = new ListTag(); bees.add(new CompoundTag());
        var hiveData = new CompoundTag(); hiveData.put("Bees",bees);
        hive.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(hiveData));
        rejected(helper,hive,"contained_creatures");
        var pack = PackageItem.containing(List.of(new ItemStack(Items.IRON_INGOT)));
        rejected(helper,pack,"contained_items");
        var tank = new ItemStack(AllBlocks.FLUID_TANK.get());
        var tankData = new CompoundTag(); tankData.put("TankContent",new CompoundTag());
        tank.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tankData));
        ItemCargoAdmission.requirePackable(tank,ItemAdmissionPolicy.EMPTY_STORAGE);
        tankData.getCompound("TankContent").putString("id","minecraft:water");
        tankData.getCompound("TankContent").putInt("amount",1000);
        tank.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(tankData));
        rejected(helper,tank,"contained_fluid");
        var unknown = new ItemStack(AllBlocks.ITEM_VAULT.get());
        var privateData = new CompoundTag(); privateData.putInt("unknownInventory",0);
        unknown.set(DataComponents.BLOCK_ENTITY_DATA,CustomData.of(privateData));
        rejected(helper,unknown,"unverifiable_storage");
        for (var item : List.of(Items.POTION,Items.SPLASH_POTION,Items.LINGERING_POTION,Items.GLASS_BOTTLE)) {
            var stack = new ItemStack(item);
            ItemCargoAdmission.requirePackable(stack,data.rules().resolve(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)).admissionPolicy());
            var identity = ItemCargoIdentity.capture(stack,registries);
            helper.assertTrue(ItemStack.isSameItemSameComponents(stack,identity.restore(registries)),"Potion/bottle components changed");
        }
        for (var item : List.of(Items.WATER_BUCKET,Items.COD_BUCKET,Items.ENDER_CHEST,Items.COMMAND_BLOCK)) {
            var stack = new ItemStack(item,1);
            try {
                ItemCargoAdmission.requirePackable(stack,data.rules().resolve(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item)).admissionPolicy());
                helper.fail("Blocked default item was admitted: "+item);
            } catch (ItemCargoAdmissionException expected) {
                helper.assertTrue(stack.getCount()==1,"Failed admission consumed input");
            }
        }
        helper.assertTrue(box.getCount()==3,"Nested content rejection consumed input");
        helper.succeed();
    }
    private static com.google.gson.JsonObject manifest() {
        try (var input = CargoTransportUpgradeGameTests.class.getResourceAsStream("/data/cargoverse/item_storage_adapters.json")) {
            return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(input,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException error) { throw new IllegalStateException(error); }
    }
    private static void rejected(GameTestHelper helper, ItemStack stack, String reason) {
        try { ItemCargoAdmission.requirePackable(stack,ItemAdmissionPolicy.EMPTY_STORAGE); helper.fail("Nonempty/unknown storage accepted"); }
        catch (ItemCargoAdmissionException expected) { helper.assertTrue(expected.reason().equals(reason),"Wrong admission reason: "+expected.reason()); }
    }
    private CargoTransportUpgradeGameTests() {}
}
