package cn.or15.cargoverse.architecture;

import cn.or15.cargoverse.test.CargoVerseTestKit;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RotaryDockingModularityArchitectureTest {
    @Test
    void rotaryDockingKeepsKineticsStatePairingAndPhysicsSeparated() throws Exception {
        Path root = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/blockentity");
        for (String module : List.of("DockingEndpoint.java", "RotaryDockingActuator.java",
            "RotaryDockingStateMachine.java", "RotaryDockingPairingService.java",
            "RotaryDockingGeometry.java", "RotaryDockingConstraintFactory.java",
            "RotaryDockingConstraintController.java", "RotaryDockingAlignment.java",
            "RotaryDockingAlignmentCoordinator.java",
            "RotaryDockingPortIndex.java", "RotaryDockingEndpointIdentity.java",
            "RotaryDockingEndpointStatus.java", "RotaryDockingRestoreRecord.java",
            "RotaryDockingRestorer.java")) {
            assertTrue(Files.isRegularFile(root.resolve(module)), "Missing rotary docking module: " + module);
        }

        String facade = Files.readString(root.resolve("RotaryDockingConnectorBlockEntity.java"));
        assertTrue(facade.contains("extends KineticBlockEntity"));
        assertTrue(facade.contains("this.stateMachine.tick(serverLevel, this.getSignedActuationSpeed())"));
        assertTrue(facade.contains("tag.put(RESTORE_RECORD, record.toTag())"),
            "The connector must persist its logical endpoint identity and recovery phase");
        assertTrue(facade.contains("this.restorer.process(serverLevel)"),
            "Runtime ticking must give persisted connection restoration priority");
        assertTrue(facade.contains(
            "RotaryDockingConnectorBlock.modelRight(this.getBlockState()).getOpposite()"),
            "Engagement RPM sign must follow the exported model's local X axis");
        assertTrue(facade.contains("return this.interfacePartPos()"),
            "The heavy interface must dock from its automatically placed second half");
        assertFalse(facade.contains("CargoDocking"),
            "The heavy interface must not depend on the legacy cargo docking system");
        assertFalse(facade.contains("RotaryConstraintHandle"),
            "The kinetic facade must not own raw physics handles");
        assertFalse(facade.toLowerCase().contains("redstone"),
            "The rotary connector must be controlled only by signed kinetics");
        assertTrue(facade.lines().count() <= 180, "Rotary docking facade became a monolith");

        String bootstrap = Files.readString(CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/CargoVerseMod.java"));
        assertTrue(bootstrap.contains(
            "ModBlocks.HEAVY_DOCKING_INTERFACE.get(), () -> 6.0D"),
            "The heavy interface must apply a 6 SU Create stress impact");

        String pairing = Files.readString(root.resolve("RotaryDockingPairingService.java"));
        assertTrue(pairing.contains("RotaryDockingPortIndex.nearby("));
        assertTrue(pairing.contains("HeavyConnectionPointBlockEntity"));
        assertFalse(pairing.contains("CargoDocking"),
            "Heavy pairing must target only heavy connection points");
        assertFalse(pairing.contains("getAllEntities") || pairing.contains("blockEntityList"),
            "Rotary docking search must use the incremental port index");
        assertTrue(pairing.contains("CAPTURE_RADIUS = 0.60D"),
            "Heavy docking capture must use the interface-part-centered 0.6 block radius");
        assertTrue(pairing.contains("captureDistance(level, this.connector, passive)"));
        assertFalse(pairing.contains("RigidBodyHandle") || pairing.contains("addLinearAndAngularVelocity"),
            "Heavy docking capture must not apply magnetic guidance velocity");
        assertTrue(pairing.contains("this.constraints.capture(level, candidate)"));
        assertTrue(pairing.contains("this.constraints.promote(level, candidate)"),
            "A completed stroke must promote the temporary lock to a bearing");
        assertFalse(pairing.contains("northFacesPerpendicular"),
            "Model north-face normals must not restrict heavy docking capture");
        assertTrue(pairing.contains("bearingAxesWithinCaptureAngle("),
            "Capture must reject connection points whose West-East axes differ too much");
        assertTrue(pairing.contains("RotaryDockingEndpointIdentity"),
            "Pairing must identify moving endpoints by structure UUID and local position");

        String geometry = Files.readString(root.resolve("RotaryDockingGeometry.java"));
        assertTrue(geometry.contains("BEARING_REAR_OFFSET = 3.0D / 16.0D"));
        assertTrue(geometry.contains("BEARING_UP_OFFSET = 2.0D / 16.0D"),
            "The rotary anchor must resolve to model coordinate 5,10,8");
        assertFalse(geometry.contains("OPPOSED_DOT_TOLERANCE"),
            "Capture alignment must not require a pre-aligned facing angle");
        assertFalse(geometry.contains("PERPENDICULAR_DOT_TOLERANCE"));
        assertTrue(geometry.contains("return firstLevel != secondLevel"),
            "A world-fixed heavy interface must be compatible with a moving connection point");
        assertTrue(geometry.contains("MAX_CAPTURE_AXIS_ANGLE_DEGREES = 30.0D"));
        assertTrue(geometry.contains("FINAL_LOCK_POSITION_TOLERANCE = 0.25D"));
        assertTrue(geometry.contains("FINAL_LOCK_AXIS_ANGLE_DEGREES = 5.0D"));
        assertTrue(geometry.contains("CONNECTION_POINT_UP_OFFSET = 4.0D / 16.0D"),
            "The connection-point bearing must use model coordinate 5,12,8");

        String controllerSource = Files.readString(root.resolve("RotaryDockingConstraintController.java"));
        String coordinator = Files.readString(root.resolve("RotaryDockingAlignmentCoordinator.java"));
        assertFalse(controllerSource.contains("FixedConstraintHandle temporaryHandle"),
            "Individual interfaces must not own competing temporary fixed constraints");
        assertTrue(coordinator.contains("Map<StructurePair, AlignmentGroup>"));
        assertTrue(coordinator.contains("FixedConstraintHandle handle"),
            "Each structure pair must share one temporary alignment handle");
        assertFalse(coordinator.contains("installPersistent("),
            "The shared alignment coordinator must not install final constraints for members");
        assertTrue(coordinator.contains("createdTick")
                && coordinator.contains("selectInitialMain(level)"),
            "The unique guide main must be selected from pre-guidance candidate geometry");
        assertTrue(coordinator.contains("group.main == participant"),
            "Only the fixed main may complete shared guidance");
        assertTrue(coordinator.contains("rejectAll()"),
            "Failure of the unique main must reject every waiting subordinate");
        assertTrue(coordinator.contains("WAITING_FOR_MAIN")
                && coordinator.contains("MAIN_LOCKED")
                && coordinator.contains("MAIN_FAILED"),
            "Finalization must retain an explicit monotonic main lifecycle");
        assertTrue(coordinator.contains("if (this.state == State.MAIN_FAILED) return false;")
                && coordinator.contains("this.state == State.WAITING_FOR_MAIN"),
            "A failed finalization group must never be committed back to MAIN_LOCKED");
        assertFalse(facade.contains("ForTest"),
            "GameTest assembly must not expand the production rotary-docking facade");
        assertTrue(pairing.contains("readyForIndependentCommit()"),
            "Each interface must commit only after its own engagement stroke completes");
        assertTrue(pairing.contains("!this.constraints.finalizationMain()")
                && pairing.contains("withinFinalLockTolerance"),
            "Only subordinate interfaces may be rejected by the final tolerance filter");
        assertTrue(controllerSource.contains("RotaryConstraintHandle persistentHandle"));
        assertTrue(controllerSource.contains("this.persistentHandle = created;"));
        assertTrue(controllerSource.indexOf("this.persistentHandle = created;")
            < controllerSource.indexOf("this.clearTemporary(level);"),
            "Bearing promotion must install the persistent handle before releasing alignment");

        String alignment = Files.readString(root.resolve("RotaryDockingAlignment.java"));
        String bearingFactory = Files.readString(root.resolve("RotaryDockingConstraintFactory.java"));
        assertTrue(alignment.contains("firstBody == null") && alignment.contains("new Quaterniond()"));
        assertTrue(bearingFactory.contains("new RotaryConstraintConfiguration("),
            "Final heavy connections must remain rotary rather than fixed constraints");
        assertTrue(bearingFactory.contains("ServerSubLevel firstBody =")
            && bearingFactory.contains("? body : null"),
            "Static-world controller constraints must pass a null first physics body to Sable");
        assertTrue(bearingFactory.contains("transform(globalAxis")
                && bearingFactory.contains("invert().transform(globalAxis"),
            "Current-position subordinate bearings must begin with coincident world axes");

        String stateMachine = Files.readString(root.resolve("RotaryDockingStateMachine.java"));
        assertTrue(stateMachine.contains("abortFailedFinalization(level)"),
            "Waiting subordinates must observe main failure before completing their stroke");
        assertTrue(stateMachine.contains("this.pairing.cancelCandidate(level)"),
            "Stopping before full closure must release the temporary lock");
        assertTrue(stateMachine.contains("RotaryDockingEndpointStatus.WAITING")
            && stateMachine.contains("suspendPairingForRestore(level)"),
            "Temporarily unavailable endpoints must enter restoration instead of disconnecting");
        assertTrue(stateMachine.contains("RotaryDockingEndpointStatus.INVALID"),
            "Only permanently invalid endpoints may be disconnected immediately");

        String identity = Files.readString(root.resolve("RotaryDockingEndpointIdentity.java"));
        assertTrue(identity.contains("structureId") && identity.contains("localPos"));
        assertTrue(identity.contains("getPlot().getCenterBlock()"),
            "Moving endpoint positions must be stored relative to their Sable plot");
        String restorer = Files.readString(root.resolve("RotaryDockingRestorer.java"));
        assertTrue(restorer.contains("MAX_ATTEMPTS") && restorer.contains("MAX_BACKOFF_TICKS"),
            "Connection restoration must have bounded retry work and backoff");
        assertTrue(restorer.contains("restoreConnected") && restorer.contains("restoreFailed"),
            "Restoration must rebuild the bearing or explicitly degrade state");
        String index = Files.readString(root.resolve("RotaryDockingPortIndex.java"));
        assertTrue(index.contains("invalidate(level, this, identity, false)"),
            "Lazy invalidation must use the unified endpoint cleanup path");
        assertTrue(index.contains("index.interfaceByPoint.remove(identity)"),
            "Unified endpoint invalidation must release occupancy");
        assertTrue(index.contains("connector.onPassivePortUnavailable(identity, retryable)"),
            "Unified endpoint invalidation must notify the occupying interface");

        String actuator = Files.readString(root.resolve("RotaryDockingActuator.java"));
        assertTrue(actuator.contains("DEFAULT_THRESHOLD_TURNS = 4.0D"),
            "The engagement stroke must leave enough time for discovery and temporary alignment");

        Path blockRoot = CargoVerseTestKit.projectRoot()
            .resolve("src/main/java/cn/or15/cargoverse/block");
        String controller = Files.readString(blockRoot.resolve("RotaryDockingConnectorBlock.java"));
        assertTrue(controller.contains("implements IBE<RotaryDockingConnectorBlockEntity>, ICogWheel"));
        assertTrue(controller.contains("return false;"),
            "The heavy connector must not expose an axial shaft connection");
        assertTrue(controller.contains("HEAVY_DOCKING_INTERFACE_PART"),
            "The heavy interface item must place its second block automatically");
        assertTrue(controller.contains("public InteractionResult onWrenched("));
        assertTrue(controller.contains("connector.hasPhysicalConnection()"),
            "Wrench rotation must be rejected while a physical connection exists");
        assertTrue(controller.contains("context.getClickedFace()"),
            "The clicked placement cell must remain the controller origin for all six faces");
        assertTrue(controller.contains("HeavyDockingOrientation.placementFront(context, mountFace)")
                && controller.contains("HeavyDockingOrientation.rotateClockwise(oldFacing, mountFace)"),
            "Placement and wrench rotation must use the same mounting-plane frame");
        assertTrue(controller.contains("pos.relative(modelRight(state))")
                && controller.contains("setValue(HeavyDockingInterfacePartBlock.MOUNT_FACE"),
            "The second half must be placed on model +X while copying the front/up frame");
        assertTrue(controller.contains("KineticBlockEntity.switchToBlockState("),
            "Rotating the controller must rebuild its Create kinetic state safely");
        assertTrue(controller.contains("HeavyDockingOrientation.modelRight(front, up).getAxis()"),
            "The cog axis must follow the exported model's local X axis");
        assertTrue(controller.contains("HeavyDockingInterfacePartBlock.removeFromController("),
            "Controlled assembly changes must remove the second half silently");
        assertTrue(Files.isRegularFile(blockRoot.resolve("HeavyDockingInterfacePartBlock.java")));
        String part = Files.readString(blockRoot.resolve("HeavyDockingInterfacePartBlock.java"));
        assertTrue(part.contains("implements com.simibubi.create.content.equipment.wrench.IWrenchable"));
        assertTrue(part.contains("controller.rotateAssembly("),
            "Wrenching the second half must delegate to the controller");
        assertTrue(part.contains("return Shapes.empty();"),
            "The automatically placed second half must not have collision");
        assertTrue(part.contains("return SHAPE;"),
            "The automatically placed second half must retain a full selection outline");
        assertTrue(part.contains("level.removeBlock(pos, false)"),
            "Controller-driven removal must avoid block-breaking particles and drops");
        assertTrue(Files.isRegularFile(blockRoot.resolve("HeavyConnectionPointBlock.java")));
        String connectionPointBlock = Files.readString(
            blockRoot.resolve("HeavyConnectionPointBlock.java"));
        assertTrue(connectionPointBlock.contains(
            "Block.box(0.0D, 0.0D, 8.0D, 16.0D, 16.0D, 16.0D)"));
        assertTrue(connectionPointBlock.contains("getCollisionShape("));
        assertTrue(connectionPointBlock.contains("shapeFor(state.getValue(FACING))"),
            "Heavy connection-point collision must follow its six-way model rotation");
        assertTrue(connectionPointBlock.contains("context.getClickedFace()")
                && connectionPointBlock.contains(
                    "HeavyDockingOrientation.placementFront(context, mountFace)")
                && connectionPointBlock.contains("case UP -> UP_SHAPE")
                && connectionPointBlock.contains("case DOWN -> DOWN_SHAPE"),
            "Heavy connection points must place and collide on all six faces");
        assertTrue(Files.isRegularFile(root.resolve("HeavyConnectionPointBlockEntity.java")));

        String legacyPort = Files.readString(root.resolve("CargoDockingPortBlockEntity.java"));
        String legacyPairing = Files.readString(root.resolve("CargoDockingPairingService.java"));
        assertFalse(legacyPort.contains("RotaryDocking") || legacyPairing.contains("RotaryDocking"),
            "The legacy docking system must remain unaware of heavy docking");
    }
}
