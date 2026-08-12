package cn.or15.cargoverse.blockentity;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingPortBlock;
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

    @GameTest(template = TEMPLATE, timeoutTicks = 80)
    public static void connectorLocksAndSurvivesLoadMonitorArming(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        spawnPassive(helper, new Vector3d(5.0D, 2.0D, 4.0D));
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();

        helper.runAtTickTime(2, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            helper.assertTrue(connector != null, "Cargo docking connector block entity was not created");
            connector.handleRedstoneSignal(true);
        });
        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            connector.handleRedstoneSignal(false);
        });
        helper.runAtTickTime(25, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            helper.assertTrue(connector != null && connector.hasOtherPort(),
                "Cargo docking connector did not retain its fixed constraint after alignment");
            helper.assertTrue(connector.connectorState()
                    == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Cargo docking connector did not remain visually connected");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 40)
    public static void restoreRejectsPortsThatMovedOutOfTolerance(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        ServerSubLevel passiveBody = spawnPassive(helper, new Vector3d(8.0D, 2.0D, 4.0D));
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        BlockPos passivePos = passiveBody.getPlot().getCenterBlock();

        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            CargoDockingPortBlockEntity passive = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(passivePos);
            helper.assertTrue(connector != null && passive != null,
                "Cargo docking endpoints were not created");
            helper.assertTrue(!connector.pairingService().restore(helper.getLevel(), passive),
                "Restore created a fixed constraint across an unsafe distance");
            helper.assertTrue(!connector.hasOtherPort() && !passive.hasOtherPort(),
                "Rejected restore left a physical pairing behind");
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 120)
    public static void serializedConnectionRestoresAfterRuntimeHandleIsLost(GameTestHelper helper) {
        ServerSubLevel connectorBody = spawnConnector(helper, new Vector3d(4.0D, 2.0D, 4.0D));
        spawnPassive(helper, new Vector3d(5.0D, 2.0D, 4.0D));
        BlockPos connectorPos = connectorBody.getPlot().getCenterBlock();
        AtomicReference<CompoundTag> saved = new AtomicReference<>();

        helper.runAtTickTime(2, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            connector.handleRedstoneSignal(true);
        });
        helper.runAtTickTime(3, () -> {
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            connector.handleRedstoneSignal(false);
        });
        helper.runAtTickTime(28, () -> {
            ServerLevel level = helper.getLevel();
            CargoDockingPortBlockEntity connector = (CargoDockingPortBlockEntity)
                level.getBlockEntity(connectorPos);
            helper.assertTrue(connector != null && connector.hasOtherPort(),
                "Fixture did not establish a connection before reload simulation");

            connector.constraintController().breakConstraint();
            helper.assertTrue(!connector.hasOtherPort(),
                "Runtime handle remained valid after simulated physics shutdown");
            saved.set(connector.saveWithoutMetadata(level.registryAccess()));
            helper.assertTrue(saved.get().contains("RestoreEndpoint", net.minecraft.nbt.Tag.TAG_COMPOUND),
                "Logical endpoint was lost when the runtime handle became invalid");

            connector.onChunkUnloaded();
            level.removeBlockEntity(connectorPos);
            CargoDockingPortBlockEntity restored = new CargoDockingPortBlockEntity(
                connectorPos, level.getBlockState(connectorPos));
            restored.loadWithComponents(saved.get(), level.registryAccess());
            level.setBlockEntity(restored);
            helper.assertTrue(restored.pendingRestoreIdentity() != null,
                "Serialized logical endpoint was not loaded into the restorer");
        });
        helper.runAtTickTime(55, () -> {
            CargoDockingPortBlockEntity restored = (CargoDockingPortBlockEntity)
                helper.getLevel().getBlockEntity(connectorPos);
            helper.assertTrue(restored != null && restored.hasOtherPort(),
                "Saved logical endpoint did not rebuild the lost fixed constraint; pending="
                    + (restored == null ? null : restored.pendingRestoreIdentity())
                    + ", state=" + (restored == null ? null : restored.connectorState()));
            helper.assertTrue(restored.connectorState()
                    == CargoDockingConnectorBlock.ConnectorState.CONNECTED,
                "Restored connector did not return to CONNECTED state");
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
}
