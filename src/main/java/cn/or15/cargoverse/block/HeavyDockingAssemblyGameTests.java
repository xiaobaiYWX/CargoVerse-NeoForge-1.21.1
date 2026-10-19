package cn.or15.cargoverse.block;

import cn.or15.cargoverse.blockentity.RotaryDockingConnectorBlockEntity;
import cn.or15.cargoverse.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Shared terminal lifetime contract, exercised over all 24 valid heavy-interface frames. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class HeavyDockingAssemblyGameTests {
    private HeavyDockingAssemblyGameTests() {}

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "heavy_assembly_removal")
    public static void normalRemovalPreservesReplacementsAndDropsOneItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        for (Direction up : Direction.values()) {
            for (Direction facing : Direction.values()) {
                if (up.getAxis() == facing.getAxis()) continue;
                BlockState state = state(facing, up);
                place(level, pos, state);
                BlockPos part = HeavyDockingAssembly.partPosition(pos, state);
                BlockState partState = level.getBlockState(part);
                helper.assertTrue(HeavyDockingAssembly.matchesController(state, partState),
                    "Placement did not create the matching placeholder");
                helper.assertTrue(level.getBlockEntity(part) == null, "Placeholder owns an unexpected entity");
                for (BlockState member : new BlockState[] {state, partState}) {
                    var drops = Block.getDrops(member, level, pos, null);
                    helper.assertTrue(drops.size() == 1 && drops.getFirst().getCount() == 1
                        && drops.getFirst().is(ModBlocks.HEAVY_DOCKING_INTERFACE.get().asItem()),
                        "Each mined half must yield exactly one interface, never a placeholder item");
                }
                helper.assertTrue(partState.getBlock().getCloneItemStack(partState, null, level, part, null)
                    .is(ModBlocks.HEAVY_DOCKING_INTERFACE.get().asItem()), "Picking the placeholder returned no interface");
                var old = (RotaryDockingConnectorBlockEntity) level.getBlockEntity(pos);
                level.setBlock(part, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(level.getBlockState(pos).isAir() && level.getBlockEntity(pos) == null
                    && !old.hasController(), "Removing the placeholder left its core alive");
                helper.assertTrue(level.getBlockState(part).is(Blocks.STONE), "Cleanup erased the replacement");
                level.removeBlock(part, false);

                place(level, pos, state);
                level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(level.getBlockState(part).isAir()
                    && level.getBlockState(pos).is(Blocks.STONE), "Core removal retained a half or erased replacement");
                level.removeBlock(pos, false);

                place(level, pos, state);
                BlockState foreign = partState.setValue(HeavyDockingInterfacePartBlock.FACING, facing.getOpposite());
                level.setBlock(part, foreign, Block.UPDATE_ALL);
                level.removeBlock(pos, false);
                helper.assertTrue(level.getBlockState(part).equals(foreign),
                    "Cleanup removed a different assembly's placeholder");
                level.removeBlock(part, false);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "heavy_assembly_rotation")
    public static void wrenchMovesOnlyItsOwnHalfAndHonorsObstructions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        var block = (RotaryDockingConnectorBlock) ModBlocks.HEAVY_DOCKING_INTERFACE.get();
        for (Direction up : Direction.values()) {
            for (Direction facing : Direction.values()) {
                if (up.getAxis() == facing.getAxis()) continue;
                BlockState initial = state(facing, up);
                place(level, pos, initial);
                var controller = level.getBlockEntity(pos);
                for (int turn = 0; turn < 4; turn++) {
                    BlockState current = level.getBlockState(pos);
                    BlockPos oldPart = HeavyDockingAssembly.partPosition(pos, current);
                    helper.assertTrue(block.rotateAssembly(level, pos, current) == InteractionResult.SUCCESS,
                        "Wrench rotation was rejected");
                    BlockState rotated = level.getBlockState(pos);
                    helper.assertTrue(level.getBlockEntity(pos) == controller && level.getBlockState(oldPart).isAir(),
                        "Rotation replaced the core entity or retained its old half");
                    helper.assertTrue(HeavyDockingAssembly.matchesController(rotated,
                        level.getBlockState(HeavyDockingAssembly.partPosition(pos, rotated))),
                        "Rotated half has the wrong orientation");
                }
                helper.assertTrue(level.getBlockState(pos).equals(initial), "Four rotations did not restore the frame");
                BlockState rotated = initial.setValue(RotaryDockingConnectorBlock.FACING,
                    HeavyDockingOrientation.rotateClockwise(facing, up));
                BlockPos blocked = HeavyDockingAssembly.partPosition(pos, rotated);
                level.setBlock(blocked, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(block.rotateAssembly(level, pos, initial) == InteractionResult.PASS
                    && level.getBlockState(pos).equals(initial) && level.getBlockState(blocked).is(Blocks.STONE),
                    "Rotation overwrote an obstruction or partially moved the assembly");
                level.removeBlock(blocked, false);
                level.removeBlock(pos, false);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "heavy_assembly_core_lifetime")
    public static void bypassedCallbacksRespectCoreLifetimeWithoutResurrectingIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockState initial = state(Direction.NORTH, Direction.UP);
        place(level, pos, initial);
        BlockPos part = HeavyDockingAssembly.partPosition(pos, initial);
        var controller = (RotaryDockingConnectorBlockEntity) level.getBlockEntity(pos);
        replaceWithoutCallbacks(level, part, Blocks.STONE.defaultBlockState());
        controller.tick();
        helper.assertTrue(controller.hasController() && level.getBlockState(part).is(Blocks.STONE),
            "Missing placeholder invalidated its surviving core or was recreated");
        replaceWithoutCallbacks(level, pos, Blocks.AIR.defaultBlockState());
        controller.tick();
        helper.assertTrue(!controller.hasController() && level.getBlockState(pos).isAir()
            && level.getBlockEntity(pos) == null, "Stale core entity survived or resurrected the removed block");
        helper.assertTrue(!controller.saveWithoutMetadata(level.registryAccess()).contains("RestoreRecord"),
            "Removed core still serializes a connection restore record");
        level.removeBlock(part, false);

        place(level, pos, initial);
        controller = (RotaryDockingConnectorBlockEntity) level.getBlockEntity(pos);
        replaceWithoutCallbacks(level, pos, Blocks.AIR.defaultBlockState());
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        var replacement = level.getBlockEntity(pos);
        controller.tick();
        helper.assertTrue(replacement != null && level.getBlockEntity(pos) == replacement,
            "Stale controller tick erased the replacement block entity");
        level.removeBlock(pos, false);
        level.removeBlock(part, false);
        helper.succeed();
    }

    @GameTest(template = "rail_empty", timeoutTicks = 20, batch = "heavy_assembly_drops")
    public static void ordinaryBreakAndSneakWrenchReturnOnlyOneCompleteItem(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        BlockState initial = state(Direction.NORTH, Direction.UP);
        BlockPos part = HeavyDockingAssembly.partPosition(pos, initial);
        AABB bounds = new AABB(pos).inflate(2);
        for (BlockPos target : new BlockPos[] {pos, part}) {
            place(level, pos, initial);
            level.destroyBlock(target, true);
            var drops = level.getEntitiesOfClass(ItemEntity.class, bounds);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1
                && drops.getFirst().getItem().is(ModBlocks.HEAVY_DOCKING_INTERFACE.get().asItem()),
                "Breaking either half produced missing, duplicate or placeholder drops");
            drops.forEach(ItemEntity::discard);
            place(level, pos, initial);
            level.destroyBlock(target, false);
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, bounds).isEmpty(),
                "No-drop removal still spawned an interface item");
            for (GameType mode : new GameType[] {GameType.SURVIVAL, GameType.CREATIVE}) {
                place(level, pos, initial);
                var player = helper.makeMockPlayer(mode);
                player.setItemInHand(InteractionHand.MAIN_HAND, AllItems.WRENCH.asStack());
                var member = level.getBlockState(target);
                var context = new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false));
                ((IWrenchable) member.getBlock()).onSneakWrenched(member, context);
                int returned = player.getInventory().items.stream()
                    .filter(stack -> stack.is(ModBlocks.HEAVY_DOCKING_INTERFACE.get().asItem()))
                    .mapToInt(ItemStack::getCount).sum();
                helper.assertTrue(returned == (mode == GameType.CREATIVE ? 0 : 1)
                    && level.getEntitiesOfClass(ItemEntity.class, bounds).isEmpty(),
                    "Sneak-wrench removal returned the wrong item count in " + mode);
                helper.assertTrue(level.getBlockState(pos).isAir() && level.getBlockState(part).isAir(),
                    "Sneak-wrench removal left an assembly half");
            }
        }
        helper.succeed();
    }

    private static BlockState state(Direction facing, Direction up) {
        return ModBlocks.HEAVY_DOCKING_INTERFACE.get().defaultBlockState()
            .setValue(RotaryDockingConnectorBlock.FACING, facing)
            .setValue(RotaryDockingConnectorBlock.MOUNT_FACE, up);
    }

    private static void place(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        state.getBlock().setPlacedBy(level, pos, state, null, ItemStack.EMPTY);
    }

    private static void replaceWithoutCallbacks(ServerLevel level, BlockPos pos, BlockState state) {
        var chunk = level.getChunkAt(pos);
        chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(
            pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        chunk.setUnsaved(true);
    }
}
