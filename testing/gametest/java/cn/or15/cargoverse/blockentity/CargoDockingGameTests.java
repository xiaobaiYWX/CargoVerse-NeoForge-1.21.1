package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
import cn.or15.cargoverse.cargo.CargoPhysicalState;
import cn.or15.cargoverse.physics.CargoPhysicsAdapters;
import cn.or15.cargoverse.registry.ModBlocks;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.concurrent.atomic.AtomicReference;

/** In-world regression coverage for the ordinary cargo docking system. */
@GameTestHolder("cargoverse")
@PrefixGameTestTemplate(false)
public final class CargoDockingGameTests {
    private static final String TEMPLATE = "rail_empty";

    private CargoDockingGameTests() {
    }

    @GameTest(template = TEMPLATE, batch = "sable_ordinary_01_lock", setupTicks = 5, timeoutTicks = 80)
    public static void connectorLocksAndSurvivesLoadMonitorArming(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        ServerSubLevel passiveBody = spawnPassive(helper, new Vector3d(5.0D, 2.0D, 4.0D));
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
            helper.assertTrue(passive.portVisualState() == CargoDockingPortVisualState.NORMAL,
                "Fully aligned passive port did not finish in its closed NORMAL pose");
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
    public static void serializedConnectionRestoresAfterRuntimeHandleIsLost(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        spawnPassive(helper, new Vector3d(5.0D, 2.0D, 4.0D));
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        AtomicReference<CargoDockingPortBlockEntity> restoredReference = new AtomicReference<>();

        helper.runAtTickTime(2, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.handleRedstoneSignal(true);
        });
        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            connector.handleRedstoneSignal(false);
        });
        helper.startSequence().thenWaitUntil(() -> {
            ServerLevel level = helper.getLevel();
            CargoDockingPortBlockEntity connector = requireDockingPort(helper, connectorPos, "connector");
            helper.assertTrue(connector.hasOtherPort(),
                "Fixture did not establish a connection before reload simulation");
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

    private static ServerSubLevel spawnConnector(GameTestHelper helper, Vector3d position) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> accessor.setBlock(
                BlockPos.ZERO,
                ModBlocks.CARGO_DOCKING_CONNECTOR.get().defaultBlockState()
                    .setValue(CargoDockingConnectorBlock.FACING, Direction.EAST),
                Block.UPDATE_ALL));
    }

    private static ServerSubLevel spawnPassive(GameTestHelper helper, Vector3d position) {
        return SableTestHelper.spawnSubLevel(SubLevelContainer.getContainer(helper.getLevel()),
            SableTestHelper.absolutePosition(helper, position), accessor -> accessor.setBlock(
                BlockPos.ZERO,
                ModBlocks.CARGO_DOCKING_PORT.get().defaultBlockState()
                    .setValue(CargoDockingPortBlock.FACING, Direction.WEST),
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
