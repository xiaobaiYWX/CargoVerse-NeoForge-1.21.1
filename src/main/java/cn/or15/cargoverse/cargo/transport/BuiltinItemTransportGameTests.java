package cn.or15.cargoverse.cargo.transport;

import cn.or15.cargoverse.cargo.data.CargoDataReloadListener;
import cn.or15.cargoverse.trade.CargoClass;
import com.google.gson.JsonParser;
import java.util.HashSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Registry-backed validation includes Create and Aeronautics' bundled modules. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class BuiltinItemTransportGameTests {
    private BuiltinItemTransportGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void shippedTagsResolveToRegisteredItemsAndPublishedProfiles(GameTestHelper helper) throws Exception {
        var rules = CargoDataReloadListener.INSTANCE.get().rules();
        var classifications = rules.classifications();
        var resources = helper.getLevel().getServer().getResourceManager();
        var members = new HashSet<ResourceLocation>();
        var classes = new HashSet<CargoClass>();
        for (var entry : resources.listResources(ItemTransportProfile.DIRECTORY,
            location -> location.getNamespace().equals("cargoverse") && location.getPath().endsWith(".json")).entrySet()) {
            String path = entry.getKey().getPath();
            var profileId = ResourceLocation.fromNamespaceAndPath("cargoverse",
                path.substring(ItemTransportProfile.DIRECTORY.length() + 1, path.length() - 5));
            ItemTransportProfile profile;
            try (var reader = entry.getValue().openAsReader()) {
                profile = ItemTransportProfile.fromJson(profileId, JsonParser.parseReader(reader).getAsJsonObject());
            }
            if (profile.isDefault()) continue;
            classes.add(profile.cargoClass());
            var tag = BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, profile.membershipTag()))
                .orElseThrow(() -> new IllegalStateException("Unbound transport tag " + profile.membershipTag()));
            int count = 0;
            for (var holder : tag) {
                count++;
                var item = BuiltInRegistries.ITEM.getKey(holder.value());
                helper.assertTrue(holder.value() != Items.AIR && members.add(item), "Invalid/duplicate cargo item " + item);
                helper.assertTrue(rules.resolve(item).equals(profile.snapshot()), "Unpublished or wrong profile for " + item);
                helper.assertTrue(classifications.resolve(item) == profile.cargoClass(),
                    "Goggle display classification differs from server rules for " + item);
            }
            helper.assertTrue(count > 0, "Empty loaded transport tag " + profile.membershipTag());
        }
        helper.assertTrue(classes.size() == 14 && members.size() >= 1100, "Builtin classification did not load");
        helper.assertTrue(rules.classifiedItemCount() == members.size(), "Classified count differs from loaded tags");
        helper.assertTrue(classifications.resolve(ResourceLocation.parse("minecraft:knowledge_book"))
            == rules.resolve(ResourceLocation.parse("minecraft:knowledge_book")).cargoClass(),
            "Goggle fallback classification differs from server rules");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30, batch = "builtin_item_transport")
    public static void liveRulesKeepIdentityAndContainerProtectionIndependent(GameTestHelper helper) {
        var data = CargoDataReloadListener.INSTANCE.get();
        var rules = data.rules();
        var glass = ResourceLocation.parse("minecraft:glass");
        helper.assertTrue(rules.resolve(glass).cargoClass() == CargoClass.CONSTRUCTION_MATERIAL,
            "Glass fell back to general supplies");
        boolean checked = false;
        for (var container : data.containers()) {
            if (!container.specialDesigns().contains(ResourceLocation.parse("cargoverse:fragile"))) continue;
            var protectedGlass = data.transportFor(glass, container);
            helper.assertTrue(!protectedGlass.affixIdsRaw().contains("cargoverse:fragile"), "Container protection was ignored");
            helper.assertTrue(rules.resolve(glass).affixIdsRaw().contains("cargoverse:fragile"), "Protection rewrote base item rules");
            helper.assertTrue(protectedGlass.unitMass() == rules.resolve(glass).unitMass(), "Protection changed mass");
            checked = true;
            break;
        }
        helper.assertTrue(checked, "No builtin fragile-protected container to test");
        helper.assertTrue(rules.resolve(ResourceLocation.parse("minecraft:knowledge_book")).profileId()
            .equals(ResourceLocation.parse("cargoverse:default")), "Unconfigured item lost its fallback");
        helper.succeed();
    }
}
