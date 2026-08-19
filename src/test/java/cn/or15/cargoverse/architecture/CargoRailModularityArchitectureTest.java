package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CargoRailModularityArchitectureTest {
    @Test
    void slideInterfaceSharesNodePlacementAndOrientationState() throws Exception {
        Path root = CargoVerseTestKit.projectRoot().resolve("src/main/java/cn/or15/cargoverse");
        String node = Files.readString(root.resolve("block/CargoRailBlock.java"));
        String slide = Files.readString(root.resolve("block/CargoRailInterfaceBlock.java"));
        String renderer = Files.readString(root.resolve("client/CargoRailRenderer.java"));
        String physics = Files.readString(root.resolve("blockentity/CargoRailPhysics.java"));
        String heavyOrientation = Files.readString(root.resolve("block/HeavyDockingOrientation.java"));
        assertTrue(node.contains("public static Direction.Axis placementAxis("));
        assertTrue(node.contains("BlockPlacementFacing.inPlaneFacingPlayer(context, face)")
                && heavyOrientation.contains("BlockPlacementFacing.inPlaneFacingPlayer(context, up)"),
            "Rail nodes, slide interfaces and heavy endpoints must share one mounting-plane placement rule");
        assertTrue(slide.contains("CargoRailBlock.placementAxis(context, face)")
                && slide.contains("builder.add(FACING, AXIS)"),
            "Slide placement must share the node's mounting-plane axis rule");
        assertTrue(renderer.contains("state.getValue(CargoRailInterfaceBlock.AXIS)")
                && renderer.contains("CargoVerseClient.CARGO_RAIL_INTERFACE"),
            "Slide rendering must use the persisted node-style frame");
        assertTrue(physics.contains("getValue(CargoRailInterfaceBlock.AXIS)"),
            "Slide capture physics must use the same persisted axis as rendering");
    }

    @Test
    void managerRemainsALifecycleOrchestrator() throws Exception {
        Path blockEntities = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        String manager = Files.readString(blockEntities.resolve("CargoRailManager.java"));
        for (String implementationMethod : List.of(
            "void rebuildAffectedComponents(", "void restorePersistentAttachments(",
            "void captureNearestInterfaces(", "boolean applyRailCenterOfMass(",
            "Projection projectInterface("
        )) {
            assertFalse(manager.contains(implementationMethod),
                "CargoRailManager absorbed implementation responsibility: " + implementationMethod);
        }
        for (String module : List.of(
            "CargoRailLevelRuntime.java", "CargoRailGroupController.java",
            "CargoRailMotionController.java", "CargoRailPhysics.java",
            "CargoRailTopologyRuntime.java", "CargoRailConstants.java",
            "CargoRailAlignment.java", "CargoRailGroupFactory.java",
            "CargoRailRuntimeRegistry.java", "CargoRailGroupState.java",
            "CargoRailGroupContext.java", "CargoRailMotionContext.java",
            "CargoRailInterfaceIndex.java", "CargoRailCaptureService.java",
            "CargoRailCaptureContext.java", "CargoRailAttachmentRestorer.java",
            "CargoRailAttachmentRestoreContext.java",
            "CargoRailConnectionLifecycle.java", "CargoRailConnectionContext.java",
            "CargoRailTransitionService.java", "CargoRailTransitionContext.java",
            "RailGroup.java", "RailConnection.java", "Projection.java"
        )) {
            assertTrue(Files.isRegularFile(blockEntities.resolve(module)), "Missing rail module: " + module);
        }
        assertFalse(Files.exists(blockEntities.resolve("CargoRailTypes.java")),
            "Rail domain models returned to a nested type container");
        for (Path source : Files.list(blockEntities)
            .filter(path -> path.getFileName().toString().startsWith("CargoRail"))
            .filter(path -> path.getFileName().toString().endsWith(".java"))
            .toList()) {
            if (source.endsWith("CargoRailManager.java")) continue;
            assertFalse(Files.readString(source).contains("import static cn.or15.cargoverse.blockentity.CargoRailManager"),
                "Rail module depends statically on the lifecycle manager: " + source.getFileName());
        }
        String runtime = Files.readString(blockEntities.resolve("CargoRailLevelRuntime.java"));
        assertTrue(runtime.lines().count() <= 300,
            "CargoRailLevelRuntime grew beyond its remaining orchestration boundary");
        assertFalse(runtime.contains("CargoRailRestoreQueue<"));
        assertFalse(runtime.contains("Map<SpatialCell"));
        assertFalse(runtime.contains("Map<BlockPos, Cooldown>"));
        assertFalse(runtime.contains("private RailTransition findPathTransition("));
        assertFalse(runtime.contains("boolean switchToFixed("));
        assertFalse(runtime.contains("CargoRailAttachmentSavedData.get(level).put("));
        for (String state : List.of("rails", "interfaces", "connectionIndex", "connections",
            "topologyRuntime", "restoreQueue", "interfacesByCell", "cellByInterface", "cooldowns")) {
            assertTrue(runtime.contains("private final") && !runtime.contains("    final Map<BlockPos, CargoRailBlockEntity> " + state),
                "Runtime collection is exposed to sibling modules: " + state);
        }

        String physics = Files.readString(blockEntities.resolve("CargoRailPhysics.java"));
        assertFalse(manager.contains("import static cn.or15.cargoverse.blockentity.CargoRailPhysics"),
            "Lifecycle manager statically depends on physics implementation");
        assertFalse(physics.contains("CargoRailManager"),
            "Physics implementation depends on lifecycle manager");
        assertFalse(manager.contains("CargoRailTypes") || physics.contains("CargoRailTypes"),
            "Removed nested model container is still referenced");

        String groups = Files.readString(blockEntities.resolve("CargoRailGroupController.java"));
        String motion = Files.readString(blockEntities.resolve("CargoRailMotionController.java"));
        assertTrue(groups.contains("private final CargoRailGroupContext runtime"));
        assertTrue(groups.contains("private final CargoRailGroupState state"));
        assertFalse(groups.contains("CargoRailLevelRuntime"),
            "Group controller depends on the complete level runtime");
        assertTrue(motion.contains("private final CargoRailMotionContext runtime"));
        assertFalse(motion.contains("CargoRailLevelRuntime"),
            "Motion controller depends on the complete level runtime");
        String lifecycle = Files.readString(blockEntities.resolve("CargoRailConnectionLifecycle.java"));
        String transitions = Files.readString(blockEntities.resolve("CargoRailTransitionService.java"));
        assertTrue(lifecycle.contains("private final CargoRailConnectionContext context"));
        assertTrue(transitions.contains("private final CargoRailTransitionContext context"));
        assertFalse(lifecycle.contains("CargoRailLevelRuntime"));
        assertFalse(transitions.contains("CargoRailLevelRuntime"));

        String groupState = Files.readString(blockEntities.resolve("CargoRailGroupState.java"));
        for (String mutableState : List.of("groupsAtNode", "groupsByPath",
            "groups", "lastGroupTick", "poweredByPath", "captureEndpoints")) {
            assertTrue(groupState.contains("private final") && groupState.contains(mutableState),
                "Group state is not encapsulated: " + mutableState);
            assertFalse(groups.contains("private final Map") && groups.contains(mutableState),
                "Group controller owns mutable group state: " + mutableState);
        }
    }
}
