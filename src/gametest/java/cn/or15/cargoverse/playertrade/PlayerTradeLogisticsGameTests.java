package cn.or15.cargoverse.playertrade;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.block.PlayerTradeVaultReceiverBlock;
import cn.or15.cargoverse.blockentity.PlayerTradePointBlockEntity;
import cn.or15.cargoverse.blockentity.PlayerTradeVaultReceiverBlockEntity;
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
    private record Setup(PlayerTradePointBlockEntity core, PlayerTradeVaultReceiverBlockEntity receiver, BlockPos cut, ItemVaultBlockEntity vault) {}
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
        level.setBlock(receiverPos, ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        for (int x = 3; x <= 6; x++) pipe(helper, x, 1, 3);
        pipe(helper, 6, 1, 3); pipe(helper, 6, 1, 4);
        return new Setup(core, (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(receiverPos),
            helper.absolutePos(new BlockPos(6, 1, 3)), (ItemVaultBlockEntity)level.getBlockEntity(tank));
    }
    @GameTest(template="rail_empty", timeoutTicks=70)
    public static void cargoTerminalMastsReserveSpaceUseNarrowCollisionAndRemoveWithTheirTerminal(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = helper.absolutePos(new BlockPos(10, 1, 10));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
        for (var candidate : java.util.List.of(ModBlocks.PLAYER_CONTAINER_LOADER.get(), ModBlocks.PLAYER_CARGO_UNLOADER.get())) {
            var block = (cn.or15.cargoverse.block.PlayerCargoTerminalBlock)candidate;
            for (var facing : Direction.Plane.HORIZONTAL) {
                var state = block.defaultBlockState().setValue(cn.or15.cargoverse.block.PlayerCargoTerminalBlock.FACING, facing);
                var mast = cn.or15.cargoverse.block.PlayerCargoTerminalBlock.Part.MAST.position(origin, facing);
                player.setYRot(facing.getOpposite().toYRot());
                var context = new net.minecraft.world.item.context.BlockPlaceContext(level, player, net.minecraft.world.InteractionHand.MAIN_HAND,
                    new ItemStack(block), new net.minecraft.world.phys.BlockHitResult(origin.getCenter(), Direction.UP, origin, false));
                level.setBlock(mast, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                helper.assertTrue(block.getStateForPlacement(context) == null, "Mast placement overwrote an occupied block");
                level.removeBlock(mast, false);
                helper.assertTrue(block.getStateForPlacement(context) != null, "Clear mast space rejected terminal placement");
                level.setBlock(origin, state, Block.UPDATE_ALL);
                block.setPlacedBy(level, origin, state, null, ItemStack.EMPTY);
                var mastState = level.getBlockState(mast);
                helper.assertTrue(mastState.is(block) && mastState.getValue(cn.or15.cargoverse.block.PlayerCargoTerminalBlock.PART)
                    == cn.or15.cargoverse.block.PlayerCargoTerminalBlock.Part.MAST, "Mast placeholder was not placed");
                helper.assertTrue(cn.or15.cargoverse.block.PlayerCargoTerminalBlock.controllerPosition(mast, mastState).equals(origin),
                    "Mast did not resolve its actual controller");
                var bounds = mastState.getCollisionShape(level, mast).bounds();
                helper.assertTrue(bounds.getXsize() < 0.5 && bounds.getZsize() < 0.5 && bounds.maxY == 15.0 / 16,
                    "Mast retained a full-block collision");
                helper.assertTrue(!PlayerTradeLogisticsEndpoints.connects(mastState, facing.getOpposite()), "Mast became a logistics inlet");
                level.removeBlock(mast, false);
                for (var part : block.parts()) helper.assertTrue(level.getBlockState(part.position(origin, facing)).isAir(),
                    "Removing mast retained a terminal member: " + part);
            }
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=70)
    public static void paintedInletsAreTheOnlyTerminalPortsForEveryFacingAndMember(GameTestHelper helper) {
        var blocks = java.util.List.of(ModBlocks.PLAYER_TRADE_POINT.get(), ModBlocks.PLAYER_CONTAINER_LOADER.get(),
            ModBlocks.PLAYER_CARGO_UNLOADER.get(), ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get(),
            ModBlocks.PLAYER_TRADE_BEACON.get(), ModBlocks.PLAYER_WAREHOUSE_INFORMATION_CABINET.get());
        var expected = java.util.List.of("bottom_right", "bottom_back_center", "bottom_back_right", "bottom_back_center", "bottom_left", "bottom_left");
        for (int i = 0; i < blocks.size(); i++) for (var facing : Direction.Plane.HORIZONTAL) {
            int ports = 0;
            for (var state : blocks.get(i).getStateDefinition().getPossibleStates()) {
                if (state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING) != facing) continue;
                String part = state.getValues().entrySet().stream().filter(e -> e.getKey().getName().equals("part"))
                    .map(e -> ((net.minecraft.util.StringRepresentable)e.getValue()).getSerializedName()).findFirst().orElseThrow();
                for (var outward : Direction.values()) {
                    boolean allowed = part.equals(expected.get(i)) && outward == facing.getOpposite();
                    helper.assertTrue(PlayerTradeLogisticsEndpoints.connects(state, outward) == allowed,
                        "Unexpected painted port: " + state + " side=" + outward);
                    if (allowed) ports++;
                }
            }
            helper.assertTrue(ports == 1, "Terminal must expose exactly one painted inlet per facing");
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=30)
    public static void receiverExposesOnlyItsRotatedFrontFace(GameTestHelper helper) {
        for (var facing : Direction.values()) for (boolean bound : java.util.List.of(false, true)) {
            var state = ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
                .setValue(PlayerTradeVaultReceiverBlock.FACING, facing)
                .setValue(PlayerTradeVaultReceiverBlock.BOUND, bound);
            for (var side : Direction.values()) {
                boolean expected = facing.getAxis().isHorizontal() && side == facing;
                helper.assertTrue(PlayerTradeLogisticsEndpoints.connects(state, side) == expected,
                    "Receiver port did not follow its model front: " + state + " side=" + side);
            }
        }
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void receiverSideCannotAttachOrRetainOwnershipAfterFrontDisconnects(GameTestHelper helper) {
        var setup = setup(helper);
        var level = helper.getLevel();
        var front = setup.receiver.getBlockPos().north();
        level.removeBlock(front, false);
        for (int z = 3; z <= 5; z++) pipe(helper, 7, 1, z);
        helper.runAfterDelay(5, () -> {
            var network = PlayerTradeLogisticsNetwork.get(level);
            helper.assertTrue(setup.core.enableTrading() && setup.receiver.tradePointId() == null,
                "Side-adjacent tunnel claimed receiver");
            helper.assertTrue(!PlayerTradeTunnelConnections.at(level, setup.receiver.getBlockPos().east()).planarPort(Direction.WEST)
                && !network.approve(level, setup.receiver.getBlockPos(), setup.core.ownerId()),
                "Side wall exposed a visual inlet or allowed approval");
            pipe(helper, 6, 1, 4);
            helper.runAfterDelay(5, () -> {
                network.tick(level);
                helper.assertTrue(setup.core.tradePointId().equals(setup.receiver.tradePointId())
                    && setup.receiver.getBlockState().getValue(PlayerTradeVaultReceiverBlock.BOUND),
                    "Front tunnel did not attach receiver");
                level.removeBlock(front, false);
                helper.runAfterDelay(5, () -> {
                    network.tick(level);
                    helper.assertTrue(setup.receiver.tradePointId() == null
                        && !setup.receiver.getBlockState().getValue(PlayerTradeVaultReceiverBlock.BOUND),
                        "Side tunnel kept receiver active after front was cut");
                    helper.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=60)
    public static void plainCoreAndWarehouseWallsNeverAttachEvenWithAdjacentTunnels(GameTestHelper helper) {
        var core = core(helper, new BlockPos(2, 1, 2)); var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(6, 1, 6));
        var warehouseBlock = ModBlocks.PLAYER_TRADE_INVENTORY_TERMINAL.get();
        level.setBlock(pos, warehouseBlock.defaultBlockState(), Block.UPDATE_ALL);
        warehouseBlock.setPlacedBy(level, pos, warehouseBlock.defaultBlockState(), null, ItemStack.EMPTY);
        var warehouse = level.getBlockEntity(pos);
        pipe(helper, 4, 1, 2); // unpainted core side
        helper.runAfterDelay(5, () -> {
            var network = PlayerTradeLogisticsNetwork.get(level);
            helper.assertTrue(core.enableTrading() && network.ownerAt(helper.absolutePos(new BlockPos(4, 1, 2))) == null,
                "Core seeded network from an unpainted wall");
            for (int x = 3; x <= 5; x++) pipe(helper, x, 1, 3);
            pipe(helper, 5, 1, 4); // unpainted front extension of warehouse
            helper.runAfterDelay(5, () -> {
                network.tick(level);
                helper.assertTrue(((PlayerTradePointBoundComponent)warehouse).tradePointId() == null
                    && !network.approve(level, pos, core.ownerId()), "Plain warehouse wall admitted ownership or approval");
                helper.assertTrue(PlayerTradeLogisticsTestFixture.connect(warehouse, core),
                    "Painted rear warehouse inlet could not attach");
                helper.succeed();
            });
        });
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
    @GameTest(template="rail_empty", timeoutTicks=85)
    public static void inclinedNetworkAllowsEndpointBranchesButLocksRampAndClearsOwnershipAfterCut(GameTestHelper helper) {
        var core = core(helper, new BlockPos(2, 1, 2)); var level = helper.getLevel();
        for (int x = 3; x <= 6; x++) pipe(helper, x, 1, 3);
        pipe(helper, 6, 1, 3); pipe(helper, 6, 1, 4); pipe(helper, 6, 2, 5); pipe(helper, 6, 3, 6);
        pipe(helper, 6, 3, 7); pipe(helper, 7, 3, 7); pipe(helper, 8, 3, 7);
        var tank = helper.absolutePos(new BlockPos(10, 3, 7));
        level.setBlock(tank, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(tank.west(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        var receiver = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(tank.west());
        helper.runAfterDelay(12, () -> {
            var network = PlayerTradeLogisticsNetwork.get(level);
            helper.assertTrue(core.enableTrading() && core.tradePointId().equals(receiver.tradePointId()), "Uphill route did not discover warehouse");
            for (var local : java.util.List.of(new BlockPos(6, 1, 4), new BlockPos(6, 2, 5)))
                helper.assertTrue(level.getBlockState(helper.absolutePos(local)).getValue(PlayerTradeLogisticsTunnelBlock.ACTIVE),
                    "Incline in the active network did not select its on state");
            var upper = helper.absolutePos(new BlockPos(6, 3, 6));
            var turn = upper.south();
            helper.assertTrue(PlayerTradeTunnelConnections.at(level, turn).kind() == PlayerTradeTunnelShape.Kind.FLAT
                && Integer.bitCount(PlayerTradeTunnelConnections.at(level, turn).mask()) == 2, "First ordinary block outside node could not turn");
            pipe(helper, 7, 1, 3); pipe(helper, 7, 2, 5); pipe(helper, 5, 3, 6);
            helper.runAfterDelay(8, () -> {
                network.tick(level);
                helper.assertTrue(core.tradePointId().equals(receiver.tradePointId()), "Adding endpoint branches damaged main route");
                for (var local : java.util.List.of(new BlockPos(7, 1, 3), new BlockPos(5, 3, 6)))
                    helper.assertTrue(core.tradePointId().equals(network.ownerAt(helper.absolutePos(local))), "Endpoint branch was not claimed: " + local);
                helper.assertTrue(network.ownerAt(helper.absolutePos(new BlockPos(7, 2, 5))) == null, "Ramp admitted a side branch");
                helper.assertTrue(PlayerTradeTunnelConnections.linked(upper, PlayerTradeTunnelConnections.at(level, upper),
                    upper.west(), PlayerTradeTunnelConnections.at(level, upper.west())), "Upper endpoint could not turn directly");
                var blockedHeadroom = helper.absolutePos(new BlockPos(6, 2, 4));
                level.setBlock(blockedHeadroom, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                network.tick(level);
                helper.assertTrue(receiver.tradePointId() == null, "Obstructed incline remained usable");
                level.removeBlock(blockedHeadroom, false); network.tick(level);
                helper.assertTrue(core.tradePointId().equals(receiver.tradePointId()), "Clearing incline headroom did not restore route");
                var saved = new CompoundTag(); network.save(saved, level.registryAccess());
                helper.assertTrue(saved.toString().contains("rising_south") && saved.toString().contains("upper_south"), "Persistence lost inclined route geometry");
                var restored = PlayerTradeLogisticsNetwork.load(saved, level.registryAccess());
                helper.assertTrue(core.tradePointId().equals(restored.ownerAt(receiver.getBlockPos()))
                    && !restored.connected(level, core.tradePointId(), receiver.getBlockPos()), "Restored route lost reservations or skipped live validation");
                level.removeBlock(helper.absolutePos(new BlockPos(6, 2, 5)), false); network.tick(level);
                helper.assertTrue(receiver.tradePointId() == null && !core.vaultAvailable(), "Cut incline retained ghost warehouse binding");
                pipe(helper, 6, 2, 5);
                helper.runAfterDelay(10, () -> {
                    network.tick(level);
                    helper.assertTrue(core.tradePointId().equals(receiver.tradePointId()), "Repaired incline did not reconnect");
                    helper.succeed();
                });
            });
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=65)
    public static void networkTraversesTheSameInclinedPortsDownhill(GameTestHelper helper) {
        var core = core(helper, new BlockPos(2, 4, 2)); var level = helper.getLevel();
        for (int x = 3; x <= 6; x++) pipe(helper, x, 4, 3);
        pipe(helper, 6, 4, 3); pipe(helper, 6, 4, 4);
        pipe(helper, 6, 3, 5); pipe(helper, 6, 2, 6); pipe(helper, 6, 2, 7);
        pipe(helper, 6, 2, 8); pipe(helper, 7, 2, 8); pipe(helper, 8, 2, 8);
        var tank = helper.absolutePos(new BlockPos(10, 2, 8));
        level.setBlock(tank, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(tank.west(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
        var receiver = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(tank.west());
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(core.enableTrading() && core.tradePointId().equals(receiver.tradePointId()), "Downhill traversal failed");
            var network = PlayerTradeLogisticsNetwork.get(level);
            helper.assertTrue(network.distance(level, core.tradePointId(), helper.absolutePos(new BlockPos(8, 2, 8))) == 11,
                "Incline distance did not count each physical tunnel once");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void verticalAdjacencyNeverPropagatesLogistics(GameTestHelper helper) {
        var core = core(helper, new BlockPos(2, 1, 2)); var level = helper.getLevel();
        for (int x = 3; x <= 6; x++) pipe(helper, x, 1, 3);
        pipe(helper, 6, 3, 2); pipe(helper, 6, 3, 3);
        var tank = helper.absolutePos(new BlockPos(6, 3, 5));
        level.setBlock(tank, AllBlocks.ITEM_VAULT.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(tank.north(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        var receiver = (PlayerTradeVaultReceiverBlockEntity)level.getBlockEntity(tank.north());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(core.enableTrading() && receiver.tradePointId() == null, "Vertical tunnel adjacency propagated ownership");
            var network = PlayerTradeLogisticsNetwork.get(level);
            helper.assertTrue(network.ownerAt(helper.absolutePos(new BlockPos(6, 3, 2))) == null, "Stacked tunnel was claimed");
            helper.assertTrue(!network.approve(level, receiver.getBlockPos(), core.ownerId()), "Approval bypassed an absent horizontal route");
            helper.succeed();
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
    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void activationOwnsEndpointsAndCutClearsOnlyDisconnectedBranch(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(setup.receiver.tradePointId() == null && !setup.receiver.bindTo(setup.core), "Remote binding bypassed activation");
            helper.assertTrue(setup.core.enableTrading() && setup.core.isOpen(), "Incomplete network could not activate");
            helper.assertTrue(setup.core.tradePointId().equals(setup.receiver.tradePointId()) && setup.core.vaultAvailable(), "Receiver was not physically discovered");
            setup.vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 12));
            setup.core.refreshVaultStock();
            helper.assertTrue(setup.core.listing("minecraft:bread").units() == 12, "Native inventory did not route through network");
            level.removeBlock(setup.cut, false);
            PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(!setup.core.vaultAvailable() && setup.receiver.tradePointId() == null && setup.receiver.ownerId() == null,
                "Cut kept a stale usable binding or owner");
            helper.assertTrue(setup.core.isOpen() && setup.vault.getInventoryOfBlock().getStackInSlot(0).getCount() == 12,
                "Cut deactivated whole core or deleted inventory");
            pipe(helper, 6, 1, 3); PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(setup.core.vaultAvailable(), "Reconnected tunnel did not automatically reactivate endpoint");
            setup.core.pauseTrading();
            helper.assertTrue(setup.receiver.tradePointId() == null && !setup.core.isOpen(), "Deactivation retained ownership");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void alternatePathSurvivesAndLoopsDoNotExtendRange(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel();
        pipe(helper, 5, 1, 3); pipe(helper, 5, 1, 4);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(setup.core.enableTrading(), "Network did not activate");
            level.removeBlock(setup.cut, false);
            PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(setup.core.vaultAvailable(), "One cut invalidated an intact alternate route");
            int distance = PlayerTradeLogisticsNetwork.get(level).distance(level, setup.core.tradePointId(), helper.absolutePos(new BlockPos(6, 1, 4)));
            helper.assertTrue(distance == 5, "BFS did not retain shortest path distance: " + distance);
            var saved = new CompoundTag(); PlayerTradeLogisticsNetwork.get(level).save(saved, level.registryAccess());
            var restored = PlayerTradeLogisticsNetwork.load(saved, level.registryAccess());
            helper.assertTrue(setup.core.tradePointId().equals(restored.ownerAt(setup.receiver.getBlockPos())), "Reload lost endpoint reservation");
            helper.succeed();
        });
    }
    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void firstActivatedCoreBlocksCoveredCoreUntilReleased(GameTestHelper helper) {
        var first = core(helper, new BlockPos(2, 1, 2)); var second = core(helper, new BlockPos(6, 1, 2));
        for (int x = 3; x <= 7; x++) pipe(helper, x, 1, 3);
        helper.assertTrue(first.enableTrading(), "First core did not activate");
        helper.assertTrue(!second.enableTrading() && !second.isOpen(), "Covered core activated despite first claim");
        first.pauseTrading();
        helper.assertTrue(second.enableTrading(), "Released coverage was not available to another core");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void joiningActiveNetworksDropsOnlyTheLastPlacedBridge(GameTestHelper helper) {
        var first = core(helper, new BlockPos(2, 1, 2)); var second = core(helper, new BlockPos(6, 1, 2));
        pipe(helper, 3, 1, 3); pipe(helper, 7, 1, 3);
        helper.assertTrue(first.enableTrading() && second.enableTrading(), "Independent cores could not activate");
        var left = helper.absolutePos(new BlockPos(3, 1, 3)); var right = helper.absolutePos(new BlockPos(7, 1, 3));
        for (int x = 4; x <= 6; x++) pipe(helper, x, 1, 3);
        var network = PlayerTradeLogisticsNetwork.get(helper.getLevel()); network.tick(helper.getLevel());
        helper.assertTrue(first.isOpen() && second.isOpen() && first.tradePointId().equals(network.ownerAt(left))
            && second.tradePointId().equals(network.ownerAt(right)), "Joining active networks stole existing territory");
        var bridge = helper.absolutePos(new BlockPos(6, 1, 3));
        helper.assertTrue(helper.getLevel().getBlockState(bridge).isAir()
            && helper.getLevel().getBlockState(left.east()).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get())
            && helper.getLevel().getBlockState(left.east(2)).is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get()), "Conflict did not break only the newly placed connecting block");
        var drops = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(bridge));
        helper.assertTrue(drops.stream().filter(drop -> drop.getItem().is(ModBlocks.PLAYER_TRADE_LOGISTICS_TUNNEL.get().asItem()))
            .mapToInt(drop -> drop.getItem().getCount()).sum() == 1, "Bridge break did not drop exactly one tunnel");
        helper.succeed();
    }
    @GameTest(template="rail_empty", timeoutTicks=45, batch="logistics_range_config")
    public static void configuredRangeUsesPathLengthNotStraightLineDistance(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); int original = CargoVerseConfig.playerTradeLogisticsRange.get();
        helper.runAfterDelay(5, () -> {
            try {
                CargoVerseConfig.playerTradeLogisticsRange.set(4);
                helper.assertTrue(setup.core.enableTrading() && !setup.core.vaultAvailable(), "Five-tunnel path ignored four-tunnel range");
                CargoVerseConfig.playerTradeLogisticsRange.set(5); PlayerTradeLogisticsNetwork.get(level).tick(level);
                helper.assertTrue(setup.core.vaultAvailable(), "Endpoint at exact range was excluded");
            } finally { CargoVerseConfig.playerTradeLogisticsRange.set(original); }
            helper.succeed();
        });
    }
    private PlayerTradeLogisticsGameTests() {}

    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void onlyOwnerCanExtendAnAlreadyClaimedTunnelNetwork(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel();
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(setup.core.enableTrading(), "Network did not activate");
            var pos = helper.absolutePos(new BlockPos(5, 1, 4));
            var snapshot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, pos);
            pipe(helper, 5, 1, 4);
            var outsider = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(UUID.randomUUID(), "ForeignBuilder"));
            var rejected = new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(snapshot,
                level.getBlockState(pos.north()), outsider);
            PlayerTradeLogisticsEvents.placed(rejected);
            helper.assertTrue(rejected.isCanceled(), "Outsider extended a claimed network");
            level.removeBlock(pos, false);
            snapshot = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, pos);
            pipe(helper, 5, 1, 4);
            var owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level, new com.mojang.authlib.GameProfile(setup.core.ownerId(), "NetworkBuilder"));
            var accepted = new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(snapshot,
                level.getBlockState(pos.north()), owner);
            PlayerTradeLogisticsEvents.placed(accepted);
            helper.assertTrue(!accepted.isCanceled(), "Owner could not extend their network");
            PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(setup.core.vaultAvailable(), "Authorized extension disabled warehouse");
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void foreignPlacedEndpointNeedsOwnerApprovalAndNeverRemoteBinds(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel(); var network = PlayerTradeLogisticsNetwork.get(level);
        network.placed(level, setup.receiver.getBlockPos(), UUID.randomUUID());
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(setup.core.enableTrading() && setup.receiver.tradePointId() == null,
                "Activation automatically claimed another player's endpoint");
            helper.assertTrue(!network.approve(level, setup.receiver.getBlockPos(), UUID.randomUUID()), "Foreign player approved topology");
            helper.assertTrue(network.approve(level, setup.receiver.getBlockPos(), setup.core.ownerId()) && setup.core.vaultAvailable(),
                "Owner could not approve a physically connected endpoint");
            setup.core.pauseTrading();
            helper.assertTrue(!network.approve(level, setup.receiver.getBlockPos(), setup.core.ownerId()), "Approval remotely bound an inactive network");
            helper.succeed();
        });
    }

    @GameTest(template="rail_empty", timeoutTicks=45)
    public static void itemAndFluidWarehousesShareNetworkButNeverShareNativeContents(GameTestHelper helper) {
        var setup = setup(helper); var level = helper.getLevel();
        var tank = helper.absolutePos(new BlockPos(8, 1, 6));
        level.setBlock(tank, AllBlocks.FLUID_TANK.getDefaultState(), Block.UPDATE_ALL);
        level.setBlock(tank.north(), ModBlocks.PLAYER_TRADE_VAULT_RECEIVER.get().defaultBlockState()
            .setValue(PlayerTradeVaultReceiverBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
        pipe(helper, 7, 1, 4); pipe(helper, 8, 1, 4);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(setup.core.enableTrading() && setup.core.vaultAvailable() && setup.core.fluidWarehouseAvailable(), "Mixed warehouse network did not activate");
            setup.vault.getInventoryOfBlock().setStackInSlot(0, new ItemStack(Items.BREAD, 7)); setup.core.refreshVaultStock();
            var fluid = (com.simibubi.create.content.fluids.tank.FluidTankBlockEntity)level.getBlockEntity(tank);
            fluid.getTankInventory().fill(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 2000),
                net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
            helper.assertTrue(setup.core.listing("minecraft:bread").units() == 7 && setup.core.fluidWarehouseRows().getFirst().units() == 2000,
                "Mixed network lost native contents or confused item/fluid units");
            level.removeBlock(helper.absolutePos(new BlockPos(8, 1, 4)), false); PlayerTradeLogisticsNetwork.get(level).tick(level);
            helper.assertTrue(setup.core.vaultAvailable() && !setup.core.fluidWarehouseAvailable(), "One cut disabled an unrelated warehouse branch");
            helper.succeed();
        });
    }
}
