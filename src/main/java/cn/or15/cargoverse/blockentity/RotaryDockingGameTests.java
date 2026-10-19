package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.HeavyDockingInterfacePartBlock;
import cn.or15.cargoverse.block.RotaryDockingConnectorBlock;
import cn.or15.cargoverse.registry.ModBlocks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.neoforge.gametest.SableTestHelper;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.concurrent.atomic.AtomicReference;

/** In-world coverage for Create gear input into the heavy docking interface. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class RotaryDockingGameTests {
    private static final String TEMPLATE = "rail_empty";
    private static final BlockPos CONTROLLER = new BlockPos(4, 2, 4);

    private RotaryDockingGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_01_kinetics", setupTicks = 5, timeoutTicks = 80)
    public static void sideCogDrivesEngagementStroke(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);

        helper.runAfterDelay(30, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(Math.abs(connector.getSpeed()) > 0.001F,
                "Create side cog did not propagate RPM into the heavy docking interface");
            helper.assertTrue(connector.engagementProgress() > 0.0D,
                "Heavy docking engagement did not integrate the received RPM");
            helper.assertTrue(connector.engagementProgress() < 1.0D,
                "Maximum RPM closed the interface before its search window elapsed");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_02_capture", setupTicks = 5, timeoutTicks = 170)
    public static void capturesAlignsPromotesAndUnlocks(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);

        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(10, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity) helper.getLevel()
                .getBlockEntity(pointBody.getPlot().getCenterBlock());
            helper.assertTrue(connector.hasTemporaryAlignment(),
                "A compatible moving connection point was not captured with a temporary lock; "
                    + dockingDiagnostics(helper.getLevel(), connector, point));
        });
        helper.runAtTickTime(82, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity) helper.getLevel()
                .getBlockEntity(pointBody.getPlot().getCenterBlock());
            helper.assertTrue(connector.hasPhysicalConnection(),
                "A completed engagement stroke did not promote the fixed lock to a rotary constraint; "
                    + dockingDiagnostics(helper.getLevel(), connector, point));
        });
        helper.runAtTickTime(98, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "The promoted rotary constraint did not remain valid until release");
            setMotorSpeed(helper, motorPos(CONTROLLER), -256);
        });
        helper.runAtTickTime(145, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(!connector.hasPhysicalConnection(),
                "Reverse rotation did not remove the rotary constraint");
            helper.assertTrue(connector.engagementProgress() <= 1.0E-9D,
                "Reverse rotation did not fully release the engagement stroke");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_03_restore", setupTicks = 5, timeoutTicks = 140)
    public static void serializedConnectionRebuildsItsRotaryConstraint(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        AtomicReference<CompoundTag> saved = new AtomicReference<>();

        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(112, () -> {
            ServerLevel level = helper.getLevel();
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "Fixture did not establish a connection before serialization");
            saved.set(connector.saveWithoutMetadata(level.registryAccess()));
            BlockPos controllerPos = connector.getBlockPos();
            level.removeBlock(controllerPos, false);
            var state = interfaceState();
            level.setBlock(controllerPos, state, Block.UPDATE_ALL);
            level.setBlock(interfacePartPos(controllerPos, state), interfacePartState(state),
                Block.UPDATE_ALL);
            RotaryDockingConnectorBlockEntity restored =
                (RotaryDockingConnectorBlockEntity) level.getBlockEntity(controllerPos);
            restored.loadWithComponents(saved.get(), level.registryAccess());
        });
        helper.runAtTickTime(132, () -> {
            RotaryDockingConnectorBlockEntity restored = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(restored.hasPhysicalConnection(),
                "Serialized endpoint identity did not rebuild the rotary constraint");
            helper.assertTrue(restored.dockingState() == RotaryDockingState.CONNECTED,
                "Restored connector did not return to CONNECTED state");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_04_exclusive_claim", setupTicks = 5, timeoutTicks = 90)
    public static void twoInterfacesCannotClaimTheSameConnectionPoint(GameTestHelper helper) {
        BlockPos secondController = CONTROLLER.east();
        placeInterface(helper, CONTROLLER);
        placeInterface(helper, secondController);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));

        helper.runAtTickTime(12, () -> {
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity) helper.getLevel()
                .getBlockEntity(pointBody.getPlot().getCenterBlock());
            RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(point);
            RotaryDockingConnectorBlockEntity first = helper.getBlockEntity(CONTROLLER);
            RotaryDockingConnectorBlockEntity second = helper.getBlockEntity(secondController);
            helper.assertTrue(RotaryDockingPortIndex.reserve(helper.getLevel(), identity,
                    first.getBlockPos()),
                "The first heavy interface could not reserve an unoccupied connection point");
            helper.assertTrue(!RotaryDockingPortIndex.reserve(helper.getLevel(), identity,
                    second.getBlockPos()),
                "A second heavy interface claimed an already reserved connection point");
            RotaryDockingPortIndex.release(helper.getLevel(), identity, first.getBlockPos());
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_05_shared_alignment", setupTicks = 5, timeoutTicks = 140)
    public static void twoInterfacesShareAlignmentAndLockIndependently(GameTestHelper helper) {
        BlockPos secondController = CONTROLLER.south(2);
        placeDrivenInterface(helper, CONTROLLER);
        placeDrivenInterface(helper, secondController);
        ServerSubLevel pointBody = spawnConnectionPointPair(helper,
            alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);

        helper.runAtTickTime(2, () -> {
            setMotorSpeed(helper, motorPos(CONTROLLER), 256);
            setMotorSpeed(helper, motorPos(secondController), 256);
        });
        helper.runAtTickTime(112, () -> {
            RotaryDockingConnectorBlockEntity first = helper.getBlockEntity(CONTROLLER);
            RotaryDockingConnectorBlockEntity second = helper.getBlockEntity(secondController);
            helper.assertTrue(first.hasPhysicalConnection() || second.hasPhysicalConnection(),
                "The uniquely selected main interface did not create a rotary constraint");
            RotaryDockingConnectorBlockEntity nonMain = first.hasPhysicalConnection()
                ? second : first;
            helper.assertTrue(nonMain.hasPhysicalConnection()
                    || nonMain.dockingState() == RotaryDockingState.ENGAGED_EMPTY,
                "The non-main member neither locked nor completed its tolerance decision");
            helper.assertTrue(!first.hasTemporaryAlignment() && !second.hasTemporaryAlignment(),
                "Finalized interfaces retained shared temporary guidance");
            helper.assertTrue(!pointBody.isRemoved()
                    && new Vector3d(pointBody.logicalPose().position()).isFinite(),
                "Multi-interface finalization invalidated the moving structure pose");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_06_reject_misaligned", setupTicks = 5, timeoutTicks = 110)
    public static void misalignedEndpointIsRejectedWithoutImpulse(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper,
            alignedPointPosition(CONTROLLER), Direction.NORTH);
        stabilizeUntil(helper, pointBody, 24);
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(45, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity)
                helper.getLevel().getBlockEntity(pointBody.getPlot().getCenterBlock());
            helper.assertTrue(!RotaryDockingGeometry.bearingAxesWithinCaptureAngle(
                    helper.getLevel(), connector, point),
                "The test fixture did not create an axis-incompatible endpoint");
            helper.assertTrue(!connector.hasPhysicalConnection(),
                "The axis-incompatible endpoint created a final constraint");
            helper.assertTrue(connector.dockingState() == RotaryDockingState.ENGAGED_EMPTY,
                "The axis-incompatible endpoint was not rejected cleanly");
            helper.assertTrue(!connector.hasTemporaryAlignment(),
                "An axis-incompatible endpoint received temporary physical guidance");
            helper.assertTrue(!pointBody.isRemoved(),
                "The moving structure disappeared while rejecting a subordinate bearing");
            Vector3d position = new Vector3d(pointBody.logicalPose().position());
            helper.assertTrue(position.isFinite(),
                "Subordinate rejection produced a non-finite physical pose");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_08_destroy_release", setupTicks = 5, timeoutTicks = 120)
    public static void destroyingConnectionPointReleasesTheBearing(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(82, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "Fixture did not establish a connection before endpoint destruction");
            helper.getLevel().setBlock(pointBody.getPlot().getCenterBlock(),
                Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        });
        helper.runAtTickTime(95, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(!connector.hasPhysicalConnection(),
                "Destroying the heavy connection point did not release the bearing");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_09_reload_restore", setupTicks = 5, timeoutTicks = 140)
    public static void temporarilyUnloadedConnectionPointRestoresAfterReload(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        AtomicReference<BlockPos> pointPos = new AtomicReference<>();
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(82, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "Fixture did not establish a connection before endpoint unload");
            BlockPos pos = pointBody.getPlot().getCenterBlock();
            pointPos.set(pos);
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity)
                helper.getLevel().getBlockEntity(pos);
            point.setLevel(null);
            helper.getLevel().removeBlockEntity(pos);
        });
        helper.runAtTickTime(92, () -> {
            BlockPos pos = pointPos.get();
            helper.getLevel().setBlockEntity(new HeavyConnectionPointBlockEntity(
                pos, helper.getLevel().getBlockState(pos)));
        });
        helper.runAtTickTime(112, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "The bearing was not rebuilt after the connection-point block entity reloaded");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_10_lazy_invalidation", setupTicks = 5, timeoutTicks = 90)
    public static void lazyInvalidationClearsReservationAndNotifiesConnector(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper,
            alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(82, () -> {
            ServerLevel level = helper.getLevel();
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(),
                "Fixture did not establish a connection before lazy invalidation");
            BlockPos pos = pointBody.getPlot().getCenterBlock();
            HeavyConnectionPointBlockEntity point = (HeavyConnectionPointBlockEntity)
                level.getBlockEntity(pos);
            RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(point);
            point.setLevel(null);
            level.removeBlockEntity(pos);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);

            RotaryDockingPortIndex.nearby(level, connector,
                RotaryDockingPairingService.CAPTURE_RADIUS);

            helper.assertTrue(!RotaryDockingPortIndex.isReserved(level, identity),
                "Lazy invalidation left a stale heavy connection-point reservation");
            helper.assertTrue(!connector.hasPhysicalConnection(),
                "Lazy invalidation did not notify and release the occupying interface");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_11_part_removal", setupTicks = 5, timeoutTicks = 120)
    public static void interfacePartRemovalReleasesConnectedConstraintsAndReservation(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(82, () -> {
            ServerLevel level = helper.getLevel();
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(), "Fixture did not establish its bearing");
            BlockPos part = interfacePartPos(helper.absolutePos(CONTROLLER), connector.getBlockState());
            BlockState original = level.getBlockState(part);
            replaceWithoutCallbacks(level, part, Blocks.AIR.defaultBlockState());
            connector.tick();
            helper.assertTrue(connector.hasController() && connector.hasPhysicalConnection(),
                "Missing placeholder removed a connection owned by a surviving core");
            replaceWithoutCallbacks(level, part, original);
            level.setBlock(part, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            assertInterfaceReleased(helper, connector, pointBody);
            helper.assertTrue(level.getBlockState(part).is(Blocks.STONE),
                "Dismantling erased the placeholder's replacement");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = "sable_heavy_12_core_removal", setupTicks = 5, timeoutTicks = 120)
    public static void bypassedCoreRemovalCannotLeaveGhostBearingOrResurrectCore(GameTestHelper helper) {
        placeDrivenInterface(helper, CONTROLLER);
        ServerSubLevel pointBody = spawnConnectionPoint(helper, alignedPointPosition(CONTROLLER));
        stabilizeUntil(helper, pointBody, 24);
        helper.runAtTickTime(2, () -> setMotorSpeed(helper, motorPos(CONTROLLER), 256));
        helper.runAtTickTime(82, () -> {
            RotaryDockingConnectorBlockEntity connector = helper.getBlockEntity(CONTROLLER);
            helper.assertTrue(connector.hasPhysicalConnection(), "Fixture did not establish its bearing");
            replaceWithoutCallbacks(helper.getLevel(), connector.getBlockPos(), Blocks.AIR.defaultBlockState());
            connector.tick();
            assertInterfaceReleased(helper, connector, pointBody);
            helper.assertTrue(helper.getLevel().getBlockState(connector.getBlockPos()).isAir(),
                "Disconnect rewrote the removed controller into the world");
            helper.succeed();
        });
    }

    private static void assertInterfaceReleased(GameTestHelper helper,
        RotaryDockingConnectorBlockEntity connector, ServerSubLevel pointBody) {
        ServerLevel level = helper.getLevel();
        var point = (HeavyConnectionPointBlockEntity) level.getBlockEntity(pointBody.getPlot().getCenterBlock());
        var identity = RotaryDockingEndpointIdentity.from(point);
        helper.assertTrue(level.getBlockEntity(connector.getBlockPos()) == null
            && !connector.hasPhysicalConnection() && !connector.hasTemporaryAlignment(),
            "Interface teardown retained an entity or alignment constraint");
        helper.assertTrue(!RotaryDockingPortIndex.isReserved(level, identity),
            "Interface teardown retained its connection-point reservation");
        helper.assertTrue(!connector.saveWithoutMetadata(level.registryAccess()).contains("RestoreRecord"),
            "Interface teardown retained a pending or connected restore record");
    }

    private static void replaceWithoutCallbacks(ServerLevel level, BlockPos pos, BlockState state) {
        var chunk = level.getChunkAt(pos);
        chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(
            pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        chunk.setUnsaved(true);
    }

    private static void placeDrivenInterface(GameTestHelper helper, BlockPos controller) {
        var state = placeInterface(helper, controller);
        Direction inputDirection = RotaryDockingConnectorBlock.modelRight(state);
        helper.setBlock(controller.above(), AllBlocks.COGWHEEL.get().defaultBlockState()
            .setValue(CogWheelBlock.AXIS,
                RotaryDockingConnectorBlock.inputAxis(state.getValue(RotaryDockingConnectorBlock.FACING),
                    state.getValue(RotaryDockingConnectorBlock.MOUNT_FACE))));
        helper.setBlock(controller.above().relative(inputDirection.getOpposite()),
            AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
                .setValue(DirectionalKineticBlock.FACING, inputDirection));
    }

    private static net.minecraft.world.level.block.state.BlockState placeInterface(
        GameTestHelper helper, BlockPos controller) {
        var state = interfaceState();
        helper.setBlock(controller, state);
        helper.setBlock(interfacePartPos(controller, state), interfacePartState(state));
        return state;
    }

    private static net.minecraft.world.level.block.state.BlockState interfaceState() {
        return ModBlocks.HEAVY_DOCKING_INTERFACE.get().defaultBlockState()
            .setValue(RotaryDockingConnectorBlock.FACING, Direction.EAST);
    }

    private static net.minecraft.world.level.block.state.BlockState interfacePartState(
        net.minecraft.world.level.block.state.BlockState controllerState) {
        return ModBlocks.HEAVY_DOCKING_INTERFACE_PART.get().defaultBlockState()
            .setValue(HeavyDockingInterfacePartBlock.FACING,
                controllerState.getValue(RotaryDockingConnectorBlock.FACING))
            .setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE,
                controllerState.getValue(RotaryDockingConnectorBlock.MOUNT_FACE));
    }

    private static BlockPos interfacePartPos(BlockPos controller,
                                              net.minecraft.world.level.block.state.BlockState state) {
        return controller.relative(RotaryDockingConnectorBlock.modelRight(state));
    }

    private static BlockPos motorPos(BlockPos controller) {
        Direction inputDirection = RotaryDockingConnectorBlock.modelRight(interfaceState());
        return controller.above().relative(inputDirection.getOpposite());
    }

    private static Vector3d alignedPointPosition(BlockPos controller) {
        var state = interfaceState();
        BlockPos part = interfacePartPos(controller, state);
        Direction front = state.getValue(RotaryDockingConnectorBlock.FACING);
        return new Vector3d(part.getX() + 0.5D, part.getY() + 0.5D,
            part.getZ() + 0.5D).fma(-3.0D / 16.0D,
            new Vector3d(front.getStepX(), front.getStepY(), front.getStepZ()));
    }

    private static ServerSubLevel spawnConnectionPoint(GameTestHelper helper, Vector3d position) {
        return spawnConnectionPoint(helper, position, Direction.EAST);
    }

    private static ServerSubLevel spawnConnectionPoint(GameTestHelper helper, Vector3d position,
                                                        Direction facing) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> accessor.setBlock(
                BlockPos.ZERO,
                ModBlocks.HEAVY_CONNECTION_POINT.get().defaultBlockState()
                    .setValue(cn.or15.cargoverse.block.HeavyConnectionPointBlock.FACING,
                        facing),
                Block.UPDATE_ALL));
    }

    private static ServerSubLevel spawnConnectionPointPair(GameTestHelper helper,
                                                            Vector3d position) {
        return spawnConnectionPointPair(helper, position, Direction.EAST, Direction.EAST);
    }

    private static ServerSubLevel spawnConnectionPointPair(GameTestHelper helper,
                                                            Vector3d position,
                                                            Direction firstFacing,
                                                            Direction secondFacing) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> {
                var base = ModBlocks.HEAVY_CONNECTION_POINT.get().defaultBlockState();
                accessor.setBlock(BlockPos.ZERO, base.setValue(
                    cn.or15.cargoverse.block.HeavyConnectionPointBlock.FACING, firstFacing),
                    Block.UPDATE_ALL);
                accessor.setBlock(new BlockPos(0, 0, 2), base.setValue(
                    cn.or15.cargoverse.block.HeavyConnectionPointBlock.FACING, secondFacing),
                    Block.UPDATE_ALL);
            });
    }

    private static void setMotorSpeed(GameTestHelper helper, BlockPos motorPos, int speed) {
        CreativeMotorBlockEntity motor = helper.getBlockEntity(motorPos);
        motor.generatedSpeed.setValue(speed);
        motor.updateGeneratedRotation();
    }

    private static void stabilizeUntil(GameTestHelper helper, ServerSubLevel body, int finalTick) {
        Vector3d position = new Vector3d(body.logicalPose().position());
        Quaterniond orientation = new Quaterniond(body.logicalPose().orientation());
        var handle = SubLevelContainer.getContainer(helper.getLevel()).physicsSystem()
            .getPhysicsHandle(body);
        for (int tick = 1; tick <= finalTick; tick++) {
            helper.runAtTickTime(tick, () -> handle.teleport(position, orientation));
        }
    }

    private static String dockingDiagnostics(ServerLevel level,
                                             RotaryDockingConnectorBlockEntity connector,
                                             HeavyConnectionPointBlockEntity point) {
        if (point == null) return "point=null, speed=" + connector.getSpeed()
            + ", progress=" + connector.engagementProgress();
        RotaryDockingEndpointIdentity identity = RotaryDockingEndpointIdentity.from(point);
        return "speed=" + connector.getSpeed()
            + ", progress=" + connector.engagementProgress()
            + ", state=" + connector.dockingState()
            + ", distance=" + RotaryDockingGeometry.captureDistance(level, connector, point)
            + ", connectorCenter=" + RotaryDockingGeometry.globalCenter(level, connector)
            + ", pointCenter=" + RotaryDockingGeometry.globalCenter(level, point)
            + ", connectorAnchor=" + dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(
                level, connector.dockingSurfacePosition())
            + ", pointAnchor=" + dev.ryanhcode.sable.Sable.HELPER.projectOutOfSubLevel(
                level, point.dockingSurfacePosition())
            + ", axisAngle=" + RotaryDockingGeometry.bearingAxisAngleDegrees(level, connector, point)
            + ", identity=" + identity
            + ", resolution=" + (identity == null ? null : identity.resolve(level).status())
            + ", nearby=" + RotaryDockingPortIndex.nearby(level, connector,
                RotaryDockingPairingService.CAPTURE_RADIUS).size();
    }
}
