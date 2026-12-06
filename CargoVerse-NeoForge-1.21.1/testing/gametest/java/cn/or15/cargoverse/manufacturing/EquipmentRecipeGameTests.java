package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.item.VoidSettlementUnitItem;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crafter.MechanicalCraftingRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class EquipmentRecipeGameTests {
    private static Recipe<?> recipe(GameTestHelper helper, String path) {
        return helper.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("cargoverse", path))
            .orElseThrow(() -> new IllegalStateException("Missing equipment recipe: " + path)).value();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20)
    public static void survivalEquipmentRecipesLoadAndHaveUniqueWorkbenchInputs(GameTestHelper helper) {
        var level = helper.getLevel();
        var outputs = Map.of(
            "enclosure_fence", 4, "cargo_rail", 8, "cargo_docking_port", 2);
        for (String id : List.of(
            "logistics_tunnel_entrance", "enclosure_fence", "player_shipping_profile", "cargo_information_pda",
            "vehicle_instrument_base", "vehicle_compass", "vehicle_attitude_indicator", "vehicle_vertical_speed_indicator",
            "vehicle_track_deviation_indicator", "vehicle_speedometer", "vehicle_speedometer_mps", "vehicle_barometer",
            "mass_trim_block", "cargo_rail", "cargo_rail_stop", "cargo_docking_port",
            "vehicle_speedometer_kph_from_mps", "vehicle_speedometer_knots_from_kph", "vehicle_speedometer_mps_from_knots")) {
            var crafting = (CraftingRecipe) recipe(helper, id);
            var stacks = new ArrayList<ItemStack>();
            for (var ingredient : crafting.getIngredients()) {
                stacks.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
            }
            int width = Math.min(3, stacks.size());
            int height = (stacks.size() + width - 1) / width;
            if (crafting instanceof ShapedRecipe shaped) {
                width = shaped.getWidth();
                height = shaped.getHeight();
            }
            while (stacks.size() < width * height) stacks.add(ItemStack.EMPTY);
            var input = CraftingInput.of(width, height, stacks);
            var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
            helper.assertTrue(matches.size() == 1 && matches.getFirst().value() == crafting,
                "Competing or unavailable crafting recipe: " + id);
            String output = id.split("_from_", 2)[0];
            var actual = crafting.assemble(input, level.registryAccess());
            helper.assertTrue(BuiltInRegistries.ITEM.getKey(actual.getItem()).toString().equals("cargoverse:" + output)
                && actual.getCount() == outputs.getOrDefault(id, 1), "Wrong crafting output: " + id);
        }
        for (String id : List.of("assembly_core", "navigation_guide", "cargo_rail_interface", "cargo_docking_connector")) {
            var mechanical = (MechanicalCraftingRecipe) recipe(helper, id);
            helper.assertTrue(mechanical.getResultItem(level.registryAccess()).getCount() == 1,
                "Wrong mechanical crafting count: " + id);
        }
        var core = (MechanicalCraftingRecipe) recipe(helper, "assembly_core");
        helper.assertTrue(core.getWidth() == 4 && core.getHeight() == 4, "Assembly core needs a 4×4 crafter");
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20)
    public static void settlementAndInstrumentSequencesEndInAGuaranteedPress(GameTestHelper helper) {
        var level = helper.getLevel();
        var registries = level.registryAccess();
        for (String id : List.of("void_settlement_unit", "instrument_movement")) {
            var assembly = (SequencedAssemblyRecipe) recipe(helper, id);
            var recipes = assembly.getSequence();
            var press = recipes.getLast().getRecipe();
            var output = assembly.getResultItem(registries);
            helper.assertTrue(assembly.getLoops() == 1 && assembly.resultPool.size() == 1 && output.getCount() == 1
                && BuiltInRegistries.ITEM.getKey(output.getItem()).toString().equals("cargoverse:" + id),
                "Unexpected sequence result or loop count: " + id);
            helper.assertTrue(press.getSerializer() == AllRecipeTypes.PRESSING.getSerializer()
                && press.getIngredients().size() == 1 && press.getIngredients().getFirst().test(assembly.getTransitionalItem()),
                "Sequence must finish by pressing its own transitional item: " + id);

            var inventory = new ItemStackHandler(2);
            var input = new RecipeWrapper(inventory);
            var workpiece = assembly.getIngredient().getItems()[0].copy();
            for (var step : recipes.subList(0, recipes.size() - 1)) {
                inventory.setStackInSlot(0, workpiece);
                inventory.setStackInSlot(1, step.getRecipe().getIngredients().get(1).getItems()[0].copy());
                var deploy = SequencedAssemblyRecipe.getRecipe(level, input, AllRecipeTypes.DEPLOYING.getType(),
                    DeployerApplicationRecipe.class).orElseThrow().value();
                workpiece = deploy.rollResults(level.getRandom()).getFirst();
                helper.assertTrue(workpiece.is(assembly.getTransitionalItem().getItem()), "Wrong workpiece: " + id);
            }
            var finalPress = SequencedAssemblyRecipe.getRecipe(level, new SingleRecipeInput(workpiece),
                AllRecipeTypes.PRESSING.getType(), PressingRecipe.class).orElseThrow().value();
            var manufactured = finalPress.rollResults(level.getRandom());
            helper.assertTrue(manufactured.size() == 1 && ItemStack.matches(manufactured.getFirst(), output),
                "Create processing returned the wrong result: " + id);
        }
        var settlement = (SequencedAssemblyRecipe) recipe(helper, "void_settlement_unit");
        helper.assertTrue(settlement.getSequence().get(1).getRecipe().getIngredients().get(1).test(new ItemStack(Items.ENDER_EYE))
            && VoidSettlementUnitItem.balance(settlement.getResultItem(registries)) == 0,
            "Settlement unit must fit an Eye of Ender before pressing and start empty");
        var movement = (SequencedAssemblyRecipe) recipe(helper, "instrument_movement");
        var precision = BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:precision_mechanism"));
        helper.assertTrue(movement.getSequence().get(2).getRecipe().getIngredients().get(1).test(new ItemStack(precision)),
            "Instrument movement must fit a precision mechanism before pressing");
        helper.succeed();
    }
}
