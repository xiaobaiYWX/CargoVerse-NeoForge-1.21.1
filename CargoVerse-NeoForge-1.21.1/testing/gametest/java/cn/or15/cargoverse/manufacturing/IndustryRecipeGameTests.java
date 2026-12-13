package cn.or15.cargoverse.manufacturing;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.recipe.ProcessingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;
import java.util.Map;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class IndustryRecipeGameTests {
    private static Recipe<?> recipe(GameTestHelper h, String name) {
        return h.getLevel().getRecipeManager().byKey(ResourceLocation.parse("cargoverse:industry/" + name))
            .orElseThrow(() -> new IllegalStateException("Missing industry recipe: " + name)).value();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20)
    public static void allIndustryRecipesLoadWithValidInputsAndExactOutputs(GameTestHelper h) {
        var expected = Map.ofEntries(
            Map.entry("standard_fasteners", 16), Map.entry("industrial_components", 4),
            Map.entry("textile_bundle", 8), Map.entry("processed_produce", 8),
            Map.entry("fine_ceramic_powder", 2), Map.entry("refined_desiccant", 8),
            Map.entry("containment_panels", 4), Map.entry("sealing_joints", 4),
            Map.entry("cushioning_module", 4), Map.entry("seedling_tray", 4),
            Map.entry("optical_lenses", 4), Map.entry("calibrated_gyroscope", 4),
            Map.entry("thermal_control_unit", 2), Map.entry("pressure_regulator", 2));
        h.assertTrue(h.getLevel().getRecipeManager().getRecipes().stream()
            .filter(r -> r.id().getNamespace().equals("cargoverse") && r.id().getPath().startsWith("industry/")).count() == 15,
            "Industry recipe coverage changed");
        expected.forEach((name, count) -> {
            var recipe = recipe(h, name);
            for (var ingredient : recipe.getIngredients()) {
                if (ingredient == net.minecraft.world.item.crafting.Ingredient.EMPTY) continue;
                h.assertTrue(ingredient.getItems().length > 0, "Unresolved item/tag in " + name);
            }
            var output = recipe.getResultItem(h.getLevel().registryAccess());
            h.assertTrue(output.is(BuiltInRegistries.ITEM.get(ResourceLocation.parse("cargoverse:" + name)))
                && output.getCount() == count, "Wrong batch output: " + name);
            if (recipe instanceof ProcessingRecipe<?, ?> processing) {
                h.assertTrue(processing.validate().isEmpty(), "Invalid Create recipe: " + name + processing.validate());
                var rolled = processing.rollResults(h.getLevel().random);
                h.assertTrue(rolled.size() == 1 && rolled.getFirst().getCount() == count,
                    "Unexpected chance or byproduct: " + name);
            }
        });
        var sealant = (ProcessingRecipe<?, ?>) recipe(h, "industrial_sealant");
        h.assertTrue(sealant.validate().isEmpty() && sealant.getFluidResults().size() == 1
            && sealant.getFluidResults().getFirst().getAmount() == 1000
            && sealant.getFluidIngredients().getFirst().amount() == 250
            && sealant.getRollableResults().isEmpty(), "Sealant must produce fluid without a bucket");
        var powder = recipe(h, "fine_ceramic_powder");
        var input = powder.getIngredients().getFirst().getItems()[0];
        long matches = h.getLevel().getRecipeManager().getRecipes().stream().map(r -> r.value())
            .filter(r -> r.getType() == powder.getType() && r.getIngredients().size() == 1
                && r.getIngredients().getFirst().test(input)).count();
        h.assertTrue(matches == 1, "Competing single-input processing recipe for fine ceramic powder");
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20)
    public static void fastenersCraftWithoutAnOutputFilter(GameTestHelper h) {
        var level = h.getLevel();
        var sheet = BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:iron_sheet"));
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(sheet), new ItemStack(sheet)));
        var matches = level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING, input, level);
        h.assertTrue(matches.size() == 1 && matches.getFirst().value() == recipe(h, "standard_fasteners"),
            "Two iron sheets must match exactly the standard fasteners recipe");
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void produceCompactingConsumesFullBatchAndRejectsMissingInputs(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
        h.runAfterDelay(2, () -> {
            var basin = (BasinBlockEntity) h.getLevel().getBlockEntity(pos);
            var recipe = recipe(h, "processed_produce");
            basin.getInputInventory().setStackInSlot(0, new ItemStack(Items.WHEAT, 8));
            basin.getInputInventory().setStackInSlot(1, new ItemStack(Items.CARROT, 4));
            basin.getInputInventory().setStackInSlot(2, new ItemStack(Items.POTATO, 3));
            h.assertTrue(!BasinRecipe.match(basin, recipe), "Incomplete farm batch was accepted");
            basin.getInputInventory().setStackInSlot(2, new ItemStack(Items.POTATO, 4));
            h.assertTrue(BasinRecipe.match(basin, recipe) && BasinRecipe.apply(basin, recipe), "Farm batch failed");
            for (int i = 0; i < 3; i++) h.assertTrue(basin.getInputInventory().getStackInSlot(i).isEmpty(), "Unconsumed input");
            int count = 0;
            for (int i = 0; i < basin.getOutputInventory().getSlots(); i++) count += basin.getOutputInventory().getStackInSlot(i).getCount();
            h.assertTrue(count == 8, "Wrong actual farm batch yield");
            h.succeed();
        });
    }

    @GameTest(template = "rail_empty", timeoutTicks = 30)
    public static void sealantRequiresHeatAndConsumesWaterWithoutCreatingBuckets(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        h.getLevel().setBlock(pos, AllBlocks.BASIN.getDefaultState(), 3);
        h.runAfterDelay(2, () -> {
            var basin = (BasinBlockEntity) h.getLevel().getBlockEntity(pos);
            basin.getInputInventory().setStackInSlot(0, new ItemStack(Items.SLIME_BALL));
            basin.getInputInventory().setStackInSlot(1, new ItemStack(Items.CLAY_BALL));
            basin.inputTank.getPrimaryHandler().fill(new FluidStack(Fluids.WATER, 250), IFluidHandler.FluidAction.EXECUTE);
            var recipe = recipe(h, "industrial_sealant");
            h.assertTrue(!BasinRecipe.match(basin, recipe), "Sealant did not require heat");
            h.getLevel().setBlock(pos.below(), AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED), 3);
            basin.tick(); // Refresh Create's per-tick heat cache after changing the heat source.
            h.assertTrue(BasinRecipe.match(basin, recipe) && BasinRecipe.apply(basin, recipe), "Heated sealant batch failed");
            h.assertTrue(basin.inputTank.getPrimaryHandler().getFluidInTank(0).isEmpty(), "Water not consumed");
            h.assertTrue(basin.getInputInventory().getStackInSlot(0).isEmpty()
                && basin.getInputInventory().getStackInSlot(1).isEmpty(), "Sealant solids not consumed");
            var fluid = basin.getTanks().getSecond().getPrimaryHandler().getFluidInTank(0);
            h.assertTrue(fluid.getAmount() == 1000 && BuiltInRegistries.FLUID.getKey(fluid.getFluid())
                .equals(ResourceLocation.parse("cargoverse:industrial_sealant")), "Wrong sealant output");
            h.succeed();
        });
    }
}
