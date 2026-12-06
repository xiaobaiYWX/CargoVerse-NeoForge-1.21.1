package cn.or15.cargoverse.client.ponder;

import cn.or15.cargoverse.blockentity.CargoBuilderBlockEntity;
import cn.or15.cargoverse.manufacturing.builder.CargoBlueprints;
import cn.or15.cargoverse.menu.CargoStructurePreviewSnapshot;
import cn.or15.cargoverse.worldui.SurfaceAnchor;
import cn.or15.cargoverse.worldui.terminal.CargoBuilderSurfaces;
import cn.or15.cargoverse.worldui.terminal.CargoBuilderWorldUi;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.level.PonderLevel;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class ContainerBuilderScene {
    private static final BlockPos BUILDER = new BlockPos(4, 1, 7);
    private static final BlockPos BARREL = new BlockPos(4, 1, 6);
    private static final Direction FACING = Direction.SOUTH;
    private static final BlockPos OUTPUT = new BlockPos(2, 2, 1);
    private static final Vec3i SIZE = new Vec3i(4, 5, 5);
    private static final BlockPos OUTPUT_END = OUTPUT.offset(SIZE).offset(-1, -1, -1);
    private static final String RECIPE = "cargoverse:spl/courier_mc_s";
    private static final String CONTAINER_NAME = "SPL Courier S";
    private static final int BUILD_TICKS = 200;

    private ContainerBuilderScene() {}

    static void build(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title(CargoVersePonderPlugin.CONTAINER_BUILDER_SCENE, "Building a Cargo Container");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.62F);
        scene.setSceneOffsetY(-.5F);
        scene.removeShadow();
        scene.addInstruction(ponder -> ponder.getTransform().yRotation.startWithValue(-30));
        CargoBuilderPonderPlayback.begin(scene, BUILDER, FACING, OUTPUT, SIZE, BUILD_TICKS);

        var select = util.select();
        var cargo = select.fromTo(OUTPUT, OUTPUT_END);
        Vec3 panel = Vec3.atBottomCenterOf(BUILDER).add(0, 1.2, 0);
        Vec3 blueprintSlot = Vec3.atBottomCenterOf(BUILDER).add(0, 1.4, -.36);
        Vec3 materials = util.vector().topOf(BARREL);
        Vec3 cargoCenter = Vec3.atLowerCornerOf(OUTPUT).add(SIZE.getX() / 2.0, 2, SIZE.getZ() / 2.0);
        var buttons = CargoBuilderSurfaces.create(BUILDER, FACING);
        Vec3 yellowButton = buttonCenter(buttons, CargoBuilderWorldUi.OPEN.buttonId());
        Vec3 greenButton = buttonCenter(buttons, CargoBuilderWorldUi.START.buttonId());
        var blueprint = CargoBlueprints.create(RECIPE);

        scene.world().showSection(select.layer(0), Direction.UP);
        scene.idle(10);
        scene.world().showSection(select.fromTo(BUILDER.west(), BUILDER.east()).add(select.position(BUILDER.above())), Direction.DOWN);
        scene.idle(12);
        caption(scene, 73, panel, "The Cargo Builder makes a container from a printed blueprint and the required materials.");
        scene.idle(86);

        scene.overlay().showControls(blueprintSlot, Pointing.DOWN, 34).rightClick().withItem(blueprint);
        caption(scene, 74, blueprintSlot,
            "Hold a printed cargo blueprint and right-click the builder. The blueprint slots in and projects the container.");
        scene.idle(14);
        scene.addInstruction(ponder -> {
            var world = ponder.getWorld();
            updateBuilder(world, tag -> {
                tag.put("DisplayedBlueprint", blueprint.save(world.registryAccess()));
                tag.put("Preview", capturePreview(world).saveToTag());
                tag.putLong("Origin", OUTPUT.asLong());
                tag.putInt("Duration", BUILD_TICKS);
                tag.putString("Name", CONTAINER_NAME);
                tag.putString("State", "idle");
                tag.putBoolean("MissingMaterials", true);
            });
        });
        scene.idle(75);

        scene.rotateCameraY(-55);
        scene.world().showSection(select.position(BARREL), Direction.DOWN);
        scene.overlay().showOutline(PonderPalette.BLUE, "supply_barrel", select.position(BARREL), 74);
        caption(scene, 74, materials, "Place a barrel directly behind the builder and put the required materials in it.");
        scene.idle(88);

        scene.overlay().showControls(yellowButton, Pointing.DOWN, 32).rightClick();
        caption(scene, 81, yellowButton, "Press the yellow button to check the recipe's material list and what is still missing.");
        scene.idle(6);
        CargoBuilderPonderPlayback.press(scene, CargoBuilderWorldUi.OPEN);
        scene.idle(92);

        caption(scene, 73, materials, "This S-size Courier takes 32 iron ingots, 8 standard fastener crates and 2 industrial components crates.");
        scene.world().modifyBlock(BARREL, state -> state.setValue(BarrelBlock.OPEN, true), false);
        supply(scene, materials, 0, new ItemStack(Items.IRON_INGOT, 32));
        supply(scene, materials, 1, material("standard_fasteners", 8));
        supply(scene, materials, 2, material("industrial_components", 2));
        scene.world().modifyBlock(BARREL, state -> state.setValue(BarrelBlock.OPEN, false), false);
        scene.addInstruction(ponder -> updateBuilder(ponder.getWorld(), tag -> tag.putBoolean("MissingMaterials", false)));
        scene.rotateCameraY(55);
        scene.idle(25);

        caption(scene, 68, panel,
            "To manufacture a container, your shipping license must meet or exceed its size class. This one requires at least an S license.");
        scene.idle(80);

        scene.overlay().showControls(greenButton, Pointing.DOWN, 34).rightClick();
        caption(scene, 88, greenButton,
            "Once the materials are ready, press the green button. The drones build the container behind the terminal.");
        scene.idle(16);
        CargoBuilderPonderPlayback.press(scene, CargoBuilderWorldUi.START);
        scene.idle(4);
        CargoBuilderPonderPlayback.startBuild(scene);
        scene.addInstruction(ponder -> updateBuilder(ponder.getWorld(), tag -> {
            tag.putLong("Job", 1);
            tag.putString("State", "printing");
        }));
        scene.world().modifyBlockEntity(BARREL, BarrelBlockEntity.class, BarrelBlockEntity::clearContent);
        scene.idle(BUILD_TICKS);

        scene.addInstruction(ponder -> updateBuilder(ponder.getWorld(), tag -> {
            tag.putLong("Job", 0);
            tag.put("Preview", CargoStructurePreviewSnapshot.EMPTY.saveToTag());
            tag.putString("State", "complete");
        }));
        scene.world().showSection(cargo, null);
        scene.effects().indicateSuccess(OUTPUT.offset(2, 3, 2));
        caption(scene, 76, cargoCenter, "The container is complete. The drones return to the builder.");
        scene.idle(85);
        scene.markAsFinished();
    }

    private static ItemStack material(String item, int count) {
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("cargoverse", item)), count);
    }

    private static void supply(SceneBuilder scene, Vec3 at, int slot, ItemStack stack) {
        scene.overlay().showControls(at, Pointing.DOWN, 20).withItem(stack);
        scene.idle(11);
        scene.world().modifyBlockEntity(BARREL, BarrelBlockEntity.class, barrel -> barrel.setItem(slot, stack.copy()));
        scene.idle(11);
    }

    private static CargoStructurePreviewSnapshot capturePreview(PonderLevel world) {
        var blocks = new ArrayList<CargoStructurePreviewSnapshot.PreviewBlock>();
        for (BlockPos pos : BlockPos.betweenClosed(OUTPUT, OUTPUT_END)) {
            var state = world.getBlockState(pos);
            if (!state.isAir()) blocks.add(new CargoStructurePreviewSnapshot.PreviewBlock(
                pos.getX() - OUTPUT.getX(), pos.getY() - OUTPUT.getY(), pos.getZ() - OUTPUT.getZ(), Block.getId(state)));
        }
        return new CargoStructurePreviewSnapshot(SIZE.getX(), SIZE.getY(), SIZE.getZ(), 0, blocks);
    }

    private static void updateBuilder(PonderLevel world, Consumer<CompoundTag> change) {
        if (world.getBlockEntity(BUILDER) instanceof CargoBuilderBlockEntity builder) {
            var registries = world.registryAccess();
            var tag = builder.getUpdateTag(registries);
            change.accept(tag);
            builder.loadWithComponents(tag, registries);
        }
    }

    private static Vec3 buttonCenter(List<SurfaceAnchor> surfaces, String id) {
        var anchor = surfaces.stream().filter(surface -> surface.surfaceId().equals(id)).findFirst().orElseThrow();
        return anchor.point(anchor.canvasWidth() / 2.0, anchor.canvasHeight() / 2.0, .03);
    }

    private static void caption(SceneBuilder scene, int duration, Vec3 target, String text) {
        scene.overlay().showText(duration).text(text).pointAt(target).attachKeyFrame();
    }
}
