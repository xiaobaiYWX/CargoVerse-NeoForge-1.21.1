package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.block.LogisticsTunnelEntranceBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.LogisticsTunnelEntranceBlockEntity;
import cn.or15.cargoverse.config.CargoVerseConfig;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.logistics.vault.ItemVaultBlockEntity;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cargoverse_logistics")
@PrefixGameTestTemplate(false)
public final class PlayerTradeLogisticsGameTests {
    private record Setup(PlayerTradePointBlockEntity core, LogisticsTunnelEntranceBlockEntity receiver, BlockPos cut, ItemVaultBlockEntity vault) {}
    private static PlayerTradePointBlockEntity core(GameTestHelper helper, BlockPos local) {
        var level = helper.getLevel(); var pos = helper.absolutePos(local); var block = ModBlocks.PLAYER_TRADE_POINT.get();
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        block.setPlacedBy(level, pos, block.defaultBlockState(), null, ItemStack.EMPTY);
        var core = (PlayerTradePointBlockEntity)level.getBlockEntity(pos); core.setOwner(UUID.randomUUID(), "NetworkOwner"); return core;
    }
    private static void pipe(GameTestHelper helper, int x, int y, int z) {
        helper.getLevel().setBlock(helper.absolutePos(new BlockPos(x, y, z)), ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
    }
    private static Setup setup(GameTestHelper helper) {
        var core = core(helper, new BlockPos(2, 1, 2)); var level = helper.getLevel();
        var tank = helper.absolutePos(new BlockPos(6, 1, 6));
        level.setBlock(tank, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        var receiverPos = tank.north();
        level.setBlock(receiverPos, ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState()
            .setValue(LogisticsTunnelEntranceBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        for (int x = 3; x <= 6; x++) pipe(helper, x, 1, 3);
        pipe(helper, 6, 1, 3); pipe(helper, 6, 1, 4);
        return new Setup(core, (LogisticsTunnelEntranceBlockEntity)level.getBlockEntity(receiverPos),
            helper.absolutePos(new BlockPos(6, 1, 3)), (ItemVaultBlockEntity)level.getBlockEntity(tank));
    }
    @GameTest(template="rail_empty", timeoutTicks=30)
    public static void receiverExposesOnlyItsRotatedFrontFace(GameTestHelper helper) {
        for (var facing : Direction.values()) for (boolean bound : java.util.List.of(false, true)) {
            var state = ModBlocks.LOGISTICS_TUNNEL_ENTRANCE.get().defaultBlockState()
                .setValue(LogisticsTunnelEntranceBlock.FACING, facing)
                .setValue(LogisticsTunnelEntranceBlock.BOUND, bound);
            for (var side : Direction.values()) {
                boolean expected = facing.getAxis().isHorizontal() && side == facing;
                helper.assertTrue(PlayerTradeLogisticsEndpoints.connects(state, side) == expected,
                    "Receiver port did not follow its model front: " + state + " side=" + side);
            }
        }
        helper.succeed();
    }

    @GameTest(template="rail_empty", timeoutTicks=70)
    public static void inclinesResolveAllFourDirectionsAndBothEndpointModels(GameTestHelper helper) {
        var level = helper.getLevel();
        var directions = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        var origins = new BlockPos[]{new BlockPos(6, 1, 6), new BlockPos(14, 1, 6), new BlockPos(6, 1, 16), new BlockPos(14, 1, 16)};
        for (int i = 0; i < 4; i++) {
            var p = origins[i]; var d = directions[i];
            for (var local : java.util.List.of(p.relative(d, -1), p, p.relative(d), p.relative(d, 2).above(), p.relative(d, 3).above(2), p.relative(d, 4).above(2)))
                level.setBlock(helper.absolutePos(local), ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
            // Pre-existing landing junctions must not prevent the incline from forming.
            for (var local : java.util.List.of(p.relative(d.getClockWise()), p.relative(d.getCounterClockWise()),
                p.relative(d, 3).above(2).relative(d.getClockWise()), p.relative(d, 3).above(2).relative(d.getCounterClockWise())))
                level.setBlock(helper.absolutePos(local), ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().getStateDefinition().getPossibleStates().size() == 170, "Tunnel layout state count expanded unexpectedly");
            for (int i = 0; i < 4; i++) {
                var p = helper.absolutePos(origins[i]); var d = directions[i];
                var positions = java.util.List.of(p, p.relative(d), p.relative(d, 2).above(), p.relative(d, 3).above(2));
                for (int j = 0; j < 4; j++) {
                    var layout = PlayerTradeTunnelConnections.at(level, positions.get(j));
                    var expected = j == 0 ? PlayerTradeTunnelShape.Kind.LOWER : j == 3 ? PlayerTradeTunnelShape.Kind.UPPER : PlayerTradeTunnelShape.Kind.RAMP;
                    helper.assertTrue(layout != null && layout.kind() == expected && layout.uphill() == d, "Wrong incline layout: " + d + " step=" + j + " actual=" + layout);
                    if (j == 0 || j == 3) helper.assertTrue(Integer.bitCount(layout.mask()) == 3 && layout.renderMask() == 15,
                        "Endpoint did not form a four-way transition");
                    if (j < 3) helper.assertTrue(PlayerTradeTunnelConnections.linked(positions.get(j), layout, positions.get(j + 1), PlayerTradeTunnelConnections.at(level, positions.get(j + 1))), "Adjacent slope ports were not reciprocal");
                    var rotated = layout.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
                    helper.assertTrue(rotated.kind() == expected && rotated.uphill() == d.getClockWise(), "Incline rotation lost rise direction");
                }
            }
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=100)
    public static void settledUpperEndpointsExtendIntoContinuousRampsInEitherBuildOrder(GameTestHelper helper) {
        var level = helper.getLevel();
        var origins = new BlockPos[]{new BlockPos(6, 1, 8), new BlockPos(16, 1, 6),
            new BlockPos(6, 1, 16), new BlockPos(16, 1, 16)};
        var directions = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        // Settle every placement so the old top is already UPPER before extending it.
        // Immediate bulk placement does not reproduce this bug.
        for (int step = 0; step < 5; step++) {
            final int placed = step;
            helper.runAfterDelay(1 + step * 8, () -> {
                for (int i = 0; i < origins.length; i++) {
                    var local = origins[i].relative(directions[i], placed).above(placed);
                    pipe(helper, local.getX(), local.getY(), local.getZ());
                }
            });
        }
        helper.runAfterDelay(42, () -> {
            assertContinuousIncline(helper, origins, directions);
            for (int i = 0; i < origins.length; i++) for (int step = 0; step < 5; step++)
                level.removeBlock(helper.absolutePos(origins[i].relative(directions[i], step).above(step)), false);
        });
        for (int step = 0; step < 5; step++) {
            final int placed = 4 - step;
            helper.runAfterDelay(50 + step * 8, () -> {
                for (int i = 0; i < origins.length; i++) {
                    var local = origins[i].relative(directions[i], placed).above(placed);
                    pipe(helper, local.getX(), local.getY(), local.getZ());
                }
            });
        }
        helper.runAfterDelay(92, () -> {
            assertContinuousIncline(helper, origins, directions);
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=70)
    public static void extendingUpperLandingPreservesItsBranchUntilTheBranchIsRemoved(GameTestHelper helper) {
        var level = helper.getLevel();
        var bottom = helper.absolutePos(new BlockPos(8, 1, 8));
        var landing = bottom.south().above();
        var high = landing.south().above();
        var branch = landing.east();
        var tunnel = ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().defaultBlockState();
        level.setBlock(bottom, tunnel, Block.UPDATE_ALL);
        level.setBlock(landing, tunnel, Block.UPDATE_ALL);
        level.setBlock(branch, tunnel, Block.UPDATE_ALL);
        helper.runAfterDelay(8, () -> {
            level.setBlock(high, tunnel, Block.UPDATE_ALL);
            helper.runAfterDelay(8, () -> {
                var shape = PlayerTradeTunnelConnections.at(level, landing);
                helper.assertTrue(shape.kind() == PlayerTradeTunnelShape.Kind.UPPER && shape.planarPort(Direction.EAST)
                    && PlayerTradeTunnelConnections.linked(landing, shape, branch, PlayerTradeTunnelConnections.at(level, branch)),
                    "Extending slope silently removed a landing branch");
                level.removeBlock(branch, false);
                // An overhead obstruction must still prevent the unbranched landing becoming a ramp.
                level.setBlock(landing.above(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(PlayerTradeTunnelConnections.at(level, landing).kind() == PlayerTradeTunnelShape.Kind.UPPER,
                        "Landing became a ramp through blocked headroom");
                    level.removeBlock(landing.above(), false);
                    helper.runAfterDelay(8, () -> {
                        var extended = PlayerTradeTunnelConnections.at(level, landing);
                        helper.assertTrue(extended.kind() == PlayerTradeTunnelShape.Kind.RAMP
                            && PlayerTradeTunnelConnections.linked(landing, extended, high, PlayerTradeTunnelConnections.at(level, high)),
                            "Landing did not extend after branch and obstruction were removed");
                        helper.succeed();
                    });
                });
            });
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=85)
    public static void destroyedInclinesReleaseBothEndpointPortsForFlatReuse(GameTestHelper helper) {
        var level = helper.getLevel();
        var directions = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        var origins = new BlockPos[]{new BlockPos(6, 1, 6), new BlockPos(14, 1, 6), new BlockPos(6, 1, 16), new BlockPos(14, 1, 16)};
        for (int i = 0; i < 4; i++) {
            var p = origins[i]; var d = directions[i];
            for (var local : java.util.List.of(p.relative(d, -1), p, p.relative(d), p.relative(d, 2).above(),
                p.relative(d, 3).above(2), p.relative(d, 4).above(2))) pipe(helper, local.getX(), local.getY(), local.getZ());
        }
        helper.runAfterDelay(12, () -> {
            for (int i = 0; i < 4; i++) {
                var p = helper.absolutePos(origins[i]); var d = directions[i];
                helper.assertTrue(PlayerTradeTunnelConnections.at(level, p).kind() == PlayerTradeTunnelShape.Kind.LOWER
                    && PlayerTradeTunnelConnections.at(level, p.relative(d, 3).above(2)).kind() == PlayerTradeTunnelShape.Kind.UPPER,
                    "Fixture did not form an incline: " + d);
                level.removeBlock(p.relative(d), false);
                level.removeBlock(p.relative(d, 2).above(), false);
                for (var endpoint : java.util.List.of(p, p.relative(d, 3).above(2)))
                    helper.assertTrue(PlayerTradeTunnelConnections.effective(level, endpoint).flat(), "Removed incline still reserved endpoint port");
            }
            helper.runAfterDelay(8, () -> {
                for (int i = 0; i < 4; i++) {
                    var p = helper.absolutePos(origins[i]); var d = directions[i];
                    for (var endpoint : java.util.List.of(p, p.relative(d, 3).above(2)))
                        helper.assertTrue(PlayerTradeTunnelConnections.at(level, endpoint).flat(), "Stale joint remained in block state");
                    var lowerFlat = origins[i].relative(d);
                    var upperFlat = origins[i].relative(d, 2).above(2);
                    pipe(helper, lowerFlat.getX(), lowerFlat.getY(), lowerFlat.getZ());
                    pipe(helper, upperFlat.getX(), upperFlat.getY(), upperFlat.getZ());
                }
                helper.runAfterDelay(8, () -> {
                    for (int i = 0; i < 4; i++) {
                        var p = helper.absolutePos(origins[i]); var d = directions[i];
                        var upper = p.relative(d, 3).above(2);
                        helper.assertTrue(PlayerTradeTunnelConnections.linked(p, PlayerTradeTunnelConnections.at(level, p),
                            p.relative(d), PlayerTradeTunnelConnections.at(level, p.relative(d))), "Lower port could not reconnect on the same plane");
                        helper.assertTrue(PlayerTradeTunnelConnections.linked(upper, PlayerTradeTunnelConnections.at(level, upper),
                            upper.relative(d.getOpposite()), PlayerTradeTunnelConnections.at(level, upper.relative(d.getOpposite()))),
                            "Upper port could not reconnect on the same plane");
                    }
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void tunnelStatesAreHorizontalAndRotationPreservesTheirConnections(GameTestHelper helper) {
        var block = ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get(); var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(5, 1, 5));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        var directions = new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (int mask = 0; mask < 16; mask++) {
            level.removeBlock(pos, false);
            for (int i = 0; i < 4; i++) {
                if ((mask & (1 << i)) != 0) level.setBlock(pos.relative(directions[i]), block.defaultBlockState(), Block.UPDATE_ALL);
                else level.removeBlock(pos.relative(directions[i]), false);
            }
            level.setBlock(pos.above(), block.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(pos.below(), block.defaultBlockState(), Block.UPDATE_ALL);
            var context = new net.minecraft.world.item.context.BlockPlaceContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(block), new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos), Direction.UP, pos, false));
            var state = block.getStateForPlacement(context);
            helper.assertTrue(state != null && state.getProperties().size() == 2, "Independent slope flags multiplied the state space");
            for (int i = 0; i < 4; i++) {
                var layout = state.getValue(PlayerTradeLogisticsTunnelBlock.SHAPE);
                helper.assertTrue(layout.planarPort(directions[i]) == ((mask & (1 << i)) != 0), "Placement connection mask mismatch");
                var rotated = state.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90);
                helper.assertTrue(rotated.getValue(PlayerTradeLogisticsTunnelBlock.SHAPE).planarPort(directions[i].getClockWise()) == layout.planarPort(directions[i]),
                    "Rotation lost a horizontal port");
                var mirrored = state.mirror(net.minecraft.world.level.block.Mirror.LEFT_RIGHT);
                helper.assertTrue(mirrored.getValue(PlayerTradeLogisticsTunnelBlock.SHAPE).planarPort(net.minecraft.world.level.block.Mirror.LEFT_RIGHT.mirror(directions[i])) == layout.planarPort(directions[i]),
                    "Mirror lost a horizontal port");
            }
            level.setBlock(pos, state, Block.UPDATE_ALL);
            var shape = state.getShape(level, pos).bounds();
            helper.assertTrue(shape.minY == 0 && shape.maxY <= 1, "Collision did not follow floor-mounted model");
        }
        var x = block.defaultBlockState().setValue(PlayerTradeLogisticsTunnelBlock.SHAPE, PlayerTradeTunnelShape.ISOLATED_X);
        helper.assertTrue(x.rotate(net.minecraft.world.level.block.Rotation.CLOCKWISE_90).getValue(PlayerTradeLogisticsTunnelBlock.SHAPE) == PlayerTradeTunnelShape.ISOLATED_Z,
            "Isolated straight axis did not rotate");
        helper.succeed();
    }
    private static void assertContinuousIncline(GameTestHelper helper, BlockPos[] origins, Direction[] directions) {
        var level = helper.getLevel();
        for (int i = 0; i < origins.length; i++) for (int step = 0; step < 5; step++) {
            var pos = helper.absolutePos(origins[i].relative(directions[i], step).above(step));
            var shape = PlayerTradeTunnelConnections.at(level, pos);
            var expected = step == 4 ? PlayerTradeTunnelShape.Kind.UPPER : PlayerTradeTunnelShape.Kind.RAMP;
            helper.assertTrue(shape != null && shape.kind() == expected && shape.uphill() == directions[i],
                "Settled incline did not extend: " + directions[i] + " step=" + step + " shape=" + shape);
            if (step < 4) {
                var next = pos.relative(directions[i]).above();
                helper.assertTrue(PlayerTradeTunnelConnections.linked(pos, shape, next, PlayerTradeTunnelConnections.at(level, next)),
                    "Continuous slope ports are not reciprocal: " + directions[i] + " step=" + step);
            }
        }
    }
}
