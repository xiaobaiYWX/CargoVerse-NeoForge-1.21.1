package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.registry.ModBlocks;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllItems;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** In-world regression coverage for the ordinary cargo docking system. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class CargoDockingGameTests {
    private static final String TEMPLATE = "rail_empty";

    private CargoDockingGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = "docking_drops", timeoutTicks = 20)
    public static void dockingEquipmentDropsOnceAndOnlyTheConnectorCanBeRecoveredWithWrench(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DockingDropTest"));
        player.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        player.setPos(pos.getCenter().add(2, 0, 0));
        var hit = new BlockHitResult(pos.getCenter().relative(Direction.EAST, 0.5), Direction.EAST, pos, false);
        var dropArea = new AABB(pos).inflate(2);

        for (Block block : List.of(ModBlocks.CARGO_DOCKING_CONNECTOR.get(), ModBlocks.CARGO_DOCKING_PORT.get())) {
            level.setBlockAndUpdate(pos, block.defaultBlockState());
            player.setItemInHand(InteractionHand.MAIN_HAND, Items.IRON_PICKAXE.getDefaultInstance());
            helper.assertTrue(player.gameMode.destroyBlock(pos) && level.isEmptyBlock(pos),
                "Survival breaking did not remove " + block);
            var drops = level.getEntitiesOfClass(ItemEntity.class, dropArea);
            helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(block.asItem())
                && drops.getFirst().getItem().getCount() == 1, "Wrong survival drop for " + block);
            drops.getFirst().discard();

            level.setBlockAndUpdate(pos, block.defaultBlockState());
            var wrench = AllItems.WRENCH.asStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, wrench);
            player.setShiftKeyDown(false);
            player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, hit);
            helper.assertTrue(level.getBlockState(pos).is(block) && player.getInventory().countItem(block.asItem()) == 0,
                "Using a wrench without sneaking must leave " + block + " installed");

            player.setShiftKeyDown(true);
            var result = player.gameMode.useItemOn(player, level, wrench, InteractionHand.MAIN_HAND, hit);
            if (block == ModBlocks.CARGO_DOCKING_PORT.get()) {
                helper.assertTrue(level.getBlockState(pos).is(block) && player.getInventory().countItem(block.asItem()) == 0,
                    "Sneaking with a wrench must leave the port installed");
            } else {
                helper.assertTrue(result.consumesAction() && level.isEmptyBlock(pos),
                    "Sneaking with a wrench did not remove the connector");
                helper.assertTrue(player.getInventory().countItem(block.asItem()) == 1,
                    "Wrench must return exactly one connector to inventory");
            }
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, dropArea).isEmpty(),
                "Using the wrench must not leave an extra drop");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_01_lock", setupTicks = 5, timeoutTicks = 80)
    public static void connectorLocksAndSurvivesAlignment(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        ServerSubLevel passiveBody = spawnPassive(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        alignInitialAnchors(helper, connectorBody, passiveBody);
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        BlockPos passivePos = passiveBody.getPlot().getCenterBlock();

        helper.runAtTickTime(2, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.handleRedstoneSignal(true);
        });
        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.handleRedstoneSignal(false);
        });
        helper.runAtTickTime(25, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            helper.assertTrue(connector.hasOtherPort(),
                "Cargo docking connector did not retain its fixed constraint after alignment");
            helper.assertTrue(connector.connectorState()
                    == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Cargo docking connector did not remain visually connected");
            CargoDockingPortBlockEntity passive = requireDockingPort(helper, passivePos, "passive port");
            helper.assertTrue(passive.hasOtherPort(), "Passive port lost its shared constraint");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_02_restore_reject", setupTicks = 5, timeoutTicks = 40)
    public static void restoreRejectsPortsThatMovedOutOfTolerance(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        ServerSubLevel passiveBody = spawnPassive(helper, new Vector3d(8.0D, 2.0D, 4.0D));
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        BlockPos passivePos = passiveBody.getPlot().getCenterBlock();

        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            CargoDockingPortBlockEntity passive = requireDockingPort(helper, passivePos, "passive port");
            helper.assertTrue(!connector.pairingService().restore(helper.getLevel(), passive),
                "Restore created a fixed constraint across an unsafe distance");
            helper.assertTrue(!connector.hasOtherPort() && !passive.hasOtherPort(),
                "Rejected restore left a physical pairing behind");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_03_runtime_restore", setupTicks = 5, timeoutTicks = 180)
    public static void rotatedUpFacingPortsLockAndRestoreAfterRuntimeHandleIsLost(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4, 2, 4), Direction.UP);
        ServerSubLevel passiveBody = spawnPassive(helper, new Vector3d(4, 2, 4), Direction.UP);
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        BlockPos passivePos = passiveBody.getPlot().getCenterBlock();
        helper.runAtTickTime(1, () -> {
            var connector = requireDockingPort(helper, connectorPos, "up-facing connector");
            var passive = requireDockingPort(helper, passivePos, "up-facing port");
            helper.assertTrue(connector.getFacing() == Direction.UP && passive.getFacing() == Direction.UP
                && !CargoDockingGeometry.directionsOpposed(connector, passive),
                "Before rotation both endpoints should face the same way");
            var pose = passiveBody.logicalPose();
            pose.orientation().rotateX(Math.PI);
            SubLevelContainer.getContainer(helper.getLevel()).physicsSystem().getPhysicsHandle(passiveBody)
                .teleport(new Vector3d(pose.position()), new Quaterniond(pose.orientation()));
        });
        alignInitialAnchors(helper, connectorBody, passiveBody);
        AtomicReference<CargoDockingPortBlockEntity> restoredReference = new AtomicReference<>();

        helper.runAtTickTime(2, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            var passive = requireDockingPort(helper, passivePos, "rotated port");
            helper.assertTrue(CargoDockingGeometry.directionsOpposed(connector, passive),
                "Rotation must turn matching local facings into opposed world normals");
            connector.handleRedstoneSignal(true);
            helper.assertTrue(connector.canPairWith(passive), "Search rejected opposed world normals with identical local facings");
        });
        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.handleRedstoneSignal(false);
        });
        helper.startSequence().thenWaitUntil(() -> {
            ServerLevel level = helper.getLevel();
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            helper.assertTrue(connector.hasOtherPort() && !connector.constraintController().isAligning()
                && connector.pairingService().isDockStillValid(),
                "Rotated endpoints did not retain their connection after alignment");
            CargoDockingPortBlockEntity connectedPassive = connector.getOtherPort();
            double preBreakDistance = connectedPassive == null ? Double.POSITIVE_INFINITY
                : CargoDockingGeometry.tipDistance(level, connector, connectedPassive);
            helper.assertTrue(preBreakDistance <= CargoDockingPairingService.RESTORE_DISTANCE,
                "Fixture connection was not inside restore tolerance before handle loss; tipDistance="
                    + preBreakDistance);
        }).thenExecute(() -> {
            ServerLevel level = helper.getLevel();
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.constraintController().breakConstraint();
            helper.assertTrue(!connector.hasOtherPort(),
                "Runtime handle remained valid after simulated physics shutdown");
            connector.tick();
            helper.assertTrue(connector.pendingRestoreIdentity() != null,
                "A lost runtime handle did not enter restore before normal search processing");
            CompoundTag saved = connector.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(saved.contains("RestoreEndpoint", net.minecraft.nbt.Tag.TAG_COMPOUND),
                "Logical endpoint was lost when the runtime handle became invalid");

            connector.onChunkUnloaded();
            level.removeBlockEntity(connectorPos);
            CargoDockingPortBlockEntity restored = new CargoDockingPortBlockEntity(
                connectorPos, level.getBlockState(connectorPos));
            restored.loadWithComponents(saved, level.registryAccess());
            level.setBlockEntity(restored);
            restoredReference.set(restored);
        }).thenWaitUntil(() -> {
            CargoDockingPortBlockEntity restored = restoredReference.get();
            helper.assertTrue(restored.hasOtherPort(),
                "Registered connector did not restore its constraint; pending="
                    + restored.pendingRestoreIdentity() + ", state=" + restored.connectorState());
            helper.assertTrue(restored.connectorState()
                    == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Restored connector did not return to CONNECTED state");
        }).thenExecute(() -> {
            ServerLevel level = helper.getLevel();
            CargoDockingPortBlockEntity previous = restoredReference.get();
            var connected = level.getBlockState(connectorPos);
            CompoundTag saved = previous.saveWithoutMetadata(level.registryAccess());
            CargoDockingPortBlockEntity replacement = new CargoDockingPortBlockEntity(connectorPos, connected);
            replacement.loadWithComponents(saved, level.registryAccess());
            level.setBlockEntity(replacement);
            helper.assertTrue(level.getBlockState(connectorPos) == connected,
                "Replacing the block entity changed the connector's block state during registration");
            helper.assertTrue(previous.isRemoved() && !previous.hasOtherPort() && !replacement.hasOtherPort(),
                "Replacement must release the retired instance's handle and wait to restore");
            restoredReference.set(replacement);
        }).thenWaitUntil(() -> {
            CargoDockingPortBlockEntity replacement = restoredReference.get();
            helper.assertTrue(replacement.hasOtherPort()
                    && replacement.connectorState() == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Replacing a connected block entity did not restore the saved dock");
        }).thenSucceed();
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_04_mass_refresh", setupTicks = 5, timeoutTicks = 40)
    public static void massPlaceholderRefreshUpdatesLiveSableBody(GameTestHelper helper) {
        ServerSubLevel body = SableTestHelper.spawnSubLevel(
            SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, new Vector3d(4.0D, 2.0D, 4.0D)),
            accessor -> {
                accessor.setBlock(BlockPos.ZERO,
                    ModBlocks.CARGO_MASS_PLACEHOLDER.get().defaultBlockState(),
                    Block.UPDATE_ALL);
                accessor.setBlock(new BlockPos(1, 0, 0),
                    Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            });
        helper.runAtTickTime(3, () -> {
            CargoPhysicalState physical = new CargoPhysicalState(
                helper.getLevel().dimension().location().toString(), "sable",
                body.getUniqueId().toString(), body.getRuntimeId(),
                "cargoverse:test_mass_refresh", BlockPos.ZERO, 2, 1, 1, 2);
            var assignment = CargoPhysicsAdapters.current().assignMass(
                helper.getLevel(), physical, 1.0D, 75.0D);
            helper.assertTrue(assignment.isPresent(),
                "Live Sable body did not accept a mass-placeholder refresh");
            var value = assignment.orElseThrow();
            helper.assertTrue(value.placeholderCount() == 1,
                "Mass refresh did not find the authored placeholder");
            helper.assertTrue(value.containerMass() >= value.structuralMass(),
                "Resolved container mass fell below the template mass");
            helper.assertTrue(value.effectiveMass() >= value.containerMass() + 75.0D,
                "Cargo mass was not added after resolving the container base mass");
            double trackedMass = body.getMassTracker().getMass();
            helper.assertTrue(Math.abs(trackedMass - value.effectiveMass()) < 0.001D,
                "Sable body retained stale mass: tracked=" + trackedMass
                    + ", assigned=" + value.effectiveMass());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_05_placement", setupTicks = 5, timeoutTicks = 40)
    public static void placementUsesClickedFaceInWorldAndRotatedStructure(GameTestHelper helper) {
        var level = helper.getLevel();
        var body = SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(level),
            SableTestHelper.absolutePosition(helper, new Vector3d(4, 2, 4)),
            blocks -> blocks.setBlock(BlockPos.ZERO, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL));
        var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DockPlacement"));
        var savedPose = new dev.ryanhcode.sable.companion.math.Pose3d(body.logicalPose());
        try {
            BlockPos worldPos = helper.absolutePos(new BlockPos(4, 4, 4));
            assertPlacementDirections(helper, player, worldPos, null);
            for (var rotation : java.util.List.of(new org.joml.Quaterniond(),
                    new org.joml.Quaterniond().rotateY(Math.PI / 2),
                    new org.joml.Quaterniond().rotateZ(Math.PI),
                    new org.joml.Quaterniond().rotateXYZ(0.7, 1.1, -0.9))) {
                body.logicalPose().orientation().set(rotation);
                assertPlacementDirections(helper, player, body.getPlot().getCenterBlock().above(4), body.logicalPose());
            }
        } finally {
            body.logicalPose().set(savedPose);
        }
        helper.succeed();
    }

    private static void assertPlacementDirections(GameTestHelper helper,
            net.minecraft.server.level.ServerPlayer player, BlockPos pos,
            dev.ryanhcode.sable.companion.math.Pose3d pose) {
        for (Direction expected : Direction.values()) {
            var eye = net.minecraft.world.phys.Vec3.atCenterOf(pos).add(
                -expected.getStepX() * 3, -expected.getStepY() * 3, -expected.getStepZ() * 3);
            if (pose != null) eye = pose.transformPosition(eye);
            player.setPos(eye.x, eye.y - player.getEyeHeight(), eye.z);
            for (Block block : java.util.List.of(ModBlocks.CARGO_DOCKING_PORT.get(), ModBlocks.CARGO_DOCKING_CONNECTOR.get(),
                    ModBlocks.CARGO_RAIL_INTERFACE.get())) {
                var context = new net.minecraft.world.item.context.BlockPlaceContext(helper.getLevel(), player,
                    net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(block),
                    new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                        expected, pos, false));
                helper.assertTrue(context.getClickedPos().equals(pos), "Placement fixture selected another position");
                var state = block.getStateForPlacement(context);
                helper.assertTrue(state != null, "Placement unexpectedly rejected " + block + ", face=" + expected + ", pos=" + pos);
                Direction front = java.util.Arrays.stream(context.getNearestLookingDirections())
                    .filter(direction -> direction.getAxis() != expected.getAxis()).findFirst().orElseThrow().getOpposite();
                helper.assertTrue(state.getValue(CargoDockingPortBlock.FACING) == expected,
                    "Placement does not use the native local directions: " + block + ", face=" + expected + ", pose=" + pose);
                if (block == ModBlocks.CARGO_RAIL_INTERFACE.get()) helper.assertTrue(
                    state.getValue(cn.or15.cargoverse.block.CargoRailInterfaceBlock.AXIS) == front.getAxis(),
                    "Trolley axis does not follow the native local look order");

            }
        }
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_06_complete", setupTicks = 5, timeoutTicks = 80)
    public static void allCargoPortsMustMatchOneGroupWithOnlyOneConstraint(GameTestHelper helper) {
        ServerSubLevel activeBody = spawnConnector(helper, new Vector3d(4, 2, 4));
        ServerSubLevel cargoBody = SableTestHelper.spawnSubLevel(
            SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, new Vector3d(4, 2, 4)), accessor -> {
                for (int z = 0; z < 2; z++) accessor.setBlock(new BlockPos(0, 0, z),
                    ModBlocks.CARGO_DOCKING_PORT.get().defaultBlockState()
                        .setValue(CargoDockingPortBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
            });
        BlockPos mainPos = activeBody.getPlot().getCenterBlock();
        BlockPos passivePos = cargoBody.getPlot().getCenterBlock();
        alignInitialAnchors(helper, activeBody, cargoBody);
        helper.runAtTickTime(3, () -> {
            var level = helper.getLevel();
            var main = requireDockingPort(helper, mainPos, "main");
            var passive = requireDockingPort(helper, passivePos, "passive");
            helper.assertTrue(!main.pairingService().restore(level, passive),
                "Restore bypassed full cargo coverage");
            activeBody.getPlot().getEmbeddedLevelAccessor().setBlock(new BlockPos(0, 0, 1),
                ModBlocks.CARGO_DOCKING_CONNECTOR.get().defaultBlockState()
                    .setValue(CargoDockingConnectorBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
            var secondary = requireDockingPort(helper, mainPos.south(), "secondary");
            secondary.setDockingFrequency(1);
            helper.assertTrue(!main.pairingService().restore(level, passive), "Two separate groups jointly covered one cargo");
            secondary.setDockingFrequency(0);
            main.setDock(passive);
            helper.assertTrue(main.hasOtherPort(), "Complete cargo docking did not connect; mainDistance="
                + CargoDockingGeometry.tipDistance(level, main, passive)
                + ", opposed=" + CargoDockingGeometry.directionsOpposed(main, passive)
                + ", secondaryDistance=" + CargoDockingGeometry.tipDistance(level, secondary,
                    requireDockingPort(helper, passivePos.south(), "secondary passive")));
            helper.assertTrue(secondary.constraintController().currentHandle() == null,
                "Secondary connector created an additional physical constraint");
            secondary.setDock(requireDockingPort(helper, passivePos.south(), "secondary passive"));
            helper.assertTrue(secondary.constraintController().currentHandle() == null,
                "A connected group's secondary was allowed to create a second constraint");
            helper.assertTrue(CargoDockingConnectorGroupManager.validConnectorCount(level,
                CargoDockingGroupKey.from(main)) == 2, "Complete snapshot lost a secondary match");
            helper.assertTrue(CargoDockingConnectorGroupManager.loadTargets(level).stream()
                    .anyMatch(target -> target.involves(activeBody.getUniqueId())),
                "Diagnostic target was not retained");
        });
        helper.runAtTickTime(25, () -> helper.getLevel().setBlock(mainPos.south(),
            Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL));
        helper.runAtTickTime(35, () -> {
            var main = requireDockingPort(helper, mainPos, "main after secondary removal");
            helper.assertTrue(!main.hasOtherPort(), "Removing a required secondary left the main constraint alive");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_07_frequency", setupTicks = 5, timeoutTicks = 40)
    public static void bandChannelMenuPersistsAndRejectsStaleOrRemoteEdits(GameTestHelper helper) {
        var body = spawnConnector(helper, new Vector3d(4, 2, 4));
        var pos = body.getPlot().getCenterBlock();
        helper.runAtTickTime(3, () -> {
            var level = helper.getLevel();
            var connector = requireDockingPort(helper, pos, "frequency connector");
            var player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "DockFrequency"));
            var world = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,
                net.minecraft.world.phys.Vec3.atCenterOf(pos));
            player.setPos(world.x, world.y, world.z);
            var menu = new cn.or15.cargoverse.menu.CargoDockingFrequencyMenu(1, player.getInventory(), connector);
            helper.assertTrue(menu.stillValid(player), "Projected Sable connector was outside menu range");
            helper.assertTrue(menu.save(player, 259), "Z-9 frequency was rejected");
            helper.assertTrue(connector.getDockingFrequency() == 259
                && CargoDockingGroupKey.from(connector).frequency() == 259, "Frequency group did not change");
            helper.assertTrue(!menu.save(player, -1) && !menu.save(player, 260), "Out-of-range frequency was accepted");
            var saved = connector.saveWithoutMetadata(level.registryAccess());
            helper.assertTrue(saved.getInt("DockingBand") == 25 && saved.getInt("DockingChannel") == 9
                && !saved.contains("DockingGroupItemFirst"), "Frequency was not persisted independently of items");
            player.setPos(world.x + 20, world.y, world.z);
            helper.assertTrue(!menu.save(player, 2), "Remote edit was accepted");
            player.setPos(world.x, world.y, world.z);
            level.removeBlockEntity(pos);
            var replacement = new CargoDockingPortBlockEntity(pos, level.getBlockState(pos));
            replacement.loadWithComponents(saved, level.registryAccess());
            level.setBlockEntity(replacement);
            helper.assertTrue(replacement.getDockingFrequency() == 259, "Frequency was lost after reload");
            helper.assertTrue(!menu.save(player, 3), "Old menu modified a replaced block entity");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_08_count_timeout", setupTicks = 5, timeoutTicks = 90)
    public static void insufficientGroupGuidesButTearsOffAfterAlignment(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(level),
            SableTestHelper.absolutePosition(helper, new Vector3d(4, 2, 4)), accessor -> {
                for (int z = 0; z < 4; z++) accessor.setBlock(new BlockPos(0, 0, z),
                    ModBlocks.CARGO_DOCKING_CONNECTOR.get().defaultBlockState()
                        .setValue(CargoDockingConnectorBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
            });
        var cargo = SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(level),
            SableTestHelper.absolutePosition(helper, new Vector3d(6, 2, 4)), accessor -> {
                for (int z = 0; z < 3; z++) accessor.setBlock(new BlockPos(0, 0, z),
                    ModBlocks.CARGO_DOCKING_PORT.get().defaultBlockState()
                        .setValue(CargoDockingPortBlock.FACING, Direction.WEST), Block.UPDATE_ALL);
            });
        BlockPos sourcePos = source.getPlot().getCenterBlock();
        BlockPos passivePos = cargo.getPlot().getCenterBlock();
        helper.runAtTickTime(3, () -> {
            var main = requireDockingPort(helper, sourcePos, "count-check main");
            var passive = requireDockingPort(helper, passivePos, "count-check cargo");
            for (int z = 0; z < 4; z++)
                requireDockingPort(helper, sourcePos.south(z), "group member").setDockingFrequency(z < 2 ? 5 : 6);
            helper.assertTrue(!CargoDockingCompleteness.hasEnoughConnectors(main, passive),
                "Two A-5 connectors plus two A-6 connectors incorrectly covered three cargo ports");
            for (int z = 2; z < 4; z++)
                requireDockingPort(helper, sourcePos.south(z), "surplus member").setDockingFrequency(5);
            helper.assertTrue(CargoDockingCompleteness.hasEnoughConnectors(main, passive),
                "Four same-group connectors should pass the three-port count check");
            for (int z = 2; z < 4; z++)
                requireDockingPort(helper, sourcePos.south(z), "excluded member").setDockingFrequency(6);
            helper.assertTrue(CargoDockingGeometry.directionsOpposed(main, passive)
                && CargoDockingGeometry.tipsWithin(level, main, passive, CargoDockingPairingService.MAGNET_PAIR_DISTANCE),
                "Count-check fixture is not otherwise eligible for guiding");
            main.handleRedstoneSignal(true);
            helper.assertTrue(main.canGuideWith(passive, CargoDockingPairingService.MAGNET_PAIR_DISTANCE),
                "Insufficient group could not guide");
            main.pairingService().search(level);
            helper.assertTrue(main.pairingService().hasTarget(), "Insufficient group did not acquire a target");
            alignAnchors(level, source, cargo);
            main.pairingService().search(level);
            helper.assertTrue(main.hasOtherPort() && main.constraintController().isAligning()
                && main.connectorState() == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Insufficient group did not enter temporary alignment");
            helper.assertTrue(CargoDockingConnectorGroupManager.validConnectorCount(level,
                    CargoDockingGroupKey.from(main)) == 2,
                "Temporary dock did not display the two matched connectors");
            helper.assertTrue(CargoDockingConnectorGroupManager.loadTargets(level).stream()
                    .noneMatch(target -> target.involves(source.getUniqueId())),
                "Temporary dock entered the load diagnostic index");
            helper.assertTrue(!main.saveWithoutMetadata(level.registryAccess()).contains("RestoreEndpoint"),
                "Temporary dock was saved as a restorable connection");
        });
        helper.runAtTickTime(4, () -> requireDockingPort(helper, sourcePos, "main").handleRedstoneSignal(false));
        helper.runAtTickTime(8, () -> {
            var main = requireDockingPort(helper, sourcePos, "main during alignment");
            helper.assertTrue(main.hasOtherPort() && main.constraintController().isAligning(),
                "Temporary dock released before alignment finished");
        });
        helper.runAtTickTime(17, () -> {
            for (int z = 0; z < 4; z++) {
                var member = requireDockingPort(helper, sourcePos.south(z), "connector after tear-off");
                helper.assertTrue(member.connectorState() == CargoDockingConnectorBlock.ConnectorState.OFF
                    && !member.hasOtherPort(), "Insufficient group did not return to OFF after alignment");
                var visual = new CompoundTag();
                member.write(visual, level.registryAccess(), true);
                helper.assertTrue(visual.contains("TearOffTick") == (z < 2),
                    "Only the connectors that actually engaged should receive the tear-off effect");
            }
            var passive = requireDockingPort(helper, passivePos, "passive after tear-off");
            helper.assertTrue(!passive.hasOtherPort() && CargoDockingPortIndex.owningGroup(level, passivePos) == null,
                "Temporary dock retained its constraint or interface reservation");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_matched_timeout", setupTicks = 5, timeoutTicks = 40)
    public static void matchedTargetCannotExtendSearch(GameTestHelper helper) {
        var level = helper.getLevel();
        var source = spawnConnector(helper, new Vector3d(4, 2, 4));
        var cargo = spawnPassive(helper, new Vector3d(6, 2, 4));
        helper.runAtTickTime(3, () -> {
            var main = requireDockingPort(helper, source.getPlot().getCenterBlock(), "searching connector");
            var passive = requireDockingPort(helper, cargo.getPlot().getCenterBlock(), "matched target");
            main.handleRedstoneSignal(true);
            main.tick();
            main.pairingService().search(level);
            helper.assertTrue(main.canGuideWith(passive, CargoDockingPairingService.MAGNET_PAIR_DISTANCE)
                && main.pairingService().hasTarget() && !main.hasOtherPort(),
                "Fixture did not acquire an eligible target outside locking tolerance");

            // Advance the connector countdown without a physics step, keeping the target in range but out of contact.
            for (int tick = 1; tick < CargoDockingStateMachine.SEARCH_DURATION_TICKS - 1; tick++) main.tick();
            helper.assertTrue(main.pairingService().hasTarget()
                && main.connectorState() == CargoDockingConnectorBlock.ConnectorState.SEARCHING,
                "Matched target did not stay in range through the final search tick");
            main.tick();
            helper.assertTrue(!main.pairingService().hasTarget() && !main.hasOtherPort()
                && main.connectorState() == CargoDockingConnectorBlock.ConnectorState.OFF,
                "Matched target extended search past three seconds");
            helper.succeed();
        });
    }

    private static ServerSubLevel spawnConnector(GameTestHelper helper, Vector3d position) {
        return spawnConnector(helper, position, Direction.EAST);
    }

    private static ServerSubLevel spawnConnector(GameTestHelper helper, Vector3d position, Direction facing) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> accessor.setBlock(
                BlockPos.ZERO,
                ModBlocks.CARGO_DOCKING_CONNECTOR.get().defaultBlockState()
                    .setValue(CargoDockingConnectorBlock.FACING, facing),
                Block.UPDATE_ALL));
    }

    private static void alignInitialAnchors(GameTestHelper helper, ServerSubLevel first, ServerSubLevel second) {
        // Sable spawn positions refer to body poses, whose pivots change while initial mass is built.
        // Initialize this reload/matching fixture by actual model anchors, not equal body origins.
        for (int tick = 1; tick <= 3; tick++) {
            helper.runAtTickTime(tick, () -> alignAnchors(helper.getLevel(), first, second));
        }
    }

    private static void alignAnchors(ServerLevel level, ServerSubLevel first, ServerSubLevel second) {
        var a = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,
            net.minecraft.world.phys.Vec3.atCenterOf(first.getPlot().getCenterBlock()));
        var b = dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(level,
            net.minecraft.world.phys.Vec3.atCenterOf(second.getPlot().getCenterBlock()));
        second.logicalPose().position().add(a.x - b.x, a.y - b.y, a.z - b.z);
        SubLevelContainer.getContainer(level).physicsSystem().getPhysicsHandle(second).teleport(
            new Vector3d(second.logicalPose().position()), new Quaterniond(second.logicalPose().orientation()));
    }

    private static ServerSubLevel spawnPassive(GameTestHelper helper, Vector3d position) {
        return spawnPassive(helper, position, Direction.WEST);
    }

    private static ServerSubLevel spawnPassive(GameTestHelper helper, Vector3d position, Direction facing) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> accessor.setBlock(
                BlockPos.ZERO,
                ModBlocks.CARGO_DOCKING_PORT.get().defaultBlockState()
                    .setValue(CargoDockingPortBlock.FACING, facing),
                Block.UPDATE_ALL));
    }

    private static CargoDockingPortBlockEntity requireDockingPort(GameTestHelper helper,
                                                                  BlockPos position,
                                                                  String fixtureRole) {
        BlockEntity blockEntity = helper.getLevel().getBlockEntity(position);
        helper.assertTrue(blockEntity instanceof CargoDockingPortBlockEntity,
            "Expected " + fixtureRole + " to be CargoDockingPortBlockEntity at " + position
                + ", but found " + (blockEntity == null ? "no block entity"
                : blockEntity.getClass().getName()));
        return (CargoDockingPortBlockEntity) blockEntity;
    }
}
