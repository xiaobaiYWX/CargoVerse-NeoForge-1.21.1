package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.CargoVerseMod;
import cn.or15.cargoverse.block.VehicleInstrumentBaseBlock;
import cn.or15.cargoverse.blockentity.VehicleInstrumentBlockEntity;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentModules;
import cn.or15.cargoverse.vehicleinstrument.VehicleInstrumentType;
import com.simibubi.create.AllItems;
import dev.simulated_team.simulated.ponder.SmoothMovementUtils;
import dev.simulated_team.simulated.ponder.instructions.CustomAnimateWorldSectionInstruction;
import dev.simulated_team.simulated.ponder.instructions.ScaleSceneInstruction;
import dev.simulated_team.simulated.ponder.instructions.TranslateYSceneInstruction;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.WorldSectionElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;

final class VehicleInstrumentsScene {
    private static final BlockPos PANEL = new BlockPos(3, 3, 4);
    private static final Vec3 BALLOON_PIVOT = new Vec3(4.5, 6, 4.5);
    private static final List<VehicleInstrumentType> MODULES = List.of(VehicleInstrumentType.COMPASS,
        VehicleInstrumentType.ALTITUDE, VehicleInstrumentType.SPEED_KPH, VehicleInstrumentType.AIR_PRESSURE);

    private VehicleInstrumentsScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.VEHICLE_INSTRUMENTS_SCENE, "Using Vehicle Instruments");
        scene.configureBasePlate(0, 0, 9);
        scene.removeShadow();
        scene.addInstruction(ponder -> {
            ponder.getTransform().yRotation.startWithValue(-14);
            ponder.getTransform().xRotation.startWithValue(-43);
        });

        var select = util.select();
        scene.showBasePlate();
        reframe(scene, .94F, -.65F);
        scene.idle(12);
        var balloon = scene.world().showIndependentSection(select.fromTo(0, 2, 0, 8, 5, 8), Direction.UP);
        scene.world().configureCenterOfRotation(balloon, BALLOON_PIVOT);
        VehicleInstrumentPonderPlayback.begin(scene, balloon, BALLOON_PIVOT);
        scene.idle(18);

        Vec3 panel = util.vector().topOf(PANEL);
        scene.overlay().showOutline(PonderPalette.BLUE, "instrument_panel", select.position(PANEL), 69);
        scene.overlay().showText(52).text("Hold an instrument module and right-click a vehicle instrument panel to install it.")
            .pointAt(panel).attachKeyFrame();
        scene.idle(14);
        install(scene, util, 1);
        scene.idle(32);

        scene.overlay().showText(80).text("Each panel holds up to four instruments. They appear in the order you install them.")
            .pointAt(panel).attachKeyFrame();
        for (int count = 2; count <= MODULES.size(); count++) install(scene, util, count);
        scene.effects().indicateSuccess(PANEL);
        scene.idle(36);

        scene.overlay().showText(90).text("Right-click with a Create wrench to remove the last instrument installed.")
            .pointAt(panel).attachKeyFrame();
        scene.overlay().showControls(panel, Pointing.DOWN, 27).rightClick().withItem(AllItems.WRENCH.asStack());
        scene.idle(17);
        setModules(scene, util, MODULES.size() - 1);
        scene.idle(17);
        scene.overlay().showControls(panel, Pointing.DOWN, 28).withItem(moduleStack(MODULES.getLast()));
        scene.idle(66);

        reframe(scene, .49F, -4.25F);
        scene.idle(15);
        scene.world().showSectionAndMerge(select.fromTo(0, 6, 0, 8, 12, 8), Direction.UP, balloon);
        scene.idle(22);
        scene.overlay().showText(108)
            .text("Mount the panels on your vehicle. Once it is moving, the instruments read and display its flight data in real time.")
            .independent().attachKeyFrame();
        VehicleInstrumentPonderPlayback.takeOff(scene);
        fly(scene, balloon, new Vec3(-1.6, 3, -.35), new Vec3(-10, 19, 11), 44);
        fly(scene, balloon, new Vec3(3.4, -1.1, .7), new Vec3(18, -42, -23), 48);
        fly(scene, balloon, new Vec3(-1.8, -.15, -.35), new Vec3(-8, 23, 12), 32);

        reframe(scene, .98F, -3.45F);
        scene.idle(26);
        scene.overlay().showText(111)
            .text("Watch the compass and attitude indicator as the balloon turns and banks. The speed and climb rate change with its motion.")
            .independent().attachKeyFrame();
        fly(scene, balloon, new Vec3(-1.05, 1.3, -.3), new Vec3(9, 16, 18), 34);
        fly(scene, balloon, new Vec3(2.1, -1.2, .6), new Vec3(-19, -33, -36), 46);
        fly(scene, balloon, new Vec3(-1.05, -.1, -.3), new Vec3(10, 17, 18), 34);
        reframe(scene, .49F, -4.25F);
        scene.idle(33);
        scene.markAsFinished();
    }

    private static void install(SceneBuilder scene, SceneBuildingUtil util, int count) {
        scene.overlay().showControls(util.vector().topOf(PANEL), Pointing.DOWN, 17).rightClick()
            .withItem(moduleStack(MODULES.get(count - 1)));
        scene.idle(12);
        setModules(scene, util, count);
        scene.idle(8);
    }

    private static void setModules(SceneBuilder scene, SceneBuildingUtil util, int count) {
        var installed = new VehicleInstrumentModules();
        MODULES.subList(0, count).forEach(installed::add);
        scene.world().modifyBlock(PANEL, state -> state.setValue(VehicleInstrumentBaseBlock.INSTRUMENTS, count), false);
        scene.world().modifyBlockEntityNBT(util.select().position(PANEL), VehicleInstrumentBlockEntity.class, installed::write);
    }

    private static ItemStack moduleStack(VehicleInstrumentType module) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CargoVerseMod.MOD_ID, module.id()))
            .getDefaultInstance();
    }

    private static void reframe(SceneBuilder scene, float zoom, float yOffset) {
        scene.addInstruction(new ScaleSceneInstruction(zoom, 24));
        scene.addInstruction(new TranslateYSceneInstruction(yOffset, 24));
    }

    private static void fly(SceneBuilder scene, ElementLink<WorldSectionElement> balloon,
                            Vec3 offset, Vec3 rotation, int duration) {
        scene.addInstruction(CustomAnimateWorldSectionInstruction.move(balloon, offset, duration, SmoothMovementUtils.cubicSmoothing()));
        scene.addInstruction(CustomAnimateWorldSectionInstruction.rotate(balloon, rotation, duration, SmoothMovementUtils.cubicSmoothing()));
        scene.idle(duration);
    }
}
