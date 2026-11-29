package cn.or15.cargoverse.assembly;

import cn.or15.cargoverse.registry.ModBlocks;
import cn.or15.cargoverse.registry.ModItems;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;

@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class WorldAssemblyGameTests {
    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "world_assembly")
    public static void wrenchAssemblesRotatedTemplateOnlyWithCorrectState(GameTestHelper helper) {
        var level = helper.getLevel();
        var core = helper.absolutePos(new BlockPos(4, 3, 4));
        var recipe = recipe("player_trade_point");
        var frame = place(helper, recipe, core, Direction.EAST);
        var stair = frame.stream().filter(cell -> cell.state().is(Blocks.WAXED_CUT_COPPER_STAIRS)).findFirst().orElseThrow();
        helper.assertTrue(stair.state().getValue(StairBlock.FACING) == Direction.WEST, "Stair did not rotate with the core");
        level.setBlockAndUpdate(stair.pos(), stair.state().setValue(StairBlock.FACING, Direction.NORTH));

        wrench(helper, core);
        helper.assertTrue(level.getBlockState(core).is(ModBlocks.ASSEMBLY_CORE.get()) && drops(helper, core).isEmpty(),
            "The wrong stair orientation matched the recipe");
        level.setBlockAndUpdate(stair.pos(), stair.state());

        BlockPos jukeboxPos = frame.stream().filter(cell -> cell.state().is(Blocks.JUKEBOX)).findFirst().orElseThrow().pos();
        var jukebox = (JukeboxBlockEntity) level.getBlockEntity(jukeboxPos);
        jukebox.setTheItem(new ItemStack(Items.MUSIC_DISC_CAT));


        Consumer<EntityJoinLevelEvent> denyResult = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof ItemEntity item
                && item.getItem().is(ModItems.PLAYER_TRADE_POINT.get())) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(denyResult);
        try {
            wrench(helper, core);
            helper.assertTrue(frame.stream().noneMatch(cell -> level.isEmptyBlock(cell.pos()))
                && level.getBlockEntity(jukeboxPos) instanceof JukeboxBlockEntity entity
                && entity.getTheItem().is(Items.MUSIC_DISC_CAT) && drops(helper, core).isEmpty(),
                "Rejecting the result consumed the template or the disc in the jukebox");
        } finally {
            NeoForge.EVENT_BUS.unregister(denyResult);
        }

        assertAssembly(helper, recipe, core, frame);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "world_assembly")
    public static void importedTerminalTemplatesAssemble(GameTestHelper helper) {
        var core = helper.absolutePos(new BlockPos(4, 3, 4));
        for (String id : List.of("automatic_cargo_loader", "automatic_cargo_unloader", "cargo_builder", "enclosure_core",
            "player_cargo_unloader", "player_container_loader", "player_trade_beacon",
            "player_warehouse_information_cabinet")) {
            var recipe = recipe(id);
            var frame = place(helper, recipe, core, Direction.NORTH);
            if (id.equals("player_container_loader")) {
                var vault = frame.stream().map(cell -> helper.getLevel().getBlockEntity(cell.pos()))
                    .filter(ItemVaultBlockEntity.class::isInstance).map(ItemVaultBlockEntity.class::cast)
                    .findFirst().orElseThrow();
                vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.IRON_INGOT));

            }
            assertAssembly(helper, recipe, core, frame);
        }
        helper.succeed();
    }

    private static AssemblyRecipe recipe(String id) {
        return AssemblyRecipes.all().stream().filter(recipe ->
            recipe.id().equals(ResourceLocation.fromNamespaceAndPath("cargoverse", id))).findFirst().orElseThrow();
    }

    private static List<AssemblyRecipe.Cell> place(GameTestHelper helper, AssemblyRecipe recipe, BlockPos core,
                                                   Direction facing) {
        var frame = recipe.inWorld(core, facing);
        for (var cell : frame) {
            helper.getLevel().setBlock(cell.pos(), cell.state(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return frame;
    }

    private static void assertAssembly(GameTestHelper helper, AssemblyRecipe recipe, BlockPos core,
                                       List<AssemblyRecipe.Cell> frame) {
        wrench(helper, core);
        helper.assertTrue(frame.stream().allMatch(cell -> helper.getLevel().isEmptyBlock(cell.pos())),
            "Assembly left the core or materials behind: " + recipe.id());
        var drops = drops(helper, core);
        helper.assertTrue(drops.size() == 1 && ItemStack.matches(drops.getFirst().getItem(), recipe.results().getFirst()),
            "Expected exactly one terminal item: " + recipe.id());
        drops.getFirst().discard();
    }

    private static void wrench(GameTestHelper helper, BlockPos core) {
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setPos(Vec3.atCenterOf(core).add(2, 0, 0));
        var previous = player.getMainHandItem();
        var wrench = AllItems.WRENCH.asStack();
        player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
        try {
            wrench.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(core), Direction.EAST, core, false)));
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, previous);
        }
    }

    private static List<ItemEntity> drops(GameTestHelper helper, BlockPos core) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(core).inflate(2));
    }
}
