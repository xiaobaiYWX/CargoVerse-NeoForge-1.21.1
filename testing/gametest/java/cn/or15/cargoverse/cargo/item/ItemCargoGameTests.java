package cn.or15.cargoverse.cargo.item;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import cn.or15.cargoverse.cargo.CargoContainerSnapshot;
import cn.or15.cargoverse.cargo.transport.ItemTransportProfile;
import com.google.gson.JsonParser;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry-backed contracts: real components, strict codecs and nested content rejection. */
@GameTestHolder("cargoverse_transport")
@PrefixGameTestTemplate(false)
public final class ItemCargoGameTests {
    private ItemCargoGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "item_cargo_contract")
    public static void exactComponentsSurvivePackingAndOutput(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack original = new ItemStack(Items.DIAMOND_SWORD);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Cargo blade"));
        original.set(DataComponents.DAMAGE, 17);
        var enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(registries.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS), 3);
        original.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        var captured = ItemCargoPayload.capture(original, registries);
        var payload = new ItemCargoPayload(captured.identity(), 100);
        var decoded = ItemCargoPayloadCodec.decode(ItemCargoPayloadCodec.encode(payload), registries);
        helper.assertTrue(decoded instanceof ItemCargoPayloadCodec.Resolved,
            "Valid registered item did not decode");
        var restored = ((ItemCargoPayloadCodec.Resolved)decoded).payload();
        helper.assertTrue(ItemStack.isSameItemSameComponents(original, restored.outputStack(registries, 100)),
            "Packing changed name, damage or another component");
        helper.assertTrue(restored.outputStack(registries, 100).getCount() == 1,
            "Nonstackable output exceeded its native stack size");
        original.set(DataComponents.DAMAGE, 99);
        helper.assertTrue(captured.identity().restore(registries).getDamageValue() == 17,
            "Identity retained a mutable reference to the source stack");
        var ingots = new ItemCargoPayload(ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT), registries), 5_000);
        helper.assertTrue(ingots.outputStack(registries, 5_000).getCount() == 64,
            "Output ignored legal maximum stack size");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "item_cargo_contract")
    public static void unknownItemsAndComponentsAreQuarantinedWithoutDataLoss(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (boolean missingItem : new boolean[]{true, false}) {
            CompoundTag components = new CompoundTag();
            if (!missingItem) components.putString("missing:component", "keep exactly");
            var payload = new ItemCargoPayload(new ItemCargoIdentity(ResourceLocation.parse(
                missingItem ? "missing:item" : "minecraft:iron_ingot"), components), 123);
            CompoundTag raw = ItemCargoPayloadCodec.encode(payload);
            var result = ItemCargoPayloadCodec.decode(raw, registries);
            helper.assertTrue(result instanceof ItemCargoPayloadCodec.Quarantined,
                "Unknown content silently resolved or became empty");
            var quarantined = (ItemCargoPayloadCodec.Quarantined)result;
            helper.assertTrue(raw.equals(quarantined.preservedData()), "Quarantine lost original payload");
            var copy = quarantined.preservedData(); copy.putInt("Count", 1);
            helper.assertTrue(quarantined.preservedData().getInt("Count") == 123,
                "Quarantine exposed mutable data");
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "item_cargo_contract")
    public static void nestedContentsAreRejectedButEmptyContainersRemainPackable(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack box = new ItemStack(Items.SHULKER_BOX);
        ItemCargoIdentity.capture(box, registries);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIAMOND))));
        requireRejection(helper, box);
        ItemStack bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(new ItemStack(Items.DIAMOND))));
        requireRejection(helper, bundle);
        helper.succeed();
    }

    private static void requireRejection(GameTestHelper helper, ItemStack stack) {
        boolean rejected = false;
        try { ItemCargoAdmission.requirePackable(stack); }
        catch (IllegalArgumentException expected) { rejected = true; }
        helper.assertTrue(rejected, "Nonempty nested contents were accepted");
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "item_cargo_contract")
    public static void frozenLoadAndProtectionSurviveSaveReload(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        var payload = new ItemCargoPayload(ItemCargoIdentity.capture(new ItemStack(Items.IRON_INGOT), registries), 100);
        var rules = ItemTransportProfile.fromSnapshot(ResourceLocation.parse("test:metal"), JsonParser.parseString("""
            {"schema_version":3,"cargo_class":"solid","unit_mass":2,"admission_policy":"standard",
             "decal":"cargoverse:decal_none","transport":{},
             "transport_requirements":[{"id":"cargoverse:time_limit","protection_ticks":100,
              "loss_interval_ticks":20,"loss_count":10}]}
            """).getAsJsonObject()).snapshot();
        var container = new CargoContainerSnapshot("Test", "", "test:box", "", "S", 1, 100, 5,
            List.of("solid"), List.of(), "", 0);
        var load = ItemCargoLoad.load(payload, rules, container, 0);
        var raw = ItemCargoLoadCodec.encode(load);
        var decoded = ItemCargoLoadCodec.decode(raw, registries);
        helper.assertTrue(decoded instanceof ItemCargoLoadCodec.Resolved, "Frozen item load could not be restored");
        var restored = ((ItemCargoLoadCodec.Resolved)decoded).load();
        helper.assertTrue(restored.payload().equals(load.payload()) && restored.transport().equals(load.transport()) && restored.session().equals(load.session().paused()), "Reload changed item, mass rules or settled clock");
        helper.assertTrue(restored.payload().count() == 100,
            "Reload or a read invented elapsed-time loss");
        raw.getCompound("Payload").putString("Item", "missing:original_item");
        var unresolved = ItemCargoLoadCodec.decode(raw, registries);
        helper.assertTrue(unresolved instanceof ItemCargoLoadCodec.Quarantined,
            "Unknown loaded item was discarded or replaced");
        helper.assertTrue(((ItemCargoLoadCodec.Quarantined)unresolved).preservedData().equals(raw),
            "Quarantine did not retain the frozen transport rules and clock");
        helper.succeed();
    }
}
