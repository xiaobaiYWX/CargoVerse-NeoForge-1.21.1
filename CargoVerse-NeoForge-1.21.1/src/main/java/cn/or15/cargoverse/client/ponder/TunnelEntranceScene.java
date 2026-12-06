package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.registry.ModItems;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

final class TunnelEntranceScene {
    private static final BlockPos TERMINAL_ENTRANCE = new BlockPos(2, 1, 4);
    private static final BlockPos VAULT_ENTRANCE = new BlockPos(0, 1, 2);
    private static final BlockPos TANK_ENTRANCE = new BlockPos(4, 1, 2);

    private TunnelEntranceScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.TUNNEL_ENTRANCE_SCENE, "Connecting a Logistics Tunnel Network");
        scene.configureBasePlate(0, 0, 6);
        scene.scaleSceneView(0.78F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(24));
        scene.showBasePlate();
        scene.idle(10);

        var select = util.select();
        var vault = select.fromTo(0, 1, 0, 1, 2, 1);
        var tank = select.fromTo(4, 1, 0, 5, 2, 1);
        var tunnels = select.fromTo(0, 1, 3, 4, 1, 3);
        scene.world().showSection(select.fromTo(1, 1, 5, 2, 1, 5), Direction.DOWN);
        scene.world().showSection(vault, Direction.DOWN);
        scene.world().showSection(tank, Direction.DOWN);
        scene.idle(16);

        scene.world().showSection(select.position(TERMINAL_ENTRANCE), Direction.DOWN);
        caption(scene, 80, util.vector().topOf(TERMINAL_ENTRANCE),
            "Place a tunnel entrance against the terminal's logistics port. A fresh entrance creates its own frequency.");
        scene.idle(84);

        scene.overlay().showControls(util.vector().topOf(TERMINAL_ENTRANCE), Pointing.DOWN, 36)
            .rightClick().withItem(ModItems.LOGISTICS_TUNNEL_ENTRANCE.get().getDefaultInstance());
        caption(scene, 84, util.vector().topOf(TERMINAL_ENTRANCE),
            "Hold another tunnel entrance and right-click the placed one to copy its frequency.");
        scene.idle(88);

        scene.world().showSection(select.position(VAULT_ENTRANCE), Direction.DOWN);
        scene.idle(12);
        scene.world().showSection(select.position(TANK_ENTRANCE), Direction.DOWN);
        scene.idle(12);
        for (var entrance : new BlockPos[]{TERMINAL_ENTRANCE, VAULT_ENTRANCE, TANK_ENTRANCE}) {
            scene.overlay().showOutline(PonderPalette.BLUE, entrance, select.position(entrance), 80);
            scene.effects().indicateSuccess(entrance);
        }
        caption(scene, 80, util.vector().topOf(TANK_ENTRANCE),
            "Attach entrances with the copied frequency to storage. Holding that entrance item highlights matching entrances.");
        scene.idle(84);

        scene.world().showSection(tunnels, Direction.DOWN);
        caption(scene, 84, util.vector().topOf(2, 1, 3),
            "Join all three entrances with logistics tunnels to give cargo a continuous route.");
        scene.idle(20);
        scene.world().modifyBlocks(tunnels, state -> state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE, true), false);
        scene.idle(68);

        var terminal = util.vector().of(2.5, 1.65, 4.5);
        var junction = util.vector().of(2.5, 1.65, 3.5);
        scene.overlay().showLine(PonderPalette.GREEN, terminal, junction, 110);
        for (var entrance : new BlockPos[]{VAULT_ENTRANCE, TANK_ENTRANCE}) {
            var end = new Vec3(entrance.getX() + .5, junction.y, entrance.getZ() + .5);
            var corner = new Vec3(end.x, junction.y, junction.z);
            scene.overlay().showLine(PonderPalette.GREEN, junction, corner, 110);
            scene.overlay().showLine(PonderPalette.GREEN, corner, end, 110);
        }
        scene.overlay().showOutline(PonderPalette.GREEN, VAULT_ENTRANCE, vault, 110);
        scene.overlay().showOutline(PonderPalette.GREEN, TANK_ENTRANCE, tank, 110);
        caption(scene, 110, util.vector().topOf(TERMINAL_ENTRANCE.south()),
            "The terminal automatically finds connected storage on the same frequency and uses the container that matches the cargo type.");
        scene.idle(114);
        scene.markAsFinished();
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
