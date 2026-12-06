package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.block.AutomaticCargoMachineBlock;
import cn.or15.cargoverse.block.EnclosureFenceBlock;
import cn.or15.cargoverse.block.PlayerTradeLogisticsTunnelBlock;
import cn.or15.cargoverse.blockentity.AutomaticCargoMachineBlockEntity;
import cn.or15.cargoverse.blockentity.EnclosureCoreBlockEntity;
import cn.or15.cargoverse.cargo.entity.LivingCargoIdentity;
import cn.or15.cargoverse.playertrade.enclosure.EnclosureDoorMotion;
import cn.or15.cargoverse.trade.AutomaticCargoLoading;
import cn.or15.cargoverse.trade.visual.CargoDroneFlight;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.element.ElementLink;
import net.createmod.ponder.api.element.EntityElement;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class PaddockScene {
    private static final BlockPos CORE = new BlockPos(4, 1, 6);
    private static final BlockPos LOADER = new BlockPos(8, 1, 8);
    private static final BlockPos LEVER = new BlockPos(6, 1, 8);
    private static final AABB INTERIOR = new AABB(2, 1, 1, 7, 9, 5);
    private static final int PERIMETER = 22;
    private static final int AREA = 20;
    private static final int SHEEP_TO_LOAD = 2;
    private static final Vec3 CARGO_TARGET = new Vec3(9, 5.15, 12.5);
    private static final float BEAM_LENGTH = 1.874375F; // The north-facing loader's muzzle is at z=9.125625.

    private PaddockScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.PADDOCK_SCENE, "Building and Using a Paddock");
        scene.configureBasePlate(0, -2, 15);
        scene.scaleSceneView(.55F);
        scene.setSceneOffsetY(-.55F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-24));
        AutomaticCargoPonderPlayback.begin(scene);

        var select = util.select();
        scene.world().showSection(select.fromTo(0, 0, 0, 8, 0, 8), Direction.UP);
        scene.idle(14);
        scene.world().showSection(select.fromTo(3, 1, 5, 5, 2, 7), Direction.DOWN);
        caption(scene, 76, util.vector().topOf(CORE.above()), "Place the paddock core first. It tracks the enclosure and makes its animals available as cargo.");
        scene.idle(80);

        var left = select.fromTo(1, 1, 0, 1, 1, 5).add(select.position(2, 1, 5));
        var back = select.fromTo(2, 1, 0, 6, 1, 0);
        var right = select.fromTo(7, 1, 0, 7, 1, 5);
        var last = select.position(6, 1, 5);
        var fences = left.copy().add(back).add(right).add(last);
        scene.world().modifyBlocks(fences, state -> state.setValue(EnclosureFenceBlock.MARKINGS, 0), false);
        caption(scene, 92, util.vector().topOf(2, 1, 5), "Build with marking fences on the core's level. Connect its two fence sockets with an unbroken loop.");
        for (var pos : left) {
            scene.world().showSection(select.position(pos), Direction.DOWN);
            scene.idle(3);
        }
        for (int x = 2; x <= 6; x++) {
            scene.world().showSection(select.position(x, 1, 0), Direction.DOWN);
            scene.idle(4);
        }
        for (int z = 0; z <= 5; z++) {
            scene.world().showSection(select.position(7, 1, z), Direction.DOWN);
            scene.idle(3);
        }
        scene.idle(38);
        scene.world().showSection(last, Direction.DOWN);
        scene.idle(14);
        scene.world().restoreBlocks(fences);
        scene.world().modifyBlockEntityNBT(select.position(CORE), EnclosureCoreBlockEntity.class, PaddockScene::markComplete);
        scene.effects().indicateSuccess(CORE);

        scene.overlay().chaseBoundingBoxOutline(PonderPalette.GREEN, "paddock_volume", INTERIOR, 115);
        var heightBase = new Vec3(INTERIOR.maxX, INTERIOR.minY, INTERIOR.minZ);
        var heightTop = heightBase.add(0, INTERIOR.getYsize(), 0);
        scene.overlay().showBigLine(PonderPalette.GREEN, heightBase, heightTop, 115);
        caption(scene, 110, heightBase.lerp(heightTop, .5),
            "Only the columns inside the loop count. Detection extends eight blocks above the floor by default, and every four floor tiles provide space for one animal.");
        scene.idle(120);

        var firstSheep = animal(scene, EntityType.SHEEP, new Vec3(3, 1, 2.3), 24);
        scene.idle(10);
        var secondSheep = animal(scene, EntityType.SHEEP, new Vec3(5.8, 1, 3.65), -25);
        scene.idle(10);
        animal(scene, EntityType.COW, new Vec3(4.7, 1, 2.6), -40);
        caption(scene, 66, new Vec3(4.5, 2.5, 3), "Bring animals into the completed paddock. This one can supply up to five animals.");
        scene.idle(70);

        scene.rotateCameraY(59);
        scene.idle(24);
        scene.world().showSection(select.fromTo(7, 1, 8, 8, 1, 8), Direction.DOWN);
        scene.world().showSection(select.position(6, 1, 6).add(select.position(8, 1, 7)), Direction.DOWN);
        var tunnels = select.fromTo(7, 1, 6, 8, 1, 6);
        scene.idle(14);
        scene.world().showSection(tunnels, Direction.DOWN);
        scene.idle(12);
        scene.world().modifyBlocks(tunnels, state -> state.setValue(PlayerTradeLogisticsTunnelBlock.ACTIVE, true), false);
        caption(scene, 84, util.vector().topOf(7, 1, 6),
            "Connect the core's storage port to the automatic cargo loader through logistics tunnels and entrances on the same frequency.");
        scene.idle(89);

        scene.world().showSection(select.fromTo(7, 1, 10, 10, 5, 14), Direction.DOWN);
        scene.world().setBlock(LEVER, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
            .setValue(LeverBlock.FACING, Direction.WEST), false);
        scene.world().showSection(select.position(LEVER), Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(LOADER), Pointing.DOWN, 36).rightClick();
        caption(scene, 84, util.vector().topOf(LOADER), "Aim the loader at a livestock container. Right-click the loader and set it to load two sheep per trip.");
        var sheep = new LivingCargoIdentity(ResourceLocation.withDefaultNamespace("sheep"));
        scene.world().modifyBlockEntity(LOADER, AutomaticCargoMachineBlockEntity.class,
            loader -> loader.configureLoading(new AutomaticCargoLoading.Settings(sheep, true, SHEEP_TO_LOAD)));
        scene.idle(88);

        scene.overlay().showControls(util.vector().centerOf(LEVER), Pointing.DOWN, 24).rightClick();
        caption(scene, 98, util.vector().topOf(LOADER),
            "Apply redstone power. The loader finds the container and the drone flies a complete delivery cycle.");
        scene.idle(14);
        scene.world().modifyBlock(LEVER, state -> state.setValue(LeverBlock.POWERED, true), false);
        scene.world().modifyBlock(LOADER, state -> state.setValue(AutomaticCargoMachineBlock.POWERED, true), false);
        scene.effects().indicateRedstone(LEVER);
        AutomaticCargoPonderPlayback.beam(scene, BEAM_LENGTH);
        AutomaticCargoPonderPlayback.fly(scene, CARGO_TARGET, false);
        scene.idle(CargoDroneFlight.DURATION);

        scene.world().modifyBlockEntityNBT(select.position(CORE), EnclosureCoreBlockEntity.class, tag -> {
            // The display is derived state and isn't carried in the core's saved NBT.
            markComplete(tag);
            tag.put("DoorMotion", EnclosureDoorMotion.begin(scene.getScene().getCurrentTime(), null).write());
        });
        scene.world().modifyEntity(firstSheep, entity -> entity.discard());
        scene.world().modifyEntity(secondSheep, entity -> entity.discard());
        scene.idle((int) EnclosureDoorMotion.begin(0, null).release());
        intakeSmoke(scene);
        scene.overlay().showControls(CARGO_TARGET, Pointing.DOWN, 55).withItem(new ItemStack(Items.SHEEP_SPAWN_EGG, SHEEP_TO_LOAD));
        caption(scene, 92, new Vec3(4.5, 2, 4.6), "Two sheep are loaded. The doors and smoke show the intake, and the cow remains in the paddock.");
        scene.idle(35);
        scene.world().modifyBlock(LEVER, state -> state.setValue(LeverBlock.POWERED, false), false);
        scene.world().modifyBlock(LOADER, state -> state.setValue(AutomaticCargoMachineBlock.POWERED, false), false);
        AutomaticCargoPonderPlayback.beam(scene, 0);
        scene.idle(61);
        scene.markAsFinished();
    }

    private static void markComplete(CompoundTag tag) {
        tag.putBoolean("DisplayComplete", true);
        tag.putInt("DisplayPerimeter", PERIMETER);
        tag.putInt("DisplayArea", AREA);
        tag.putLong("UiRevision", 1);
    }

    private static ElementLink<EntityElement> animal(SceneBuilder scene, EntityType<? extends Mob> type, Vec3 position, float yaw) {
        return scene.world().createEntity(level -> {
            var mob = type.create(level);
            if (mob != null) {
                mob.moveTo(position.x, position.y, position.z, yaw, 0);
                mob.setYHeadRot(yaw);
                mob.setYBodyRot(yaw);
                mob.setNoAi(true);
            }
            return mob;
        });
    }

    private static void intakeSmoke(SceneBuilder scene) {
        Vec3 doorway = Vec3.atBottomCenterOf(CORE).add(0, .9, -1.45);
        for (int column = -1; column <= 1; column++) {
            var origin = doorway.add(column * .5, .1, -1.4);
            var emitter = scene.effects().simpleParticleEmitter(ParticleTypes.CLOUD, doorway.subtract(origin).scale(.18));
            scene.effects().emitParticles(origin, emitter, 1, 5);
        }
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
