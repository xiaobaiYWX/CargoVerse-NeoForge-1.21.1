package cn.or15.cargoverse.cargo.item;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.HashMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/** Explicit reviewed empty-state adapter allowlist; item properties cannot grant an unimplemented adapter. */
public final class ItemStorageAdapters {
    private static final Map<String,String> GATES = load();
    private static Map<String,String> load() {
        try (var input=ItemStorageAdapters.class.getResourceAsStream("/data/cargoverse/item_storage_adapters.json")) {
            if(input==null) throw new IllegalStateException("Missing admission registry");
            var map=new HashMap<String,String>();
            for(var element:JsonParser.parseReader(new InputStreamReader(input,StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("items")) {
                if (map.putIfAbsent(element.getAsString(),"A1") != null)
                    throw new IllegalStateException("Duplicate storage adapter ID " + element);
            }
            return Map.copyOf(map);
        } catch(java.io.IOException e) { throw new IllegalStateException("Admission registry unreadable",e); }
    }
    public static void requireEmpty(ItemStack stack) {
        String id=BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        if(!"A1".equals(GATES.get(id))) throw new ItemCargoAdmissionException("unverifiable_storage");
        var bees=stack.get(DataComponents.BEES);
        if(bees!=null&&!bees.isEmpty()) throw new ItemCargoAdmissionException("contained_creatures");
        var custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom != null && !custom.copyTag().isEmpty())
            throw new ItemCargoAdmissionException("unverifiable_storage");
        var data=stack.get(DataComponents.BLOCK_ENTITY_DATA);
        if(data!=null) {
            var tag=data.copyTag();
            if(!tag.getList("Bees",10).isEmpty()) throw new ItemCargoAdmissionException("contained_creatures");
            for (String field : new String[]{"Items", "items", "Bees"}) {
                if (!tag.contains(field)) continue;
                if (!(tag.get(field) instanceof net.minecraft.nbt.ListTag list)
                    || !list.isEmpty() && list.getElementType() != 10)
                    throw new ItemCargoAdmissionException("unverifiable_storage");
            }
            for (String field : new String[]{"RecordItem", "Book", "item"})
                if (tag.contains(field) && !tag.contains(field, 10))
                    throw new ItemCargoAdmissionException("unverifiable_storage");
            // Unknown private storage data cannot be declared empty just because no capability is exposed.
            var allowed=java.util.Set.of("id","Items","items","Bees","LootTable","LootTableSeed","RecordItem","Book","item",
                "TankContent","Inventory","Controller","LastKnownPos","Size","Length","Height","Luminosity",
                "CustomName","Lock","BurnTime","CookTime","CookTimeTotal","RecipesUsed","TransferCooldown",
                "BrewTime","Fuel","FlowerPos","disabled_slots","triggered","crafting_ticks_remaining",
                "last_interacted_slot","sherds");
            if(!allowed.containsAll(tag.getAllKeys())) throw new ItemCargoAdmissionException("unverifiable_storage");
            if (tag.contains("LootTable")) throw new ItemCargoAdmissionException("deferred_contents");
            if (tag.contains("TankContent")) {
                if (!tag.contains("TankContent", 10)) throw new ItemCargoAdmissionException("unverifiable_storage");
                // NeoForge 1.21 empty FluidStack serializes as an empty compound. Reject unknown nonempty forms.
                if (!tag.getCompound("TankContent").isEmpty()) throw new ItemCargoAdmissionException("contained_fluid");
            }
            if (tag.contains("Inventory")) {
                if (!tag.contains("Inventory", 10)) throw new ItemCargoAdmissionException("unverifiable_storage");
                var inventory=tag.getCompound("Inventory");
                if (!java.util.Set.of("Size","Items").containsAll(inventory.getAllKeys())
                    || inventory.contains("Items") && !inventory.contains("Items",9))
                    throw new ItemCargoAdmissionException("unverifiable_storage");
                if (inventory.contains("Size") && (!inventory.contains("Size", 3)
                    || inventory.getInt("Size") < 0 || inventory.getInt("Size") > 1024))
                    throw new ItemCargoAdmissionException("unverifiable_storage");
                if (inventory.get("Items") instanceof net.minecraft.nbt.ListTag list
                    && !list.isEmpty() && list.getElementType() != 10)
                    throw new ItemCargoAdmissionException("unverifiable_storage");
                if (!inventory.getList("Items",10).isEmpty()) throw new ItemCargoAdmissionException("contained_items");
            }
        }
        if(stack.getItem() instanceof com.simibubi.create.content.logistics.box.PackageItem) {
            if (stack.getOrDefault(com.simibubi.create.AllDataComponents.PACKAGE_CONTENTS,
                net.minecraft.world.item.component.ItemContainerContents.EMPTY).nonEmptyItems().iterator().hasNext())
                throw new ItemCargoAdmissionException("contained_items");
            var contents=com.simibubi.create.content.logistics.box.PackageItem.getContents(stack);
            for(int slot=0;slot<contents.getSlots();slot++)if(!contents.getStackInSlot(slot).isEmpty())
                throw new ItemCargoAdmissionException("contained_items");
        } else if(!id.startsWith("minecraft:") && !id.equals("create:item_vault") && !id.equals("create:fluid_tank")) {
            throw new ItemCargoAdmissionException("unverifiable_storage");
        }
    }
    private ItemStorageAdapters() {}
}
