package cn.or15.cargoverse.manufacturing;

import cn.or15.cargoverse.block.CargoBuilderBlock;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.menu.CargoBuilderMenu;

import net.minecraft.core.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("cargoverse_builder")
@PrefixGameTestTemplate(false)
public final class CargoBuilderBlueprintGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "blueprint_details")
    public static void writtenBlueprintDetailsUseCurrentRecipesWithoutMutatingItems(
            GameTestHelper h) {
        var blank = CargoBlueprints.blank();
        h.assertTrue(
                cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails.resolve(
                                h.getLevel(), blank)
                        .isEmpty(),
                "Blank opened details");
        h.assertTrue(
                cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails.resolve(
                                h.getLevel(), CargoBlueprints.create("cargoverse:missing"))
                        .isEmpty(),
                "Unknown recipe opened details");
        for (var id : CargoManufacturingRecipes.INSTANCE.ids()) {
            var blueprint = CargoBlueprints.create(id.toString());
            var before = blueprint.copy();
            var recipeDefinition = CargoManufacturingRecipes.INSTANCE.get(id);
            if (cn.or15.cargoverse.trade.CargoContainerOfferService.resolve(recipeDefinition.container().toString()).isEmpty()) {
                h.assertTrue(cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails.resolve(h.getLevel(), blueprint).isEmpty(),
                    "Reserved recipe exposed blueprint details: " + id);
                h.assertTrue(ItemStack.isSameItemSameComponents(blueprint, before), "Reserved blueprint mutated");
                continue;
            }

            var details =
                    cn.or15.cargoverse.manufacturing.builder.CargoBlueprintDetails.resolve(
                                    h.getLevel(), blueprint)
                            .orElseThrow();
            var recipe = CargoManufacturingRecipes.INSTANCE.get(id);
            var packet = new cn.or15.cargoverse.network.OpenCargoBlueprintPacket(h.getLevel().dimension().location(), id, details);
            var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess());
            try {
                cn.or15.cargoverse.network.OpenCargoBlueprintPacket.STREAM_CODEC.encode(wire, packet);
                var decoded = cn.or15.cargoverse.network.OpenCargoBlueprintPacket.STREAM_CODEC.decode(wire);
                h.assertTrue(decoded.dimension().equals(packet.dimension()) && decoded.recipe().equals(id)
                    && decoded.details().name().equals(details.name()) && wire.readableBytes()==0,
                    "Blueprint reply lost its dimension or recipe context");
            } finally { wire.release(); }
            h.assertTrue(
                    details.materials().size() == recipe.materials().itemCosts().size()
                            && !details.preview().isEmpty(),
                    "Blueprint omitted recipe or template: " + id);
            for (int i = 0; i < details.materials().size(); i++)
                h.assertTrue(
                        details.materials().get(i).count()
                                == recipe.materials().itemCosts().get(i).count(),
                        "Wrong material count");
            h.assertTrue(
                    ItemStack.isSameItemSameComponents(blueprint, before)
                            && blueprint.getCount() == before.getCount(),
                    "Viewing consumed or modified blueprint");
        }
        h.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 80, batch = "builder_blueprint_world")
    public static void worldTransferAndReadOnlyMenuPreserveTheBlueprintLifecycle(GameTestHelper h) {
        var s = CargoBuilderGameTests.setup(h, Direction.NORTH);
        var be = s.builder();
        var player = s.owner();
        var level = h.getLevel();
        be.inputs.clearContent();
        player.setYRot(180);
        player.setXRot(-80); // Body clicks must not target a control button.
        for (var part : CargoBuilderBlock.Part.values()) {
            var at = part.position(be.getBlockPos(), Direction.NORTH);
            var state = level.getBlockState(at);
            var hit = new BlockHitResult(at.getCenter(), Direction.NORTH, at, false);
            player.setItemInHand(
                    InteractionHand.MAIN_HAND, CargoBlueprints.create("cargoverse:aui/atlas_sd_s"));
            state.useItemOn(
                    player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(
                    player.getMainHandItem().isEmpty()
                            && CargoBlueprints.recipe(be.inputs.getItem(0)) != null,
                    "Member did not accept blueprint: " + part);
            state.useWithoutItem(level, player, hit);
            h.assertTrue(
                    be.inputs.getItem(0).isEmpty(),
                    "Empty-handed body click did not retrieve blueprint");
            player.getInventory().clearContent();
        }
        player.setItemInHand(
                InteractionHand.OFF_HAND, CargoBlueprints.create("cargoverse:aui/atlas_sd_s"));
        h.assertTrue(
                be.transferBlueprint(player, InteractionHand.OFF_HAND), "Offhand insertion failed");
        var menu = new CargoBuilderMenu(91, player.getInventory(), be);
        var slot = menu.slots.getFirst();
        h.assertTrue(
                !slot.mayPickup(player) && !slot.mayPlace(CargoBlueprints.blank()),
                "GUI slot is editable");
        for (var type : ClickType.values()) menu.clicked(0, 0, type, player);
        h.assertTrue(
                CargoBlueprints.recipe(be.inputs.getItem(0)) != null && menu.getCarried().isEmpty(),
                "GUI modified physical blueprint");
        h.assertTrue(be.start(player), "Construction could not start");
        h.assertTrue(
                !be.transferBlueprint(player, InteractionHand.MAIN_HAND),
                "Active construction released escrow");
        menu.broadcastChanges();
        h.assertTrue(
                CargoBlueprints.recipe(slot.getItem()) != null
                        && CargoBlueprints.recipe(be.displayedBlueprint()) != null,
                "Active blueprint disappeared from display");
        var tag = be.getUpdateTag(level.registryAccess());
        h.assertTrue(
                !tag.getCompound("DisplayedBlueprint").isEmpty(),
                "World blueprint was not synchronized");
        be.job().putInt("Duration", 2);
        h.runAfterDelay(
                25,
                () -> {
                    h.assertTrue(
                            !be.busy() && CargoBlueprints.isBlank(be.displayedBlueprint()),
                            "Completion did not change blueprint to blank");
                    menu.broadcastChanges();
                    h.assertTrue(
                            CargoBlueprints.isBlank(slot.getItem()),
                            "GUI did not show returned blank");
                    h.assertTrue(
                            be.transferBlueprint(player, InteractionHand.MAIN_HAND)
                                    && be.inputs.getItem(0).isEmpty(),
                            "Finished blank could not be collected");
                    h.succeed();
                });
    }
}
