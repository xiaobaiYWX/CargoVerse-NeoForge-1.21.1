package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.CargoDockingConnectorBlock;
import cn.or15.cargoverse.block.CargoDockingConnectorBlock.ConnectorState;
import cn.or15.cargoverse.registry.ModParticles;
import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static cn.or15.cargoverse.block.CargoDockingConnectorTransform.LOCK_TURN_TICKS;

final class ContainerConnectionScene {
    private static final BlockPos RECEIVER = new BlockPos(4, 6, 3);
    private static final BlockPos MISSING_CONNECTOR = new BlockPos(1, 5, 2);
    private static final List<BlockPos> CONNECTORS = List.of(
        new BlockPos(1, 5, 0), new BlockPos(4, 5, 0), MISSING_CONNECTOR, new BlockPos(4, 5, 2));
    private static final int FRAME_LIFT = 2;
    private static final Vec3 CARGO_LIFT = new Vec3(0, FRAME_LIFT + 1, 0);

    private ContainerConnectionScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.CONTAINER_CONNECTION_SCENE, "Docking a Cargo Container");
        scene.configureBasePlate(0, 0, 6);
        scene.scaleSceneView(.65F);
        scene.setSceneOffsetY(-1.35F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-28));
        CargoConnectionPonderPlayback.begin(scene);

        var select = util.select();
        scene.world().showSection(select.fromTo(0, 0, 0, 5, 0, 4), Direction.UP);
        scene.idle(10);
        var cargo = scene.world().showIndependentSection(select.fromTo(1, 1, 0, 4, 4, 3), Direction.DOWN);
        scene.idle(15);
        for (BlockPos connector : CONNECTORS) {
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, connector.below(), new AABB(connector.below()), 76);
        }
        caption(scene, 76, Vec3.atCenterOf(MISSING_CONNECTOR.below()),
            "A cargo container comes with several docking ports. This one has four.");
        scene.idle(82);

        var frame = scene.world().showIndependentSection(select.fromTo(0, 5, 0, 5, 6, 3), Direction.DOWN);
        scene.world().moveSection(frame, new Vec3(0, FRAME_LIFT, 0), 0);
        scene.idle(15);
        for (BlockPos connector : CONNECTORS) {
            Vec3 joint = framePosition(connector);
            scene.overlay().showLine(PonderPalette.GREEN, Vec3.atCenterOf(connector.below()), joint, 80);
        }
        caption(scene, 72, framePosition(MISSING_CONNECTOR),
            "Mount a cargo docking connector opposite each port to secure the container.");
        scene.idle(86);

        caption(scene, 76, framePosition(new BlockPos(2, 6, 2)),
            "The connectors work only when mounted on an assembled Sable physics structure.");
        scene.world().moveSection(frame, new Vec3(.65, 0, 0), 18);
        scene.idle(27);
        scene.world().moveSection(frame, new Vec3(-.65, 0, 0), 18);
        scene.idle(63);

        scene.overlay().showControls(framePosition(MISSING_CONNECTOR), Pointing.DOWN, 32).rightClick();
        caption(scene, 74, framePosition(MISSING_CONNECTOR),
            "Right-click a connector to configure its band and channel. All four connectors here use A-0.");
        scene.idle(88);

        highlightLocks(scene, CONNECTORS, 90);
        caption(scene, 82, framePosition(new BlockPos(2, 5, 2)),
            "Every port on one container needs a connector on the same physics structure, with the same band and channel.");
        scene.idle(96);

        caption(scene, 54, framePosition(RECEIVER),
            "One redstone pulse to a single connector activates the entire group. The blue locks search for nearby docking ports.");
        scene.idle(36);
        approach(scene, cargo, CONNECTORS);

        caption(scene, 70, framePosition(MISSING_CONNECTOR),
            "When the ports align, the locks turn green and make a quarter turn to secure the container.");
        lock(scene, cargo, CONNECTORS);
        scene.idle(71);

        caption(scene, 81, framePosition(RECEIVER),
            "Let the redstone signal turn off, then send another pulse to open the locks and release the container.");
        scene.idle(15);
        setReceiver(scene, true);
        setLocks(scene, CONNECTORS, ConnectorState.OFF);
        CargoConnectionPonderPlayback.turn(scene, false);
        scene.idle(LOCK_TURN_TICKS);
        setReceiver(scene, false);
        scene.world().moveSection(cargo, CARGO_LIFT.reverse(), 22);
        scene.idle(68);

        scene.world().setBlock(MISSING_CONNECTOR, Blocks.AIR.defaultBlockState(), false);
        scene.overlay().chaseBoundingBoxOutline(PonderPalette.RED, MISSING_CONNECTOR,
            new AABB(MISSING_CONNECTOR.above(FRAME_LIFT)), 96);
        caption(scene, 96, framePosition(MISSING_CONNECTOR),
            "Remove one connector. The remaining locks can engage briefly, but they will tear free if a port is missing a match.");
        scene.idle(34);
        var remaining = CONNECTORS.stream().filter(pos -> !pos.equals(MISSING_CONNECTOR)).toList();
        approach(scene, cargo, remaining);
        lock(scene, cargo, remaining);
        sparks(scene, remaining);
        setLocks(scene, remaining, ConnectorState.OFF);
        CargoConnectionPonderPlayback.snapOpen(scene);
        scene.world().moveSection(cargo, CARGO_LIFT.reverse(), 14);
        scene.idle(52);
        scene.markAsFinished();
    }

    private static void approach(SceneBuilder scene, ElementLink<WorldSectionElement> cargo, List<BlockPos> connectors) {
        setReceiver(scene, true);
        setLocks(scene, connectors, ConnectorState.SEARCHING);
        highlightLocks(scene, connectors, 32);
        scene.idle(12);
        setReceiver(scene, false);

        scene.world().moveSection(cargo, CARGO_LIFT.subtract(0, .16, 0), 22);
        scene.idle(22);
    }

    private static void lock(SceneBuilder scene, ElementLink<WorldSectionElement> cargo, List<BlockPos> connectors) {
        setLocks(scene, connectors, ConnectorState.CONNECTED);
        sparks(scene, connectors);
        scene.idle(1);
        CargoConnectionPonderPlayback.turn(scene, true);
        scene.world().moveSection(cargo, new Vec3(0, .16, 0), LOCK_TURN_TICKS);
        scene.idle(LOCK_TURN_TICKS);
    }

    private static void highlightLocks(SceneBuilder scene, List<BlockPos> connectors, int duration) {
        for (BlockPos pos : connectors) {
            scene.overlay().chaseBoundingBoxOutline(PonderPalette.BLUE, pos, new AABB(pos.above(FRAME_LIFT)), duration);
        }
    }

    private static void setReceiver(SceneBuilder scene, boolean powered) {
        scene.world().modifyBlock(RECEIVER, state -> state.setValue(RedstoneLinkBlock.POWERED, powered), false);
        if (powered) scene.effects().indicateRedstone(RECEIVER.above(FRAME_LIFT));
    }

    private static void setLocks(SceneBuilder scene, List<BlockPos> connectors, ConnectorState state) {
        for (BlockPos pos : connectors) {
            scene.world().modifyBlock(pos, block -> block.setValue(CargoDockingConnectorBlock.CONNECTOR_STATE, state), false);
        }
    }

    private static void sparks(SceneBuilder scene, List<BlockPos> connectors) {
        scene.addInstruction(ponder -> {
            var world = ponder.getWorld();
            var random = world.getRandom();
            for (BlockPos pos : connectors) {
                Vec3 joint = framePosition(pos);
                double phase = random.nextDouble() * Math.TAU;
                // Emit individual sparks so Ponder owns the whole burst and transforms it with the scene.
                for (int i = 0; i < 30; i++) {
                    double angle = phase + Math.TAU * i / 30;
                    double x = Math.cos(angle);
                    double z = Math.sin(angle);
                    double radius = .54 + random.nextDouble() * .06;
                    double speed = .13 + random.nextDouble() * .13;
                    world.addParticle(ModParticles.SPARKS_CONTINUED.get(),
                        joint.x + x * radius, joint.y + .12 - random.nextDouble() * .08, joint.z + z * radius,
                        x * speed, (.35 - random.nextDouble()) * .16, z * speed);
                }
            }
        });
    }

    private static Vec3 framePosition(BlockPos pos) {
        return Vec3.atCenterOf(pos.above(FRAME_LIFT));
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
